# Changelog

- NIHIL opens again. Since 0.5.2 the home, Preferences, the deck, the tasks and the wallpaper
  crashed as they opened, asking Android for the window's bars before the window had anything
  in it.
- Screen time on the home: a week of 7 × 24 dots, lighter the longer the screen was on in that
  hour, and today's total, read on the phone from when Android says the screen went on and off,
  every 5 minutes at most while in sight. Its key opens Android's Usage access; Shizuku's Grant
  and `tools/phone grant` give it too.
- Other apps' widgets on the home: the catalog offers them under NIHIL's own, by app, with
  their previews; Android asks once before NIHIL may hold one, and its app sets it up where it
  needs to. They are drawn by their app at the size of their box, with Android's colours as
  NIHIL's greys and grey all over where the icons are, and arranged as NIHIL's own: a long press
  takes one, the cross lets it go, a tap opens its settings where its app offers them again.
  After a restore on another phone they follow their new ids, or say they couldn't be loaded.
- The phone's calendar on the home, as the desktop's: the month with a dot under the days that
  have something and today in an ink circle, and what comes next, Now, Today, Tomorrow or the
  day with its time, as many rows as its box holds whole. It reads the calendars Android shows,
  all-day ones on their own days, with the calendar permission asked for by its key; while in
  sight it reads again when they change and each minute, and a tap opens the phone's calendar.
- Three more widgets for the home. System: the battery, its temperature (its dots red from
  45 °C), the memory and the storage, each a row of the desktop's dots with its figure. Tasks:
  a column of the board, chosen while arranging, with its count and as many cards as its box
  holds whole; a tap opens Tasks, and in sight it sends the board when it last went more than
  5 minutes ago. Computer: the deck's computer, what plays there with its cover in dots, the
  volume and the keys for caffeine, night light, lock and Focus, asked every 10 seconds while
  in sight; one that doesn't answer is off, not wrong, and its keys go faint. From the home,
  NIHIL reaches the computer by the network only, never by Bluetooth.
- Photos in dots on the home, as many as you want: Android's photo picker, with no permission
  asked, hands over the one you choose, NIHIL keeps a copy of 2048 px at most and draws it in
  4 dp dots the size of its box, 12 dp in from its frame. Chosen while arranging, it stays beside
  the old one until the arranging is kept, and Back puts the old one back. Too narrow for the
  words, the key to choose one is round. The copies go from phone to phone, not to the cloud.
- `tools/phone screens` takes screenshots of NIHIL from the computer over adb, at the
  phone's own size and at a small phone, a small tablet and a tablet, each upright and on its
  side, and with the font at 1.3 and 2.0. For each configuration it sets the size, density,
  font scale and rotation, opens the home screen and Settings itself, asks you to open each of
  the others (only those two can be opened from adb), and saves what you confirm into a folder
  beside the repository. The phone's size, density, font scale and rotation come back as they
  were, also on Ctrl-C.
- Shizuku is found by what it declares and not by one name: the app that owns its permission
  or one of the known forks is the one the Shizuku row opens, and none of them is ever paused
  or force-stopped from NIHIL. On Android 17 the row says *Out of date* when the manager
  installed is the official 13.6 or older, which runs there but can't hand NIHIL its binder.
- Android 17: with Advanced Protection on, Android lets only accessibility tools run, and
  NIHIL's service isn't one (it reads nothing, and says so), so the Accessibility row says
  *Blocked* instead of waiting for a service that won't start. The tasks keep their keyboard
  when the phone turns.
- The status bar can be hidden: in NIHIL's windows, or, with Shizuku running and NIHIL given
  access, everywhere, with Android's own flag, which NIHIL sends again after a restart as
  soon as Shizuku is back and clears when another option is chosen. The gesture bar can be
  hidden in NIHIL's windows, on gesture navigation, and comes back with a swipe from the
  bottom. Nothing is drawn under the camera, and while the gesture bar is hidden the home
  screen, the lists and the deck keep above where the home gesture starts.
- A music widget for the home: what plays on the phone, from any player, as the desktop's, with
  its cover in dots, the app, the title and the artist, how far it has gone in dots and the
  time, and previous, play and next. It reads Android's media sessions with the notification
  access the light already has, and where that's missing it has a key that asks for it. Its keys
  are 16 dp apart and 22 dp from the card's edge, and the time leaves them alone when the card
  is too narrow for both: nothing touches its frame at any width it can take, three columns at
  least.
- The deck's round keys stand apart: 16 dp between previous, play and next and between the
  volume's, 20 when the cards stand one over the other, and 12 between the header's rings, where
  some were 8 and seemed to touch.
- Arranging the home, nothing is drawn across a frame: the three dots of a corner stand 16 dp
  inside it, where they sat on its rounded line, and the pages end 12 dp above the + and the ✓,
  what was under them scrolling into sight, where the keys covered the edge of the last widget.
