# Screen & Steps

Less screen, more steps. An iPhone app that turns your daily steps and screen time into points, ranks you against your friends, and crowns whoever leads all of theirs. Home Screen and Lock Screen widgets show where you stand without opening the app.

```
packages/
  ios/      SwiftUI app, widgets and the Screen Time monitor (Xcode project)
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

The formula is defined twice and must stay in sync: [Score.swift](packages/ios/Core/Score.swift) (the app shows points instantly) and [score.ts](packages/server/src/lib/score.ts) (the server decides ranks and crowns).

## Server

Nitro v3 on Node 22+, managed with Deno (`deno.lock`).

```sh
deno install
ALLOW_DEV_LOGIN=true deno task dev   # http://localhost:3000, PGlite in packages/server/.data
deno task test                       # node --test: scoring, boards, crowns, both databases, Apple sign-in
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
| `APPLE_BUNDLE_IDS` | `dev.bene.Screen-And-Steps` | Accepted Sign in with Apple audiences, comma-separated. |
| `APPLE_APP_IDS` | `6X285H7J7E.dev.bene.Screen-And-Steps` | Team and bundle ID for universal links (`/.well-known/apple-app-site-association`). |
| `ALLOW_DEV_LOGIN` | `false` | `true` enables `POST /api/auth/dev` (accounts without Apple). **Never in production.** |

### API

All routes except auth take `Authorization: Bearer <token>`. Errors are JSON with a human-readable `message`.

| | |
|---|---|
| `POST /api/auth/apple` | `{identityToken, nonce, name?, timezone?}` → `{token, profile, isNew}` |
| `POST /api/auth/logout` | |
| `GET / PATCH / DELETE /api/me` | Profile (name, emoji avatar, color); delete removes everything |
| `POST /api/me/code` | New friend code |
| `PUT /api/days` | Upload up to 31 days of steps and screen minutes; returns the board |
| `GET /api/board` | You and your friends: today, 7 days, ranks, crowns |
| `GET /api/friends/lookup?code=` | Who a code belongs to |
| `POST /api/friends` | `{code}`: adds each other, instantly |
| `DELETE /api/friends/:id` | |
| `GET /add/:code` | Invite page (opens the app, or the App Store) |
| `GET /api/health` | For health checks |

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
