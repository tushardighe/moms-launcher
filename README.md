# Mom's Launcher

A replacement home screen for one Android tablet used by an 88-year-old. It shows YouTube and up to five other apps as very large buttons on a single screen, and nothing else. A hidden admin area (hold the flower in the top-right corner for 2 seconds) is where the tiles and appearance are set up.

Full requirements: [docs/moms-launcher-prd.md](docs/moms-launcher-prd.md).

## Build and install

```
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell cmd role add-role-holder android.app.role.HOME app.momslauncher 0
```

## Screenshots

Taken on the emulator at the target tablet's resolution (2120 x 3000). The image files are in [docs/screenshots](docs/screenshots).

### Her screens

| | Landscape | Portrait |
|---|---|---|
| **Home** | [<img src="docs/screenshots/home-landscape.png" width="420" alt="Home screen, landscape">](docs/screenshots/home-landscape.png) | [<img src="docs/screenshots/home-portrait.png" width="240" alt="Home screen, portrait">](docs/screenshots/home-portrait.png) |
| **YouTube** | [<img src="docs/screenshots/youtube-landscape.png" width="420" alt="YouTube screen, landscape">](docs/screenshots/youtube-landscape.png) | [<img src="docs/screenshots/youtube-portrait.png" width="240" alt="YouTube screen, portrait">](docs/screenshots/youtube-portrait.png) |

### Admin

| | Landscape | Portrait |
|---|---|---|
| **Home tiles** | [<img src="docs/screenshots/admin-home-tiles-landscape.png" width="420" alt="Admin, Home tiles, landscape">](docs/screenshots/admin-home-tiles-landscape.png) | [<img src="docs/screenshots/admin-home-tiles-portrait.png" width="240" alt="Admin, Home tiles, portrait">](docs/screenshots/admin-home-tiles-portrait.png) |
| **YouTube tiles** | [<img src="docs/screenshots/admin-youtube-tiles-landscape.png" width="420" alt="Admin, YouTube tiles, landscape">](docs/screenshots/admin-youtube-tiles-landscape.png) | [<img src="docs/screenshots/admin-youtube-tiles-portrait.png" width="240" alt="Admin, YouTube tiles, portrait">](docs/screenshots/admin-youtube-tiles-portrait.png) |
| **Appearance** | [<img src="docs/screenshots/admin-appearance-landscape.png" width="420" alt="Admin, Appearance, landscape">](docs/screenshots/admin-appearance-landscape.png) | [<img src="docs/screenshots/admin-appearance-portrait.png" width="240" alt="Admin, Appearance, portrait">](docs/screenshots/admin-appearance-portrait.png) |
| **Quick launch** | [<img src="docs/screenshots/admin-quick-launch-landscape.png" width="420" alt="Admin, Quick launch, landscape">](docs/screenshots/admin-quick-launch-landscape.png) | [<img src="docs/screenshots/admin-quick-launch-portrait.png" width="240" alt="Admin, Quick launch, portrait">](docs/screenshots/admin-quick-launch-portrait.png) |
| **Remote** | [<img src="docs/screenshots/admin-remote-landscape.png" width="420" alt="Admin, Remote, landscape">](docs/screenshots/admin-remote-landscape.png) | [<img src="docs/screenshots/admin-remote-portrait.png" width="240" alt="Admin, Remote, portrait">](docs/screenshots/admin-remote-portrait.png) |
