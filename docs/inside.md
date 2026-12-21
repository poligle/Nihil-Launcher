# Inside NIHIL for Android

## Structure

```
app/src/main/java/com/nihilshell/launcher/
├── LauncherActivity.kt    the home screen: layers, insets, gestures, receivers
├── SettingsActivity.kt    preferences, also "NIHIL" in the app list
├── WallpaperActivity.kt   the studio
├── DeckActivity.kt        the deck: music, volume, caffeine, night light, Focus, lock, apps and sites, trackpad
├── DeckScanActivity.kt    pairing: the camera and the QR
├── DeckShareActivity.kt   "Open on the computer" in the share sheet
├── WebShareActivity.kt    "Add to NIHIL" in the share sheet
├── TasksActivity.kt       the desktop's kanban, and Vector above it
├── VectorShareActivity.kt "Vector" in the share sheet
├── deck/
│   ├── DeckClient.kt      HTTPS pinned to the computer, pairing, mDNS
│   ├── BleLink.kt         the computer over Bluetooth LE, when no network reaches it
│   ├── Sightings.kt       what mDNS finds: NIHIL's own names, three at most
│   ├── Wire.kt            TLS and HTTP by hand, over the network and on a Bluetooth channel
│   ├── Names.kt           names and types from the computer, as the computer keeps them
│   ├── DeckStore.kt       the computer, its token in the Keystore, the sites
│   ├── DeckCache.kt       the icons the computer gives, kept a week
│   ├── TrackpadLink.kt    the trackpad's stream to the computer
│   ├── Vector.kt          what comes from the computer and goes to it, its listening and notification
│   ├── VectorProvider.kt  the last thing that came, for other apps to read
│   ├── VectorAction.kt    the notification's Copy and Save, and the share sheet's answer
│   └── TasksStore.kt      the kanban on the phone, its clock and its sync
├── home/
│   ├── HomeStore.kt       home.json: read once, written whole on a thread of its own
│   ├── Widget.kt          one thing on the home screen, and the kinds there are
│   ├── HomePage.kt        a page: each thing in the box the grid gives it, scrolling if they don't fit
│   ├── ClockWidget.kt     the card
│   ├── AppsWidget.kt      a list of apps and sites, the favourites
│   ├── NoteWidget.kt      a note: Markdown, its tasks ticked, written in a sheet over the keyboard
│   ├── MediaWidget.kt     what plays on the phone, from Android's media sessions
│   ├── PhotoWidget.kt     a photo in dots, from the copy kept in files/home
│   ├── SystemWidget.kt    the battery, its temperature, the memory and the storage in dots
│   ├── TasksWidget.kt     a column of the board, that opens Tasks
│   ├── DeckWidget.kt      the paired computer: what plays, the volume and the deck's keys
│   ├── CalendarWidget.kt  the phone's calendar: the month and what comes next (core/Agenda.kt)
│   ├── AndroidWidget.kt   another app's widget, through Android's AppWidgetHost, in NIHIL's greys
│   ├── UsageWidget.kt     screen time, a week of 7 × 24 dots (core/Usage.kt)
│   ├── Arrange.kt         arranging, as the desktop's widgets: drag, corner, cross, sides, keys, TalkBack
│   └── Catalog.kt         what + can put on the home: the sheet, each drawn small
├── core/
│   ├── Apps.kt            every launchable app, in every profile; icons off the main thread
│   ├── Webs.kt            the sites kept on the phone, opened in Chrome
│   ├── IconRenderer.kt    mono, grey and colour icons
│   ├── Search.kt          what the drawer shows for a query
│   ├── Fuzzy.kt           scoring: exact, prefix, word, inside, letters in order
│   ├── Calculator.kt      the calculator: sums, percentages, units, bases
│   ├── Symbolic.kt        its calculus: derivatives, integrals, equations, series, limits
│   ├── QrDecoder.kt       the deck's QR reader
│   ├── TaskBoard.kt       the kanban and how two boards merge
│   ├── Actions.kt         the "> actions"
│   ├── BrandFace.kt       NIHIL in a 5 by 7 dot face, for the wordmark
│   ├── Bars.kt            the status bar and the gesture bar: hidden, and kept clear of
│   ├── Fit.kt             columns and display text that fit with large text, the camera upright
│   ├── DeckFit.kt         how the deck lays itself out for the room it has
│   ├── Rest.kt            the deck at rest with its screen kept on: when, how dim, where it moves
│   ├── Focus.kt           Do not disturb on the phone and the computer at once, and what it undoes
│   ├── DotMatrix.kt       a photo as LEDs (pure Kotlin)
│   ├── DotRender.kt       decoding and drawing for the studio
│   ├── Keys.kt            what a key does when no view takes it
│   ├── Json.kt            JSON in plain Kotlin, for home.json and its tests
│   ├── HomeGrid.kt        the home's grid: the desktop's Desk.js on columns
│   ├── Home.kt            what home.json keeps: what's on, on which page, where, how big
│   ├── Markdown.kt        the desktop's Markdown as blocks and runs, with no tags (pure Kotlin)
│   ├── Order.kt           putting things in order one place at a time
│   ├── Pictures.kt        pictures from elsewhere, decoded no bigger than they are shown
│   ├── Prefs.kt           everything NIHIL remembers but the home
│   ├── SyncGate.kt        one sync at a time, and the one asked for during it right after
│   └── Torch.kt
├── ui/
│   ├── FrameView.kt       the frame
│   ├── Glass.kt           smoked glass: the wallpaper frosted behind surfaces (AGSL on Android 13 and later)
│   ├── Halo.kt            the light on the edge, as the desktop's
│   ├── Wordmark.kt        NIHIL in dots, the logo of Preferences and the pairing screen
│   ├── HomeView.kt        the home screen: its pages, their dots, All apps for TalkBack
│   ├── DrawerView.kt      the field and the results
│   ├── RootLayout.kt      swipes, double tap, long press
│   ├── Workspaces.kt      the home's and the deck's pages, side by side, and their dots, as the desktop's workspaces
│   ├── ReorderGrid.kt     cells put in order by holding one
│   ├── ReorderList.kt     rows put in order the same way: the tasks
│   ├── Trackpad.kt        the deck's trackpad, its LEDs under the fingers
│   ├── VectorBox.kt       Vector's box, its LEDs running round when something goes or comes
│   ├── LineIcon.kt        the desktop's glyphs, drawn from their paths by SvgPath.kt
│   ├── Emoji.kt           emoji brought to the height of the words around them
│   ├── MarkdownSpans.kt   Markdown drawn as a note draws it, its tasks and links touched
│   ├── RoundKey.kt        the desktop's round keys: +, ✓, the cross, a note's
│   ├── LedGauge.kt, AppMenu.kt, Sheet.kt, WebDialog.kt, EntryIcon.kt, Widgets.kt
│   └── Nihil.kt           tokens, fonts, motion
├── system/
│   ├── GlyphListener.kt   notification access (optional)
│   ├── LockService.kt     accessibility, to lock and light (optional)
│   ├── LockState.kt       what its row says: quiet, needs the service, or blocked by Android 17
│   ├── HaloOverlay.kt     the light on the edge over other apps
│   ├── Glyph.kt           the bus between the two
│   └── Access.kt          home role, accesses, the shade
└── privileged/            what only the shell can do, with Shizuku or adb (optional)
    ├── Privileged.kt      what the rest of NIHIL asks of it
    ├── Managers.kt        which apps are Shizuku's managers: the owner of its permission, and the known forks
    ├── Shizuku.kt         a client of Shizuku's server, without its library
    ├── ShizukuWire.kt     its protocol: descriptors, codes, keys
    ├── BinderProvider.kt  where Shizuku's server hands over its binder
    ├── Commands.kt        each command as its words
    ├── Switches.kt        which way each switch of the actions goes, from what the phone has
    ├── Secure.kt          write secure settings
    └── SecureList.kt      NIHIL's accessibility service among those on, the others untouched
app/src/main/java/moe/shizuku/api/BinderContainer.kt   the one class outside: Shizuku sends its binder by this name
tools/phone                pair, connect, grant, and screens over adb
```

