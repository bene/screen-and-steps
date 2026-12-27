# Releasing on Google Play

What to do, in order, and what to enter in Play Console. The answers describe the app as it is today: if it starts reading, storing or sharing something new, update the [privacy policy](../packages/server/src/lib/pages.ts) and these answers with it.

**Free or paid.** Play Console asks once. A free app can't become a paid one later (that needs a new app with a new package name), but it can add in-app purchases or subscriptions at any time.

## 1. Server

Deploy the server, then set in its environment:

| Variable | Value |
|---|---|
| `PUBLISHER_NAME` | Your name or company, as on the store listing. Shown on `/privacy`. |
| `CONTACT_EMAIL` | An address you read. Privacy questions and deletion requests go there. |
| `REVIEW_SIGN_IN` | `review@screenandsteps.bene.dev:<6 random digits>`. Google's reviewers sign in with it (see *App access*). The address needn't exist, but nobody else may use it. |
| `SMTP_URL`, `MAIL_FROM` | Email sign-in. See the [README](../README.md#sign-in-with-email). |
| `GOOGLE_CLIENT_IDS` | Sign in with Google. See the [README](../README.md#google-setup). |

Make sure `ALLOW_DEV_LOGIN` is not set. Read <https://screenandsteps.bene.dev/privacy> and <https://screenandsteps.bene.dev/delete-account> as a user would, and check that they hold for your hosting too: the pages say deleted data is gone, so database backups must expire, and they say nothing about access logs, so keep none or add them.

## 2. Upload key

Once, on your own computer:

```sh
keytool -genkeypair -v -keystore ~/keys/screen-and-steps-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

In `~/.gradle/gradle.properties` (never in the repository):

```properties
screenandsteps.upload.storeFile=/Users/you/keys/screen-and-steps-upload.jks
screenandsteps.upload.storePassword=…
# Only if they differ from "upload" and the store password:
# screenandsteps.upload.keyAlias=…
# screenandsteps.upload.keyPassword=…
screenandsteps.googleServerClientId=….apps.googleusercontent.com
```

Back up the keystore and its password. With Play App Signing, Google holds the key users' phones check, so a lost upload key can be reset, but that takes days.

Without `googleServerClientId` the app offers only email sign-in.

## 3. Build

For every upload, raise `versionCode` in [build.gradle.kts](../packages/android/app/build.gradle.kts) (Play refuses a number it has seen), and `versionName` when users should see a new version. Then, from `packages/android`:

```sh
./gradlew testDebugUnitTest lintRelease bundleRelease
```

Upload `app/build/outputs/bundle/release/app-release.aab`. The R8 mapping for readable crash reports is inside it.

R8 can break things only release builds show, so try the bundle from the internal testing track on a real phone before promoting it: sign in both ways, connect Health Connect, turn on usage access, add a friend, and tap the period label on a widget.

## 4. Create the app

*Create app*: name `Screen & Steps`, default language English (United States), **App**, **Free**. Accept Play App Signing and upload the bundle to **Internal testing**.

Then copy from the app signing page (search Play Console for *App signing*) the **app signing key certificate**, which is not the upload key's:

- its SHA-256 into `ANDROID_CERT_SHA256` on the server, so invite links open the app, and
- its SHA-1 into an Android OAuth client in Google Cloud, or Google sign-in fails for everyone who installs from Play.

In Google Cloud, also publish the OAuth consent screen (*In production*), with the home page and privacy policy links from this server. In *Testing*, only listed accounts can sign in.

## 5. Store listing

**App name** (30 characters at most)

```
Screen & Steps
```

**Short description** (80 at most)

```
Walk more, scroll less, and race your friends for the crown.
```

**Full description** (4,000 at most)

```
Less screen. More steps. Screen & Steps turns your day into one score and ranks you against your friends.

HOW IT WORKS
• Every 100 steps earn a point, up to 30,000 steps a day.
• Screen time is measured against a par of 4 hours: every 3 minutes under earns a point, every 3 minutes over costs one.
• So an hour less on your phone is worth as much as 2,000 extra steps.

RACE YOUR FRIENDS
• See who leads today and over the last 7 days.
• Score higher than all your friends over 7 days and you wear the crown.
• Open a friend's week to compare steps, screen time and points day by day.
• Add friends with a short code, a link or a QR code.

ON YOUR HOME SCREEN
• The "Your standing" widget shows your points and place.
• The "Leaderboard" widget shows you and your friends, ranked.
• Both can show today or the last 7 days.

YOU DECIDE WHAT COUNTS
• Steps come from Health Connect, which combines your phone, watch and fitness apps.
• Screen time comes from Android's usage access. Count every app, or only the ones you pick.
• Both are optional. A day without screen time counts as par.

YOUR DATA
• Your friends see your daily steps, minutes and points. Which apps you use never leaves your phone.
• No ads, no analytics, no selling of data.
• Delete your account and everything stored with it at any time, right in the app.

Screen & Steps needs an account (Google or email), so your friends can find you. It is made for fun and motivation, not for medical use.
```

If you release without Google sign-in, change "(Google or email)" to "(with your email address)".

**Graphics**, from [screenshots/google-play](screenshots/google-play):

| Field | File |
|---|---|
| App icon | `icon.png` |
| Feature graphic | `feature-graphic.png` |
| Phone screenshots | `01-today.png` … `06-invite.png` |

**Store settings:** category *Health & Fitness*; website `https://screenandsteps.bene.dev`; the contact email is public.

**Release notes** for the first version

```
The first version of Screen & Steps. Walk more, scroll less, and see which of your friends wears the crown.
```

## 6. App content

| Section | Answer |
|---|---|
| Privacy policy | `https://screenandsteps.bene.dev/privacy` |
| Ads | No ads |
| Advertising ID | Not used |
| Target audience | 16–17 and 18+. The privacy policy says 16 and over. |
| News, government, financial features | None |
| Health apps | See below |
| Data safety | See below |

### App access

*All or some functionality is restricted*, with these instructions:

```
Tap "Continue with email", enter the address below, tap to send the code, then enter the 6-digit code below. No email is sent for this address: the code is always the same and works any number of times.

Steps and screen time are optional; "Not now" skips each. To see the leaderboard with another person, add the friend code <CODE> under Friends.
```

Username: the address from `REVIEW_SIGN_IN`. Password: its 6 digits. For `<CODE>`, use the friend code of a second account of yours that has some steps. Reviewers will see its name and numbers, so don't use your real one. Sign in with the review account yourself first, and leave `REVIEW_SIGN_IN` set after the release, because updates are reviewed too.

### Content rating

Category *All other app types*. No violence, sexual content, language, drugs or gambling. If asked whether users can interact or share content: **yes**, people who add each other by code see each other's chosen name, emoji and scores. There is no chat, no media and no location, and anyone can remove a friend or replace their code. No purchases.

### Data safety

- Collects or shares required data types: **Yes**
- Encrypted in transit: **Yes**
- Account creation: *OAuth* (Google) and *Other* (a code sent by email)
- Account deletion URL: `https://screenandsteps.bene.dev/delete-account`

| Data type | Collected | Shared | Required | Purpose |
|---|---|---|---|---|
| Personal info › Name | Yes | No | Required | App functionality, Account management |
| Personal info › Email address | Yes | No | Optional (email sign-in only) | Account management |
| Personal info › User IDs | Yes | No | Required | App functionality, Account management |
| Personal info › Other info (time zone, avatar, friends) | Yes | No | Required | App functionality |
| Health and fitness › Fitness info (daily steps) | Yes | No | Optional | App functionality |
| App activity › Other actions (minutes in apps per day) | Yes | No | Optional | App functionality |

None is processed only ephemerally. *Shared* is **No** because Google doesn't count data passed to service providers (hosting, email), or data a user knowingly shows others: the app says before each permission that friends will see the numbers. *Installed apps* is not collected, because the list of apps stays on the phone.

### Health apps declaration

Feature: *Activity and fitness*. Not a medical device, no research. For the Health Connect permissions:

`READ_STEPS`

```
Screen & Steps is a step and screen time competition between friends. It reads the user's daily step totals for the last 7 days to calculate their score (1 point per 100 steps), show it in the app and widgets, and rank them on a leaderboard with the friends they added. No other health data is read, and none is written.
```

`READ_HEALTH_DATA_IN_BACKGROUND`

```
The home screen widgets and the friends' leaderboard show today's steps. A periodic background job reads the same daily step total so that both stay current while the app is closed. Without it, users would see outdated scores until everyone opened the app.
```

### Usage access

`PACKAGE_USAGE_STATS` is how the app measures screen time, half of the score. If a form or a reviewer asks:

```
The user's score combines steps and screen time. Usage access is the only way to measure the time spent in apps, which is core to the app and described in its listing. The app shows a disclosure and asks for agreement before it opens the system setting. Only the total minutes per day are uploaded. Which apps were used stays on the device.
```

Record a short video for this: *Measure screen time* step → disclosure → **Agree** → the system setting → back in the app. Google may ask for one.

## 7. Test, then release

1. **Internal testing** (up to 100 people you list) is available without the full review. Check the release build there, and the pre-launch report.
2. **Closed testing.** A personal developer account created after 13 November 2023 must run a closed test with at least 12 testers opted in for 14 days in a row before it can [apply for production](https://support.google.com/googleplay/android-developer/answer/14151465). Invite more than 12, since people drop out. Organization accounts and older accounts can skip this.
3. **Production.** Pick the countries and roll out. In the EU, Play Console also asks whether you are a *trader*. Traders' contact details are shown publicly, and the answer can change if the app starts earning money.
4. Once it is live, set `PLAY_STORE_URL=https://play.google.com/store/apps/details?id=dev.bene.screenandsteps` on the server, so the home page and invite pages link to it.

## Sources

Google's rules change, so check these before you submit: [account deletion](https://support.google.com/googleplay/android-developer/answer/13327111), [health apps](https://support.google.com/googleplay/android-developer/answer/14738291), [Health Connect](https://support.google.com/googleplay/android-developer/answer/12991134), [user data and disclosure](https://support.google.com/googleplay/android-developer/answer/10144311), [sign-in details for review](https://support.google.com/googleplay/android-developer/answer/15748846).
