# Nexus Design System

The Nexus Design System is a token-based layer on top of Material 3 for Jetpack Compose.
Screens never hard-code a colour, size or spacing value: they read tokens through `Nexus.*`
and build from the components in `designsystem/Components.kt`.

Source files:

| File | What it holds |
|---|---|
| `designsystem/Tokens.kt` | Palette, spacing, sizes, radii, motion, extra semantic colours |
| `designsystem/Theme.kt` | Light, dark and high-contrast schemes, the 5 product modes, type scale, `NexusTheme` |
| `designsystem/Components.kt` | Accessible building blocks used by every screen |

## Principles

1. **Clear before clever.** One primary action per area. Extra tools live in the menu sheet, so the browsing screen stays calm.
2. **Consistent.** Same component for the same job everywhere: `NexusListRow` for rows, `ToggleRow` for settings, `ActionChip` for actions, `NexusChip` for choices.
3. **Accessible by default.** Accessibility is built into the components, so a screen can't forget it.
4. **Colour says who is acting.** Indigo is the person, amber is Nexus. Nothing else is amber.
5. **Honest AI.** AI output is always labelled with its source and a reminder that it can be wrong. Without a key, features fall back to on-device tools and say so. The agent never buys, books or contacts anyone.
6. **Private by default.** Learning from browsing is off until the person turns it on. Everything is stored on the phone and can be deleted.

## Spacing (4dp grid)

| Token | Value | Typical use |
|---|---|---|
| `xxs` | 2dp | Tight text pairs |
| `xs` | 4dp | Icon to label inside chips |
| `sm` | 8dp | Gap between chips and buttons |
| `md` | 12dp | Inside banners |
| `lg` | 16dp | Card padding, page gutter |
| `xl` | 24dp | Between major blocks |
| `xxl` | 32dp | Bottom breathing room |
| `xxxl` | 48dp | End of long pages |
| `gutter` | 16dp | Horizontal page margin |

## Sizes

| Token | Value | Why |
|---|---|---|
| `touchTarget` | 48dp | Minimum target for every tappable thing (WCAG 2.5.8, Material) |
| `icon` / `iconSm` / `iconLg` | 24 / 18 / 32dp | Icon scale |
| `action` | 56dp | Main buttons and the bar on Home |
| `trailNode` | 40dp | Round markers on the trail |
| `omniboxHeight` | 52dp | The site and the Nexus button on a page |
| `progressHeight` | 3dp | Page loading bar |

## Shape

`xs 4dp`, `sm 8dp`, `md 12dp`, `lg 16dp`, `xl 28dp`, `pill` for the address bar and action chips.

## Motion

`short 150ms`, `medium 250ms`, `long 400ms`. `Motion.duration()` returns 0 when reduced motion is on.
Reduced motion follows Android's "Remove animations" setting or the app's own switch, and it also stops the ant's walk.
The ant walks only while a task runs, and only on its own lane above the bar. It never crosses the page.

## Colour

| Role | Light | Dark | Means |
|---|---|---|---|
| Ground (`surface`) | #EEF0FA | #121026 | Behind everything |
| Panel (`surfaceContainer`) | #FFFFFF | #211E40 | Bar, sheets, cards |
| Ink (`onSurface`) | #17142E | #F1F0FA | Text, lines, the trail |
| Indigo (`primary`) | #4030C8 | #BDB5FF | What you do |
| Amber (`extra.aiAccent`) | #FFB938 | #FFB938 | Nexus: acting, or waiting for you |

Amber is a fill with ink on top. For text, icons and thin lines use `extra.aiText`, which is a dark amber on light surfaces.
Indigo and amber also differ in lightness, so people who don't see colour well can tell them apart. Product modes only tint the tertiary role.
Dynamic colour (wallpaper) is opt-in, because this palette is the one that has been contrast-checked. Amber stays amber either way.

Measured contrast ratios (WCAG 2.x, text on its background). Every text pair passes AA (4.5:1):

