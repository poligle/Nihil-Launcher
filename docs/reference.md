# Gestures, search and preferences

## Gestures

| On the home screen | Does                                                       |
|--------------------|------------------------------------------------------------|
| Swipe up           | The drawer, following your finger                          |
| Swipe down         | The notification shade                                     |
| Swipe sideways     | The next or the previous page, when there are two or more  |
| Double tap         | Locks the phone (optional)                                 |
| Hold empty space   | Arrange, Add a widget, NIHIL wallpaper, Add a site, NIHIL preferences |
| Hold the card      | Arranges the home, with the card in your finger            |
| Hold a note        | Arranges the home, with the note in your finger            |
| Hold an app        | Its shortcuts, add to home, move, hide, app info, uninstall; with Shizuku, pause (not the system's apps) or resume (what NIHIL paused), and force stop; on the home screen, move your finger and it goes with it, to arrange the home |
| Hold a site        | Add to home, move, edit it with the pencil, remove         |
| Home button        | Closes the drawer or a menu; on the home screen, the first page |

Uninstall, force stop and remove, in these menus, take a second tap: the row turns red and says "Again to…".

A paused app stays paused if Shizuku stops; `adb shell pm unsuspend PACKAGE` resumes it from
the computer. One Digital Wellbeing paused is resumed there.

In the drawer, a downward drag closes it when the list is at the top; back does the same.

## Arranging the home

As the desktop's widgets: nothing is kept until you're done. Over a scrim, each thing has a
border of ink and, in the corner that faces the middle, three dots.

| Arranging          | Does                                                       |
|--------------------|------------------------------------------------------------|
| Drag a card or a list | Takes it to the nearest place free where you let it go  |
| Drag an app        | To another list, on this page or another; to a gap, where it makes a list of its own |
| Drag the three dots | Makes it bigger or smaller: lists any shape, the card only wider or narrower; pulled as far as it goes, a list reaches to the next thing |
| Hold at a side     | The page beside, and past the last a new one               |
| Let go on the cross | The card goes until it's added again, in its place; a list or a note goes for good |
| +                  | The widgets: the card, a list, a note, a photo, the music, the calendar, the system, the screen time, the tasks, the computer or another app's widget goes where the page has room, or on a new page; the card or the music, if it's on already, is grey and leads to its page |
| ✓, a tap on a gap, Home | Keeps it all; empty pages go                          |
| Back               | Puts it all back as it was                                 |

Taking away a list with apps in it, or a note with something written, takes a second tap on ✓:
it turns red and says "Again to delete". If the home is left while it's being arranged, what was
done is kept, but such a list or note comes back.

## Notes

Markdown, as the desktop's notes: `#` to `####` for titles, `**bold**`, `*italics*` or
`_italics_`, `~~struck through~~`, `` `code` `` and fenced blocks, lists with `-`, `*` or
numbers, `> quotes`, tasks with `- [ ]` and `- [x]`, and links of the web, bare or as
`[words](https://…)`. A touch on a task ticks it, or unticks it; a link opens in the browser.
Anything else, a tag or a link to something other than the web, is shown as it was written.

The pencil writes it in a sheet over the keyboard, in Space Mono, kept as you write and when
you leave it with ✓, back or a tap outside. + makes another beside it, as big, and opens it.

## Without gestures

| Key                  | Does                                                                   |
|----------------------|------------------------------------------------------------------------|
| A letter or a number | On the home screen, opens the drawer with it in the search             |
| Search, All apps     | Open the drawer                                                        |
| Menu                 | Arrange, Add a widget, NIHIL wallpaper, Add a site, NIHIL preferences     |
| Esc                  | Closes the drawer, a menu or a sheet, and leaves a page (in the deck, full screen first) |
| Page Up, Page Down, Ctrl and an arrow | The previous or the next page of the home screen      |
| Arrows, Tab, Enter   | Go through what can be used, ringed in ink, and use it                 |

Arranging, Tab and the arrows go through what's on the page, and then +, the cross and ✓;
with one ringed, the arrows move it, Shift and an arrow make it wider, narrower, taller or
shorter, Ctrl and an arrow take it to the page beside, Delete takes it away, Enter keeps it all
and Esc puts it all back. On +, the cross or ✓, Enter or Space presses it: the cross takes
away what's ringed.

With a keyboard attached, the one on the screen stays away.

With TalkBack or Switch Access, **All apps** waits at the bottom of the home screen and opens
the drawer. Its actions, and the clock card's, reach what the swipe and holding the home
screen do: Arrange, Add a widget, Search, Computer, Tasks, NIHIL wallpaper, Add a site and
NIHIL preferences. Each list has Arrange too. Arranging, each thing has its own: move it left,
right, up or down, make it wider, narrower, taller or shorter, take it to the next or the
previous page, or remove it, and TalkBack says how many columns it takes and on which page; an
app in a list can be moved to another list, or to a new one.

Two things need sight: the deck's trackpad, and pairing by the QR. Pairing can go without the
camera, by pasting the computer's invitation ([the deck](deck.md)).

## The drawer

| Type           | Gets                                                                 |
|----------------|----------------------------------------------------------------------|
| *(empty)*      | Every app and site, alphabetically, in a grid                         |
| `camara`       | *Cámara*: accents and case don't matter                              |
| `yout`         | A site kept on the phone, by its name or by its address               |
| `settings`     | *Ajustes*, through its package name (`com.android.settings`)         |
| `lin`          | Apps and actions together: here, the torch                           |
| `12*7`         | A sum is recognised on its own; enter copies the result              |
| `10 km to mi`  | So is a conversion, of units or into hex, bin and oct                |
| `> `           | The actions: torch, the [switches](#switches), sound, battery, alarms, lock, studio, preferences |
| `= `           | The calculator, [below](#the-calculator)                             |
| No match       | *Search the web for…*, in your own browser                           |

Hidden apps leave the list but search still finds them, marked *hidden*.

### Switches

A tap turns it on or off where you are, and its state shows beside it, as the torch's;
without what it needs, it opens the panel or the setting, as it says.

| Action           | Turned by NIHIL with                                          | Otherwise          |
|------------------|---------------------------------------------------------------|--------------------|
| Wi-Fi            | Shizuku                                                       | Internet panel     |
| Bluetooth        | Shizuku                                                       | Bluetooth settings |
| Mobile data      | Shizuku (phones only)                                         | Internet panel     |
| Aeroplane mode   | Shizuku                                                       | Its setting        |
| Location         | Write secure settings, or Shizuku                             | Its setting        |
| Do not disturb   | Shizuku, or the notification access the light on the edge has      | Sound panel        |
| Battery saver    | Write secure settings, or Shizuku                             | Its setting        |
| Dark theme       | Shizuku                                                       | Display settings   |
| Greyscale        | Write secure settings, or Shizuku                             | Not shown          |
| Focus            | What Do not disturb needs; the paired computer's own, at once | Not shown          |

Do not disturb by notification access is, from Android 15, a mode of NIHIL's own under
Settings → Modes, and off it ends only that mode: one from the shade or a schedule stays on,
and the switch says it didn't change. Through Shizuku it is the phone's. Greyscale is
Android's colour correction set to monochromacy, and turned off it gives back the correction
you had. Focus is Do not disturb on the phone and on the computer, and greyscale with write
secure settings; turned off, it undoes only what it turned on, however long ago and through
restarts. The deck has it as a key in its header.

### The calculator

As near the desktop's (qalc) as one Kotlin file gets, comma or point for decimals:

| Type                         | Gets                                                   |
|------------------------------|--------------------------------------------------------|
| `2(3+4)^2`, `5!`, `2pi`      | The usual, with implicit products                      |
| `200 + 15%`, `200 * 15%`     | 230 and 30: percentages as qalc reads them; `mod` for the remainder |
| `sin(30°)`, `atan(1)`        | Degrees with `°`, radians otherwise                    |
| `max(1,2)`, `gcd(12; 18)`    | Several arguments, apart with `;`, `, ` or `,`; with a `;` or a `, ` there, a comma between digits is decimal: `max(3,5; 1)` is 3.5, `max(1,5, 2)` is 2 |
| `10 km to mi`, `100 °F a °C` | Length, mass, time, temperature, data, speed, volume, area, energy, pressure, power, angle |
| `0xff`, `255 to hex`         | Hex, binary and octal, both ways                       |
| `diff(x^2)`, `diff(x^3; 2)`  | 2x, and its value at 2: 12                             |
| `integrate(x^2)`, `integrate(x^2; 0; 3)` | x^3/3 + C, and 9; bounds may be `inf`      |
| `solve(x^2 = 4)`             | x = -2, x = 2 (real solutions; `…` when there are more past eight) |
| `sum(i^2; i; 1; 10)`, `limit(sin(x)/x; x; 0)` | 385 and 1; `product` too          |

Spanish names work too: `deriva`, `integra`, `resuelve`, `suma`, `producto`, `límite`. No
currencies: they would need the internet.

What it can't work out for certain says **Error** instead of a number that could be wrong: a
limit that doesn't settle or only seems to (`limit(sin(pi/x); x; 0)`), an integral that doesn't
converge, a derivative where there is none (`diff(abs(x); x; 0)`), an equation with no root found.
A limit worked out from values near the point shows nine digits, the ones it is sure of.

### Sites

<img align="right" src="screens/menu.webp" width="220" alt="The home screen held: over the clock's card, the menu with NIHIL wallpaper, Add a site and NIHIL preferences, each with its icon.">

Hold the home screen → **Add a site**, or share a page from a browser to **Add to NIHIL**:
its address and, if you like, a name. A site waits in the drawer among the apps, by its name,
and search finds it by its name or by its address. Hold it to put it on the home screen, to
write it again with the pencil or to remove it.

It opens in Chrome, or in the phone's browser without it, each site in a tab of its own that
opening it again goes back to. Its icon comes from your computer when the phone is paired
as a deck, as the deck's sites' do, so the phone still talks to no one else; without one, it
has its letter.

<br clear="right">

## Preferences

Open **NIHIL** from the app list, the gear in the drawer, or hold the home screen.

| Setting                         | Default | What it does                                                      |
|---------------------------------|---------|-------------------------------------------------------------------|
| Home app                        |         | Makes NIHIL the home screen                                       |
| Icons                           | Mono    | `mono` themed icons in ink, `grey`, or `colour`                   |
| Icons in favourites             | On      | Icons next to the favourites, or names alone                      |
| Dim the wallpaper               | Off     | A dark veil over any wallpaper                                    |
| Smoked glass                    | Off     | The frame and every surface as dark glass                         |
| NIHIL wallpaper                 |         | The studio                                                        |
| Keyboard when the drawer opens  | On      | Type straight away, or browse first                               |
| Language                        |         | Android 13 and later: English or Spanish, whatever the phone speaks |
| Computer                        |         | The deck: pair with NIHIL on your computer                        |
| Screen on in the deck           | Off     | This phone's screen doesn't turn off while the deck is open; a minute untouched, it dims |
| Light on the edge               | On      | The light on the frame and the unread icons (needs notification access); over other apps too with Accessibility |
| Status bar                      | Shown   | Shown, hidden in NIHIL's windows, or, with Shizuku and access, hidden everywhere (it is sent again after a restart, and cleared when another option is chosen) |
| Gesture bar                     | Shown   | Gesture navigation only: hidden in NIHIL's windows; swipe from the edge to see it |
| Accessibility                   | Off     | The double tap to lock, and the light on the edge over other apps: NIHIL's accessibility service, which reads nothing; with write secure settings the switch turns it on and off itself; Android 17 with Advanced Protection on allows only accessibility tools, and the row says *Blocked* |
| Shizuku                         |         | Whether it runs and NIHIL has access; a tap asks for it, or opens the manager when it is stopped; *Out of date* when the manager installed can't hand NIHIL its binder on Android 17 |
| Secure settings                 |         | Whether NIHIL has write secure settings; with Shizuku, **Grant** gives it and notification access |
| Hidden apps                     |         | Show them in the list again                                       |
