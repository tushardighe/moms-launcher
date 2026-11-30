# Mom's Launcher: Product Requirements

Version 1.0, 30 November 2026

Working title "Mom's Launcher". Rename freely; the name appears only in the app list and in Settings.

## 1. Purpose

A replacement home screen for one Android tablet used by an 88-year-old. It shows YouTube and up to five other apps as very large buttons on a single screen, in pink with flowers, and nothing else. Her son configures it through a hidden admin area that needs no password.

## 2. Users

| User | Needs |
|---|---|
| Mom (primary) | See a handful of big buttons. Tap one, the thing opens. Press Home, she is back. Never lands anywhere unfamiliar from the launcher itself. |
| Admin (Tushar) | Choose which apps appear, set up YouTube channel or playlist tiles, adjust appearance, and reach Settings, Play Store and every other app. |

## 3. Target device and platform

- OnePlus tablet with a 12.1 inch screen, assumed to be the OnePlus Pad 2 on OxygenOS 15 (Android 15). **Verify first** with `adb shell getprop ro.product.model`, `adb shell getprop ro.build.version.release` and `adb shell wm size; adb shell wm density`.
- Tablet only. No phone layout is required.
- Kotlin, Jetpack Compose, single activity. `minSdk 30`, `targetSdk` the current stable level.
- `INTERNET` permission for one purpose only (added 2026-11-30, replacing the original "no network calls" rule): downloading the remote configuration sheet whose link the admin pastes under Admin > Remote. The app sends nothing and collects nothing. With no link set, it makes no network calls.
- Distributed as a sideloaded APK (`adb install`). No Play Store listing.

## 4. Scope

In scope for v1:

1. Home screen with a fixed YouTube tile and up to five app tiles.
2. YouTube second-level screen with up to six tiles, each opening a channel or a playlist.
3. Admin area: Home tiles, YouTube tiles, Appearance, Quick launch.
4. Portrait and landscape layouts.
5. English and Hindi strings, selected by the device language.

Out of scope for v1:

- Passwords or PINs of any kind.
- Kiosk lockdown (lock task mode, device owner). See section 12.
- Widgets, wallpapers, folders, notifications, search, app drawer on her screen.
- Cloud sync, backup, multiple profiles, remote configuration.
- Any change to what YouTube or the games look like once opened.

## 5. Reference mockups

Canvas: https://claude.ai/artifact/6f4Rrp4u4cbmvSkRywjgdS

Three artboards: Landscape (1260 x 890), Portrait (890 x 1260), Admin (1260 x 890). All pixel values in this document are mockup pixels on those frames. Convert with:

```
scale = min(screenWidthDp, screenHeightDp) / 890
dp = mockupPx * scale
```

The mockup uses letter badges and generic drawings for app icons. The real app shows each app's actual icon.

## 6. Her screens

### 6.1 Home screen

Layout, top to bottom, inside padding of 44 top, 48 sides and bottom:

1. **Header** (height 124):
   - Left: greeting (52 px, weight 900, accent colour) and below it the date (30 px, weight 600, `#5C2A44`).
   - Right: clock (84 px, weight 900, accent colour) and the admin flower (112 x 112).
2. **Tile grid** filling the remaining height, gap 30.

Greeting text by local hour: before 12:00 "Good morning", before 17:00 "Good afternoon", otherwise "Good evening". If a greeting name is set, append it after a comma ("Good morning, Maa"). Date format: weekday, day, month ("Monday 30 November"), localized. Clock follows the system 12/24-hour setting and updates on the minute.

Tiles:

- Tile 1 is always YouTube. It cannot be removed or moved.
- Tiles 2 to 6 are the apps chosen in admin, in the admin's order.
- Each tile: white fill, 4 px border `#F3A9C4`, corner radius 40, a solid offset shadow 8 px down in `#F3A9C4`, a 140 px circular badge containing the app icon at 84 px, and the label below (44 px, or 52 px when text size is Extra large, weight 900, `#3D1029`).
- Label is the app's own display name unless the admin has renamed it. One line, shrink to fit down to 80 percent, then ellipsis.

Grid shape by tile count:

