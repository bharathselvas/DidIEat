# Insights upgrade + weekly auto-backup (Design, approved 2026-12-16)

## Context
The user asked for "more useful options" on the Insights page. Today the page already has a year heatmap, skip counts, a streak, spending tiles and a weekly chart, home vs outside, top dishes and places, and snack, sugar and calorie tiles with charts. The gap is **context**: each number stands alone, so you can't tell whether this period was better or worse than usual, or why.

The user picked:
- a Highlights card
- ▲/▼ comparison with the last period
- weekday patterns
- a monthly forecast and budget
- monthly data: both a month browser and a Weekly | Monthly chart switch

They also said "the heatmap is so good, make sure it saves the data for present and future". All data is already kept forever on the phone, but:
- the heatmap shows only the last 53 weeks;
- the database has no upgrade plan (`exportSchema = false`), so a future schema change could crash the app on update.

They also want a **weekly automatic backup of everything**, using approach A: a background WorkManager job writing to a folder they pick.

The spec's guardrails (`docs/superpowers/specs/2026-12-14-did-i-eat-design.md`) still apply:
- no cloud or server;
- logging must stay fast;
- "not logged" is never counted as "skipped".

## Approaches (decided)
- **Insights features:** one sensible way, the page's existing pattern. Each figure is a pure function in `domain/`, unit-tested, computed in `InsightsViewModel.build()` and rendered by `InsightsScreen`.
- **Auto-backup**, where three options were weighed:
  - **A: WorkManager weekly job to a folder the user picks. Chosen.** It runs even when only notification actions write data (`ActionReceiver` logs meals without opening the app).
  - B: backing up when the app opens would miss those notification writes.
  - C: Android's Google cloud backup breaks the "data stays on the phone" rule.

## Design

### 1. Period browser (replaces the `Range` enum)
- `domain/Insights.kt`: `sealed interface Period { Week(start), Month(YearMonth), All }` with `start/end(today, firstData)`, `previous()`, `next()` and `label`.
- `RangeRow` becomes chips **Week | Month | All** plus `◀ December 2026 ▶`. ▶ is disabled at the current period, and ◀ is disabled before the first data.
- Spending and Snacks follow the selected period, as now. The default stays the current month.

### 2. "vs last period" badges
- `comparePeriods(current, previous)` gives a percentage change.
- **Like-for-like for an unfinished period:** Dec 1–16 is compared with Nov 1–16. A finished period is compared in full.
- Badges go on the spending, snack, sugar and kcal tiles (`StatTile` gets an optional `delta`). The Skip tiles "This week" and "This month" get them too.
- No badge for All time, or when the previous period has no data.
- Colour shows good or bad: less spend, sugar or skips is "good". The badge text says "▲ 18% vs last month" (or "last week"). TalkBack reads it as full words.

### 3. Highlights card (top of the page)
- `highlights(...)`: `List<Highlight>` in a new `domain/Highlights.kt`. It picks at most 3 notable facts for the selected period, by priority:
  1. budget status;
  2. skips well above the 4-period average;
  3. spend change of at least 20% and at least ₹100 (my call);
  4. sugar over the weekly limit;
  5. the strongest weekday pattern;
  6. a streak milestone (7, 14, 30 days).
- Each highlight is a plain sentence with a colour tag. The card is hidden if nothing qualifies.

### 4. Weekday patterns (new "Patterns" card)
- Uses the **last 12 weeks**, fixed. Patterns need more data than one week.
- `skipsByWeekday(meals, from, to)`: `Map<MealType, IntArray(7)>`, shown as a 7×3 grid (Mon–Sun × B/L/D) shaded by count. Below it, one line per meal with a clear peak, for example "Breakfast: mostly skipped on Mondays (4 of 12)".
- `spendByWeekday(items, snacks, …)` gives the average spend per weekday, shown as 7 small bars.
- Hidden until there are 14 days of logs. Only skips count, never unlogged days.

### 5. Forecast + monthly budget
- **Settings:** an optional "Monthly food budget" covering outside and snacks together (my call). `budgetPaise` goes in DataStore (`data/Settings.kt`), where 0 means none.
- `forecast(spentSoFar, today, month)` = spent ÷ days elapsed × days in month. It's shown only for the current month from day 3 on.
- **Spending section tile:** "On track for ₹4,800". With a budget, it also gets a progress bar: "₹1,200 left" or "₹300 over".
- For a past month: "Spent ₹4,100 of ₹5,000".

### 6. Weekly | Monthly charts
- One switch above the three charts (spend, sugar, kcal): 8 weekly bars or 12 monthly bars.
- `monthlyBars(...)` sits next to `weeklyBars`. Both share a `PeriodBar` type, and the chart `description`s for TalkBack follow the switch.

### 7. Heatmap: all years viewable
- A year switcher: **Past 12 months** (default, as now), then ◀ 2025 ▶ for each calendar year that has data.
- `heatmapWeeks(end, weeks)` takes an end date, which is Dec 31 for a full year. Tapping a day still opens the day sheet.

