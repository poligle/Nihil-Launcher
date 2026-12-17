# Design

The desktop's system ([`docs/design.md`](https://github.com/poligle/Nihil-Shell/blob/nihil/docs/design.md),
[`theme/nihil.nix`](https://github.com/poligle/Nihil-Shell/blob/nihil/theme/nihil.nix)), with
the same three rules before everything else:

1. **Hierarchy is made with greys.** Red is never decoration: it only interrupts (the low
   battery's LEDs, a destructive action armed) and it is never small text: what went wrong is
   said in ink, with a red LED before it.
2. **Dots are for display.** Doto draws the clock, the big numbers and one-word titles; text
   stays in Space Grotesk, labels in Space Mono. All of it in sentence case: a capital to
   start, and proper names their own (no lowercase-only lines, no capitals-only ones).
3. **The frame is hardware.** Opaque, flat, no shadows. The drawer is part of it, not a sheet
   on top, and NIHIL's own sheets take the place of Android's dialogs.

The icons are the desktop's glyphs, from Material Design Icons, filled and in one grey: the
same thing has the same icon in the drawer, the menus, the deck and the desktop's launcher.

The tokens are mirrored in [`ui/Nihil.kt`](../app/src/main/java/com/nihilshell/launcher/ui/Nihil.kt):

| Token     | Hex       | Use                               | On void | On surface | On raised |
|-----------|-----------|-----------------------------------|--------:|-----------:|----------:|
| `void`    | `#000000` | Frame, drawer, menus, sheets      |         |            |           |
| `surface` | `#0E0E0E` | Cards, fields, keys               |  1.09:1 |            |           |
| `raised`  | `#1A1A1A` | Pressed, the chosen result        |  1.21:1 |     1.11:1 |           |
| `line`    | `#2A2A2A` | 1 dp lines                        |  1.46:1 |     1.35:1 |    1.21:1 |
| `off`     | `#333333` | LEDs that are off                 |  1.66:1 |     1.53:1 |    1.38:1 |
| `faint`   | `#5E5E5E` | Text of what can't be used now    |  3.24:1 |     2.98:1 |    2.68:1 |
| `muted`   | `#858585` | Metadata, inactive icons          |  5.69:1 |     5.23:1 |    4.72:1 |
| `dim`     | `#A3A3A3` | Secondary text                    |  8.33:1 |     7.65:1 |    6.90:1 |
| `code`    | `#E6E6E6` | Code                              | 16.83:1 |    15.47:1 |   13.95:1 |
| `ink`     | `#F2F2F2` | Primary text, lit LEDs            | 18.76:1 |    17.24:1 |   15.55:1 |
| `signal`  | `#D71921` | Interrupts only, never small text |  4.05:1 |     3.72:1 |    3.36:1 |

Contrast ratios are WCAG's: every text colour but `faint`, there for what can't be used now,
keeps 4.5:1 on all three greys. What opens over something (a sheet, the dimmed wallpaper,
the favourites' shade) goes under the `scrim`, black at 60%. The home's text has no shadow:
the shade is the whole `scrim` from the first favourite in sight down, or from the line said
when there are none, so `ink` keeps 5.13:1 on it over any wallpaper, a white one too. With
smoked glass on, what comes through is never brighter than 0.09 in any channel, so `muted`
keeps 4.5:1 over the brightest dots. Over the wallpaper the glass's edges take the place of
the `line`; where there is nothing behind (Preferences, the deck, the tasks) the `line` stays,
under the glint, or the edges away from the light would be gone.

The scales have names too. One pixel of the desktop is one dp here, text in sp: the same
piece looks a little bigger in the hand than on a monitor, as a phone wants. What is touched is
48 dp at least (`Nihil.TOUCH`), even when it is drawn smaller: a key is drawn 36 dp high, a
round key 34 or 40 across. With large text, grids take fewer columns and cells grow.

| Scale            | In `Nihil.kt`                                         | Values                           |
|------------------|-------------------------------------------------------|----------------------------------|
| Text             | `Text.LABEL`, `CAPTION`, `SMALL`, `BODY`, `LARGE`, `HEADING`, `DISPLAY` | 11, 12, 13, 14, 16, 22, 28 sp |
| Doto             | `Dots.SMALL`, `TITLE`, `LARGE`                         | 20, 34, 56 sp                    |
| Radii            | `Radius.SMALL`, `CONTROL`, `ROW`, `CARD`, `DRAWER`     | 6, 8, 10, 14, 22 dp              |
| Spacing          | `Space.ROW_PADDING`, `FIELD_PADDING`, `GRID_GAP`, `DRAWER_PADDING` | 16, 12, 6, 24 dp       |
| Motion           | `FAST`, `NORMAL`, `DRAWER`, `SLOW`, `PULSE`            | 140, 240, 320, 480, 600 ms       |

Labels and metadata are Space Mono at `LABEL`; a field's text is Space Mono at `SMALL`; rows
and menus are `BODY`, the chosen one in Space Grotesk Medium; a page's title is `HEADING`.

What can't be undone (deleting a task, clearing the done ones, removing a site, uninstalling,
forgetting the computer) takes a second tap within three seconds (`Nihil.DISARM`): the first
arms it, ringed in red and saying "Again to…", with no LED before it; at rest nothing is red.
What went wrong is said in ink, Space Grotesk at 13, after a red LED (`Status`, `Notice`);
what is under way, after an ink light that pulses every `PULSE`.

Where the keyboard is, as the desktop's `FocusRing`: a 2 dp ring of ink round what has the
focus, with void inside it so it shows on a lit key too (`focused` in `ui/Widgets.kt`).

Motion uses one curve, `cubic-bezier(0.2, 0, 0, 1)` (`EASE`), and where the launcher copies
a piece of the desktop, that piece's timings: Vector's box, the charging sweep, the light.
With Android's animations off, what moves is drawn still (`moving` in `ui/Widgets.kt`): the
charging LEDs lit to the level, the light of what is under way steady.
