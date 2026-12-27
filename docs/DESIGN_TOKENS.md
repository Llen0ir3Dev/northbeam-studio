# Design tokens

Centralized design token spec for Northbeam Studio. Values are taken from the approved Phase D
reconstruction specification (reference design language of PRISM Live Studio 5.5.2) and from the
observable reference APK resource/style dump (`/data/data/com.termux/files/usr/tmp/opencode/prism_ref/ref_resources.txt`).

All tokens are defined once and consumed by the Compose theme and UI components.

## Color tokens

| Token | Hex | Usage |
|---|---|---|
| `bg_deep_charcoal` | `#101318` | App background (root window, immersive preview) |
| `surface_panel` | `#1A1F27` | Slate panels, list rows, card containers |
| `surface_elevated` | `#232B38` | Elevated cards, selected rows, dropdown items |
| `accent_electric_cyan` | `#34D3E8` | Primary accent: links, active states, focus rings |
| `accent_blue` | `#4FC3F7` | Secondary accent (informational text) |
| `live_amber` | `#FF6B3D` | Live indicator, REC badge, active primary action |
| `text_primary` | `#E8EDF7` | Primary text |
| `text_secondary` | `#9FB0CC` | Secondary/muted text |
| `text_disabled` | `#5C6A84` | Disabled-state text |
| `border_subtle` | `#2A3242` | Borders, separators, hairlines |
| `error` | `#FF5252` | Error text, error containers |
| `on_accent` | `#05121A` | Text/icon color on `live_amber` |
| `on_panel` | `#E8EDF7` | Text on `surface_panel` |
| `scrim` | `#00000088` | Modal scrim |

## Typography

Reference typography is not shipped as fonts in the APK; use the system font stack (Roboto on
Android) with the following text roles:

| Role | Size / weight | Usage |
|---|---|---|
| Display / title | 22sp, Bold | Screen titles, logo |
| Headline | 20sp, SemiBold | Section headers |
| Subhead | 16sp, Medium | Card titles |
| Body | 14sp, Regular | Default text |
| Body small | 12sp, Regular | Captions, subtitles, metadata |
| Label | 13sp, Medium | Chip/toggle labels |
| Caption | 11sp, Regular | Disabled/muted text |

## Spacing scale (dp)

`4, 8, 12, 16, 20, 24, 32, 48`.

## Shape

- Cards/panels: 8dp radius (reference rounded rectangles).
- Buttons: pill (full rounded) for primary actions; 8dp radius for secondary.
- Toggle/switch: standard M3.
- Slider: 4dp track, 16dp thumb.

## Elevation

- Cards: 1–2dp elevation on `bg_deep_charcoal`.
- Dialogs/bottom sheets: 3–4dp.

## Layout notes

- Target device: Samsung Galaxy A17 4G (SM-A175F), 360×760 dp portrait.
- Bottom navigation bars: 48–56dp tall, `surface_panel` background.
- Status-bar insets handled by `WindowInsets`/`Scaffold`.

These tokens are applied in `app/src/main/kotlin/dev/northbeam/studio/ui/theme/Theme.kt`
(`NorthbeamTheme` color scheme and typography).