- A catalog of widgets: + while arranging, or Add a widget in the home's menu, opens a sheet
  with NIHIL's own, each drawn small as it comes, where a popup listed their names. One there
  can be only one of that is on already shows in grey and leads to its page. The first new one
  is the desktop's note: Markdown in a card, with titles, bold, italics, lists, quotes, code
  and links of the web, and tasks whose boxes tick with a touch. The pencil writes it in a
  sheet over the keyboard, in Space Mono, kept as you write; + makes another beside it, as
  big, and opens it. Nothing written is ever a tag, and a link opens in the browser only if
  it's of the web. A note with something written asks for the second tap on ✓ to go. With a
  keyboard, Tab goes on from what's on the page to +, the cross and ✓, and Enter or Space
  presses them: the cross takes away what's ringed.
- The home is arranged as the desktop's widgets are. Hold the card, or an app and move your
  finger, or choose Arrange in the home's menu: over a scrim, each thing takes a border of ink
  and, in its corner that faces the middle, the desktop's three dots. What you drag goes to the
  nearest place free where you let it go; from its corner a list takes any shape and the card
  grows wider or narrower; held at a side it goes to the page beside, and past the last to a
  new one. An app goes from one list to another, on any page, or to a gap, where it makes a
  list of its own. The cross takes away what's let go on it: the card until it's added again,
  where it was; a list for good, and, with apps in it, only after a second tap on ✓, which
  turns red and says "Again to delete". + adds the card or a new list, ✓, a tap on a gap or
  Home keeps it all and closes up empty pages, back puts it all back, and leaving the home
  keeps what was done but what needed that second tap. The keys of arranging stand clear of
  the system's gestures. With a keyboard, Tab and the arrows go through it all and move and
  size what's ringed; TalkBack has each step as an action, and says columns and page.
- The home screen is made of pages that slide, as the deck's: the first is the home as it
  was, the card and the favourites where they always were, now laid out on the grid of the
  desktop's widgets, and under the pages, when there are two or more, a dot for each on a
  piece of the frame, the one in sight drawn long, as the desktop's workspaces. Home on the
  home screen goes back to the first page; Page Up and Page Down, or Ctrl and an arrow, go
  from one to the next, and TalkBack goes by them as it scrolls and says which page of how
  many it is on. The card keeps room for its row of apps with unread notifications, so
  nothing moves when one comes: a list of favourites too long for the screen starts that much
  lower.
- The home screen keeps what's on it in a file of its own, `home.json`, written whole each
  time and never half, where the favourites were a line among NIHIL's preferences. They move
  there the first time, in their order, and stay in the preferences for a version before this
  one; nothing changes to the eye. The grid the home will lay its pages on comes with it: the
  desktop's own for its widgets, on columns.
- With **Screen on in the deck**, the deck rests after a minute untouched: dimmed to a fifth,
  what it shows moved a point or two each time, round nine places, so that its brightest parts,
  the play key, the lit keys, the trackpad's dots, don't stay lit on the same pixels of an
  OLED screen for hours. The first touch, or key, or back, only brings it back: it doesn't
  press anything or reach the computer through the trackpad. It doesn't rest under a sheet or
  a menu, or with TalkBack.
- With smoked glass on, the surfaces of Preferences, the deck and the tasks keep their line,
  under the glint: with no wallpaper behind them there was no bevel to show where they end,
  and the glint fades away from the light, so their bottom and right edges were gone.
- Under the computer's name the deck says how it reaches it as it goes: when the computer stops
  answering with the deck open, two polls later it says so, and when it answers again, it
  says it is connected and how. It used to say what it heard when the deck opened until it
  was opened again.
- Upright on a tablet, as Android 16 lets the deck be, its cards go one above the other where
  they stood side by side, two tall columns mostly empty: the music over the volume, which is a
  strip with its figure, sixteen LEDs and its keys, with the cover as wide as its card, up to
  640 dp; and the apps over the sites, which take only the height of their rows. How many apps
  and sites a row holds comes from the room their card has, in any orientation, and a small
  phone shows two whole rows of them.
- The deck's music is the desktop's dashboard: the cover in dots as big as its card has room
  for, from 144 dp on a small phone to 232 on a large one, where it was 104 on all of them,
  with the player's name over the song, as the dashboard says it, and the keys under the words
  beside it. On a tablet lying down the cover goes above, up to 640 dp across. With nothing
  playing its dots are unlit, as on the desktop. The volume's figure is as big as its place,
  over LEDs of the size of the desktop's, and its keys line up with the music's; muted, the
  figure goes grey and its title says so. With the largest text the cards scroll, where they
  cut what didn't fit.
- The deck's dots are the desktop's workspaces: a dot for each page and the one shown drawn
  long, and in landscape they stand on a rail at the side, as on the desktop's bar, where
  they took a row at the foot. The pages get that height back, which a small phone lying down
  was short of: the music's keys were cut at the bottom. Over the pages, the computer's name is
  the page's title, as big as a title is, and its keys sit together, the one that forgets it a
  little apart.
- Emoji, in a task, an app's or a shortcut's name or a song, are drawn at the height of the
  words around them, where Android's own font made them half as tall again as NIHIL's capitals;
  so are those typed in the search, a task or a sheet. Nothing runs past its frame any more: a
  key grows with words on two lines and keeps them inside its ring, the app menu is as wide as
  its longest line (Otra vez para forzar detención included) up to the screen, options go on to
  a second line when the first is full, and on a narrow phone the drawer's hints keep their keys
  without their words, the alarm goes under the battery on the clock's card, and the studio's
  labels take the room they need. A tile without a picture takes its first letter whole.
