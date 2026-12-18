# Did I Eat?

[![Build](https://github.com/bharathselvas/DidIEat/actions/workflows/build.yml/badge.svg)](https://github.com/bharathselvas/DidIEat/actions/workflows/build.yml)

**A simple Android app that answers one question: did you actually eat today?**

Tap once for each meal (at home, outside, or skipped), and the app keeps track for you. Over time it shows you which meals you tend to skip, how much you spend eating out, and how much sugar comes from snacks.

There's no account and no sign-up. Your data stays on your phone.

<p align="center">
  <img src="docs/screenshots/today-light.png" width="200" alt="Today screen">
  <img src="docs/screenshots/insights-light.png" width="200" alt="Insights screen">
  <img src="docs/screenshots/history-light.png" width="200" alt="History screen">
  <img src="docs/screenshots/settings-light.png" width="200" alt="Settings screen">
</p>

---

## Download

**[Download the latest version (APK)](https://github.com/bharathselvas/DidIEat/releases/latest)**

Works on Android 8.0 or newer.

### How to install

1. Open the download link above **on your phone**.
2. Under **Assets**, tap the file ending in `.apk` (for example `DidIEat-v1.0.apk`).
3. Open the downloaded file.
4. If Android says the app is from an unknown source, tap **Settings** and turn on **Allow from this source**, then go back and tap **Install**.
5. Open **Did I Eat?** and allow notifications when asked, so the app can remind you about meals.

That's it.

> **Updating from an older version?** Just install the new APK over the old one. Your data stays.

---

## How to use it

### Every day: log your meals

Open the app. You'll see three cards: **Breakfast**, **Lunch** and **Dinner**. Under each one, tap:

| Button | Means |
|---|---|
| **Home** | You ate at home |
| **Outside** | You ate out. Add what you had and the price (both optional) |
| **Skipped** | You didn't eat this meal |

Tapped the wrong one? Tap the **✕** on the card to clear it.

At the top, it says how many meals you've logged today, for example *"2 of 3 meals logged"*.

### Forgot a day?

- The row of dates under the title shows the last 30 days. Tap any day to fill it in.
- For older dates, tap the **calendar icon** in the top-right corner.

### Snacks

Tap **Add snack**. You can:

- **Scan the barcode** on the packet with your camera, and the app looks up the sugar, calories and other nutrition info, or
- **Search by name**, or
- **Type it in yourself**.

Add how many you bought and the price, and you're done. Snacks you've added before are remembered, so next time it's even faster.

### Reminders

At meal times, the app can send you a notification like *"Did you have dinner?"*. You can answer straight from the notification: **Home**, **Skipped** or **Outside…**, without opening the app.

You only get a reminder if you haven't logged that meal yet. Change the times, or turn them off, in **Settings**.

<p align="center">
  <img src="docs/screenshots/reminder-light.png" width="200" alt="Meal reminder notification">
  <img src="docs/screenshots/widget.png" width="200" alt="Home screen widget">
</p>

### Home screen widget

Long-press your home screen, tap **Widgets**, and add **Did I Eat?**. It shows today's three meals at a glance.

---

## What each tab does

### Today
Log today's meals and snacks, or go back and fill in an earlier day.

### Insights
See how you're doing over a **week, month, year or all time**:

- **Highlights:** the most useful facts for the period, in plain sentences.
- **Meal calendar:** a year at a glance. Darker green means more meals eaten. Tap a day to see what you had.
- **Skipped meals:** how many you skipped, split into breakfast, lunch and dinner, plus your streak of full days.
- **Patterns:** which days of the week you skip meals or spend the most.
- **Spending:** money spent eating out and on snacks, your biggest spend day, and whether you're on track with your budget.
- **Snacks:** sugar and calories from snacks, week by week or month by month.

> Meals you haven't logged are **never** counted as skipped. Only meals you mark as **Skipped** count.

### History
A list of every day you've logged, newest first. Coloured circles show each meal at a glance. Tap a day to change it.

### Settings
- **Reminders:** set a time for each meal, or turn it off.
- **Currency:** ₹, $, €, £, or type your own symbol.
- **Weekly sugar limit:** shown as a line on the sugar chart.
- **Monthly food budget:** Insights tells you how much is left and where the month is heading.
- **Backup:** see below.
- **Saved dishes and places:** remove any you don't want suggested anymore.

---

## Keep your data safe (backup)

Everything is stored only on your phone, so it's worth keeping a backup.

- **Export:** Settings → Backup → **Export** saves a backup file wherever you like (for example Google Drive).
- **Weekly auto-backup:** turn it on and pick a folder. The app saves a copy every week and keeps the last 4.
- **Import:** on a new phone, install the app, then Settings → Backup → **Import** and pick your backup file.

> Importing replaces everything currently in the app with the backup.

---

## Privacy

- No account, no login, no ads, no tracking.
- Your meals, spending and settings never leave your phone unless you export a backup yourself.
- The internet is only used to look up a snack's nutrition info on [Open Food Facts](https://world.openfoodfacts.org/), a free public food database. Only the barcode or the name you searched is sent.
- The camera is only used when you choose to scan a snack's barcode.

---

## Questions

**Is it free?**
Yes.

**Does it work offline?**
Yes. Everything works offline except looking up a new snack online.

**What changed in each version?**
See the [changelog](CHANGELOG.md).

**Is it on the Play Store?**
Not yet. Download the APK from the [Releases page](https://github.com/bharathselvas/DidIEat/releases/latest).

**Is it safe to install an APK?**
Download it only from this project's Releases page. Every release is signed with the same key, so Android will only let a genuine update install over it.

**I found a bug or have an idea.**
Please [open an issue](https://github.com/bharathselvas/DidIEat/issues) and describe what happened.

---

## For developers

Built with Kotlin and Jetpack Compose (Material 3), Room for storage, CameraX + ML Kit for barcode scanning, and Glance for the widget.

```bash
git clone https://github.com/bharathselvas/DidIEat.git
cd DidIEat
./gradlew assembleDebug        # build: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # unit tests
```

Open the folder in Android Studio to run it on a phone or emulator.

### Releasing a new version

1. In `app/build.gradle.kts`, raise `versionCode` by 1 and set the new `versionName` (for example `1.1`). Android won't install an update whose `versionCode` isn't higher.
2. Add the changes to `CHANGELOG.md`.
3. Build the signed APK with `./gradlew assembleRelease`. The signing key is read from `~/.gradle/gradle.properties`, never from the repo.
4. Tag and publish: `git tag v1.1 && git push origin v1.1`, then `gh release create v1.1 DidIEat-v1.1.apk`.

---

## License

[MIT](LICENSE). Free to use, change and share.
