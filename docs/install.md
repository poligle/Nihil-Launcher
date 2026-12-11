# Install

1. Download `nihil-launcher-v….apk` from the
   [latest release](https://github.com/poligle/Nihil-Launcher/releases/latest). The
   `.sha256` next to it checks the download: `sha256sum -c nihil-launcher-v….apk.sha256`.
2. Open it on the phone and let your browser or file manager install apps when Android
   asks.
3. Open **NIHIL** from the app list and tap **Home app**, or Settings → Apps → Default
   apps → Home app.

The light on the frame needs notification access; the double tap, and the same light over
other apps, the accessibility service. NIHIL's preferences take you to both. The first time
NIHIL is the home app it asks whether to put on its own wallpaper, the night in LEDs, as
the desktop starts, or keep yours; the studio changes it. Installed from an APK file,
Android 13 and later may grey them out as a *restricted setting*: App info → ⋮ → **Allow restricted
settings**, or grant them [from the computer](#grant-once-from-the-computer), after which
NIHIL's Accessibility switch turns the service on by itself.

## Grant once from the computer

What Android lets only the shell grant, the computer grants over adb, once: write secure
settings, which NIHIL's switches use, and notification access for the light on the edge, with no
restricted setting in the way. With the phone on wireless debugging, from this repository
inside `nix develop`:

```sh
tools/phone pair IP:PORT       # Developer options → Wireless debugging → Pair device with pairing code
tools/phone connect IP:PORT    # the port on Wireless debugging's own screen
tools/phone grant
```

It lasts until NIHIL is uninstalled. With [Shizuku](https://shizuku.rikka.app) running on the
phone, Preferences → **Shizuku** gives NIHIL access, and **Grant**, beside Secure settings, does
the same in one tap.

To see NIHIL at other sizes, from the same place, with the phone on adb:

```sh
tools/phone screens [--out DIR] [--only NAMES]
```

It sets a small phone (360 × 640 dp), a small tablet (600 × 960 dp) and a tablet (800 × 1280 dp)
in turn, each upright and on its side, and the font at 1.3 and 2.0, and for each screen of
NIHIL asks you to open it and press Enter to take it (`s` skips, `q` stops). Only the home
screen and Settings open from adb, so the rest are yours to open. The screenshots go to
`nihil-screens-DATE` beside the repository, and the phone's size, density, font scale and
rotation come back as they were, also on Ctrl-C.

## Build

JDK 17 and the Android SDK: platform 36, build-tools 36.0.0.

```sh
git clone https://github.com/poligle/Nihil-Launcher nihil-launcher
cd nihil-launcher
```

**Android Studio** — open the folder and press Run.

**Nix** — the flake has a dev shell with the JDK, the SDK and `adb`:

```sh
nix develop
./gradlew installDebug      # the phone on USB or wireless debugging
./gradlew test              # the pure Kotlin core on the JVM
```

On recent NixOS (systemd 258) USB access works out of the box; on older releases, use
`programs.adb.enable`. Wireless debugging works everywhere: Developer options →
Wireless debugging → *Pair device with pairing code*, then `adb pair IP:PORT` and
`adb connect IP:PORT` with the port of the main screen.

`./gradlew assembleRelease` builds a minified APK, signed with the debug key unless you
pass your own. Every push runs the tests and a build on CI; a tag publishes a signed
release ([RELEASING.md](../RELEASING.md)).