- The calculator says Error rather than show a number that could be wrong: a limit that only
  seems to settle (sin(pi/x) at 0 was 0, abs(x)^0.5 at 0 was 0.000316), a derivative where there
  is none ((-1)^x, abs(x) at 0), an equation with no root found, or a sum that overflows. A
  limit worked out from nearby values shows the nine digits it is sure of, two roots very close
  together are both shown, and … says an equation has more roots past the eight shown.
- The version comes from the tag, with nothing to edit for a release: a tag builds that version,
  and a build between two tags is the last one's with the commits after it (0.5.0-3-gabc1234)
  and its versionCode, so it installs over that release.
- NIHIL targets Android 16. Back closes the drawer, the menus, the sheets and the deck's full
  screen as before, and Android 16 shows where it goes as the gesture is made. The studio and
  the pairing camera turn with the phone: turned, the photo is on one side and its choices on
  the other, and the camera shows the room upright, with the text and the keys in a column
  beside it that scrolls when they need more, and it stays open, with a pairing on its way,
  as the phone turns. Its keys go one under the other when they don't fit side by side. On a
  tablet or an unfolded phone Android 16 lets the deck stand upright too.
- Built against Android 16 (API 36), with the Android Gradle plugin 8.13.2, Gradle 8.14.9
  and Kotlin 2.3.21, where it was API 35, AGP 8.7.3, Gradle 8.10.2 and Kotlin 2.0.21. The
  wrapper checks Gradle by its SHA-256, its jar is 8.14.9's, and `nix develop` has platform 36
  and build-tools 36.0.0. On Android 16 TalkBack hears a switch's state through the call
  Android 16 gives for it.
- The words, as the desktop's: the empty home says "No favourites", the studio, the pairing
  camera, the home-screen row and the wallpaper notice no longer explain how they work, and
  About is the version alone. What the desktop calls the same thing is called the same:
  No results, Appearance, NIHIL preferences, Discard, Muted, App info, and the light on the
  edge where the launcher said Glyph light; the deck's webs are Sites in English. A task's
  menu moves it left or right, not "Move to To do"; the count of apps has its singular; the
  alarm keeps the "a. m." of a 12 hour clock. The documentation lists every permission the
  manifest asks for, F-Droid has its changelog, and this file has its versions.
- Every icon NIHIL draws is now the desktop's, from Material Design Icons, filled, where most
  were NIHIL's own drawn in lines and sat beside the desktop's in the same row: the actions,
  the menus, the drawer's keys, the deck and the tasks. The same thing has the same icon
  everywhere, the lock as much as the settings, and Focus has its own, apart from Do not
  disturb's.
- The home's text has no shadow any more, as the frame has none: the shade behind the
  favourites is the whole scrim from the first of them down, where it used to fade in over the
  bottom half and leave the top ones of a long list on the bare wallpaper. On a white
  wallpaper they keep 5.13:1, and the line said when there are no favourites is in ink.
- The phone is the deck of one computer at a time, and now says so: paired with another, or
  with the same one again, it lets the one before go and tells that computer, if it answers,
  where it used to keep the phone among its devices for 90 days.
- What the computer sends to Vector that is bigger than 5 MB no longer comes over Bluetooth
  by itself, minutes on the link the keys and the trackpad use: it waits in Vector's box, and
  in a notification, with its size and **Download now**, and comes when the network answers.
  A big one the network drops halfway isn't started again over Bluetooth either.
- The first time NIHIL is the home app it no longer changes the wallpaper by itself: it asks,
  with **Use NIHIL's wallpaper** and **Keep mine**, and keeping yours, or closing the sheet,
  leaves it as it was. Where the keys of a sheet don't fit side by side they go one above
  the other.
- In the calculator, a comma between digits separates the arguments of a function that takes
  several when no `;` and no comma with a space do: `max(1,2)` is 2 and `gcd(12,18)` 6, where
  they gave 1.2 and nothing. With a `;` or a `, ` there the comma is still decimal, so
  `max(3,5; 1)` is 3.5 and `max(1,5, 2)` 2, and so it is in brackets and in a function of one
  argument, as in `sqrt(2,25)`.
- When the computer's address changes, the phone looks on the network only for what is
  announced as the computer announces itself (NIHIL), three addresses at most, and goes on
  as soon as one answers, where it waited three seconds and then tried, one after another,
  everything announced as a deck.
- Lighter: a cover or an icon from the computer, and a web's favicon, is decoded near the
  size it is shown, where a big one took tens of megabytes; the Glyph light leaves aside
  what doesn't count (ongoing and foreground notifications) and reads the rest off the main
  thread; the torch and the pairing camera ask the camera service off it too, so the home
  comes up sooner. The battery's LEDs while charging, the clock, the glass, the deck's keys
  and the QR reader no longer make something new each frame or each poll, and many apps
  installed or updated at once reload the list once.
- Tasks: a change made while the board is on its way to the computer, or just before
  leaving Tasks, goes right after, where it waited until Tasks opened again with the status
  saying it was synced. The phone keeps the newest 10,000 removals, as the desktop does, so
  a board used for long is no longer refused, and one the computer won't take says so
  rather than that it doesn't answer.