### 8. Data safety for future updates
- `Db.kt`: set `exportSchema = true` and the ksp arg `room.schemaLocation = $projectDir/schemas`. Generate and keep `app/schemas/com.dideat.app.data.Db/1.json`.
- A comment requires every future version bump to add a `Migration` and a `MigrationTestHelper` test. Never add `fallbackToDestructiveMigration`.
- No schema change is needed for this work: the budget and backup settings go in DataStore.

### 9. Backup v2 + weekly auto-backup
- **Backup v2:** `BackupData` gains `settings: BackupSettings? = null`, which holds reminders, symbol, sugar limit, budget and auto-backup on/off; the folder URI is excluded because it's phone-specific. Export writes version 2. Import accepts 1 or 2: v1 files leave settings untouched, and v2 files restore settings and then call `Reminders.schedule`.
- **Auto-backup:**
  - **Settings → Backup card:** a "Weekly auto-backup" switch. Turning it on opens the folder picker (`OpenDocumentTree`) and keeps access to that folder (`takePersistableUriPermission`). The folder's address (tree URI) is stored in DataStore.
  - **Settings shows** "Last backup: 12 Dec · folder name". If access to the folder is lost, it says "Couldn't back up — pick the folder again".
  - **The weekly job:** `backup/AutoBackupWorker` (a CoroutineWorker) runs as a unique `PeriodicWorkRequest` (7 days, KEEP). It is scheduled when the switch turns on and cancelled when it turns off.
  - **Each run** writes `did-i-eat-auto-YYYY-MM-DD.json` through `DocumentFile` and keeps the newest 4 `did-i-eat-auto-*` files. Manual exports are never touched.
- The rotation logic (which files to delete) is a pure function, `filesToPrune(names, keep)`, so it can be unit-tested.
- New dependencies in `gradle/libs.versions.toml`: `androidx.work:work-runtime-ktx`, `androidx.documentfile`, and `androidx.work:work-testing` (test only).
- The Settings Backup subtitle changes to say that auto-backup saves to your chosen folder.

### Non-goals
- No cloud sync or account.
- No new logging steps.
- No calorie counting for home meals.
- No per-category budgets.

## Execution
1. Save this design as `docs/superpowers/specs/2026-12-16-insights-upgrade-design.md`.
2. Invoke `superpowers:writing-plans` to turn it into a task-by-task TDD plan in `docs/superpowers/plans/`.
3. Execute in this order:
   1. DB schema export (§8)
   2. the Period model and browser (§1)
   3. comparisons (§2)
   4. monthly bars (§6)
   5. heatmap years (§7)
   6. weekday patterns (§4)
   7. budget and forecast (§5)
   8. highlights (§3), which use everything before it
   9. backup v2 and the worker (§9)

   Each piece starts with a failing unit test in `app/src/test/kotlin/com/dideat/app/`.

## Critical files
- `domain/`, under `app/src/main/kotlin/com/dideat/app/`:
  - `domain/Insights.kt`: Period, monthlyBars
  - `domain/Stats.kt`: heatmapWeeks, skipsByWeekday
  - `domain/Spending.kt`: comparisons, forecast, spendByWeekday
  - `domain/Highlights.kt`: new
- `ui/insights/`:
  - `InsightsViewModel.kt`, `InsightsScreen.kt`
  - `Heatmap.kt`
  - `Charts.kt`
  - `ui/Common.kt`: `StatTile` delta
- Settings and data:
  - `data/Settings.kt`: budget and auto-backup keys
  - `ui/settings/SettingsScreen.kt`: budget field, auto-backup switch and status
  - `data/Backup.kt`, `data/Repository.kt` (`exportJson`/`importJson`)
  - `data/Db.kt`, `app/build.gradle.kts`, `gradle/libs.versions.toml`
- New: `backup/AutoBackupWorker.kt`.
- Existing pieces to reuse:
  - `weeklyBars`, `totals`, `spendSummary`
  - `skipCounts` and `notLoggedCounts`, which keep unlogged ≠ skipped
  - `streak`
  - `StatTile`, `SectionCard`, `SectionTitle`, `BarChart`
  - the sugar palette in `ui/theme/Theme.kt`

## Verification
- **Unit tests:** `./gradlew :app:testDebugUnitTest`. All 28 existing tests plus new ones pass, covering:
  - Period navigation and bounds
  - like-for-like comparison
  - forecast before and after day 3
  - weekday grids, where unlogged ≠ skipped
  - highlight priority and thresholds
  - monthlyBars
  - heatmap year weeks
  - `filesToPrune`
  - BackupData v1 → v2 decoding
- **Instrumented tests on the emulator only**, not the phone, because they uninstall the app. Start the emulator with `~/.local/bin/android-emulator`, then run `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest`. New tests:
  - a backup round trip that includes settings, plus a v1 file importing without touching settings
  - the AutoBackupWorker writing to and pruning a temp folder (via `TestListenableWorkerBuilder`)
  - an Insights UI test for period arrows and the chart switch
- **Visual check on the emulator** with seeded demo data (`SeedDemoData#seed`): screenshots of each new card in light and dark, a past month, a past heatmap year, and the budget bar.
- **Lint:** `./gradlew :app:lintDebug` shows no new issues.
- **Phone install** at the end: `adb -s WGHMSOZXFM55L7MF install -r …/app-debug.apk`, keeping data. The user taps Install on the prompt. No screenshots of the phone.