| Tiles | Landscape (columns x rows) | Portrait (columns x rows) |
|---|---|---|
| 1 | 1 x 1 | 1 x 1 |
| 2 | 2 x 1 | 1 x 2 |
| 3 | 3 x 1 | 1 x 3 |
| 4 | 2 x 2 | 2 x 2 |
| 5 or 6 | 3 x 2 | 2 x 3 |

Tiles stretch to fill their cell. With fewer than four tiles, cap tile height at 420 px and centre the grid vertically.

In portrait the greeting drops to 46 px and the clock to 68 px so the header fits.

### 6.2 YouTube screen

Shown when she taps the YouTube tile and two or more YouTube tiles are configured.

- Header stays as on the home screen.
- Below it, a row with a Back button (height 104, pill shape, accent fill, white 44 px label with a left chevron) and a title: "YouTube: choose what to watch" at 50 px in landscape, "Choose what to watch" at 40 px in portrait.
- Then a grid of the configured tiles using the same grid-shape table as 6.1. Each tile has a 96 px badge with a play triangle and the admin's label (same label size as home tiles, up to two lines, centred).

Special cases:

- Exactly one YouTube tile configured: the home YouTube tile opens that link directly. No second screen.
- No YouTube tiles configured: the home YouTube tile opens the YouTube app normally.

### 6.3 Interaction rules

- A tap launches immediately. No confirmation dialogs anywhere on her screens.
- Debounce taps: ignore any second tap within 700 ms of a launch. Double taps are common and must not launch twice.
- Long press on a tile does nothing. No context menus, no drag.
- Pressed state: tile scales to 97 percent; play the system click sound.
- System Back on the home screen does nothing. On the YouTube screen it returns to home.
- The system Home button from anywhere returns to the launcher's home screen, never to the YouTube sub-screen or admin (reset navigation in `onNewIntent`).
- If the launcher has been in the background for more than 60 seconds, it reopens on the home screen.
- If a configured app is no longer installed, hide its tile on her screen and flag it in admin.
- If launching fails for any reason, stay on the launcher silently and log the error. Never show her an error dialog.
- Rotation relayouts in place and keeps the current screen.
- Hide the status bar on her screens (immersive mode); the launcher already shows the time.

## 7. Admin area

### 7.1 Entry

Press and hold the flower in the top-right corner of her home screen for 2 seconds. A thin ring fills around the flower from the 0.5 second mark so the admin knows it is registering. Releasing early cancels. No password. A short tap on the flower does nothing.

### 7.2 Layout

Left sidebar (280 wide, fill `#3D1029`) with the title "Admin", four section buttons (height 68, radius 18; selected one is white with dark text) and, pinned to the bottom, "Back to her screen". Content area on the right on `#FFF7FA`, padding 36 by 40. Section order: Home tiles, YouTube tiles, Appearance, Quick launch. Admin opens on Home tiles.

Admin is used rarely and by one person. In portrait, collapse the sidebar into a top row of four tabs; no further polish is needed.

All changes save immediately. There is no Save button.

### 7.3 Home tiles

Two columns.

**Left, "On her screen (n of 6)":**

- A locked YouTube row at the top with a lock icon and "Always first".
- One row per chosen app: icon, name, Move up, Move down, Remove (each a 50 x 50 button).
- Tapping the name opens a rename field. Clearing it restores the app's own name.
- Apps that are no longer installed show a "Not installed" tag.

**Right, "All apps on this tablet":**

- Search field filtering by name as the admin types.
- Scrolling list of every launchable app (activities with `ACTION_MAIN` and `CATEGORY_LAUNCHER`), sorted by name, excluding this launcher and excluding YouTube (it has its own tile).
- Each row: icon, name, and an Add or Remove button. Add is disabled once five apps are chosen.

### 7.4 YouTube tiles

One row per tile, up to six, with:

1. Label field (free text, any script).
2. Channel / Playlist switch.
3. Link field.
4. Test button: launches the link exactly as her tile would.
5. Remove button.

Below the list: "Add a tile" (disabled at six) and the helper text "Up to six tiles. With only one, the YouTube button opens it directly."

Accepted links:

| Type | Accepted forms |
|---|---|
| Channel | `youtube.com/@handle`, `youtube.com/channel/UC...`, `youtube.com/c/name`, with or without `https://`, `www.` or `m.` |
| Playlist | `youtube.com/playlist?list=...`, or a watch link containing both `v=` and `list=` |