- The drawer follows the phone's language as soon as it changes, its names and their order,
  where it kept the old ones until an app was installed; in landscape it keeps clear of the
  three-button bar and the camera's cutout at the sides. Android asks to let NIHIL notify
  right after pairing, and before the first thing shared to the computer, not only when
  Tasks opens, so what the computer sends doesn't come in silence. Turned, split or with
  another font size, Tasks keeps its column, what was being typed and the task being
  edited, the studio its photo, and Settings its place; Vector's ring no longer turns with
  Tasks out of sight. **Try the light** is there only where it lights: with the Glyph light
  on and NIHIL as home. A list of the computer's apps with an odd entry leaves that entry
  out, where it closed the deck.
- Focus, after the `>` or as a key in the deck's header beside caffeine and the night light:
  Do not disturb on the phone and on the paired computer at once (the computer needs the
  `/v1/dnd` of a NIHIL as new as this), and greyscale too with write secure settings. Off,
  it undoes only what it turned on, so a Do not disturb or a greyscale that was already on
  stays on; the computer's goes off with it. What it turned is kept across a restart of
  NIHIL and when it is turned on again, and if the phone's Do not disturb won't take it, the
  greyscale it put goes back. It says what the computer did, as the other
  keys do, and it is offered only where NIHIL can turn the phone's Do not disturb itself.
- With Shizuku, an app's menu pauses an app that isn't the system's and resumes one NIHIL
  paused, and force-stops it after a second tap, as uninstalling takes one: a paused app's
  icon fades, as a paused work profile's did, and so does that of an app Android's own
  wellbeing paused, which is resumed there; Android keeps it closed until it is resumed.
  NIHIL, Shizuku, Settings and the root managers that start Shizuku again, the phone and the
  installer are never offered, nor apps of a work profile; a pause or a stop that didn't
  happen, by what Android says after it, says so. Without Shizuku the menu is as it was.
- With write secure settings, the Accessibility switch in Settings turns NIHIL's own service
  on and off by itself, where it used to send you to Android's Accessibility and, for an
  APK, past the restricted setting: it adds NIHIL to the services that are on and takes
  out only NIHIL, never any other. Without the grant, the switch does what it did.
- Switches after the `>`: Wi-Fi, Bluetooth, mobile data, aeroplane mode, location, Do not
  disturb, battery saver, dark theme and greyscale turn on or off with a tap where you are,
  the drawer closing, and say beside them whether they are on, as the torch does (in
  Spanish, agreeing with the name: «Activado», «Activada», «Activados»). Location, the saver
  and greyscale go by write secure settings, Do not disturb by the Glyph light's notification
  access (a mode of NIHIL's own from Android 15, which off ends only that mode and says so
  when one from the shade stays on), and any of them through Shizuku; greyscale
  is the colour correction set to monochromacy, and the correction you had comes back when
  it goes off. A switch that didn't change says so. Without what a switch needs it opens its
  panel or setting, as Wi-Fi and Bluetooth did, and greyscale isn't offered.
- What Android lets only the shell grant, granted once: `tools/phone grant`, from the
  computer over adb, or **Grant** in Settings with Shizuku running gives NIHIL write secure
  settings, and notification access for the Glyph light without the restricted setting in
  the way. `tools/phone pair` and `connect` bring the phone onto wireless debugging, as
  `tools/watch` does the watch. Settings → Behaviour says whether Shizuku is running and
  NIHIL has access (a tap asks for it, or opens Shizuku when it is stopped) and whether the
  secure settings are granted, each with its LED. NIHIL speaks Shizuku's protocol itself,
  without its library, and runs as the shell only what you tap, each command as its words;
  without Shizuku or the grant, nothing changes.
- Pairing without the camera: `nihil-deck pair` on the computer prints the invitation under
  its QR, and **Paste invitation** on the pairing screen takes it from the clipboard, for
  whoever can't point the camera or see the QR. The trackpad no longer tells TalkBack it can
  be tapped; the documentation says that it and the QR need sight. With Android's animations
  off, the Glyph light is a still ring for 600 ms where it used to show nothing at all.
- Putting things in order no longer needs a drag: a task's menu has **Move up** and **Move
  down** in its column, and holding an app or a web in the deck opens a menu with them too, as
  the favourites' had. The trackpad keeps out of the edges where Android's back and home
  gestures start, instead of losing a finger there to back, or to home in full screen.
