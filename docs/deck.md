# The deck

The phone as a remote for [NIHIL](https://github.com/poligle/Nihil-Shell) on your computer:
it opens the computer's apps and sites, plays, pauses and skips its music, turns its volume,
locks it and is its trackpad, and Vector carries things between them. It can't run commands
or read the computer's files.

1. On the computer: Preferences → Devices → **Use devices**, apply, then **Pair a device**.
2. On the phone: the laptop key under the drawer's field, `> computer`, or Preferences →
   Computer → **Pair**, and point the camera at the QR.

Without the camera, or without seeing the QR: `nihil-deck pair` on the computer prints the
same invitation as text under its QR (`nihil-deck pair --json` gives it as `uri`, as NIHIL for
Wear OS takes it). Copy it to the phone and tap **Paste invitation** on the pairing screen. It
pairs once and for a few minutes, and the computer still asks you to allow the phone; anything
the invitation went through saw its code until then.

The phone is the deck of one computer at a time: paired with another, or with the same one
again, it lets the one before go, and tells that computer so if it answers. A computer can
have several decks.

<p align="center">
  <img src="screens/deck-music.webp" width="420" alt="The deck in landscape, its first workspace: the cover of what plays on the computer, its keys, and the volume in dots beside it.">&nbsp;
  <img src="screens/deck-apps.webp" width="420" alt="The deck's second workspace: the computer's apps with their icons, and the sites kept on the phone with their favicons.">
</p>

The deck is landscape (on a tablet or an unfolded phone, Android 16 lets it stand upright,
and then the volume goes under the music, the cover as wide as its card, and the sites under
the apps), on one screen, in workspaces as the desktop's: in the first, the music as the desktop's
dashboard, the cover in dots as big as its card has room for, the player's name over the song
and its keys beside it (on a tall card, under it), and the volume, its figure in dots over its
LEDs and its keys; the apps and the sites, each scrolling on its own, in the
second; the trackpad in the third. Swipe the header or tap the dots to go from one to
another; on the first two, a swipe anywhere does it too. The dots are the desktop's
workspaces, the page shown drawn long: in landscape they stand on a rail at the side, as on
the desktop's bar, and leave the pages the height a row of them took. Over them, the
computer's name, and how the deck reaches it, as the last few seconds heard: it says when the
computer stops answering, and when it answers again. Hold an app
or a site and move it to put them in order, or choose **Move up** or **Move down** in the menu
that holding it opens. In the header, the computer's caffeine, night
light and lock, with the desktop's own icons and lit while on, and Focus, Do not disturb on
the phone and on the computer at once, where NIHIL can turn the phone's. What plays on the computer
shows as it changes. **Screen on in the deck**, in Preferences, keeps this phone's screen on
while it is open. Left a minute untouched it rests, dimmed to a fifth, and the first touch
only brings it back, the trackpad's too; each time it rests, what it shows moves a point or
two, round nine places, so that nothing stays lit in one place on an OLED screen. The apps come with the computer's icons; the sites are kept on the phone
(add one, or share it from the browser), with icons the computer finds for them.
**Open on the computer** in the share sheet opens a site there.

- **Only your computer.** HTTPS that trusts one certificate, the one whose key is pinned in
  the QR, checked before anything is sent; another key where the computer was gets nothing,
  and the phone says so. When the computer's address changes, the phone finds it again with
  mDNS; the pin still decides.
- **Its own QR reader.** The camera's frames go to `core/QrDecoder.kt` and nowhere else.
- **A token per phone**, encrypted with a key that never leaves the Android Keystore, out of
  backups. Forget the phone in Preferences and it forgets the computer too.
- **With no network in common, Bluetooth.** When none of the computer's addresses answer, the
  phone finds it over Bluetooth LE, by a UUID that changes with the computer's address every
  15 minutes, made from a key the computer gives only to paired devices (from the pin, with a
  computer not updated), and opens a channel to it with the same HTTPS on it, pinned the same. Nothing to pair in Android's settings; Android asks
  once for nearby devices. Slower than Wi-Fi: enough for the keys, the music and the trackpad,
  but a big file to Vector takes minutes, and the phone says so before it goes; one over 5 MB
  from the computer waits in Vector's box for the network, unless **Download now** brings it
  over Bluetooth. When the computer isn't found, Vector's listening looks for it again only
  every ten minutes, and the sites' icons never go this way. It needs NIHIL on the computer with **Without a network,
  over Bluetooth** on, in Preferences → Devices.

The protocol is [docs/deck.md](https://github.com/poligle/Nihil-Shell/blob/nihil/docs/deck.md)
in Nihil-Shell.

## The trackpad

<p align="center">
  <img src="screens/deck-trackpad.webp" width="640" alt="The deck's trackpad full screen: a field of dim dots from edge to edge, lit white around a finger, and the key to leave full screen in its corner.">
</p>

The third workspace is your computer's touchpad. The fingers go as they are, every sample the
screen takes with its time, to a touchpad NIHIL makes on the computer at the size of the
phone's screen; the computer's own driver reads it as the laptop's, with its settings. A tap
clicks and two taps double-click, two fingers right-click and scroll, three middle-click, a
pinch zooms, and the desktop's gestures run: switching workspaces, closing a window, the
launcher. The dots light up under your fingers. The key in its corner takes it full screen,
the header, the dots and the system's bars out of the way; the same key, or back, brings
them again. It keeps out of the edges where Android's back and home gestures start, so those
stay Android's. It is made for the eyes and the fingers: with TalkBack on, the touches are
TalkBack's, and there is no other way to move the pointer from the phone. It needs NIHIL on the computer from 10 November 2026 on; an older one says
so.

## Tasks

<img align="right" src="screens/tasks.webp" width="220" alt="Tasks on the phone, synced with the computer: To do, Doing and Done as tabs with how many cards each has, two cards to do with a pencil each, and the field for a new task at the bottom.">

The desktop's kanban, on the phone: the key beside the computer's under the drawer's field,
or `> tasks`. To do, doing and done, the same cards in the same order. Tap a card to move it
left or right, up or down in its own, or delete it; hold it and move it to put its column
in order; its pencil writes it again. Done ones are struck through, as on the desktop, and its broom clears them.
Deleting and clearing take a second tap within three seconds, "Again to delete", as on the
desktop: they reach every device.

Every change stays on the phone at once and goes to the computer when it answers; apart for
a while, each side goes on, and the next sync keeps what both did: for each card, the text
written last and the place chosen last, its column and where in it, and a deletion over
anything older (`core/TaskBoard.kt`, as `Tasks.qml` and `TaskMerge.js` on the desktop).

On the home, the tasks widget shows a column of the board, chosen while arranging, and opens
Tasks with a tap; in sight, it sends the board when it last went more than 5 minutes ago. The
computer widget shows what plays there, its volume and the keys for caffeine, night light,
lock and Focus, asked every 10 seconds while in sight. From the home both reach the computer
by the network only, never by Bluetooth.

<br clear="right">

## Vector

Above the kanban, a box of LEDs that carries one thing at a time between this phone and the
computer: a text, a picture, a video or any file, up to 100 MB. What the computer sends waits
in it, and a notification says it came, until it is used: copied (a text or a picture), saved
in `Download/Vector`, opened, shared or let go. Then the box is empty again. A tap does the
first of these, and the notification copies and saves too, with the phone unlocked. Empty, a
tap picks a picture or a file to send, its key sends what this phone copied (never what a
password manager copied), and **Vector** in the share sheet sends anything shared to it, once
you say yes; what goes shrinks out of the box, and a notification says it went, or that it
didn't when nothing of NIHIL is left on screen to say so. On
the computer it is the dashboard's Vector, under the clock, and what it saves goes to
`~/Vector`. While the phone is on and paired it listens, the request held open by the computer
until there is something; with the screen off it waits.