Behaviour:

- Normalize on save to `https://www.youtube.com/...`. Strip tracking parameters such as `si=`.
- Reject anything that is not a YouTube URL and show an inline message under the field. A row with an invalid or empty link does not appear on her screen.
- A playlist saved from a watch link (`v=` plus `list=`) starts playing straight away. A bare playlist link opens the playlist page, where she must tap Play. Say so in a one-line hint under the field so the admin picks the watch-link form when autoplay matters.
- Tiles are reordered with Move up and Move down buttons, as in Home tiles.

### 7.5 Appearance

| Setting | Options | Default |
|---|---|---|
| Colour | Rose `#A8245F`, Plum `#6E2A7F`, Lavender `#5B4A9E` | Rose |
| Text size | Large (44 px labels), Extra large (52 px labels) | Large |
| Flowers | On, Off | On |
| Name in the greeting | Free text, empty means no name | Empty |

Colour changes the accent only (greeting, clock, Back button). The pink ground and tile borders stay.

### 7.6 Quick launch

Six large buttons in a 3 x 2 grid:

| Button | Action |
|---|---|
| Settings | `Settings.ACTION_SETTINGS` |
| Play Store | Launch `com.android.vending` |
| All apps | In-app scrolling list of every launchable app; tap to open |
| Files | Launch the system file manager; hide the button if none resolves |
| Software update | `Settings.ACTION_SYSTEM_UPDATE_SETTINGS`, falling back to Settings |
| Switch home app | `Settings.ACTION_HOME_SETTINGS` |

## 8. Visual design

| Token | Value |
|---|---|
| Ground (her screens) | `#FFF0F5` |
| Ground (admin) | `#FFF7FA` |
| Primary text | `#3D1029` |
| Secondary text | `#5C2A44` (her screens), `#6B3A52` (admin) |
| Accent, default | `#A8245F` |
| Tile border and shadow | `#F3A9C4` |
| Admin card border | `#F3C6D6` |
| Badge tints, cycled by tile position | `#FCD3E1`, `#FFE0CC`, `#E8DBFA`, `#D6F0E0`, `#FFEFC2`, `#D8EAFB` |
| Flower petals | `#EE7FA8` (admin flower), `#F9BFD3`, `#FBD3E0`, `#F7B3CB` (background) |
| Flower centres | `#FFD166`, `#FFD98A`, `#FFE3A6` |

- **Typeface:** Nunito, weights 600, 800 and 900, bundled in `res/font` (SIL Open Font License). Devanagari falls back to the system font.
- **Flowers:** five round petals and a yellow centre, drawn in code (Compose `Canvas`), no image assets. Four sit partly off-screen behind the content: two bottom-left, one bottom-right, one top-centre. They never overlap a tile's label or icon.
- **Contrast:** all text at least 4.5:1 against its background.
- **Touch targets:** nothing on her screens smaller than 104 px in the mockup scale.
- **Motion:** only the 97 percent press scale. No animated transitions between her screens beyond a 150 ms cross-fade.

## 9. Language

- All launcher text comes from string resources: `values/` (English) and `values-hi/` (Hindi). The device language decides. There is no in-app language setting.
- App names come from each app in the device language.
- YouTube tile labels and renamed tile labels are shown exactly as typed.
- Hindi strings to provide: the three greetings, "Back", "Home", both YouTube screen titles, and all admin text.

## 10. Technical requirements

### 10.1 Home app registration

The single activity declares an intent filter with `ACTION_MAIN`, `CATEGORY_HOME` and `CATEGORY_DEFAULT`, with `launchMode="singleTask"` and `excludeFromRecents="true"`. On first run, request the home role through `RoleManager.ROLE_HOME`; if that is refused, open `Settings.ACTION_HOME_SETTINGS`.

### 10.2 Reading installed apps

Declare a `<queries>` element for `ACTION_MAIN` / `CATEGORY_LAUNCHER` so the launcher can list other apps without the `QUERY_ALL_PACKAGES` permission. Refresh the list when admin opens and on package added/removed broadcasts.

### 10.3 Launching

