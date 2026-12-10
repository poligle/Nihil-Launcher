package com.nihilshell.launcher.deck

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class Computer(
    val name: String,
    val pin: String,
    val port: Int,
    val hosts: List<String>,
    var last: String?,
    val device: String,
    var psm: Int? = null,           // the LE channel the computer takes over Bluetooth, if it is on it
    var key: ByteArray? = null,     // what the UUIDs it announces come from, once it gave it
    var skew: Long = 0,             // its clock less this phone's, from the Date of its last answer
) {
    fun beacon() = BleLink.Beacon(pin, key, skew)
}

class Web(val url: String, val title: String)

class DeckStore private constructor(private val app: Context) {
    private val sp = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    @Volatile
    private var token: String? = null

    @Volatile
    private var bleKey: Pair<String, ByteArray>? = null     // the key sealed, and opened

    init {
        BleLink.attach(app)
    }

    val computer: Computer?
        get() = runCatching {
            val o = JSONObject(sp.getString(COMPUTER, null) ?: return null)
            val hosts = o.getJSONArray("hosts").let { a -> List(a.length()) { a.getString(it) } }
            Computer(
                o.getString("name"), o.getString("pin"), o.getInt("port"), hosts, o.optString("last").ifEmpty { null }, o.getString("device"),
                o.optInt("psm").takeIf { it > 0 }, bleKey(), o.optLong("skew"),
            )
        }.getOrNull()

    /** Opened from the Keystore once, then kept in memory. */
    fun token(): String? = token ?: synchronized(this) { token ?: sealed()?.also { token = it } }

    private fun sealed(): String? = runCatching { String(open(sp.getString(TOKEN, null) ?: return null), Charsets.UTF_8) }.getOrNull()

    /** The computer's Bluetooth key, sealed as the token is; opened once for each time it changes. */
    private fun bleKey(): ByteArray? {
        val sealed = sp.getString(BLE_KEY, null) ?: return null
        bleKey?.takeIf { it.first == sealed }?.let { return it.second }
        return runCatching { open(sealed) }.getOrNull()?.also { bleKey = sealed to it }
    }

    private fun seal(data: ByteArray): String {
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.doFinal(data)
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun open(text: String): ByteArray {
        val (iv, data) = text.split(':').map { Base64.decode(it, Base64.NO_WRAP) }
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return cipher.doFinal(data)
    }

    /** Without a token, only for the computer kept: one forgotten or paired again meanwhile stays so. */
    @Synchronized
    fun save(computer: Computer, token: String? = null) {
        if (token == null && kept() != computer.pin + " " + computer.device) return
        val o = JSONObject()
            .put("name", computer.name)
            .put("pin", computer.pin)
            .put("port", computer.port)
            .put("hosts", JSONArray(computer.hosts))
            .put("last", computer.last ?: "")
            .put("device", computer.device)
            .put("psm", computer.psm ?: 0)
            .put("skew", computer.skew)
        val edit = sp.edit().putString(COMPUTER, o.toString())
        if (token != null) {
            edit.putString(TOKEN, seal(token.toByteArray(Charsets.UTF_8)))
            this.token = token
        }
        val key = computer.key
        if (!(key contentEquals bleKey())) {
            if (key == null) {
                edit.remove(BLE_KEY)
            } else {
                edit.putString(BLE_KEY, seal(key).also { bleKey = it to key })
            }
        }
        edit.apply()
    }

    /** What the computer says of its Bluetooth in a state, kept, whoever asked for it; true when it changed. */
    fun learn(state: JSONObject, computer: Computer): Boolean {
        val said = BleLink.said(state.optJSONObject("ble"), computer.pin)
        if (said?.psm == computer.psm && said?.key contentEquals computer.key) return false
        computer.psm = said?.psm
        computer.key = said?.key
        save(computer)
        return true
    }

    private fun kept(): String? = runCatching {
        JSONObject(sp.getString(COMPUTER, null) ?: return null).let { it.getString("pin") + " " + it.getString("device") }
    }.getOrNull()

    /** Paired anew, with one computer at a time: the one before is let go here, and given back with its token to be told so. */
    fun paired(computer: Computer, token: String): Pair<Computer, String>? {
        val before = synchronized(this) { this.computer?.let { kept -> token()?.let { kept to it } } }
        save(computer, token)
        Vector.forget(app)
        if (before != null) DeckCache.dir(app).deleteRecursively()
        return before
    }

    /** Forgotten here or by the computer (a 401): token, Vector and icons go; not for an older pairing's token. */
    fun unpaired(token: String?): Boolean {
        synchronized(this) {
            if (token != token()) return false
            sp.edit().remove(COMPUTER).remove(TOKEN).remove(BLE_KEY).apply()
            this.token = null
            bleKey = null
        }
        Vector.forget(app)
        DeckCache.dir(app).deleteRecursively()
        return true
    }

    var webs: List<Web>
        get() = runCatching {
            val a = JSONArray(sp.getString(WEBS, "[]"))
            List(a.length()) { a.getJSONObject(it).let { o -> Web(o.getString("url"), o.optString("title")) } }
        }.getOrDefault(emptyList())
        set(value) {
            val a = JSONArray()
            value.forEach { a.put(JSONObject().put("url", it.url).put("title", it.title)) }
            sp.edit().putString(WEBS, a.toString()).apply()
        }

    var appsOrder: List<String>
        get() = runCatching { JSONArray(sp.getString(APPS_ORDER, "[]")).let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(emptyList())
        set(value) = sp.edit().putString(APPS_ORDER, JSONArray(value).toString()).apply()

    var keepScreenOn: Boolean
        get() = sp.getBoolean(KEEP_ON, false)
        set(value) = sp.edit().putBoolean(KEEP_ON, value).apply()

    /** Whether Android was asked once for nearby devices, for the computer over Bluetooth. */
    var askedBluetooth: Boolean
        get() = sp.getBoolean(ASKED_BLUETOOTH, false)
        set(value) = sp.edit().putBoolean(ASKED_BLUETOOTH, value).apply()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    companion object {
        const val FILE = "deck"
        const val STATE = "/v1/state?ble=2"     // ble=2: the key's UUIDs are looked for here
        private const val COMPUTER = "computer"
        private const val TOKEN = "token"
        private const val BLE_KEY = "ble_key"
        private const val WEBS = "webs"
        private const val APPS_ORDER = "apps_order"
        private const val KEEP_ON = "keep_screen_on"
        private const val ASKED_BLUETOOTH = "asked_bluetooth"
        private const val KEYSTORE = "AndroidKeyStore"
        private const val ALIAS = "nihil-deck-token"
        private const val CIPHER = "AES/GCM/NoPadding"

        @Volatile
        private var instance: DeckStore? = null

        fun get(context: Context): DeckStore =
            instance ?: synchronized(this) { instance ?: DeckStore(context.applicationContext).also { instance = it } }
    }
}
