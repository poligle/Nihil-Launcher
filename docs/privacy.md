# Permissions

| Permission                     | What for                                                          |
|--------------------------------|-------------------------------------------------------------------|
| `SET_WALLPAPER`                | The studio, and NIHIL's wallpaper if you take it when it is home  |
| `EXPAND_STATUS_BAR`            | Swipe down for the notifications                                  |
| `REQUEST_DELETE_PACKAGES`      | "Uninstall" in the app menu                                       |
| `INTERNET`                     | The deck, only ever to the computer it was paired with            |
| `POST_NOTIFICATIONS`           | What came over Vector, and that something was or wasn't sent      |
| `READ_CALENDAR`, optional      | The calendar widget: the phone's own calendars, read on the phone, asked for by its key |
| `PACKAGE_USAGE_STATS`, optional | The screen time widget: when the screen was on, hour by hour, read on the phone; given in Android's Usage access, by Shizuku or by `tools/phone grant` |
| `CAMERA`                       | The deck, to read the computer's pairing QR                       |
| `BLUETOOTH_SCAN`               | The deck, to find the paired computer when no network reaches it  |
| `BLUETOOTH_CONNECT`            | The deck, to open a channel to that computer                      |
| Notification access, optional  | The light on the frame and the unread icons                       |
| Accessibility, optional        | To lock the phone on a double tap, and the light on the edge over other apps |
| `QUERY_ADVANCED_PROTECTION_MODE` | Whether Advanced Protection is on, to say beside the Accessibility switch that Android 17 blocks the service; nothing else of it is read |
| `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE` | Whether Wi-Fi and mobile data are on, beside their switches |
| Shizuku or a fork of it, optional (`moe.shizuku.manager.permission.API_V23`; NIHIL looks for the apps that own it or are named in its list of managers, and no other) | The switches NIHIL turns as the shell, pausing and force-stopping an app from its menu, and granting what is below in one tap |
| `WRITE_SECURE_SETTINGS`, optional | Location, battery saver and greyscale, from their switches, and NIHIL's own accessibility service, from its switch; only adb or Shizuku can grant it |

`INTERNET` reaches only the paired computer, over HTTPS pinned to its key; the sites'
icons come through it too. Pairing tells the computer this phone's name; when its addresses don't answer, the phone asks the
local network for it (mDNS). The camera's frames never leave the phone: NIHIL reads the QR
itself. The clipboard is read only when you ask: Vector's paste, and Paste invitation when
pairing. Bluetooth is for the same computer, when its addresses don't answer: the phone looks
only for the UUIDs its key makes, a key it gives paired devices alone and the phone keeps
encrypted as the token, never for where it is (`neverForLocation`), and on the channel goes
the same HTTPS, pinned to its key. Of a notification, NIHIL looks at which app posted it,
its flags and its category, never its text; silent notifications and anything Do Not
Disturb holds back stay dark. With the music widget, NIHIL also reads what plays from
Android's media sessions (the app, the title, the artist, the cover and how far it has gone)
to show it, and sends its keys back there; that never leaves the phone.

Another app's widget on the home is drawn by that app, with what it decides to show; Android
asks you before NIHIL may hold it, and NIHIL listens to it only while it's in front.

A photo widget keeps a copy of the photo you choose inside NIHIL (2048 pixels at most on its
long side), and takes it away with the widget. Android's photo picker hands over only that one
photo, so NIHIL asks for no permission to your photos. The copies go from phone to phone with
Android's transfer, never to its cloud backup. The accessibility service reads no content and only
listens to NIHIL's own windows; the light it draws is a window of its own that takes no
touch, and is there only while the light runs.

Shizuku, if it is installed and you give NIHIL access in its own dialog, runs as the shell
only what you tap: a switch in the actions, pause, resume or force stop in an app's menu, or
granting write secure settings, notification access and usage access, or hiding the status bar everywhere
if you choose it, which it sends again after a restart and clears when you choose another
option. Each command
goes as its words, never through a shell, and NIHIL asks Android for nothing hidden. Its
server hands NIHIL its binder through `content://com.nihilshell.launcher.shizuku`, which
only the shell can call. Write secure settings, once granted, stays until NIHIL is
uninstalled; NIHIL writes with it only the settings of the switches you tap, and its own
accessibility service when you turn its switch on or off, added to the services that are on
and taken out alone, never any other. The state beside
a switch comes from Android's public answers, not from a command.
