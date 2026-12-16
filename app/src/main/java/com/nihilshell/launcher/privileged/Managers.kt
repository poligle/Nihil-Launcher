package com.nihilshell.launcher.privileged

/** The apps that run a server speaking Shizuku's protocol: the official one and its forks. */
object Managers {
    const val PERMISSION = "moe.shizuku.manager.permission.API_V23"

    val KNOWN = listOf("moe.shizuku.privileged.api", "af.shizuku.plus.api", "af.shizuku.plus.dhizuku", "kerneldroid.nightzuku")

    /** Whoever declares the permission first, then the known ones; only those [installed]. */
    fun order(owner: String?, installed: (String) -> Boolean): List<String> =
        (listOfNotNull(owner) + KNOWN).distinct().filter(installed)

    private const val ANDROID_17 = 37

    /** Shizuku 13.6 and older can't list apps on Android 17, so they never hand NIHIL the binder. */
    fun outdated(sdk: Int, versionName: String?): Boolean {
        if (sdk < ANDROID_17 || versionName == null) return false
        val parts = versionName.split('.', '-').mapNotNull { it.toIntOrNull() }
        return parts.size >= 2 && parts[0] == 13 && parts[1] <= 6
    }
}
