# kotlin-diet-diary

[![CI](https://github.com/khaledX5/kotlin-diet-diary/actions/workflows/ci.yml/badge.svg)](https://github.com/khaledX5/kotlin-diet-diary/actions/workflows/ci.yml)
![Kotlin 2.4](https://img.shields.io/badge/Kotlin-2.4-7f52ff)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285f4)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3ddc84)
![License: MIT](https://img.shields.io/badge/license-MIT-green)

**"كلت إيه؟" (Kalt Eh, "What did you eat?") is an Android food diary in Arabic and English. It puts your eating plan on a plate, logs the day against it, and makes a report for your coach. There is no server behind it.**

It works for both sides: the person who follows a plan, and the nutrition coach who writes plans, sends them as a link and reads the days that come back.

The app is not on Google Play yet; to try it, [build it from source](#quick-start). More about it on the [app page](https://khaledx5.github.io/kotlin-diet-diary/) and in the [privacy policy](https://khaledx5.github.io/kotlin-diet-diary/privacy/).

<p>
  <img src="store/en/1-today.png" width="200" alt="Today: the day's meals on a plate, with the next meal below">
  <img src="store/en/2-meal.png" width="200" alt="Logging a meal">
  <img src="store/en/4-report.png" width="200" alt="The report of one day">
  <img src="store/ar/1-today.png" width="200" alt="Today in Arabic, right to left">
</p>

> [!NOTE]
> The app is not a medical device. It does not diagnose, treat, cure or prevent any condition, and every calorie number in it is an estimate.

---

## Contents

- [What it does](#what-it-does)
- [Quick start](#quick-start)
- [Architecture](#architecture)
- [The life of one plan link](#the-life-of-one-plan-link)
- [Data model](#data-model)
- [Design decisions and trade-offs](#design-decisions-and-trade-offs)
- [Testing](#testing)
- [Project structure](#project-structure)
- [Release builds](#release-builds)
- [Limitations](#limitations)

---

## What it does

| The need | What the app does |
| --- | --- |
| A plan on paper is hard to follow | The plan becomes data: meals, their parts, the foods to pick from and the amounts. Type it, open a link or a file, or read it from a photo with an outside app and check it before use. |
| "What is left today?" | The day is a plate. Logged meals fill it with food, and the next meal and its time are right below. |
| Real meals are not the planned ones | Every food has its own amount beside the planned one, a comment for each part of a meal, and a place for snacks and things off the plan. |
| More than food | Water, sleep, weight, the belly at three lines, and body measurements. |
| No time to tap | Say the meal. The phone's own speech app writes it down, the foods of the plan are picked, and the user checks them before saving. |
| "Prepare lunch four hours after breakfast" | Reminders ring at a fixed time, after one meal, or between all meals, and stay quiet once a later meal is logged. |
| Showing the week to the coach | A report of a day, a week or chosen days, as a picture, a PDF or text to copy. |
| Seeing where it goes | Charts of weight and estimated calories. |
| A coach with many clients | Clients with subscription dates, a plan editor, ready plans, and results for each version of a client's plan. |
| Changing phones | Optional Google sign-in keeps a copy in a hidden app folder on the user's own Drive. |

No ads and no tracking. A guest's diary stays on the phone until they share something from it.

## Quick start

You need JDK 21, the Android SDK, and a phone or emulator running Android 8.0 or newer.

```bash
git clone https://github.com/khaledX5/kotlin-diet-diary.git
cd kotlin-diet-diary
./gradlew installDebug
```

Open **كلت إيه؟** and continue as a guest. The app starts in Arabic; English is in the settings.

| Command | What it does |
| --- | --- |
| `./gradlew installDebug` | Build and install the debug app on the connected device |
| `./gradlew spotlessCheck lintDebug testDebugUnitTest assembleDebug` | Everything CI runs: format, lint, tests, the build |
| `./gradlew spotlessApply` | Format the code (ktlint) |

**Google sign-in does not work in your own build out of the box.** Google ties it to the package name and the signing key. To use it, create a Google Cloud project with the Drive API on, and an Android OAuth client with your key's SHA-1. Everything else works without it.

## Architecture

One Gradle module with four main packages. The rules sit in `domain`, which imports nothing from Android.

```mermaid
flowchart TB
    subgraph app ["Android"]
        ui["ui<br/>Compose screens, one AppViewModel"]
        reminders["reminders<br/>alarms, notifications, boot receiver"]
    end

    subgraph data ["data"]
        repo["Repository&lt;T&gt;<br/>one StateFlow per value"]
        json[("JsonFile<br/>atomic private JSON files")]
        sync["AccountSync"]
        cloud["Cloud<br/>DriveCloud"]
    end

    domain["domain: no Android imports<br/>plan, diary, report, analysis,<br/>reminders, plan links, backup"]

    ui --> repo
    ui --> sync
    ui --> domain
    reminders --> repo
    reminders --> domain
    repo --> json
    repo -. every change books the next alarm .-> reminders
    sync --> repo
    sync --> cloud
    data --> domain
```

- **State is immutable.** A change is a function from the old `Diary` to a new one, and the screens follow a `StateFlow`.
- **One copy per process.** The screens and the reminder receiver share the same repositories, so an answer from a notification and a tap on the screen cannot work on different data.
- **Wiring is by hand.** A few `by lazy` values in `KaltEhApplication` do the job, so there is no dependency injection framework.

## The life of one plan link

A coach sends a plan without the plan ever being stored on a server:

```mermaid
sequenceDiagram
    autonumber
    participant D as Coach's app
    participant C as Any chat app
    participant P as Static page (GitHub Pages)
    participant F as Client's app

    D->>D: plan → JSON → deflate → Base64 URL
    D->>C: link to the page, with the packed plan after the hash sign
    C->>P: the client taps the link
    Note over P: What follows the hash stays in the browser.<br/>The server of the page never gets it.
    P->>F: the button opens the app with the packed plan
    F->>F: unpack with a size limit, check every part
    F->>F: show what changes, then use or cancel
```

The client's days go back the same careful way, as a file: sleep is removed before it is made, and the coach's app checks it before importing.

## Data model

There is no database. Four private JSON files hold everything but the photos:

| File | Holds |
| --- | --- |
| `diary.json` | The plan and the one before it, every logged day, reminders, settings |
| `practice.json` | The coach's side: clients, their plans, the days they sent. Not written until it is used |
| `account.json` | The signed-in account, and which cloud copy this phone last saw |
| `place.json` | The day and page that were open, so the app opens there again. Never leaves the phone |

A `Plan` has meals; a `Meal` has variants (such as dinner "when hungry"); a `Variant` has slots; and a `Slot` is full once the picked foods add up to the points it needs. "One portion of bread or rice, and two of vegetables" is data, not code.

## Design decisions and trade-offs

### 1. JSON files instead of Room

One person's diary is small, is always needed whole, and also has to travel whole: to Drive, and to a new phone. One serializable `Diary` covers storage, backup and restore with one format.

Writes go through `AtomicFile`, so a phone that dies in the middle of a write keeps the old copy. A file that cannot be read is put aside under another name before a new one is started, never written over.

**Trade-off.** Every change rewrites the whole file. That is fine for one person's diary and would be wrong for shared or very large data.

### 2. A log keeps its own words

A logged food stores its name and amount, not only the id of a food in the plan. When a new plan arrives, old days still say what was really eaten, even if that meal no longer exists.

### 3. The plan is inside the link

Sending a plan usually means a backend, accounts and a database of people's diets. Here the link carries the plan, so there is nothing to host, leak or pay for.

Links come from outside, so they are not trusted. Unpacking stops at 1 MB, so a tiny link cannot grow into something huge; a link that was cut says so; and the plan goes through the same check as any other imported plan.

**Trade-off.** Links are long, a changed plan needs a new link, and a link cannot be taken back once it is sent.

### 4. An import replaces only what was imported

People add their own foods and meals to a plan. A new plan from the coach should not wipe them, and the last import should not pile up under the new one. So each meal and food is marked when it was added by hand, and an import replaces everything else. What stays is shown before the import is used.

### 5. The user's own Drive as the backup

Signing in asks for one permission, `drive.appdata`: a hidden folder that belongs to this app. The app cannot see any other file on the Drive.

`AccountSync` follows two rules:

- **Never write over a copy this phone has not seen.** Each phone remembers the version it last read or wrote. If the copy has moved on, another phone was there.
- **Never replace the phone's data without asking,** unless the phone is new. When both sides differ, the user picks, and nothing is saved until they do.

A copy that was deleted from one phone is not quietly made again by another.

**Trade-off.** Keeping one side loses the other: there is no merge of two diaries. The version is also checked just before the write and not in the same request, so two phones saving in the same instant could still cross.

### 6. Only the next reminder is booked

The app asks Android for one alarm: the nearest moment at which anything should ring. When it rings, or the diary changes, the next one is worked out again from the diary. There is no list of booked alarms to keep in step with logged meals and edited times. A restart, an app update or a clock change books it again too.

### 7. The day ends at five in the morning

A dinner at 1 AM belongs to the evening before it. The diary day therefore turns at 5:00, and logs, reminders and reports all use that one rule.

### 8. Calories say how sure they are

The built-in numbers are rough, for the amounts a plan is written in ("10 tablespoons of rice"), and the user can replace any of them. A food nobody knows is listed as unknown and not counted as zero in silence, and days with unlogged meals are left out of the average. Calories burned are estimated from a body test (the scale's own number, or lean mass) and how active the user is, and are not shown without one.

### 9. Photos are read by an app the user picks

Reading a plan from a photo inside the app would need a paid service, and a server to hide its key. Instead, the app shares the photo together with a ready request to an AI app the user chooses, and checks the answer that is pasted back.

**Trade-off.** It takes more taps, and the photo goes to whichever app the user picked. In return, there is no key to protect and no photo passes through a server of ours.

## Testing

167 unit tests run on every push. They are plain JUnit on the JVM, with no emulator.

| Area | What it proves |
| --- | --- |
| Plans and imports | Links and files come back whole; cut, foreign or newer ones are refused with a reason; what was added by hand survives many imports |
| Account and backup | Restore on a new phone, two phones, lost internet, lost permission, unreadable and deleted copies |
| Reminders | Rings after a meal and between meals, stays quiet when it should |
| Meals said out loud | Numbers, units, "no bread", foods off the plan, in Egyptian Arabic and English |
| Reports and analysis | Chosen days and hours, items off the plan, meals that have left the plan, averages |
| The coach's side | Subscriptions and renewals, older files that never replace newer days, results for each plan version |
| Amounts, body values, settings | Reading and changing amounts, pasted body tests, migrated diaries |

The sync tests use a fake `Cloud` in memory, so cases like "the other phone saved first" are ordinary unit tests.

There are no automated UI tests. Screens are checked by hand on an emulator, in both languages and both themes.

## Project structure

```text
.
├── app/src/main/java/.../kalteh/
│   ├── domain/        Rules and texts, no Android: plan, diary, report, analysis, links, backup
│   ├── data/          JSON files, repositories, Drive, account sync
│   ├── reminders/     Alarms, notifications, the receiver
│   ├── ui/            Compose screens, theme, plate and stickers, report as picture and PDF
│   └── KaltEhApplication.kt
├── app/src/test/      Unit tests
├── design/            The three design directions, and the scripts behind the food drawings
├── docs/              GitHub Pages: app page, privacy policy, the page behind plan links
├── store/             Store texts and pictures, and the signing script
└── .github/workflows/ CI
```

## Release builds

```powershell
.\store\sign.ps1
```

The script builds the `.aab` for Google Play with `-Pstore`, which keeps the debug key away from it, and signs it with an upload key kept outside the repository, making the key on the first run. `keytool` and `jarsigner` ask for the password themselves, so it is never saved.

A plain `./gradlew assembleRelease` signs with the machine's debug key, for installing by hand.

## Limitations

- **Android only.** On any other system, a plan link opens a page that explains this.
- **Photos are not in the backup.** They stay on the phone.
- **Voice needs a speech app on the phone,** usually the one from Google, which works under its own privacy policy.
- **No live connection between the two sides.** Plans and days travel when somebody sends them.
- **A coach who stays a guest has one copy of their clients' data,** on that phone.
- **Calorie estimates cover common Egyptian foods.** For anything else, the user types the number.

## License

[MIT](LICENSE). The Cairo font is under the [SIL Open Font License](app/src/main/assets/licenses/cairo-OFL.txt).
