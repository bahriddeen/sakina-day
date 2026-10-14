# Themes

Settings › App › Theme picks a colour theme and an appearance (System, Light or Dark). The pick applies at once on every screen and is saved in settings, so it survives restarts and travels in backups.

## Research: how Todoist does it (checked 2026-10-13)

**Verified, from Doist's own sources**
- **Themes:** Todoist (red), Dark, Moonstone, Tangerine, Kale, Blueberry, Lavender and Raspberry, plus a mystery theme unlocked at Karma "Enlightenment". All of them exist on web, desktop, iOS and Android. ([Help centre: Change your Todoist color theme](https://www.todoist.com/help/articles/change-color-themes-zD0N5K))
- **Free or Pro:** the sources disagree. Doist's open-source CLI ([`Doist/todoist-cli`](https://github.com/Doist/todoist-cli), `src/commands/settings/helpers.ts`) lists Moonstone (id 2) and Tangerine (3) as free, and Kale (5), Blueberry (6), Lavender (8) and Raspberry (12) as Pro. The current help-centre page lists Kale as free and Moonstone and Tangerine as Pro. Older copies of the page agree with the CLI.
- **Dark mode:** Dark is a separate theme, with an "Auto dark mode" that follows the system. "Sync theme" shares one theme across devices or keeps one per device.
- **Android path:** Browse › ⚙ › Theme.

**Not verified**
- **Theme colours:** Doist publishes no hex values for its theme accents. The only extracted palette found ([shadcn.io/design/todoist](https://www.shadcn.io/design/todoist/raw), third-party) covers the todoist.com marketing site: brand red `#E34432`, warm ink `#25221E`, muted `#97938C`. Those are not in-app theme colours.
- **How a theme is applied:** this comes from general familiarity with the apps. It was not checked against the current app or any document. The theme recolours the accent (add button, primary buttons, selected navigation and lists, switches, links), while text and surfaces stay neutral.

**What we took from Todoist** (as far as the above goes)
- Named accent themes.
- Neutral text, with only the accent changing.
- Dark as its own surface set with a follow-the-system option.
- A visual swatch picker that applies immediately.

**What we didn't take**
- Their exact colours, which are unknown.
- Their logo, the Todoist red brand theme, and paid tiers.

Every hex value below is ours. The theme names borrow Todoist's names for familiarity; the colours are not Todoist's.

## How the theme system works

- `ui/theme/ThemeCatalog.kt`:
  - `MindfulColors` holds every colour role a screen may use;
  - `ThemeCatalog.all` is the list of themes;
  - the shared light and dark neutrals live here too.
  - **Adding a theme:** add one `ThemeSpec` line (a light accent and a dark accent; containers and strip tints are derived) and a `theme_<key>` string in both `strings.xml` files. Nothing else changes.
- `MindfulTheme(colors)` (`Theme.kt`) provides `LocalMindfulColors` and builds Material 3's `ColorScheme` from it. That way dialogs, menus, bottom sheets, date and time pickers, snackbars and switches follow the theme without per-screen code.
- **`Tokens` / `Type`:** they keep their old names, but each property now reads the active theme (`@Composable` getters). Inside a `Canvas` or `remember {}`, read the colour into a local first. The compiler enforces this.
- **Storage:** `AppSettings.theme` is a key stored as text, so an unknown key from a newer backup falls back to Ink without dropping the other settings. `AppSettings.appearance` is SYSTEM, LIGHT or DARK, and defaults to LIGHT.
- **`MainActivity`:**
  - reads settings once before the first frame, so there's no flash of the default theme;
  - recolours on every change;
  - sets the status and navigation bar icons and background for light or dark.
- **Habit and book colours** (`HabitPalette`) are fixed mid-tones in every theme. The exceptions are "ink", which follows the text colour, and "no colour", which follows the theme accent. Use `HabitPalette.color(key)` in UI code.
- **Fixed-meaning colours** follow light and dark but not the accent: category colours, the prayer dial's time-of-day ring, the gold "now" sun, book purple, the streak flame.
- **Notes** keeps its own Apple-Notes-style palette (`notes/ui/NotesUi.kt`), in light and dark. With Ink it keeps its yellow accent. With any colour theme it takes that theme's accent (`secondary` for text and icons, `onPrimary` on fills, `primaryContainer` for soft tints). `NotesColors` and `NotesType` read the theme the same way `Tokens` and `Type` do; `NotesColors.palette` is for code outside composition, such as the editor's text transformation.
- **Not themed:** the home-screen widget (Glance) stays light. Notifications use the system style.

## Semantic tokens

| Token | `Tokens.` name | Used for |
|---|---|---|
| `primary` | `Selected` | Filled main actions: add buttons, primary buttons, selected pills, switch track, progress rings, the focus dial |
| `onPrimary` | `OnSelected` | Text and icons on `primary` |
| `primaryContainer` / `onPrimaryContainer` | `SelectedContainer` / `OnSelectedContainer` | Soft accent tint behind selected rows and badges (Material containers) |
| `secondary` | `Accent` | The accent as text on a card ("Turn on", links); always ≥ 4.5:1 |
| `navigationSelected` | `NavSelected` | Selected bottom-bar tab |
| `checkboxChecked` | `CheckboxChecked` | Ticked task and prayer boxes |
| `background` | `Page` | Screen background |
| `surface` | `Card` | Cards, top bars, bottom bar, dialogs, sheets, menus |
| `surfaceVariant` | `Inset` | Fields, unchecked tracks, icon tiles |
| `onBackground` / `onSurface` | `Ink` | Main text and icons |
| `onSurfaceVariant` | `TextSecondary` | Secondary text: times, subtitles, hints |
| `label` | `Label` | Placeholders, chevrons, small uppercase labels (≥ 3:1) |
| `outline` | `PillBorder` | Control borders |
| `outlineVariant` / `hairline` | `Border` / `Hairline` | Card borders, dividers |
| `error` / `onError` | `Now` / `OnNow` | "Now" badge, warnings |
| `success` | `Positive` | Done counts, positive changes |
| `danger` / `onDanger` | `Danger` / `OnDanger` | Delete, reset, skip, quit-habit slips |
| `stripDone` / `stripMid` / `stripFaint` | `StripDone` / … | Habit strip and heatmap: done, partly, empty |

### Neutrals (shared by every theme)

| Token | Light | Dark |
|---|---|---|
| background | `#FAFBF6` | `#121211` |
| surface | `#FFFFFF` | `#1C1C1A` |
| surfaceVariant | `#F5F4EF` | `#272724` |
| onBackground / onSurface | `#161614` | `#ECEBE6` |
| onSurfaceVariant | `#6F706A` (was `#9B9C97`) | `#A8A79F` |
| label | `#8A8B85` (was `#AFB0AB`) | `#85847E` |
| outline | `#DCDCD6` | `#46453F` |
| outlineVariant | `#EDEEE9` | `#2E2E2B` |
| hairline | `#E5E6E1` | `#292926` |
| disabled | `#A8A8A6` | `#5A5954` |
| error / onError | `#B3483A` / `#FFFFFF` | `#EF8E80` / `#2B0B06` |
| success | `#5E7A55` | `#9CC28F` |
| danger / onDanger | `#83573C` / `#FFFFFF` | `#D9A07E` / `#2A160A` |

Light neutrals are the colours sampled from the original mindful.so screenshots, with one exception. The two grey text colours were darkened, because the originals measured 2.8:1 and 2.2:1 against white, below WCAG AA.

### Derived accent values

Light accents derive from one colour: white text on it; container = 12% of it over white; strip mid/faint = 30% and 8%. Dark accents derive from one light colour: near-black text on it; container = 22% over the dark surface; strip mid/faint = 40% and 14%. Ink uses hand-picked values that keep the original look.

### Accent tokens, light

| Theme | primary · checkboxChecked | onPrimary | primaryContainer | onPrimaryContainer | secondary · navigationSelected | strip done / mid / faint |
|---|---|---|---|---|---|---|
| Ink | `#1F1E1B` | `#FFFFFF` | `#EFEEEA` | `#161614` | `#161614` | `#2A2722` / `#DCD8CC` / `#F4F0EF` |
| Raspberry | `#B8285A` | `#FFFFFF` | `#F6E5EB` | `#6E1836` | `#B8285A` | `#B8285A` / `#EABECE` / `#F9EEF2` |
| Lavender | `#7656B8` | `#FFFFFF` | `#EFEBF6` | `#47346E` | `#7656B8` | `#7656B8` / `#D6CCEA` / `#F4F1F9` |
| Blueberry | `#2F5FC2` | `#FFFFFF` | `#E6ECF8` | `#1C3974` | `#2F5FC2` | `#2F5FC2` / `#C1CFED` / `#EEF2FA` |
| Kale | `#3E7D4A` | `#FFFFFF` | `#E8EFE9` | `#254B2C` | `#3E7D4A` | `#3E7D4A` / `#C5D8C9` / `#F0F5F1` |
| Tangerine | `#B85A0E` | `#FFFFFF` | `#F6EBE2` | `#6E3608` | `#A3500C` | `#B85A0E` / `#EACEB7` / `#F9F2EC` |
| Moonstone | `#4F6475` | `#FFFFFF` | `#EAECEE` | `#2F3C46` | `#4F6475` | `#4F6475` / `#CAD0D6` / `#F1F3F4` |
| Lagoon | `#1F7A78` | `#FFFFFF` | `#E4EFEF` | `#134948` | `#1F7A78` | `#1F7A78` / `#BCD7D6` / `#EDF4F4` |
| Clay | `#A2543A` | `#FFFFFF` | `#F4EAE7` | `#613223` | `#A2543A` | `#A2543A` / `#E3CCC4` / `#F8F1EF` |

### Accent tokens, dark

| Theme | primary · checkboxChecked | onPrimary | primaryContainer | onPrimaryContainer | secondary · navigationSelected | strip done / mid / faint |
|---|---|---|---|---|---|---|
| Ink | `#ECEBE6` | `#161614` | `#2E2E2B` | `#ECEBE6` | `#ECEBE6` | `#D9D7D0` / `#5A5853` / `#2A2926` |
| Raspberry | `#F2879F` | `#1D1013` | `#4B3437` | `#F9C9D4` | `#F2879F` | `#F2879F` / `#72474F` / `#3A2B2D` |
| Lavender | `#C4B0F0` | `#18151D` | `#413D49` | `#E4DBF8` | `#C4B0F0` | `#C4B0F0` / `#5F5770` / `#343138` |
| Blueberry | `#9BB8F5` | `#13161D` | `#383E4A` | `#D2DFFA` | `#9BB8F5` | `#9BB8F5` / `#4F5A72` / `#2E3239` |
| Kale | `#8FCB97` | `#111812` | `#354236` | `#CDE8D0` | `#8FCB97` | `#8FCB97` / `#4A624C` / `#2C342C` |
| Tangerine | `#FFB26B` | `#1F150D` | `#4E3D2C` | `#FFDCBC` | `#FFB26B` | `#FFB26B` / `#77583A` / `#3C3125` |
| Moonstone | `#AFC2D0` | `#151719` | `#3C4142` | `#DBE4EA` | `#AFC2D0` | `#AFC2D0` / `#575E63` / `#313333` |
| Lagoon | `#7DD3CC` | `#0F1918` | `#314441` | `#C4EBE8` | `#7DD3CC` | `#7DD3CC` / `#436561` / `#2A3633` |
| Clay | `#EFA58A` | `#1D1411` | `#4A3A33` | `#F8D6CA` | `#EFA58A` | `#EFA58A` / `#705347` / `#3A2F2A` |

## Accessibility checks

`ThemeCatalogTest` checks every theme in both appearances:
- text on accent fills ≥ 4.5:1 (lowest: Tangerine light, 4.66);
- body text ≥ 7:1;
- secondary and accent text ≥ 4.5:1 on both page and card;
- icons, ticks, rings and chevrons ≥ 3:1.

Selected states don't rely on colour alone: a selected pill is filled, and a selected swatch has a thick ring and a tick. The picker's swatches announce their name and selected state to screen readers, and the decorative preview is hidden from them.
