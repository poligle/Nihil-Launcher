# What's in it

- **The frame.** The screen is black and the wallpaper is a rounded card set into it, the
  same frame as the desktop. The status bar and the gesture bar sit on the frame, and the
  card follows the screen's own rounded corners.
- **The drawer is the frame growing, and the desktop's launcher.** Swipe up and the card's
  bottom edge follows your finger until the whole screen is frame. The apps in a monochrome
  grid, the first result raised and in colour, the field at the bottom by your thumb.
- **The desktop's clock.** A black card with the time in dots, the day and the date; under a
  hairline, the battery as ten LEDs (red at 15 % when it isn't charging), the next alarm and
  the apps with unread notifications.
- **The home screen in pages.** The card and the favourites are the first page, where they
  always were, laid out on the grid of the desktop's widgets; the other pages slide in from
  the side, as the deck's. Under them, with two or more, a dot for each on a piece of the
  frame, the one in sight drawn long, as the desktop's workspaces.
- **Arranged as the desktop's widgets.** Hold the card, or an app and move it, or choose
  Arrange: everything takes a border of ink, goes where you drag it, grows from its corner and
  goes on the cross, and an app goes from one list to another or makes a list of its own. Hold
  it at a side for the next page, or a new one. Nothing is kept until ✓, and back puts it all
  back. [More](reference.md#arranging-the-home).
- **A catalog of widgets, and notes.** + while arranging, or Add a widget, shows NIHIL's
  widgets, each drawn small as it comes. Notes are the desktop's: Markdown, with tasks that
  tick with a touch and links of the web, written in a sheet over the keyboard, as many as you
  want. [More](reference.md#notes).
- **Photos in dots.** A photo you choose, drawn in dots as big as its box, as many as you want;
  NIHIL keeps a copy and asks for no permission to your photos.
- **The phone, the board and the computer.** A system card with the battery, its temperature,
  the memory and the storage in rows of dots; a column of the board, as many cards as fit, that
  opens Tasks; and the computer the deck is paired with, what plays there, its volume and the
  deck's keys, asked every 10 s by the network only while in sight.
- **The phone's calendar.** The month with a dot under the days that have something and today in
  a circle, and what comes next, from the calendars the phone shows; read on the phone, with the
  calendar permission asked for by its key, and opened at today with a tap.
- **Screen time in dots.** A week of 7 × 24 dots, lighter the longer the screen was on in that
  hour, and today's total, read on the phone with usage access.
- **Other apps' widgets.** Under NIHIL's own in the catalog, by app; drawn by their app at the
  size of their box, in NIHIL's greys, moved and taken away as NIHIL's are.
- **What plays on the phone.** The music widget shows the cover in dots, the app, the title and
  the artist, how far it has gone, and previous, play and next, from any player; it reads them
  with the notification access the light has, and asks for it with a key where it's missing.
- **The light on the edge.** With notification access, the desktop's light runs once round the
  frame for every notification, twice and in red for a call or an alarm, and climbs from the
  bottom when the charger goes in. With the accessibility service, round the screen's own
  corners over any app.
- **The deck.** Paired with NIHIL on your computer, the phone opens its apps and sites, plays
  its music, turns its volume, locks it and is its trackpad, with the desktop's own gestures.
  The desktop's kanban comes along, in sync, and Vector carries a text, a picture, a video or
  any file either way. [More](deck.md).
- **Sites, as apps.** Add one from the home screen's menu or a browser's share sheet: it
  waits in the drawer among the apps, goes on the home screen like them, and opens in Chrome
  in a tab of its own. [More](reference.md#sites).
- **One field.** Apps, actions and sums in a single search, accents and case ignored;
  `>` for actions, `=` for a calculator near the desktop's qalc: units, bases, percentages,
  derivatives, integrals and equations.
- **Wallpaper studio.** A photo becomes an LED matrix at the exact resolution of the
  screen, with the desktop's algorithm; a fresh install starts with NIHIL's night.
- **Icons in one voice.** Themed icons in ink; apps without one get their foreground layer
  in greys. Or grey, or the original colours. NIHIL's own is the Android robot in dots, as
  the desktop wears the NixOS snowflake.
- **Switches in the field.** Wi-Fi, Bluetooth, mobile data, aeroplane mode, location, Do
  not disturb, battery saver, dark theme and greyscale, after a `>`: a tap turns them on or
  off where you are and the drawer closes, their state beside them as the torch's. Location,
  the saver and greyscale need write secure settings, Do not disturb the notification access
  the light on the edge has (on Android 15 and later it is a mode of NIHIL's own), and all of them
  can go through Shizuku. Without, each opens its panel or setting, as before, and greyscale
  isn't there. [More](reference.md#switches).
- **Focus.** `> focus`, or its key in the deck's header: Do not disturb on the phone and on
  the paired computer at once, and greyscale too with write secure settings. Turned off, it
  undoes only what it did: a Do not disturb that was already on stays on. A watch that
  mirrors the phone's Do not disturb follows it. It is there when NIHIL can turn Do not
  disturb where you are.
- **Pause or stop an app.** With Shizuku, holding an app that isn't the system's offers to
  pause it, its icon faded and closed to you until you resume it from the same menu, and
  holding any app to force-stop it, with a second tap. Never NIHIL, Shizuku or its forks, Settings, what
  starts Shizuku again or what the phone needs to stay a phone.
- **What only adb can grant, granted once.** `tools/phone grant` from the computer, or
  [Shizuku](https://shizuku.rikka.app) on the phone with one tap on **Grant**, gives NIHIL
  write secure settings and notification access, and usage access for the screen time widget,
  with no restricted setting in the way; the
  secure settings stay until NIHIL is uninstalled, with or without Shizuku. With them,
  NIHIL's Accessibility switch turns its own service on and off, beside any others that
  are on, with no trip to Android's Accessibility. Preferences says
  whether Shizuku is running and whether they are granted. Without either, nothing changes.
  [More](install.md#grant-once-from-the-computer).
- **Spanish or English**, the phone's language or its own (Android 13 and later).
- **Smoked glass**, off unless chosen: the frame and every surface as dark glass, as on the
  desktop. The wallpaper NIHIL put on shows through frosted, clear and bent near the edges,
  bright dots glowing through it and lighting the edges near them (Android 13 and later);
  any other wallpaper shows through the smoke without the bend. What comes through is never
  brighter than 0.09 in any channel, so muted text keeps 4.5:1 over the brightest dots, and
  with the wallpaper dimmed it comes through dimmed too. Where no wallpaper is behind, as in
  Preferences, the deck and the tasks, each surface keeps its line under the glint.

## Wallpaper studio

<img align="right" src="screens/studio-night.webp" width="220" alt="A night sky over snowy mountains as a phone wallpaper made of LEDs.">

Hold the home screen → **NIHIL wallpaper**, or type `> wallpaper`.

Pick a photo and it becomes an LED matrix at the exact resolution of the screen (on a
tablet, a square as long as its longest side, so it shows dot for dot either way up), with
the same algorithm and constants as the desktop's
[`theme/dotmatrix.py`](https://github.com/poligle/Nihil-Shell/blob/nihil/theme/dotmatrix.py):
the light of each cell, the black point raised so a night sky stays off, single
highlights lit as stars, and LEDs that grow with their brightness.

Fine, normal or coarse dots; the home screen, the lock screen or both. It all happens on
the phone: the photo goes nowhere.

<sub>Right: the desktop's <code>night.jpg</code> through the studio's algorithm, normal dots.</sub>

<br clear="right">
