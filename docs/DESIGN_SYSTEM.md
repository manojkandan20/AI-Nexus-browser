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
4. **Honest AI.** AI output is always labelled with its source and a reminder that it can be wrong. Without a key, features fall back to on-device tools and say so. The agent never buys, books or contacts anyone.
5. **Private by default.** Learning from browsing is off until the person turns it on. Everything is stored on the phone and can be deleted.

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
| `omniboxHeight` | 52dp | Address bar |
| `bottomBarHeight` | 64dp | Toolbar with five 48dp buttons |
| `progressHeight` | 3dp | Page loading bar |

## Shape

`xs 4dp`, `sm 8dp`, `md 12dp`, `lg 16dp`, `xl 28dp`, `pill` for the address bar and action chips.

## Motion

`short 150ms`, `medium 250ms`, `long 400ms`. `Motion.duration()` returns 0 when reduced motion is on.
Reduced motion follows Android's "Remove animations" setting or the app's own switch, and it also stops the ant mascot's walk.

## Colour

Brand: indigo primary, slate secondary, teal tertiary (the AI accent). Each product mode lightly re-tints the tertiary role
(Work = slate, Learn = green, Creative = amber) so modes feel different while the brand stays the same.
Dynamic colour (wallpaper) is opt-in, because the Nexus palette is the one that has been contrast-checked.

Measured contrast ratios (WCAG 2.x, text on its background). Every pair passes AA (4.5:1) and most pass AAA (7:1):

```
light primary                      #4A3AD9 on #FFFFFF:  7.25
light primaryContainer             #150067 on #E4DFFF: 13.27
light secondary                    #5D5C72 on #FFFFFF:  6.48
light secondaryContainer           #1A1A2C on #E2E0F9: 13.24
light tertiary                     #006B5E on #FFFFFF:  6.43
light tertiaryContainer            #00201B on #9EF2E0: 13.28
light error                        #BA1A1A on #FFFFFF:  6.46
light errorContainer               #410002 on #FFDAD6: 13.26
light onSurface                    #1B1B21 on #FBF8FF: 16.30
light onSurfaceVariant             #47464F on #FBF8FF:  8.85
light onSurfaceVariant/highest     #47464F on #E4E1E9:  7.20
light primary text on surface      #4A3AD9 on #FBF8FF:  6.89
light outline (UI 3:1)             #787680 on #FBF8FF:  4.25
light success                      #1E6B32 on #FBF8FF:  6.23
light warning                      #7A5900 on #FBF8FF:  6.13
dark  primary                      #2A1A9E on #C6BFFF:  7.07
dark  primaryContainer             #E4DFFF on #3B29C2:  7.14
dark  secondary                    #2F2F42 on #C6C4DD:  7.68
dark  secondaryContainer           #E2E0F9 on #45455A:  7.22
dark  tertiary                     #00382F on #82D5C4:  7.63
dark  tertiaryContainer            #9EF2E0 on #005047:  7.25
dark  error                        #690005 on #FFB4AB:  7.72
dark  errorContainer               #FFDAD6 on #93000A:  7.24
dark  onSurface                    #E4E1E9 on #121019: 14.58
dark  onSurfaceVariant             #C8C5D0 on #121019: 11.09
dark  onSurfaceVariant/highest     #C8C5D0 on #35343B:  7.24
dark  primary text on surface      #C6BFFF on #121019: 11.04
dark  outline (UI 3:1)             #918F9A on #121019:  5.92
dark  success                      #8BD89A on #121019: 11.12
dark  warning                      #F5BF48 on #121019: 11.16
```

High-contrast mode pushes surfaces to pure white or black and secondary text to near-black or near-white.
Status is never shown by colour alone: there is always an icon or a word too (for example the lock icon plus "Not secure",
the score meter's number plus "strong / moderate / weak", ✓ and ✗ in quizzes, and a dashed second line in charts).

## Glass theme

On by default (Settings → Appearance → Glass theme). A soft colour backdrop sits behind the app, drawn as three large radial
gradients, and panels are frosted glass: white (light) or `#1E1C28` (dark) at 72% opacity, 92% for sheets, with a light rim on top.
Android has no reliable background blur before Android 12, so the frost comes from opacity and the rim, not blur, which also keeps text sharp.
High-contrast mode turns glass off and uses solid surfaces.

| Token / API | Use |
|---|---|
| `NexusBackdrop()` | The colour field behind everything (hidden from screen readers) |
| `Modifier.glass(shape, strong)` | Frosted panel: toolbar, cards |
| `glassFill(strong)` | Glass colour for containers such as sheets and the address bar |
| `LocalGlass` | Whether glass is on |

Worst-case contrast, measured where the backdrop is brightest (text on glass, and "bare" text drawn straight on the backdrop):

```
light {'onSurface': 15.29, 'onSurfaceVariant': 8.3, 'primary': 6.46, 'aiPrimary': 7.59, 'bare onSurface': 11.28, 'bare onSurfaceVariant': 6.13, 'bare primary': 4.77, 'bare aiPrimary': 5.6}
dark {'onSurface': 11.94, 'onSurfaceVariant': 9.08, 'primary': 9.04, 'aiPrimary': 9.02, 'bare onSurface': 8.76, 'bare onSurfaceVariant': 6.66, 'bare primary': 6.63, 'bare aiPrimary': 6.61}
```

## AI is working

While an AI request runs, the ant researches, or an AI screen is open, `LocalAiActive` is true and the theme shifts:
the backdrop turns teal, cyan and violet; the accent (primary) moves to teal; the address bar gets an AI gradient rim; a working bar
appears under it; and the centre Nexus button glows. With reduced motion the change is instant and the glow is steady.
TalkBack hears "Nexus is working" and the Nexus button reads "Nexus AI, working".

## Type scale

All sizes are in `sp`, so they follow the system font size. Reading text uses `bodyLarge` (16sp / 25sp line height); secondary text is 15sp, and nothing is smaller than 12sp.
The reader adds its own size slider (80 to 200%) and a dyslexia-friendly style (wider letter and word spacing, taller lines, sans-serif).

| Style | Size / line height |
|---|---|
| displaySmall | 36 / 44 |
| headlineMedium | 28 / 36 |
| headlineSmall | 24 / 32 |
| titleLarge | 22 / 28 |
| titleMedium | 16 / 24 |
| bodyLarge | 16 / 25 |
| bodyMedium | 15 / 22 |
| labelLarge | 14 / 20 |
| bodySmall / labelMedium | 13 / 18 |

## Components

| Component | Built-in accessibility |
|---|---|
| `NexusIconButton` | 48dp; `label` is required and becomes the TalkBack label |
| `NexusPrimaryButton`, `NexusSecondaryButton`, `NexusTextButton` | 48dp minimum height |
| `SectionHeader` | Marked as a heading so TalkBack users can jump between sections |
| `ToggleRow` | The whole row is the switch (role Switch), so the target is large and the label is read with the state |
| `NexusChip` / `ActionChip` | 48dp height; choice chips expose selected state |
| `NexusListRow` | Whole row is one target, at least 56dp tall |
| `InfoBanner` | Icon plus text, never colour alone |
| `EmptyState` | Title (heading), one sentence, one next action |
| `ScoreMeter` | Reads "Label: 72 out of 100, strong" |
| `NexusTopBar` | Title marked as heading, labelled back button |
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
