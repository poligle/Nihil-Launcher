# Permissions

| Permission                     | What for                                                          |
|--------------------------------|-------------------------------------------------------------------|
| `SET_WALLPAPER`                | The studio, and NIHIL's wallpaper the first time it is home       |
| `EXPAND_STATUS_BAR`            | Swipe down for the notifications                                  |
| `REQUEST_DELETE_PACKAGES`      | "Uninstall" in the app menu                                       |
| `INTERNET`                     | The deck, only ever to the computer it was paired with            |
| `CAMERA`                       | The deck, to read the computer's pairing QR                       |
| `BLUETOOTH_SCAN`               | The deck, to find the paired computer when no network reaches it  |
| `BLUETOOTH_CONNECT`            | The deck, to open a channel to that computer                      |
| Notification access, optional  | The light on the frame and the unread icons                       |
| Accessibility, optional        | To lock the phone on a double tap, and the Glyph light over other apps |
| Shizuku, optional (`moe.shizuku.manager.permission.API_V23`) | Grants what NIHIL asks for below in one tap, as the shell |
| `WRITE_SECURE_SETTINGS`, optional | The system settings NIHIL changes for you; only adb or Shizuku can grant it |

`INTERNET` reaches only the paired computer, over HTTPS pinned to its key; the webs'
icons come through it too. The camera's frames never leave the phone: NIHIL reads the QR
itself. The clipboard is read only when you ask: Vector's paste, and Paste invitation when
pairing. Bluetooth is for the same computer, when its addresses don't answer: the phone looks
only for the UUIDs its key makes, a key it gives paired devices alone and the phone keeps
encrypted as the token, never for where it is (`neverForLocation`), and on the channel goes
the same HTTPS, pinned to its key. Of a notification, NIHIL looks at which app posted it,
its flags and its category, never its text; silent notifications and anything Do Not
Disturb holds back stay dark. The accessibility service reads no content and only
listens to NIHIL's own windows; the light it draws is a window of its own that takes no
touch, and is there only while the light runs.

Shizuku, if it is installed and you give NIHIL access in its own dialog, runs as the shell
only what you tap: granting write secure settings and notification access. Each command
goes as its words, never through a shell, and NIHIL asks Android for nothing hidden. Its
server hands NIHIL its binder through `content://com.nihilshell.launcher.shizuku`, which
only the shell can call. Write secure settings, once granted, stays until NIHIL is
uninstalled.
