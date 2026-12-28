# Design tokens

Centralized design token spec for Northbeam Studio (PRISM Live Studio 5.5.2 Community Edition).

## Provenance

Values are **measured from the reference APK** (`com.prism.live` 5.5.2), not invented:
`aapt2 dump resources com.prism.live.apk` → `/data/data/com.termux/files/usr/tmp/opencode/prism_ref/ref_resources.txt`,
`type color` and `type dimen` resource blocks. The earlier Phase D working approximation
(`#101318` / `#1A1F27` / `#34D3E8` / `#FF6B3D`) is superseded whenever a measured
reference resource exists, because the reference interface is the design authority.

All tokens are defined once in `app/src/main/kotlin/dev/northbeam/studio/ui/theme/Theme.kt`
(`NorthbeamTokens`) and consumed by `NorthbeamTheme` and UI components.

## Color tokens (measured)

| Token | Hex / ARGB | Reference resource | Usage |
|---|---|---|---|
| `bg_midnight` | `#020107` | `color/black_4` family, `midnight_40/45/60/75`, `color/bg_effect_item_default_bg` (`#B3020107`) | Preview/backdrop base, scrims |
| `bg_deep_charcoal` | `#161518` | `color/dark` (`#FF161518`), `color_161617`, `color_0d0d0e` | App/root background |
| `surface_panel` | `#1D1D1D` | `color/color_1d1d1d`, `color_bottom_sheet_background` (`#B31D1D1D`) | Panels, cards, bottom sheets |
| `surface_bottom_menu` | `#1E1E1F` | `color/mystudio_bottom_menu_background` | Bottom menubar/navigation |
| `surface_elevated` | `#282828` | `color/color_282828`, `color_1f1f20` | Elevated rows, selected states |
| `header_slate` | `#464E66` | `color/header_background`, `color/tab_indicator`, `color/tab_text_selected` | Header bars, tab indicators |
| `accent_lime` | `#EFFC35` | `color/button_background_enable`, `button_get_started_background_normal`, `mystudio_asset_delete_enabled`, `mediapicker_music_add_selected_text_color`, `simple_music_playing_icon_bar` | Primary action button, active control, seek/progress |
| `accent_lime_pressed` | `#D2DF15` | `color/button_background_pressed` | Pressed primary button |
| `button_disabled` | `#EAEBED` | `color/button_background_disable` | Disabled primary button |
| `text_on_accent` | `#020107` | `color/button_text_color_enable` | Text on lime button |
| `text_disabled_on_accent` | `#33050407` | `color/button_text_color_disable` | Disabled text on lime button |
| `live_red` | `#FF273B` | `color/color_ff273b`, `call_notification_decline_color` `#FFD93025` | LIVE / REC indicator |
| `error` | `#FF7043` | `color/error_color_material_dark` | Error text and containers |
| `text_primary` | `#FFFFFF` | `color/white`, `color/header_text` | Primary text on dark |
| `text_secondary` | `#B3FFFFFF` | `color/color_effect_unselected_text`, `secondary_text_default_material_dark` | Secondary/muted text |
| `text_disabled` | `#4DFFFFFF` | `color/primary_text_disabled_material_dark`, `mystudio_asset_delete_disabled` `#4CFFFFFF` | Disabled text |
| `border_subtle` | `#33FFFFFF` | `color/white_20`, `browser_actions_divider_color` `#1E000000` | Hairlines, separators |
| `light_panel` | `#F9F9F9` | `color/tab_background`, `selected_panel_background` | Light tab/selected panel |
| `light_panel_text` | `#1E1E1E` | `color/target_item_text` | Text on `light_panel` |
| `scrim` | `#B3020107` | `color/bg_effect_item_default_bg` | Backdrop scrim |

White alpha ladder (measured): `white_10` `#1AFFFFFF`, `white_12` `#1EFFFFFF`,
`white_15` `#26FFFFFF`, `white_20` `#33FFFFFF`, `white_25` `#40FFFFFF`, `white_30` `#4CFFFFFF`,
`white_35` `#5BFFFFFF`, `white_40` `#66FFFFFF`, `white_50` `#80FFFFFF`, `white_60` `#99FFFFFF`,
`white_65` `#A6FFFFFF`, `white_70` `#B3FFFFFF`, `white_75` `#C0FFFFFF`, `white_80` `#CCFFFFFF`,
`white_85` `#D9FFFFFF`, `white_90` `#E6FFFFFF`, `white_95` `#F2FFFFFF`.

Accent helpers: mint `#00FFA3` (`color_00ffa3_15` `#2600FFA3`), `#3DF18C`, `#F5FE64`.
Third-party platform button colors are documented for reference only and are not used
(third-party platform OAuth is excluded from this edition): YouTube `#FFD50505`,
Twitch `#FF9147FF`, Kick `#FF4BE316`, AfreecaTV `#FF0545B1`, Facebook `#FF1877F1`,
Chzzk `#FF00FFA3`, Band `#FF00EE65`.

## Typography

Reference typography sizes measured from `type dimen`:
- `default_navigation_active_text_size` = 14sp
- `default_navigation_text_size` = 12sp

Fonts are not shipped as app-specific assets in the APK; use the Android system Roboto stack.

| Role | Size / weight | Usage |
|---|---|---|
| Display / title | 22sp, Bold | Screen titles |
| Headline | 20sp, SemiBold | Section headers |
| Subhead | 16sp, Medium | Card titles |
| Body | 14sp, Regular | Default text, active navigation label |
| Body small | 12sp, Regular | Captions, inactive navigation label |
| Label | 13sp, Medium | Chip/toggle labels |
| Caption | 11sp, Regular | Muted metadata |

## Spacing & component dimensions (measured from `type dimen`)

- Navigation bar text: 12sp / 14sp active; `editing_gnb_item_size` = 44dp; `editing_gnb_item_left_right_padding` = 6dp.
- Bottom menu background: `#1E1E1F`, height 48–56dp (estimated from 44dp item + padding).
- Effect/item tiles: `effect_item_size` = 60dp, `effect_item_image_size` = 56dp, `effect_item_round_radius` = 10dp, `effect_item_margin` = 6dp, `effect_item_side_margin` = 10dp, `effect_item_selected_stroke_width` = 2dp.
- Bottom sheet background: `#B31D1D1D`.
- Common spacing scale (dp): `4, 6, 8, 10, 12, 16, 20, 24, 32, 48`.

## Shape

- Cards/panels: 8dp radius (reference rounded rectangles); effect/item tiles: 10dp radius.
- Buttons: pill (full rounded) for primary actions; 8–10dp radius for secondary/tiles.
- Selected indicator stroke: 2dp `accent_lime` / `header_slate`.

## Elevation

- Cards: 1–2dp elevation on `bg_deep_charcoal`.
- Dialogs/bottom sheets: 3–4dp.

## Layout & insets

- Target device: Samsung Galaxy A17 4G (SM-A175F), 360×760 dp portrait.
- Status bar and navigation bar insets handled by `WindowInsets.systemBars` / `Scaffold`.
- Studio preview is 16:9 to match the encoder output (720p30) and EGL FBO blit.

## Known Phase D deviation (tracked)

The Phase D plan's `#101318` / `#1A1F27` / `#34D3E8` / `#FF6B3D` values were visual
approximations made before the APK resource extraction. They are superseded by the measured
palette above; the visual discrepancy report tracks the migration of each screen.