```
light text on ground               #17142E on #EEF0FA: 15.71
light quiet text on ground         #4B4766 on #EEF0FA:  7.72
light quiet text on highest        #4B4766 on #DFE1F0:  6.76
light text on indigo               #FFFFFF on #4030C8:  8.49
light indigo text on ground        #4030C8 on #EEF0FA:  7.47
light text on indigo soft          #17142E on #DEDBFF: 13.34
light amber text on ground         #7A4B00 on #EEF0FA:  6.52
light amber text on highest        #7A4B00 on #DFE1F0:  5.70
light error text on ground         #A8201A on #EEF0FA:  6.40
light success text on ground       #14613A on #EEF0FA:  6.60
light outline on ground (3:1)      #7C7896 on #EEF0FA:  3.71
light outline on white (3:1)       #7C7896 on #FFFFFF:  4.21
ink on amber (both themes)         #17142E on #FFB938: 10.42
ink on amber soft                  #17142E on #FFEBC2: 15.23
dark  text on ground               #F1F0FA on #121026: 16.48
dark  quiet text on panel          #C4C1DB on #211E40:  9.06
dark  quiet text on highest        #C4C1DB on #332F5C:  7.05
dark  ink on indigo                #17142E on #BDB5FF:  9.54
dark  indigo text on panel         #BDB5FF on #211E40:  8.47
dark  text on indigo soft          #F1F0FA on #3A3468:  9.93
dark  text on amber soft           #F1F0FA on #4A3714: 10.06
dark  amber text on panel          #FFB938 on #211E40:  9.25
dark  error text on panel          #FFB4AB on #211E40:  9.34
dark  outline on panel (3:1)       #8A86A8 on #211E40:  4.57
```

High-contrast mode pushes surfaces to pure white or black and secondary text to near-black or near-white.
Status is never shown by colour alone: there is always an icon or a word too (for example the lock icon plus "Not secure",
the score meter's number plus "strong / moderate / weak", ✓ and ✗ in quizzes, and a dashed second line in charts).

## Glass theme

Optional and off by default (Settings, Appearance). It adds a soft backdrop that follows the time of day and makes panels slightly
see-through. High contrast always uses solid surfaces. The backdrop does not change while Nexus works. Contrast on glass has not been
re-measured with the 0.6 palette, which is one reason it is off by default.

## The trail

`ui/Trail.kt`. A dotted path with round markers, for things in order. An outlined marker is yours; an amber marker with the ant is Nexus.
Home uses it for what you left unfinished. The dots are decoration, so TalkBack skips them.

## When Nexus is working

The ant walks its lane above the bar with one line of text, a thin bar shows at the top of the page, and the Nexus button gets an ink ring.
With reduced motion the ant stands still. TalkBack hears the line once, politely, and the button reads "Nexus AI, working".

## Type scale

The typeface is Atkinson Hyperlegible Next, made by the Braille Institute for people with low vision (`res/font`, SIL Open Font License in
`docs/licenses`). Characters it lacks, such as Tamil and Hindi, use the phone's own fonts.

All sizes are in `sp`, so they follow the system font size. Reading text uses `bodyLarge` (16sp / 25sp line height); secondary text is 15sp, and nothing is smaller than 12sp.
The reader adds its own size slider (80 to 200%) and a dyslexia-friendly style (wider letter and word spacing, taller lines, sans-serif).

| Style | Size / line height |
|---|---|
| displaySmall | 36 / 44 |
| headlineMedium | 28 / 36 |
| headlineSmall | 24 / 32 |
| titleLarge | 22 / 28 |
| titleMedium | 17 / 24 |
| bodyLarge | 16 / 25 |
| bodyMedium | 15 / 22 |
| labelLarge | 14 / 20 |
| bodySmall / labelMedium | 13 / 18 |

## Components

| Component | Built-in accessibility |
|---|---|
| `NexusIconButton` | 48dp; `label` is required and becomes the TalkBack label |
| `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusTextButton` | 56dp minimum height (48dp for text buttons) |
| `SectionHeader` | Marked as a heading so TalkBack users can jump between sections |
| `ToggleRow` | The whole row is the switch (role Switch), so the target is large and the label is read with the state |
| `NexusChip` / `ActionChip` | 48dp height; choice chips expose selected state |
| `NexusListRow` | Whole row is one target, at least 56dp tall |
| `InfoBanner` | Icon plus text, never colour alone |
| `EmptyState` | Title (heading), one sentence, one next action |
| `ScoreMeter` | Reads "Label: 72 out of 100, strong" |
| `NexusTopBar` | Title marked as heading, labelled back button |
| `TrailRow` (ui) | Whole row is one target, at least 80dp, grows with text size |
| `AntLane` (ui) | Polite live region; becomes a button when results are ready; still when reduced motion is on |

## Accessibility checklist used for every screen

- Every icon-only control has a spoken label; decorative icons have none.
- Every target is at least 48 by 48dp.
- Headings are marked; status changes are announced through a polite live region.
- Text scales with the system font size (long labels wrap or truncate with an ellipsis instead of overlapping).
- Colour pairs pass WCAG AA; high-contrast mode is available.
- Motion can be turned off and respects the system setting.
- Charts and the knowledge map have a text description and a list alternative.
- Web pages can be adjusted: text size (50 to 250%), dyslexia-friendly spacing, high contrast, less clutter, read aloud, image descriptions.
