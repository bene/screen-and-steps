# Store screenshots

| | Size | For |
|---|---|---|
| `screenshots/app-store/01…06` | 1320 × 2868 | App Store Connect, iPhone 6.9" (it scales them down for smaller iPhones) |
| `screenshots/google-play/01…06` | 1440 × 2560 | Play Console, phone screenshots (9:16) |
| `screenshots/google-play/feature-graphic.png` | 1024 × 500 | Play Console, feature graphic |
| `screenshots/google-play/icon.png` | 512 × 512 | Play Console, app icon. Made from the launcher icon's vector drawables. |

The Google Play listing text and everything else Play Console asks for is in [google-play.md](google-play.md).

All are opaque PNGs (no alpha channel, which App Store Connect rejects).

Each frame is a real capture of the app from `captures/`, composed by `src/screenshot.html` (headline, bumper plate, device frame, and a magnified card lifted out of the screen). The copy and crop boxes are in `src/panels.js`.

## Render

```sh
node store/src/render.mjs            # everything
node store/src/render.mjs ios 2      # one frame: platform (ios, android, feature, icon) and panel index
```

Needs Google Chrome and ImageMagick (`magick`).

## Captures

The app screens are debug builds in demo mode, light appearance, status bar at 9:41:

- iOS (iPhone 18 Pro Max simulator): `-demo`, with `-tab board|friends` and `-sheet person|rules`. Status bar: `xcrun simctl status_bar booted override --time 9:41 --batteryState charged --batteryLevel 100 …`
- Android (emulator, 1080 × 2400): `--ez demo true`, with `--es tab …` and `--es sheet …`. Status bar: System UI demo mode (`am broadcast -a com.android.systemui.demo …`).

The widgets (`home.png`) need a cached board, because demo mode doesn't write one. The sample week was loaded into a local dev server (`ALLOW_DEV_LOGIN=true`), `GET /api/board` saved as `board.json`, and the apps signed in with `-devToken` against an unreachable `-apiBaseURL` so nothing replaced it. On iOS `board.json` goes in the app group container (`xcrun simctl get_app_container booted dev.bene.Screen-And-Steps group.dev.bene.screen-and-steps`); on Android in `files/` (`adb shell run-as dev.bene.screenandsteps`). Both widgets are set to *Last 7 days*.

`android/welcome.png` is only used for the plates in the feature graphic.