- Apps: `PackageManager.getLaunchIntentForPackage`, with `FLAG_ACTIVITY_NEW_TASK`.
- YouTube links: `ACTION_VIEW` on the normalized URL with `setPackage("com.google.android.youtube")`. If YouTube is not installed, fall back to the same intent without the package so a browser handles it.

### 10.4 Configuration storage

One JSON document in Jetpack DataStore, serialized with kotlinx.serialization:

```json
{
  "version": 1,
  "apps": [
    { "package": "com.example.solitaire", "label": null }
  ],
  "youtube": [
    { "id": "a1", "label": "Bhajans", "type": "playlist", "url": "https://www.youtube.com/watch?v=...&list=..." },
    { "id": "a2", "label": "News", "type": "channel", "url": "https://www.youtube.com/@..." }
  ],
  "appearance": { "colour": "rose", "textSize": "large", "flowers": true, "greetingName": "" }
}
```

`label: null` means use the app's own name. The config must survive app updates and reboots. Unknown fields are ignored on load; a corrupt file falls back to defaults (YouTube tile only) without crashing.

### 10.5 First run

With no apps configured, her screen shows the YouTube tile alone plus a one-line hint at the bottom, visible only in this state: "Hold the flower for 2 seconds to set up." The hint disappears once any app is added.

### 10.6 Quality

- Cold start to interactive home screen in under 1 second on the target tablet.
- No crashes on rotation, on package removal, or when YouTube is absent.
- Unit tests for link validation and normalization, the grid-shape table, and config load/save including the corrupt-file case.

## 11. Device setup checklist (done once by the admin)

1. Enable Developer options and USB debugging; install the APK with `adb install`.
2. Set the launcher as the default Home app (the menu path on OxygenOS 15 needs confirming on the device).
3. Switch system navigation to three buttons, so Home is a visible button and not a swipe.
4. Sign in to YouTube on the tablet; consider YouTube Premium to remove ads.
5. Turn off notifications for every app she does not need.
6. Install the games, then choose them in Admin, Home tiles.
7. Set display sleep, brightness and volume to suit her.
8. After any OxygenOS update, check that the Home app setting has not reverted.

## 12. Known limits and a possible phase 2

- Once YouTube or a game is open, the launcher has no control over what she sees there.
- The notification shade and the recent-apps button remain reachable. Step 5 above reduces what she can stumble into.
- Phase 2, only if she does get lost in practice: a kiosk lock using lock task mode. This needs the app to be made device owner over ADB, which normally requires removing the Google account from the tablet first. Not part of v1.

## 13. Acceptance tests on the tablet

1. After a reboot, the launcher appears as the home screen with no chooser dialog.
2. Home button from inside YouTube and from inside each game returns to the launcher home screen.
3. Each app tile opens the correct app.
4. A channel tile opens that channel inside the YouTube app.
5. A playlist tile saved from a watch link starts playing; one saved from a bare playlist link opens the playlist page.
6. With one YouTube tile configured, the home YouTube tile opens it directly; with two or more, the second screen appears; with none, YouTube opens normally.
7. Rotating on the home screen, the YouTube screen and in admin relayouts correctly with no clipped labels at either text size.
8. A rapid double tap on a tile launches the app once.
9. A long press on a tile does nothing. A short tap on the flower does nothing. A 2 second hold opens admin.
10. Adding, removing, reordering and renaming apps in admin is reflected on her screen immediately and after a reboot.
11. Uninstalling a configured game removes its tile from her screen without a crash and flags it in admin.
12. An invalid link in a YouTube row shows the inline message and the tile does not appear on her screen.
13. Switching the device language to Hindi changes the greeting, date, Back and titles to Hindi.
14. Each Quick launch button opens its target; "Switch home app" allows returning to the OnePlus home screen.

## 14. Suggested build order

1. Project skeleton, home role, her home screen with hard-coded tiles. Run test 1 and 2 on the device before going further, since OxygenOS behaviour is the main unknown.
2. YouTube link launching with hard-coded links (tests 4 to 6).
3. Config storage and the admin Home tiles and YouTube tiles sections.
4. Appearance, Quick launch, Hindi strings.
5. Full acceptance pass in both orientations.
