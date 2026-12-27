# Screen & Steps

<img src="store/screenshots/google-play/feature-graphic.png" width="100%" alt="Less screen. More steps. Race your friends every day. Lead them all week to wear the crown.">

Less screen, more steps. An app for iPhone and Android that turns your daily steps and screen time into points, ranks you against your friends, and crowns whoever leads all of theirs. Widgets show where you stand without opening the app.

**iPhone**

<p align="center">
  <img src="store/screenshots/app-store/01-today.png" width="15%" alt="iPhone today: your score, steps and screen time">
  <img src="store/screenshots/app-store/02-leaderboard.png" width="15%" alt="iPhone leaderboard: you and your friends over the last 7 days">
  <img src="store/screenshots/app-store/03-points.png" width="15%" alt="iPhone: How points work">
  <img src="store/screenshots/app-store/04-widgets.png" width="15%" alt="iPhone: Home screen widgets">
  <img src="store/screenshots/app-store/05-friend-week.png" width="15%" alt="iPhone: A friend's week, day by day">
  <img src="store/screenshots/app-store/06-invite.png" width="15%" alt="iPhone: Adding friends with a code">
</p>

**Android**

<p align="center">
  <img src="store/screenshots/google-play/01-today.png" width="15%" alt="Android today: your score, steps and screen time">
  <img src="store/screenshots/google-play/02-leaderboard.png" width="15%" alt="Android leaderboard: you and your friends over the last 7 days">
  <img src="store/screenshots/google-play/03-points.png" width="15%" alt="Android: How points work">
  <img src="store/screenshots/google-play/04-widgets.png" width="15%" alt="Android: Home screen widgets">
  <img src="store/screenshots/google-play/05-friend-week.png" width="15%" alt="Android: A friend's week, day by day">
  <img src="store/screenshots/google-play/06-invite.png" width="15%" alt="Android: Adding friends with a code">
</p>

These are the store screenshots; [store/README.md](store/README.md) explains how to render them again.

```
packages/
  ios/      SwiftUI app, widgets and the Screen Time monitor (Xcode project)
  android/  Jetpack Compose app and Glance widgets (Gradle project)
  server/   Nitro API on Node, with PGlite or PostgreSQL
```

## How scoring works

Each day is scored on its own, in each person's own time zone:

| | Points |
|---|---|
| Steps | **+1 per 100 steps**, counting up to 30,000 (max +300) |
| Screen time | **±1 per 3 minutes** against a par of 4 hours: 1h → +60, 4h → 0, 6h → −40 |
| Untracked screen time | Counts as par (0) |

`day = floor(min(steps, 30000) / 100) + trunc((240 − screenMinutes) / 3)`