- What is touched is 48 dp to the touch and drawn as before: the drawer's keys, its clear key
  and hints, the deck's header keys, full screen and page dots, Vector's keys, the pencil and
  the broom in Tasks, the options and the unread row on the clock's card. With large text the
  drawer and the deck show fewer columns, names under icons go on two lines, rows and cells
  grow instead of cutting their text, the favourites end in an ellipsis and the clock shrinks
  to fit its card. With the animations off (Android's animation scale at 0) what moves is
  drawn still: the charging LEDs lit to the level, the light of what is under way steady, the
  trackpad's glow gone with the finger, and Vector's box no longer starts its lap again every
  frame. A drag picked up vibrates on Android 12 and 13 too, and a long press once, not twice.
- TalkBack hears what is there, and once. A setting is one stop, its title as a switch, on or
  off, and says so when it changes; the switch is no stop of its own, nor a Tab of its own. The
  notices are spoken and stay as long as Time to take action asks, as does the second tap.
  The computer's caffeine and night light say whether they are on, and the volume is one stop
  with its figure, said again after a key turns it. Vector reads what waits and its size, and
  says what a tap does. The keys are buttons, the options a choice with the one chosen, and
  the sections and titles headings; the battery is read once, the drawer's clear key says
  Clear, its hints Actions and Calculate, and a hidden app that it is hidden.
- Everything a swipe or a long press opens can be reached without them. With TalkBack or
  Switch Access, **All apps** at the bottom of the home screen opens the drawer, and its
  actions and the clock card's reach the search, the computer, Tasks, the wallpaper studio,
  adding a web and the settings. With a keyboard, typing on the home screen opens the drawer
  with what was typed in its search (the search and all-apps keys open it too, and Menu the
  home screen's menu); Esc closes the drawer, a menu or a sheet and leaves a page, as back
  does; what has the focus is ringed in ink, as on the desktop, and the drawer's list shows
  the row the arrows are on. With a keyboard attached, the one on the screen stays away.
- Over Bluetooth the computer goes by a UUID that changes every 15 minutes with its address,
  made from a key it gives only to paired devices, inside TLS: whoever has seen it once no
  longer knows the laptop again. The phone keeps the key encrypted as the token, takes the
  computer's time from the Date of its answers, so clocks apart don't matter, and looks for
  the UUID made from the pin only with a computer not updated. It takes the key from every
  state it asks for, the deck's and Vector's listening every 15 minutes, as the key changes
  when the computer forgets another device. A device found is used until its UUID changes,
  and one that takes the channel and fails the pin, as anything near can announce the UUID it
  heard, is passed over for three minutes instead of tried again each time; a handshake cut
  short only sends the phone to look again.
- NIHIL's own sheets in place of Android's dialogs, which brought the phone maker's type,
  colours, buttons and shadow: adding or editing a web, adding one to the computer, editing a
  task, Open on the computer and sending with Vector from the share sheet. Flat and opaque
  over the scrim, the title in Space Grotesk, the fields as the desktop's (Space Mono, a line
  that turns grey with the focus), Cancel and the key that does it; an address that isn't
  one is said under the field, in ink after a red LED, where the deck used to close without
  a word. Adding a web from the share sheet says so with NIHIL's notice, not a toast.
- Smoked glass lets through no more than the desktop's does: no channel of the wallpaper
  brighter than 0.09, its hue kept, so the drawer's names, the date and the deck's lines keep
  4.5:1 over the brightest dots (they fell to 1.3:1 over a white one). With **Dim the
  wallpaper** on, the frame and the cards darken what they show too, instead of showing it
  brighter than around them. Without the glass its pictures of the wallpaper are let go.
- What can't be undone takes a second tap, as on the desktop: deleting a task, clearing the
  done ones, removing a web, uninstalling and forgetting the computer arm first, ringed in
  red, saying "Again to delete" (or to clear, remove, uninstall, forget), and go back to rest
  after three seconds; at rest nothing is red. Deleting a task and clearing the done ones
  went at the first tap before, to every device. Low battery is said in ink beside its red
  LEDs, not in small red text. What went wrong is said in ink after a red LED (the deck that
  doesn't answer, Tasks that couldn't sync, the studio, the QR, an access missing in
  Settings, the notices), and what is under way after a light that pulses.
- The desktop's design tokens, by name (`ui/Nihil.kt`): muted is #858585, as on the desktop,
  so the sums' line and the fields' placeholders read at 4.5:1 or more, and there are faint,
  code, the scrim, the pulse and the scales of text, dots, radii and spacing, one pixel of
  the desktop to one dp. Each piece measures what the desktop's does: the drawer's field in
  Space Mono at 13, its rows and the menu's at 48 with the text at 14 and the chosen one in
  Medium, the sums in dots at 56, the favourites at 22, the keys' hints, the cards and the
  menu rounded as there, a task on a card of its own, the day and date on one line, the
  cover of what plays in dots, and the pages 24 from their sides. A key is drawn 36 high in
  48 to the touch, and what can't be used is faint: the studio shows its settings once
  there is a photo and greys out Apply while it renders. Pressing is the desktop's hover,
  not a white flash. One scrim, black at 60%, darkens the wallpaper and the favourites, and
  the QR's bands are black. The motion is the desktop's: one curve everywhere, Vector's
  arrival, exit and flash, the charging sweep a step every half second and the light's rise.
- Away from the computer the phone tries less: the webs' icons, asked for at every return
  to the home screen while one was missing, are asked for again a quarter of an hour after
  the computer didn't answer, never over Bluetooth, and nothing of them runs on the main
  thread. Vector, listening with the screen on, looks for the computer over Bluetooth again
  ten minutes after it wasn't found instead of every couple of minutes, and goes on over
  Bluetooth as before once it answers there. A request takes up the last TLS session with
  the computer instead of a whole handshake.
- Vector in the share sheet asks first, naming what goes and the computer, as Open on the
  computer does: any app could start it and send the computer what it wanted in this
  phone's name. What is shared is read as soon as it is sent, and when it fails with no
  screen of NIHIL left to say so, a notification says it didn't go and why. The
  notification of what came asks for the phone to be unlocked before it copies or saves,
  and with the lock screen hiding what notifications say, it shows only who sent it. What a
  password manager copied isn't sent: "Passwords aren't sent", as on the computer.
- The deck's requests go by hand over the network too, as over Bluetooth, so the phone knows
  how far each one went: a key whose answer is lost is not pressed again another way (the
  volume went up twice, caffeine and night light undid themselves), only a question is
  asked again. A big file to Vector hears what the computer says before taking it all: no
  room on the computer, another file still coming, or this phone forgotten, instead of
  "doesn't answer" and the same file again over Bluetooth. Another key where the computer
  was says so, instead of "doesn't answer". What the computer sends is read up to a limit,
  and an answer that crawls is cut: half a minute, and as long as its size takes over the
  slowest Bluetooth. A name from the computer shows as it is written.
- When the computer forgets this phone, the phone forgets it at the first answer that says
  so, wherever it comes (the deck while open, Tasks, Vector, the trackpad, Open on the
  computer, the webs' icons), with what Vector had from it and its icons, and the deck goes
  to its pairing screen. The deck no longer went on asking with the old token until the
  computer stopped answering it, pairing again too, for a minute. The token is read from
  the Keystore once instead of at every icon and every few seconds.
- Pairing: with the camera denied, the screen says so and offers **Allow the camera**
  (Android's question again, or NIHIL's page in the system's settings once Android no longer
  asks) instead of asking over and over. Once paired, back leaves the deck instead of going
  to the pairing screen again; a pairing that ends after its screen is gone is kept; and a
  computer that said no says so, not that it doesn't answer. Forgetting the computer tells
  it even when the deck is left at once.

## 0.4.4 — 2026-11-19

- A read on a pipe the deck closed itself fails with an error on any JDK, where on some it
  looked as if the computer had finished; the tests ask for it.

## 0.4.3 — 2026-11-19

- The deck with no network in common: when none of the computer's addresses answer, the phone
  reaches it over Bluetooth LE, a channel to it (L2CAP) with the same HTTPS on it, pinned the
  same (`deck/BleLink.kt`, `deck/Wire.kt`). Everything goes that way: the keys, the music, the
  apps, the trackpad, Vector and pairing, even from a QR with no address. Nothing to pair in
  Android's settings; Android asks once for nearby devices, when the QR or the computer says it
  is on Bluetooth. The deck says **Connected: Bluetooth**, and a file over 5 MB to Vector says
  first that it will take a few minutes. It needs NIHIL on the computer with **Without a
  network, over Bluetooth** on.

## 0.4.2 — 2026-11-14

- Vector, as on the desktop: what the computer sends waits in the box until it is used,
  copied (a text or a picture), saved in `Download/Vector`, opened, shared or let go, and then
  the box is empty again; a tap does the first, and keys under it the rest, in place of the
  menu held. The notification copies and saves. Empty, a tap picks a picture or a file to
  send. What goes shrinks out of the box, and a notification says it went. A share counts
  once an app is chosen.

## 0.4.1 — 2026-11-14

- Vector, in Tasks above the kanban, in place of the deck's clipboard key: a text, a picture, a
  video or any file, up to 100 MB, either way between this phone and the computer. What the
  computer sends waits in a box of LEDs, a tap from the clipboard (a picture or a file as
  itself), and opens or is shared when held; a notification says it came. Its keys send what
  this phone copied, or a file picked, and **Vector** in the share sheet sends anything shared.
  Each side keeps only the last one. While the phone is on and paired it listens to the
  computer (`deck/Vector.kt`), which holds the request open until there is something. It needs
  a NIHIL on the computer with Vector.
- Settings say no more than their names: the lines that explained each section and option
  are gone, and only what needs doing stays (an access to allow, Glyph light listening). The
  deck's pairing screen is its title and its key.

## 0.4.0 — 2026-11-14

- Smoked glass, off unless chosen in Settings: the frame and every card, key and row as dark
  glass, as on the desktop. On the home screen the wallpaper shows through a third of the
  smoke and, with one NIHIL put on and Android 13 or later, as the desktop's glass has it:
  clear and bent at the edges, frosted beyond, the light of bright dots spread through the
  frost and gathered by the edge near them, with a glint where the light from the top left
  catches it (`ui/Glass.kt`, AGSL; the frost reads a chain of smaller copies of the
  wallpaper, made once as it loads). On Android 12 it is the wallpaper frosted through the
  smoke, flat; with another wallpaper, the smoke and the glint over it.
- F-Droid: NIHIL's page in `fastlane/` (English and Spanish, the icon, a banner and eight
  screenshots) and a draft of its F-Droid metadata in `docs/fdroid/`; `nihilVersionCode`
  is written out, for F-Droid to read, and the build checks it (`RELEASING.md`, F-Droid).
- The deck shares the clipboard with the computer: its key, next to the lock, sends what this
  phone copied there, or brings what the computer copied here. Android lets an app read its
  clipboard only while it is in front, so it goes when asked. It needs a NIHIL on the
  computer that knows it (the deck says so when it doesn't). Vector replaces it in 0.4.1.

## 0.3.6 — 2026-11-13

- On its side, the home screen has two panes no wider than a big phone: the clock's card
  at the top on the left and the favourites at the bottom against the right edge, under the
  thumb; on a tablet the wallpaper shows between them, and the shade behind the favourites
  stays behind them. Each pane keeps clear of the frame only on its own side, so a turned
  phone's cutout or buttons no longer take room from both. On a tablet the clock is the
  desktop's size.
- The drawer is no wider than the desktop's launcher, in the middle: on a tablet on its
  side the field and the grid no longer cross the whole screen.
- On a tablet the studio, and the night of a fresh install, draw the wallpaper as a square
  as long as the screen's longest side: Android shows its middle either way up, dot for
  dot, where an upright one was stretched on its side and its LEDs blurred.
- Open on the computer asks first, naming the web's site and the computer: any app on the
  phone could start it, not only the share sheet, and have the computer open a web of its
  own choosing without a word.

## 0.3.5 — 2026-11-10

- The home screen turns with the phone, as Android's auto-rotate says, and on a tablet: on
  its side, the clock's card on the left and the favourites on the right. The card is never
  wider than on a big phone.

## 0.3.4 — 2026-11-10

- Holding the home screen opens its menu again, and a double tap locks it again: the
  favourites' list, which fills the height since it starts at the bottom, kept the
  touches.
- Settings: Double tap to lock is Accessibility now, the setting for both things its service
  does: the double tap, and the Glyph light over other apps. Off, neither.
- Tasks: the done ones are struck through, as on the desktop, and cleared with its broom,
  the one its notifications have, instead of a word.
- The deck: the volume's card is narrower and fills its height, its level in LEDs too,
  and its keys at the music's. Swiping the header changes workspace from any of them,
  the trackpad too, which goes full screen from its corner and says nothing but why it
  doesn't work, when it doesn't. What plays on the computer shows as it changes, not only
  after a key.

## 0.3.3 — 2026-11-10

- The deck forgets the computer with a cross instead of a bin, and its dots have no names
  beside them.
- The home screen's favourites fade where they meet the clock, instead of going over it.
- Webs on the phone too: Add a web, holding the home screen, or Add to NIHIL from a
  browser's share sheet. They are in the drawer among the apps, go on the home screen as
  apps do, and open in Chrome (or the phone's browser without it), each in its own tab.
  Their icons come from the paired computer, as the deck's webs' do; without it, their
  letter.
- Tasks: held and moved, a card goes to another place in its column, and the desktop has
  the same order (each card has a rank there, as the desktop's: `core/TaskBoard.kt`). A
  pencil on each card writes it again. A side from before doesn't undo an order.
- The deck's third workspace is the computer's trackpad: the fingers go to a touchpad
  there, and its own driver makes of them what the laptop's touchpad does (a tap clicks,
  two fingers right-click and scroll, three middle-click, a pinch zooms, and the desktop's
  gestures run). LEDs light up under the fingers. It needs NIHIL on the computer from this
  day on.

## 0.3.2 — 2026-11-09

- The deck's top has the computer's caffeine, night light and lock, with the desktop's own
  icons, lit while on (NIHIL on the computer from this day on). The lock is no longer under
  the volume.
- The phone's screen staying on in the deck is a setting now: Settings, Screen on in the deck.
- The cover of what plays is in greys, as everything else.
- No NIHIL over the deck and the tasks; in Settings, and on the deck before pairing, NIHIL is
  the logo's own dots, with its one-column I.

## 0.3.1 — 2026-11-09

- The README and nihilshell.com/android wear the launcher's own logo, the Android robot in
  dots before NIHIL, instead of the old ring and the desktop's snowflake; the website has
  the icon as its favicon and its own social image (`docs/brand/social-preview.png`).
- CI: a dependency that fails to download is tried 8 times instead of 3, and a new version
  no longer starts the build without its cache.

## 0.3.0 — 2026-11-08

- Tasks: the desktop's kanban on the phone, synced through the deck. Each side goes on alone
  and the next sync keeps what both did: the text written last and the column chosen last
  win for each card, a deletion wins over anything older (`core/TaskBoard.kt`).
- The deck: the cover of what plays; caffeine, the cup at the top, keeps the screen on; apps
  and webs put in order by holding one and moving it; "Connected: address".
- The home screen's favourites scroll when there are more than fit under the clock, and move
  when held, as the deck's tiles.
- The studio applies a wallpaper with one key, and then asks where: home screen, lock screen
  or both.
- Holding the home screen no longer offers the system's wallpaper.
- Everything is written in sentence case, and nothing is set apart with "·" any more.
- The icon is only the robot's lit dots, on black; the README and the website show it, and the
  website uses it as its favicon.
- More room above "Try the light".

## 0.2.0 — 2026-11-08

- The Glyph light for notifications runs on the home screen even when a heads-up
  notification takes the focus (One UI did, and the light never ran). Settings says whether
  Android has connected NIHIL to the notifications, and **Try the light** runs it.
- The battery charging is the desktop's: a light scans from the level to the end, an LED
  every 160 ms, each one fading in and out.
- Settings' headings are written as the desktop's: Look, Behaviour, Apps, About.
- The version is one line (`nihilVersion`); Android's versionCode comes from it, so every
  release and pre-release goes up on its own.
- The deck is landscape and fits one screen, in workspaces as the desktop's: the music,
  the volume and the lock in one; the apps and the webs, each scrolling on its own, in the
  other. Swipe between them or tap their dots. Forgetting the computer is the bin at the top.
- "Open on the computer" from the share sheet works over whatever is on screen, without
  turning the phone.
- The calculator is nearer the desktop's (qalc): percentages as it reads them
  (200 + 15% = 230), `mod`, degrees (sin(30°)), 0x 0b 0o numbers and conversions into hex,
  bin and oct, more functions (ceil, trunc, hyperbolics, min, max, hypot, gcd, lcm, root,
  log with a base) and unit conversions: `10 km to mi`, `100 °F a °C`, `1 gb to mb`, also
  without `=`. `%` is now a percentage, as on the desktop; the remainder is `mod`.
- Settings, Language (Android 13 and later): NIHIL can speak English or Spanish whatever
  the phone's language.
- About: no more "no internet permission"; the link goes to nihilshell.com/android.
- NIHIL's icon is the Android robot in dots over a round matrix, as the desktop wears the
  NixOS snowflake in dots; with its monochrome layer for themed icons, and its attribution
  (Creative Commons 3.0 BY) in About and the README.
- Calculus in the calculator, as the desktop's qalc does it: `diff(x^2)` = 2x and its value
  at a point, `integrate(x^2)` = x^3/3 + C where the rules reach and definite integrals to
  `inf`, `solve(x^2 = 4)`, `sum`, `product` and `limit`; with Spanish names too.
- README: the new look, the deck, the calculator and the icon.

- The deck: the phone as a remote for NIHIL on the computer (Nihil-Shell's docs/deck.md).
  Pairing with the QR in the computer's Preferences, Phone, read by NIHIL's own QR reader
  (core/QrDecoder.kt: no libraries, the camera's frames never leave the phone); HTTPS that
  trusts only the computer's pinned key; the token encrypted with the Android Keystore and
  kept out of backups. Its music, volume and lock; its apps with their icons and the webs
  kept here with theirs, which the computer finds; sharing a web opens it there. From the
  drawer's laptop key, `> computer` and Settings. Two permissions, for it alone: INTERNET,
  only ever to the paired computer, and CAMERA, only to read its QR.

- It looks like the desktop now, piece by piece from home/shell:
  - The drawer is the desktop's launcher: the apps in a grid, monochrome, the first
    result raised and in colour; the field at the bottom, on the surface with a hairline
    and how many apps it holds; under it the keys `>` and `=`, which start each mode.
    Actions, the web search and the calculator stay as rows across.
  - The home screen's clock is a card like the desktop's clock widget: the time in Doto,
    the day and the date, and under a hairline the battery, the next alarm and the unread
    apps.
  - Settings are the desktop's Preferences: a heading for each section saying what it is
    for, settings with their name on the left and the control on the right, hairlines
    between them; the desktop's toggle, choice and key buttons.
  - Labels are written as they are, in Space Mono, without capitals; notices are cards like
    the desktop's notifications; the app menu is the desktop's black card.

- The Glyph light is the desktop's: a segment that runs round clockwise from the top-right
  corner (red and twice for a call or an alarm), and the charger's two lights rising, as
  strokes with their glow instead of LEDs.
- Over other apps too: the accessibility service, when it is on, draws the light round the
  screen's own corners in a window that takes no touch and goes when the light does.
- The notification listener is bound again when Android dropped it after an update.
- NIHIL's own wallpaper, the night in LEDs, the first time it is the home app on a fresh
  install. An update never changes it.
- A paused work profile's apps show half lit, and suspended apps update at once.
- TalkBack hears the switches as switches, on or off, and which option is chosen.
- Each icon is painted once however many rows ask for it; fewer allocations as the home
  screen and the drawer draw.
- CI: Android lint as a report; a release's versionCode must be above the last one's.

- Settings: when the Glyph light or the double tap is on but Android hasn't granted its
  access yet, tapping the row opens the access page instead of switching it off.
- README: a proper one, with the design language, settings, the drawer's grammar and the
  structure of the code.

## 0.1.0 — 2026-10-29

The first version.

- The frame: the wallpaper as a rounded card set into a black screen; the
  drawer is the frame growing over it.
- A 25 × 7 LED clock, the battery as ten LEDs, the next alarm, unread apps.
- The Glyph light around the frame for notifications, calls, alarms and the
  charger (optional, needs notification access).
- One search field for apps and actions, accents and case ignored; `>` for
  actions, `=` for the calculator.
- App menu with shortcuts, favourites, hide, info and uninstall.
- Wallpaper studio: a photo as an LED matrix at the screen's resolution.
- Settings: icon style (mono, grey, colour), dimmed wallpaper, keyboard on
  open, Glyph light, double tap to lock (optional, accessibility).
- English and Spanish. No internet permission.