## Technical details

- **No libraries.** Views are built in code on the framework: `ListView`, `PopupWindow`,
  `LauncherApps`, `RoleManager`, `WindowInsets`. The only dependencies are the Kotlin
  standard library and, for the tests, JUnit.
- **Shizuku without its library.** Its server hands over its binder through a provider only
  the shell can call, as a Parcelable it names `moe.shizuku.api.BinderContainer`, the one
  class NIHIL keeps under that name (`app/proguard-rules.pro`). The rest is `IBinder.transact`
  with the codes of Shizuku's AIDL: attach, ask, and `newProcess`, which takes each command
  as its words and runs it with no shell between, for eight seconds at most. NIHIL calls
  nothing hidden of Android.
- **Shizuku's managers.** The one that owns `moe.shizuku.manager.permission.API_V23` is
  asked from Android, and after it come the known ones (Shizuku, its forks that keep the
  protocol); NIHIL opens the first that is installed and never stops or pauses any. The
  official 13.6 and before can't hand a binder over on Android 17, where
  `IPackageManager.getInstalledPackages` returns another type, and from the outside it
  can't be told from a server that doesn't run: the row says *Out of date* when the manager
  installed is that old on Android 17.
- **The bars.** In NIHIL's own windows the status bar and the gesture bar are hidden with
  `WindowInsetsController` and come back with a swipe from their edge. The insets are still
  read with the display cutout, so nothing is drawn under the camera, and while the gesture
  bar is hidden the bottom edge keeps above where Android's home gesture starts, as the
  deck's trackpad keeps off the sides. The gesture bar is offered on gesture navigation only.
  *Hidden everywhere* is Android's own flag, `cmd statusbar send-disable-flag system-icons
  clock notification-icons`, run as the shell; it empties the bar and leaves its place and the
  camera's dot, and lasts until it is cleared or the phone restarts, so NIHIL sends it again
  when Shizuku hands over its binder and clears it with `none` when another option is chosen.
  The expansion, home and recents flags are never sent: the last two take the gestures away.
- **The frame** is one even-odd path: the screen minus a rounded card whose corner comes
  from the display's own `RoundedCorner`. Opening the drawer only moves the card's bottom
  edge, so each frame of the animation is a single path redraw.
- **Nothing runs in the background.** The clock follows `TIME_TICK` and the battery its
  broadcast, only while the home screen is visible. The notification listener and the
  accessibility service exist only if you turn them on.
- **The light on the edge** is the desktop's (`GlyphLight.qml`): a segment that runs once round,
  clockwise from the top-right corner, and two lights that climb from the bottom for the
  charger. Round the card on the home screen; round the screen's own corners, from the
  accessibility service, over other apps.
- **Icons**: Android 13's monochrome layer tinted ink. Without one, the foreground layer is
  clipped to the icon's circle, turned to greys and inverted when it's mostly dark; a
  foreground that fills the icon falls back to grey. Rendered on two threads, cached.
- **The trackpad** sends fingers, not gestures: each frame says which fingers touch and
  where, in twentieths of a millimetre, with the screen's own time for every sample. On the
  computer they become a uinput touchpad as large as the phone's screen, so libinput's taps,
  scrolling and pinches and Hyprland's gestures behave as on the laptop. The frames keep the
  phone's spacing there, 25 ms late: libinput reads speed from their times.
- **Bluetooth**, when none of the computer's addresses answer: an LE connection-oriented
  channel (L2CAP) to the computer, found by the UUIDs its key makes for the epoch before, this
  one and the next, on the computer's clock as its last `Date` said (by the one its pin makes,
  before it gave a key), with no bonding: TLS is the check, as over the network. A device found
  is used until its epoch ends; one that fails the pin is passed over for three minutes. The
  key comes with every state, the deck's and the one Vector's listening asks for every 15
  minutes, and is kept from whichever comes. The channel is no socket, so TLS runs in an `SSLEngine` on its
  two streams and HTTP/1.1 is written by hand on top (`deck/Wire.kt`), the trackpad's upgrade
  too. A channel is kept six seconds for the next request, and once Bluetooth has answered
  where the network didn't, it goes first for half a minute.
- **The home** is kept in `files/home.json`, as the desktop keeps its widgets in
  `widgets.json`: what's on, the page each is on, and its place and size for each class of
  screen (the grid's columns, and whether the window is wider than tall). It's written whole
  with `AtomicFile`, never half; a file that isn't JSON is kept aside as `home.json.bad` and
  left until something good is written. The favourites came from the preferences the first
  time, and stay there for the versions before.
- **Sites** open with an app id each (`Browser.EXTRA_APPLICATION_ID`), so Chrome goes back to
  the tab it opened for that site instead of opening another.
- **Search** strips accents (NFD), scores exact, prefix, start of a word, inside and
  letters in order, and gives actions a small handicap so apps win ties.
- **Swipe down** uses `StatusBarManager.expandNotificationsPanel` through reflection, as
  many launchers do; if Android ever blocks it, the accessibility service opens the shade.
- **The QR reader** takes a camera frame's luminance through the steps of any reader: a
  local threshold, the finder patterns measured along the code's own axes, the alignment
  pattern, a perspective transform, format and version, Reed-Solomon, the segments.
  Versions 1 to 15, square modules or the desktop's dots.
- **The calculator's calculus** works on expression trees: derivatives by the rules,
  simplified enough to read; antiderivatives where the rules reach; definite integrals,
  equations, sums and limits numerically (adaptive Simpson, bisection).
- **Tests** cover the pure core on the JVM: search, the calculator and its calculus, the QR
  reader (codes drawn square and in dots, turned, small, noisy and damaged, and the
  desktop's QR as it shows on a screen), the LED font, the dot matrix and icon statistics,
  and the deck's wire: TLS both ways at once on two streams, heads and bodies, and the
  Bluetooth UUIDs as the computer makes them.