So an hour less on your phone is worth the same as 2,000 extra steps. The leaderboard ranks either **today** or **the last 7 days** (a rolling window with today included, so there's no Monday reset). Ties share a rank (1, 2, 2, 4).

**The crown.** You wear the crown when your 7-day score is higher than every one of *your* friends' scores, and you have at least one friend. All your friends see it next to your name. Everyone is measured against their own friends, so two of your friends who don't know each other can both wear one, but never while you're ahead of them. Ties mean no crown.

The formula is defined three times and must stay in sync: [Score.swift](packages/ios/Core/Score.swift) and [Score.kt](packages/android/app/src/main/java/dev/bene/screenandsteps/core/Score.kt) (the apps show points instantly), and [score.ts](packages/server/src/lib/score.ts) (the server decides ranks and crowns). The Android and server tests check the same cases.

## Server

Nitro v3 on Node 22+, managed with Deno (`deno.lock`).

```sh
deno install
ALLOW_DEV_LOGIN=true deno task dev   # http://localhost:3000, PGlite in packages/server/.data
deno task test                       # node --test: scoring, boards, crowns, both databases, Apple, Google and email sign-in
deno task typecheck
deno task lint
deno task build                      # packages/server/.output, self-contained
```

### Database: PGlite or PostgreSQL

| | |
|---|---|
| **PGlite** (default) | Postgres compiled to WebAssembly, running inside the server process. No database to run; data lives in `PGLITE_DIR`. One server instance only. |
| **PostgreSQL** | Set `DATABASE_URL=postgres://…`. Use it to run more than one instance, or if you want managed backups. |

Both use the same SQL and migrations (applied at startup, under an advisory lock). Pick one before launch: the server doesn't move data from one to the other.

### Environment

| Variable | Default | |
|---|---|---|
| `DATABASE_URL` | unset | `postgres://user:pass@host:5432/db` switches to PostgreSQL. Add `?sslmode=require` for TLS. |
| `PGLITE_DIR` | `.data/pglite` (`/data/pglite` in Docker) | Where PGlite keeps its files. |
| `DATABASE_POOL_SIZE` | `10` | PostgreSQL connections. |
| `PORT` | `3000` | |
| `PUBLIC_URL` | `https://screenandsteps.bene.dev` | Used in invite links. |
| `APP_STORE_URL` | unset | Shown on invite pages once the app is live. |
| `PLAY_STORE_URL` | unset | The same for Google Play. |
| `APPLE_BUNDLE_IDS` | `dev.bene.Screen-And-Steps` | Accepted Sign in with Apple audiences, comma-separated. |
| `APPLE_APP_IDS` | `6X285H7J7E.dev.bene.Screen-And-Steps` | Team and bundle ID for universal links (`/.well-known/apple-app-site-association`). |
| `GOOGLE_CLIENT_IDS` | unset | The *Web application* OAuth client ID(s) whose Google ID tokens are accepted, comma-separated. Unset turns Sign in with Google off. |
| `ANDROID_PACKAGE` | `dev.bene.screenandsteps` | For App Links (`/.well-known/assetlinks.json`). |
| `ANDROID_CERT_SHA256` | unset | SHA-256 fingerprints (`AB:CD:…`) of the certificates the Android app is signed with, comma-separated. Unset, invite links open the browser page instead of the app. |
| `SMTP_URL` | unset | Where sign-in codes are emailed from, as a URL: `smtps://user:password@host:465`, or `smtp://…:587` for STARTTLS. URL-encode the password if it has `@`, `:` or `/` in it. Unset turns email sign-in off. |
| `MAIL_FROM` | `Screen & Steps <signin@screenandsteps.bene.dev>` | The sender, on a domain your SMTP provider may send for. |
| `PUBLISHER_NAME` | unset | Who runs the service, named on the privacy policy. |
| `CONTACT_EMAIL` | unset | Where privacy questions and deletion requests go. Unset, the pages point to the contact on the store listing. |
| `REVIEW_SIGN_IN` | unset | A sign-in for app reviewers, who can't receive emailed codes: `address:123456`. That address always signs in with that code, so give it to nobody else. |
| `ALLOW_DEV_LOGIN` | `false` | `true` enables `POST /api/auth/dev` (accounts without Apple, Google or email), and without `SMTP_URL` writes email codes to the log. **Never in production.** |

### API

All routes except auth take `Authorization: Bearer <token>`. Errors are JSON with a human-readable `message`.

| | |
|---|---|
| `POST /api/auth/apple` | `{identityToken, nonce, name?, timezone?}` → `{token, profile, isNew}` |
| `POST /api/auth/google` | `{idToken, nonce, name?, timezone?}` → the same |
| `POST /api/auth/email/start` | `{email}` → `{email}`: emails a 6-digit code |
| `POST /api/auth/email/verify` | `{email, code, name?, timezone?}` → `{token, profile, isNew}` |
| `POST /api/auth/logout` | |
| `GET / PATCH / DELETE /api/me` | Profile (name, emoji avatar, color); delete removes everything |
| `POST /api/me/code` | New friend code |
| `PUT /api/days` | Upload up to 31 days of steps and screen minutes; returns the board |
| `GET /api/board` | You and your friends: today, 7 days, ranks, crowns |
| `GET /api/friends/lookup?code=` | Who a code belongs to |
| `POST /api/friends` | `{code}`: adds each other, instantly |
| `DELETE /api/friends/:id` | |
| `GET /add/:code` | Invite page (opens the app, or the App Store or Google Play) |
| `GET /privacy`, `GET /delete-account` | The privacy policy, and how to delete an account without the app. Both stores need them. |
| `GET /api/health` | For health checks |

### Sign in with email

The apps ask for an address, the server emails a 6-digit code, and typing it in signs in, creating the account the first time. There's no password. Because the address is the account, one account works on both iPhone and Android.

- A code works once, for 10 minutes. Five wrong tries use it up. Only a hash of it is stored.
- Asking again within 30 seconds sends nothing new (the first code still works). Each address can ask 5 times an hour, and each IP address 10 times in 10 minutes.
- The answer is the same whether or not the address has an account.
- Addresses are trimmed and lowercased. Apple, Google and email accounts are separate, even with the same address.

Any SMTP provider works, for example Resend (`smtps://resend:<API key>@smtp.resend.com:465`) or Postmark (`smtp://<server token>:<server token>@smtp.postmarkapp.com:587`). Set up the sending domain with the provider (SPF and DKIM) so codes don't land in spam. The provider must be allowed to send from `MAIL_FROM`.

## Deploying on Dokploy

The [Dockerfile](Dockerfile) installs with Deno, builds with Nitro, and runs the bundle on `node:22-slim` as a non-root user, with a health check on `/api/health`.

**With PGlite** (simplest):
1. Create an **Application** from this repo, build type **Dockerfile**.
2. Under *Advanced → Volumes*, mount a volume at `/data`.
3. Under *Domains*, add `screenandsteps.bene.dev` → port `3000`, HTTPS on.

**With PostgreSQL**, either:
- create a PostgreSQL service in Dokploy and set `DATABASE_URL` on the application to its internal connection URL (no `/data` volume needed), or
- create a **Compose** service from [docker-compose.postgres.yml](docker-compose.postgres.yml), set `POSTGRES_PASSWORD` in its environment, and add the domain to the `server` service, port `3000`.

[docker-compose.yml](docker-compose.yml) is the same thing with PGlite.

Run only one instance with PGlite: it is a single-process database.

Set `SMTP_URL` and `MAIL_FROM` for email sign-in, and the Google settings for Android, in the service's environment. The compose files pass them through.

## iOS app

Open `packages/ios/Screen And Steps.xcodeproj` (Xcode 27, iOS 27). Three targets share code through folders:

| | |
|---|---|
| `Core/` | Score, models, API client, Keychain session, local log. In all targets. |
| `Shared/` | Theme, avatars, formatting, Health reader, charts. In the app and widgets. |
| `Screen And Steps/` | The app: Today, Leaderboard, Friends, onboarding, settings. |
| `ScreenAndStepsWidgets/` | *Your standing* (small, and all three Lock Screen shapes) and *Leaderboard* (medium, large). Each can show today or 7 days. |
| `ScreenTimeMonitor/` | DeviceActivity monitor extension that records today's screen time. |

The design follows fit's "chalk and iron" language: chalk grounds, ink cards, yellow plates for the main action and the crown, green for steps, blue for screen time, red when over par.

The app icon is drawn by a script: `swift Scripts/make-app-icon.swift` (from `packages/ios`).

### Apple setup

In the developer account for team `6X285H7J7E`, the app ID `dev.bene.Screen-And-Steps` needs:

- **Sign in with Apple**
- **HealthKit** (with background delivery)
- **App Groups**: `group.dev.bene.screen-and-steps`, also on `.widgets` and `.monitor`
- **Associated Domains**: `applinks:screenandsteps.bene.dev` (the server serves the association file)
- **Family Controls**, on the app and `.monitor`. Development builds work right away; **App Store and TestFlight distribution need Apple's approval** of the Family Controls (Distribution) entitlement. Request it early.

### How data flows

1. **Steps** come from HealthKit: read when the app opens, on an hourly background delivery, from a background refresh task, and by the widgets when they refresh.
2. **Screen time**: the user picks what counts (all apps, or some) in the Screen Time picker. The monitor extension gets threshold events (every 5 minutes up to 3h, every 10 up to 8h, then every 30) and writes the minutes to the app group. Apple doesn't give apps exact screen time, so it's measured in those steps, and it never goes down within a day.
3. The app, widgets and monitor upload the last days to the server (at most every few minutes), which returns the board. The board is cached in the app group, so widgets show it offline and roll over at midnight.

### Debug launch arguments

Set these in the scheme (*Run → Arguments*) in debug builds:

| | |
|---|---|
| `-demo` | Sample data, no account or server |
| `-tab board` / `friends` | Open on a tab |
| `-onboarding welcome` / `profile` / `health` / `screenTime` / `friends` | Show an onboarding step (with `-demo`) |
| `-sheet settings` / `rules` / `add` / `person` | Open a sheet (with `-demo`) |
| `-sheet email` / `emailCode` | The email sign-in sheet, at either step (with `-demo -onboarding welcome`) |
| `-scrolled` | Open scrolled to the bottom |
| `-apiBaseURL http://localhost:3000` | Use a local server (widgets and monitor follow) |
| `-devToken <token>` | Sign in with a token from `POST /api/auth/dev` |

To try the whole loop locally:

```sh
ALLOW_DEV_LOGIN=true deno task dev
curl -s -XPOST localhost:3000/api/auth/dev -H 'content-type: application/json' -d '{"name":"Me"}'
# → {"token":"…","profile":{"friendCode":"…"}}; make a few more and POST /api/friends with your code
```

Then run the app with `-apiBaseURL http://localhost:3000 -devToken <token>`. The simulator has no Screen Time, and no steps until you add some in the Health app.

To try email sign-in locally, run the app with only `-apiBaseURL`. Without `SMTP_URL`, the dev server prints each code to its log.

## Android app

Open `packages/android` in Android Studio, or build from the command line with its bundled JDK:

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew assembleDebug lintDebug testDebugUnitTest
```

It targets Android 17 (API 37) and runs on Android 10 and later. Compose 1.13 builds against API 37.1, which the build downloads into your SDK the first time.

| | |
|---|---|
| `core/` | Score, models, API client, Keystore-encrypted session, local log, board cache and sync. |
| `data/` | Health Connect steps, screen time from usage stats, the background worker. |
| `ui/` | The app: Today, Leaderboard, Friends, onboarding, settings, sheets. Same layout and colors as the iOS app. |
| `widget/` | Glance widgets: *Your standing* (2×2) and *Leaderboard* (4×2, resizable). Each can show today or 7 days; tap the label to switch. |

Library versions are pinned to what Kotlin 2.2 (the version AGP 9.5 ships) can read; [libs.versions.toml](packages/android/gradle/libs.versions.toml) says which ones and why. Release builds run R8 over the app and its libraries. Anything a library creates from a class name needs a rule in [rules.keep](packages/android/app/src/main/keepRules/rules.keep); so far that's only the widgets' tap action. The launcher icon is drawn by `python3 scripts/launcher-icon.py` (from `packages/android`).

Accounts are per sign-in method: someone who signs in with Apple on an iPhone and with Google on Android gets two accounts. Signing in with email on both gives one account. Friends work across both platforms either way.

### Google setup

In a Google Cloud project, under *APIs & Services → Credentials*:

1. Create an OAuth client of type **Web application**. Its client ID goes in two places:
   - the build, as the Gradle property `screenandsteps.googleServerClientId` (in `packages/android/gradle.properties`, `~/.gradle/gradle.properties`, or `-P…`), and
   - the server, as `GOOGLE_CLIENT_IDS`.
2. Create an OAuth client of type **Android** with package `dev.bene.screenandsteps` and the SHA-1 of each signing certificate: your debug key, your upload key, and (with Play App Signing) the app signing key from Play Console's *App integrity* page. Without it, Google refuses the sign-in.

Without the property, the Google button is hidden, and the app offers only email (and, in debug builds, *Developer sign-in*).

For invite links to open the app directly, set `ANDROID_CERT_SHA256` on the server to the SHA-256 of the same certificates (`keytool -list -v -keystore …`, or Play Console's App integrity page).

### How data flows

1. **Steps** come from Health Connect (built into Android 14 and later; on 10–13 it's an app from Google Play). The app asks to read steps, and to read them in the background so the worker can sync while the app is closed.
2. **Screen time** comes from usage access (`PACKAGE_USAGE_STATS`), which the user turns on in Settings. The app adds up the time apps spent in the foreground, like Digital Wellbeing; the home screen doesn't count. The user can count every app or only the ones they pick. Unlike on iOS, the minutes are exact. Which apps were used stays on the phone; only the day's minutes are uploaded.
3. The app, the widgets and a WorkManager job (every 15 minutes or so, as Android allows) upload the last days and get the board back. The board is cached on the phone, so the widgets work offline and roll over at midnight.

Before each permission, the app shows what it collects, who sees it, and that it goes on in the background, and asks for agreement (`Disclosure` in [Root.kt](packages/android/app/src/main/java/dev/bene/screenandsteps/ui/Root.kt)). Google Play requires that; keep it if you change the flow. Health Connect links to `PrivacyActivity` from its permission screens.

### Releasing

[store/google-play.md](store/google-play.md) has the whole path to Google Play: signing, the listing text, and the answers for Play Console.

### Debug launch extras

In debug builds, pass these to `MainActivity`:

```sh
adb shell am start -S -W -f 0x10008000 -n dev.bene.screenandsteps/.MainActivity --ez demo true --es tab board
```

| | |
|---|---|
| `--ez demo true` | Sample data, no account or server |
| `--es tab board` / `friends` | Open on a tab |
| `--es onboarding welcome` / `profile` / `health` / `screentime` / `friends` | Show an onboarding step (with `demo`) |
| `--es sheet settings` / `rules` / `add` / `apps` / `person` | Open a sheet (with `demo`) |
| `--es sheet email` / `emailCode` | The email sign-in sheet, at either step (with `demo` and `--es onboarding welcome`) |
| `--es apiBaseURL http://localhost:3000` | Use a local server (widgets and the worker follow) |
| `--es devToken <token>` | Sign in with a token from `POST /api/auth/dev` |

`-f 0x10008000` starts a fresh task. The activity is `singleTask`, so without it Android may bring back the old task and its old extras.

To use a server on your computer, either point the app at `http://10.0.2.2:3000` (the emulator's name for your computer), or forward the port and use `localhost`, which also works on a phone over USB:

```sh
adb reverse tcp:3000 tcp:3000
```

Debug builds allow plain HTTP to `10.0.2.2`, `localhost` and `127.0.0.1` only. The emulator has no step data until you add some in Health Connect, but usage access and screen time work.
