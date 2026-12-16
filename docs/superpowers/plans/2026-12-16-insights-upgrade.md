# Insights Upgrade + Weekly Auto-Backup Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the Insights page context and more ways to look at the data:
- a period browser, plus ▲/▼ badges comparing with the previous period
- weekday patterns
- a forecast and monthly budget
- highlights
- monthly charts and past heatmap years

Then make the user's data safe for the long term: an exported DB schema and a weekly backup of everything, settings included.

**Architecture:** Every new figure is a pure function in `domain/`, unit-tested on the JVM, computed in `InsightsViewModel.build()`, and drawn by `InsightsScreen`. Settings go in DataStore (`data/Settings.kt`), so the Room schema stays at version 1. The auto-backup is a WorkManager `CoroutineWorker` writing JSON through the Storage Access Framework (SAF: Android's folder picker and file access) to a folder the user picks.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), Room 2.8.4 with KSP, DataStore Preferences, kotlinx.serialization, WorkManager, androidx.documentfile, JUnit4.

**Spec:** `docs/superpowers/specs/2026-12-16-insights-upgrade-design.md`

## Global Constraints
- minSdk 26, compileSdk and targetSdk 37, Java 17. Paths below are relative to `app/src/main/kotlin/com/dideat/app/` unless they start with `app/`.
- No cloud, no server, no account. No new steps when logging a meal or snack.
- "Not logged" is never counted as "skipped": skip figures come only from `MealStatus.SKIPPED` rows.
- Money is `Long` paise, shown via `formatMoney(paise, settings.symbol)` (`domain/Money.kt`) and parsed with `parsePaise`.
- Weeks start on Monday (`LocalDate.weekStart()` in `domain/Insights.kt`).
- The sugar limit is **grams per week** (`Settings.sugarLimitG`, 0 means none).
- Colours come from `LocalPalette` (`ui/theme/Theme.kt`). Use `home` for good, `outside` for bad and `onSurfaceVariant` for neutral. Never hard-code hex.
- Every new interactive element is at least 48 dp tall and has a TalkBack description.
- Room: never add `fallbackToDestructiveMigration`. Any future version bump needs a `Migration` and a test.
- The project is **not a git repo**, so each task ends with a test checkpoint instead of a commit.
- Instrumented tests run **only on the emulator** (`ANDROID_SERIAL=emulator-5554`), never on the phone `WGHMSOZXFM55L7MF`: `connectedDebugAndroidTest` uninstalls the app and wipes the user's data.
- Commands: unit tests `./gradlew :app:testDebugUnitTest --tests '<Class>'`. adb is `/home/bharath/Android/Sdk/platform-tools/adb`. Start the emulator with `~/.local/bin/android-emulator`, never headless.

## Review Focus
1. **The first days of a month or week** (for example Dec 1): comparison windows, the forecast and highlights must not divide by zero or compare a 1-day period with a 30-day one. Tests: Task 3 `comparisonWindow_firstDayOfMonth`, Task 7 `forecast_nullBeforeDay3`.
2. **A short previous month** (Mar 31 compared with February): the like-for-like window is clamped to the end of February. Test: Task 3 `comparisonWindow_clampsToShorterMonth`.
3. **A brand-new user with no data, or a period before the first log**: no badges, no Patterns card, no Highlights card, and ◀ is disabled. Tests: Task 2 `canGoBack_falseAtFirstData`, Task 3 `noComparisonBeforeFirstData`, Task 8 `highlights_emptyForNoData`.
4. **Restoring a v1 backup file after the upgrade**: the import must still work and leave the current settings untouched. Tests: Task 9 `decodesV1WithoutSettings` and the instrumented `v1ImportKeepsSettings`.
5. **The backup folder's permission revoked or the folder deleted**: the worker must not crash, must record the failure, and Settings must ask the user to pick the folder again. Test: Task 10 `runOnce_missingFolder_recordsFailure`.

---

### Task 1: Export the Room schema (data safety for future updates)

**Files:**
- Modify: `data/Db.kt`, `app/build.gradle.kts`
- Create (generated): `app/schemas/com.dideat.app.data.Db/1.json`

**Interfaces:** Produces nothing new. The schema JSON becomes the baseline for future `MigrationTestHelper` tests.

- [ ] **Step 1:** In `Db.kt`, set `exportSchema = true`. Above `@Database`, add the comment: `// Bumping version? Add a Migration plus a MigrationTestHelper test against app/schemas. Never use fallbackToDestructiveMigration: it deletes the user's history.`
- [ ] **Step 2:** In `app/build.gradle.kts`, add `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`.
- [ ] **Step 3:** Run `./gradlew :app:compileDebugKotlin`. Expected: BUILD SUCCESSFUL, and `app/schemas/com.dideat.app.data.Db/1.json` exists with `"version": 1` and all 6 entities.

### Task 2: Period model + period browser

**Files:**
- Modify: `domain/Insights.kt` (replace `enum class Range`), `ui/insights/InsightsViewModel.kt`, `ui/insights/InsightsScreen.kt` (`RangeRow` becomes `PeriodRow`)
- Test: `app/src/test/kotlin/com/dideat/app/PeriodTest.kt` (new), and remove the two `Range.*.start` assertions in `UiMathTest.kt`

**Interfaces:** Produces:
```kotlin
sealed interface Period {
  data class Week(val start: LocalDate) : Period      // always a Monday
  data class Month(val month: YearMonth) : Period
  data object All : Period
}
enum class PeriodKind { WEEK, MONTH, ALL }
fun currentPeriod(kind: PeriodKind, today: LocalDate): Period
fun Period.bounds(today: LocalDate, firstData: LocalDate?): ClosedRange<LocalDate>  // end clamped to today; All starts at firstData ?: today
fun Period.previous(): Period?            // All -> null
fun Period.next(): Period?                // All -> null
fun Period.canGoBack(firstData: LocalDate?): Boolean     // previous() exists and ends on/after firstData
fun Period.canGoForward(today: LocalDate): Boolean       // next() exists and starts on/before today
fun Period.label(): String   // Week: "7 Dec – 13 Dec" ("29 Dec – 4 Jan" across years); Month: "December 2026"; All: "All time"
val Period.noun: String      // "week" | "month" | "" (used in "vs previous month")
```
`InsightsState.range: Range` becomes `period: Period`. The `InsightsViewModel` API becomes `setKind(k: PeriodKind)`, `previous()` and `next()`. `InsightsState` gains `firstData: LocalDate?`.

- [ ] **Step 1: Write the failing tests** in `PeriodTest` (today = 2026-12-16, a Wednesday):
  - `currentWeek_startsMonday`: `currentPeriod(WEEK, today) == Week(2026-12-14)`
  - `monthBounds_clampToToday`: `Month(2026-12).bounds(today, null) == 2026-12-01..2026-12-16`
  - `pastMonthBounds_full`: `Month(2026-11).bounds(today, null) == 2026-11-01..2026-11-30`
  - `navigation`: `Month(2026-12).previous() == Month(2026-11)`; `Week(2026-12-14).next() == Week(2026-12-21)`; `All.previous() == null`
  - `canGoForward_falseAtCurrent`: `!Month(2026-12).canGoForward(today)`, `Month(2026-11).canGoForward(today)`
  - `canGoBack_falseAtFirstData`: `!Month(2026-11).canGoBack(firstData = 2026-11-05)`, `Month(2026-12).canGoBack(2026-11-05)`, `!Month(2026-12).canGoBack(null)`
  - `labels`: `"December 2026"`, `"14 Dec – 20 Dec"`, `"29 Dec – 4 Jan"` for `Week(2025-12-29)`, `"All time"`
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests 'com.dideat.app.PeriodTest'`. Expected: compile FAIL, because `Period` is undefined.
- [ ] **Step 3:** Implement the interfaces above in `domain/Insights.kt` and delete `Range`. In the ViewModel, replace the `range` flow with `MutableStateFlow<Period>(currentPeriod(MONTH, LocalDate.now()))`, and make `from..to` come from `period.bounds(today, first)`. The skip tiles keep using the fixed current week and month.
- [ ] **Step 4:** Build `PeriodRow`: a 3-way `SingleChoiceSegmentedButtonRow` (Week | Month | All) and, under it, a row with `IconButton ◀`, the centred `period.label()`, and `IconButton ▶`. ◀ and ▶ are hidden for All and disabled per `canGoBack`/`canGoForward`. Their content descriptions are "Previous month" and "Next month" (with "week" for weeks). The Spending and Snacks `SectionTitle` subtitles show `period.label()`.
- [ ] **Step 5:** Run `./gradlew :app:testDebugUnitTest`. Expected: PeriodTest and all existing tests PASS.

### Task 3: "vs previous period" badges

**Files:**
- Modify: `domain/Insights.kt`, `ui/Common.kt` (`StatTile`), `ui/insights/InsightsViewModel.kt`, `ui/insights/InsightsScreen.kt`
- Test: `app/src/test/kotlin/com/dideat/app/PeriodTest.kt`

**Interfaces:**
- Consumes `Period` from Task 2.
- Produces:
```kotlin
/** The previous period's matching days: like-for-like while [this] is unfinished, the whole previous period once it's over. */
fun Period.comparisonWindow(today: LocalDate, firstData: LocalDate?): ClosedRange<LocalDate>?  // null for All, no data, or window ending before firstData
fun percentChange(current: Double, previous: Double): Int?   // rounded; null when previous == 0.0
data class Delta(val percent: Int, val against: String, val goodWhenDown: Boolean = true)  // against = "previous month"
```
- `StatTile(..., delta: Delta? = null)`.
- `InsightsState` gains `spendDelta`, `snackDelta`, `sugarDelta`, `kcalDelta`, `skipWeekDelta`, `skipMonthDelta`, all `Delta?`.

- [ ] **Step 1: Write the failing tests:**
  - `comparisonWindow_unfinishedMonth`: `Month(2026-12)` with today 2026-12-16 gives `2026-11-01..2026-11-16`
  - `comparisonWindow_finishedMonth`: `Month(2026-11)` gives `2026-10-01..2026-10-31`
  - `comparisonWindow_clampsToShorterMonth`: `Month(2027-03)` with today 2027-03-31 gives `2027-02-01..2027-02-28`
  - `comparisonWindow_firstDayOfMonth`: today 2026-12-01 gives `2026-11-01..2026-11-01`
  - `comparisonWindow_week`: `Week(2026-12-14)` with today Wed 16th gives `2026-12-07..2026-12-09`
  - `noComparisonBeforeFirstData`: firstData 2026-12-03 gives `null`. `All` gives `null`.
  - `percentChange`: `(118.0, 100.0) == 18`, `(50.0, 100.0) == -50`, `(5.0, 0.0) == null`
- [ ] **Step 2:** Run `--tests 'com.dideat.app.PeriodTest'`. Expected: FAIL (unresolved).
- [ ] **Step 3:** Implement. In `build()`, compute `spendSummary` and `totals` over the comparison window and fill in the deltas. Spend uses `outsidePaise + snackPaise` for "Eating out" and `snackPaise` for "Snacks". The skip deltas use `skipCounts` over the current week and month against `Week/Month.comparisonWindow`.
- [ ] **Step 4:** In `StatTile`, render the delta as a `labelMedium` line under the value:
  - text: `"▲ 18% vs previous month"`, `"▼ 50% vs previous month"`, or `"Same as previous month"` when the percent is 0
  - colour: `palette.outside` when the value worsened (`percent > 0 == goodWhenDown`), `palette.home` when it improved, `onSurfaceVariant` when it's 0
  - `Modifier.semantics { contentDescription = "up 18 percent vs previous month" }`
- [ ] **Step 5:** Run `./gradlew :app:testDebugUnitTest`. Expected: all PASS.

### Task 4: Weekly | Monthly charts

**Files:**
- Modify: `domain/Insights.kt`, `ui/insights/InsightsViewModel.kt`, `ui/insights/InsightsScreen.kt`
- Test: `app/src/test/kotlin/com/dideat/app/NutritionSpendingTest.kt`

**Interfaces:** Produces:
- Rename `WeekBar` to `PeriodBar(start: LocalDate, outsidePaise, snackPaise, sugarG, kcal)`. `weeklyBars` returns `List<PeriodBar>`.
- `fun monthlyBars(items, snacks, today: LocalDate, months: Int, zone: ZoneId = ZoneId.systemDefault()): List<PeriodBar>`: oldest first, the last bar is today's month, and `start` is the 1st.
- `enum class ChartScale { WEEKLY, MONTHLY }`.
- `InsightsState` gains `monthBars: List<PeriodBar>` (12 months).

- [ ] **Step 1: Write the failing test** `monthlyBars_groupsByCalendarMonth`: one outside item on 2026-11-30 (₹100), one on 2026-12-01 (₹50), and a snack bought 2026-10-15. With `months = 3` and today 2026-12-16:
  - starts are `[2026-10-01, 2026-11-01, 2026-12-01]`
  - `outsidePaise` is `[0, 10000, 5000]`
  - `snackPaise[0] > 0`
- [ ] **Step 2:** Run it. Expected: FAIL.
- [ ] **Step 3:** Implement `monthlyBars`, grouped with `YearMonth.from(date)`.
- [ ] **Step 4:** UI: put one `SingleChoiceSegmentedButtonRow` (Weekly | Monthly) above "Weekly spend" and keep its state with `rememberSaveable`. It swaps the bars for all three charts, and:
  - chart titles become "Spend per month" (and so on), with the label format `"MMM"`
  - chart `description`s say "last 12 months"
  - the sugar chart's `limit` is `null` in monthly mode, because the limit is weekly
- [ ] **Step 5:** Run `./gradlew :app:testDebugUnitTest`. Expected: all PASS.

### Task 5: Heatmap — every year viewable

**Files:**
- Modify: `domain/Stats.kt`, `ui/insights/Heatmap.kt`, `ui/insights/InsightsScreen.kt` (`MealsSection`)
- Test: `app/src/test/kotlin/com/dideat/app/StatsTest.kt`

**Interfaces:** Produces:
- `fun heatmapYear(year: Int, today: LocalDate): List<List<LocalDate?>>`: Monday-first columns from `weekStart(Jan 1)` through the week of Dec 31. Days outside `year`, or after `today`, are `null`.
- `fun heatmapYears(firstData: LocalDate?, today: LocalDate): List<Int>`: newest first, from `today.year` down to `firstData.year`. With no data it's `[today.year]`.
- `Heatmap(...)` takes `weeks: List<List<LocalDate?>>` instead of computing `heatmapWeeks(today, 53)`.

- [ ] **Step 1: Write the failing tests:**
  - `heatmapYear_2026`: the first column's first non-null date is `2026-01-01` (a Thursday, so Mon–Wed are null). The last non-null date is `2026-12-16` when today is 2026-12-16.
  - `heatmapYear_pastYearIsFull`: for `heatmapYear(2025, today)`, the last non-null date is `2025-12-31`.
  - `heatmapYears_range`: `heatmapYears(2024-06-01, 2026-12-16) == [2026, 2025, 2024]`, and `heatmapYears(null, …) == [2026]`.
- [ ] **Step 2:** Run `--tests 'com.dideat.app.StatsTest'`. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** In `MealsSection`, add the view state `var year by rememberSaveable { mutableStateOf<Int?>(null) }`, where `null` means "Past 12 months" and the weeks come from `heatmapWeeks(today, 53)`. The row is ◀ label ▶ (48 dp), stepping through `[null] + heatmapYears(...)`. The subtitle says "The past year. Tap a day for details." or "2025. Tap a day for details.", and the heatmap scrolls to its start when the year changes.
- [ ] **Step 5:** Run `./gradlew :app:testDebugUnitTest`. Expected: all PASS.

### Task 6: Weekday patterns card

**Files:**
- Create: `domain/Patterns.kt`
- Modify: `ui/insights/InsightsViewModel.kt`, `ui/insights/InsightsScreen.kt` (new `PatternsSection` after `SkipSection`)
- Test: `app/src/test/kotlin/com/dideat/app/PatternsTest.kt` (new)

**Interfaces:** Produces:
```kotlin
fun patternWindow(today: LocalDate, firstLog: LocalDate?): ClosedRange<LocalDate>?  // last 12 weeks (today-83..today) clamped to firstLog; null if < 14 days of logs
fun skipsByWeekday(meals: List<Meal>, from: LocalDate, to: LocalDate): Map<MealType, IntArray>  // index 0 = Monday; SKIPPED only
fun weekdayOccurrences(from: LocalDate, to: LocalDate): IntArray                     // how many Mondays… in range
fun peakWeekday(counts: IntArray): Int?   // index of a clear peak: max >= 2 and strictly greater than every other day
fun spendByWeekday(items: List<OutsideItem>, snacks: List<SnackRow>, from: LocalDate, to: LocalDate, zone: ZoneId = ZoneId.systemDefault()): LongArray  // average paise per occurrence of each weekday
```
`InsightsState` gains `patterns: Patterns?`, where `data class Patterns(val skips: Map<MealType, IntArray>, val occurrences: IntArray, val spend: LongArray)`.

- [ ] **Step 1: Write the failing tests:**
  - `skipsByWeekday_countsOnlySkipped`: a SKIPPED breakfast on Mon 2026-12-07 and Mon 12-14, plus a HOME breakfast on Tue 12-08, gives `skips[BREAKFAST]` of `[2,0,0,0,0,0,0]`.
  - `skipsByWeekday_unloggedNotCounted`: no meals at all gives all zeros.
  - `peakWeekday`: `[3,1,0,0,0,0,0]` gives `0`, `[2,2,0,…]` gives `null`, and `[1,0,…]` gives `null`.
  - `weekdayOccurrences`: 2026-12-01..2026-12-14 gives `[2,2,2,2,2,2,2]`.
  - `spendByWeekday_average`: ₹100 outside on each of two Mondays over 2026-12-01..2026-12-14 gives `spend[0] == 10000`.
  - `patternWindow`: firstLog 10 days ago gives `null`. Firstlog 200 days ago gives `(today-83)..today`.
- [ ] **Step 2:** Run `--tests 'com.dideat.app.PatternsTest'`. Expected: FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Build `PatternsSection`, shown only when `patterns != null`. Content, in order:
  - `SectionTitle("Patterns", subtitle = "Last 12 weeks")`
  - a 7×3 grid: columns M T W T F S S, rows B, L, D, as 32 dp rounded cells tinted `palette.skipped` with alpha scaled by count ÷ max, and the count inside
  - one line per meal that has a `peakWeekday`: `"Breakfast: mostly skipped on Mondays (4 of 12)"` (the plural weekday name, count, occurrences)
  - a "Spend by weekday" `BarChart` of 7 bars in `palette.outside`
  - the grid's TalkBack description lists every non-zero cell
- [ ] **Step 5:** Run `./gradlew :app:testDebugUnitTest`. Expected: all PASS.

### Task 7: Monthly budget + forecast

**Files:**
- Modify: `data/Settings.kt`, `ui/settings/SettingsScreen.kt`, `domain/Spending.kt`, `ui/insights/InsightsViewModel.kt`, `ui/insights/InsightsScreen.kt`
- Test: `app/src/test/kotlin/com/dideat/app/NutritionSpendingTest.kt`

**Interfaces:** Produces:
- `Settings.budgetPaise: Long = 0` (key `longPreferencesKey("budget_paise")`) and `SettingsStore.setBudget(paise: Long)`.
- `fun forecast(spentPaise: Long, today: LocalDate): Long?`: `spent / today.dayOfMonth * today.lengthOfMonth()`, rounded. It's `null` when `today.dayOfMonth < 3`.
- `data class Budget(val limitPaise: Long, val spentPaise: Long, val forecastPaise: Long?)`, with `leftPaise = limit - spent` and `fraction = spent / limit`.
- `InsightsState` gains `budget: Budget?`: non-null only when the period is a `Month` and either a budget is set or it's the current month with a forecast.

- [ ] **Step 1: Write the failing tests:**
  - `forecast_nullBeforeDay3`: `forecast(5000, 2026-12-02) == null`.
  - `forecast_scalesToMonth`: `forecast(160000, 2026-12-16) == 310000`, because ₹1,600 in 16 days of a 31-day month projects to ₹3,100.
- [ ] **Step 2:** Run it. Expected: FAIL.
- [ ] **Step 3:** Implement the domain function and the Settings key.
- [ ] **Step 4:** In Settings, add a "Monthly food budget" money field next to the sugar limit field, following its existing pattern (`SettingsScreen.kt:224`). Parse it with `parsePaise`. Blank means 0, and the hint says "Optional — outside meals and snacks together".
- [ ] **Step 5:** In the Spending section, when `budget != null`, show a `BudgetCard` under the two stat tiles:
  - current month: `"On track for ₹3,100"` when the forecast is non-null
  - with a limit: a `LinearProgressIndicator` (coloured `home`, turning `outside` past 100%) and `"₹1,200 left"` or `"₹300 over"`
  - past month: `"Spent ₹4,100 of ₹5,000"`
- [ ] **Step 6:** Run `./gradlew :app:testDebugUnitTest`. Expected: all PASS.

### Task 8: Highlights card

**Files:**
- Create: `domain/Highlights.kt`
- Modify: `ui/insights/InsightsViewModel.kt`, `ui/insights/InsightsScreen.kt` (first item after the title)
- Test: `app/src/test/kotlin/com/dideat/app/HighlightsTest.kt` (new)

**Interfaces:**
- Consumes `Budget` (Task 7), `Delta`/`comparisonWindow` (Task 3), `Patterns`/`peakWeekday` (Task 6), and `streak` (`domain/Stats.kt`).
- Produces:
```kotlin
enum class Tone { GOOD, WARN, INFO }
data class Highlight(val text: String, val tone: Tone)
data class HighlightInput(
  val noun: String,                 // "week" | "month" | "" (All)
  val budget: Budget?,
  val skipsNow: Int, val skipsUsual: Double?,      // usual = mean of the previous 4 periods' skips; null if none
  val spendNow: Long, val spendPrev: Long?,        // like-for-like window; null when no comparison
  val sugarWeeksOver: Int, val sugarWeeks: Int,    // weeks in the period over Settings.sugarLimitG; 0/0 when no limit
  val pattern: Pair<MealType, Int>?,               // strongest peak: meal and weekday index
  val streak: Int,
  val money: (Long) -> String,
)
fun highlights(input: HighlightInput): List<Highlight>   // at most 3, in the priority order below
```
The rules, in priority order, with their exact copy:
1. **Budget**, with a limit set:
   - `spent > limit`: WARN `"₹300 over your ₹5,000 budget."`
   - else `forecast > limit`: WARN `"On track for ₹5,400, ₹400 over budget."`
   - else, if the forecast is non-null: GOOD `"On track to stay ₹1,200 under budget."`
2. **Skips**: `skipsNow >= 3 && (skipsUsual == null || skipsNow >= 2 * skipsUsual)` gives WARN `"Skipped 4 meals this month, usually about 1."` Use "this {noun}", or "so far" when the noun is empty. The "usually" clause is dropped when `skipsUsual` is null.
3. **Spend**: when `spendPrev` is non-null, `pct = percentChange`, `|pct| >= 20`, and `|spendNow - spendPrev| >= 10000`:
   - WARN `"Spent 35% more than the same days last month."`
   - or GOOD `"Spent 35% less than the same days last month."`
4. **Sugar**: `sugarWeeksOver > 0` gives WARN `"Sugar was over your weekly limit in 2 of 4 weeks."`
5. **Pattern**: INFO `"Breakfast is most often skipped on Mondays."`
6. **Streak**: `streak >= 7` gives GOOD `"7 days in a row with all three meals."`

- [ ] **Step 1: Write the failing tests:**
  - `highlights_emptyForNoData`: all zeros and nulls give `emptyList()`.
  - `highlights_capsAtThreeInPriorityOrder`: input triggering all 6 rules gives 3 items: budget, skips, spend.
  - `budget_overAndOnTrack`: one input per branch, with the exact strings above.
  - `spend_belowThresholdIgnored`: +25% but only a ₹50 difference gives no spend highlight.
  - `skips_needDoubleUsual`: now 3 with usual 2.0 gives none. Now 4 with usual 2.0 gives `"Skipped 4 meals this month, usually about 2."`
- [ ] **Step 2:** Run `--tests 'com.dideat.app.HighlightsTest'`. Expected: FAIL.
- [ ] **Step 3:** Implement. In `build()`:
  - Compute `skipsUsual` from `skipCounts` over the 4 previous periods' full bounds, averaged over those that start on or after `firstData`.
  - Compute `sugarWeeksOver` from `weeklyBars` restricted to the period, counting weeks where `sugarG > limit`.
- [ ] **Step 4:** Build `HighlightsCard`: a `SectionCard` with a row per highlight, each with a 10 dp tone dot (GOOD `home`, WARN `outside`, INFO `dinner`) and `bodyLarge` text. It's hidden when the list is empty.
- [ ] **Step 5:** Run `./gradlew :app:testDebugUnitTest`. Expected: all PASS.

### Task 9: Backup v2 — settings included

**Files:**
- Modify: `data/Backup.kt`, `data/Repository.kt` (`exportJson`/`importJson`), `data/Settings.kt`, `ui/settings/SettingsScreen.kt` (the VM's `export`/`import`)
- Test: `app/src/test/kotlin/com/dideat/app/BackupFormatTest.kt` (new), `app/src/androidTest/kotlin/com/dideat/app/BackupTest.kt`

**Interfaces:** Produces:
```kotlin
@Serializable data class BackupReminder(val enabled: Boolean, val minuteOfDay: Int)
@Serializable data class BackupSettings(val reminders: Map<MealType, BackupReminder>, val symbol: String, val sugarLimitG: Int, val budgetPaise: Long)
// BackupData: add `val settings: BackupSettings? = null` — the only defaulted field, so v1 files still decode.
fun Settings.toBackup(): BackupSettings                       // data/Settings.kt
suspend fun SettingsStore.restore(b: BackupSettings)          // writes every key in one edit {}
suspend fun Repository.exportJson(settings: BackupSettings?): String   // writes version = 2
suspend fun Repository.importJson(json: String): BackupSettings?       // accepts version 1 or 2; returns settings to apply
```
**Plan call:** auto-backup on/off and the folder are **not** in the backup. They depend on a folder permission granted on this phone, which can't be carried to another device.

- [ ] **Step 1: Write the failing tests:**
  - JVM `BackupFormatTest.decodesV1WithoutSettings`: the v1 JSON string `{"version":1,"logs":[],"items":[],"foods":[],"places":[],"products":[],"snacks":[]}` decodes with `settings == null`.
  - JVM `BackupFormatTest.v2RoundTrip`: encoding then decoding a `BackupData` with settings (symbol `"$"`, budget `500000`) is equal.
  - Instrumented `BackupTest.exportIncludesSettings`: `repo.importJson(repo.exportJson(s))` returns `s`.
  - Instrumented `BackupTest.v1ImportKeepsSettings`: importing the v1 string returns `null`.
  - Existing callers updated: `exportJson(null)`.
- [ ] **Step 2:** Run `--tests 'com.dideat.app.BackupFormatTest'`. Expected: FAIL.
- [ ] **Step 3:** Implement. In the Settings VM:
  - export passes `settings.first().toBackup()`
  - import applies the returned settings with `settingsStore.restore(it)`, then calls `Reminders.schedule(app)`
  - the success snackbar says "Backup restored, settings included." or "Backup restored." for a v1 file
- [ ] **Step 4:** Run `./gradlew :app:testDebugUnitTest`. Expected: all PASS. The instrumented tests run in Task 11.

### Task 10: Weekly auto-backup

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `data/Settings.kt`, `ui/settings/SettingsScreen.kt`
- Create: `backup/AutoBackup.kt`, `backup/AutoBackupWorker.kt`
- Test: `app/src/test/kotlin/com/dideat/app/AutoBackupTest.kt` (new)

**Interfaces:**
- Consumes `exportJson(settings)` and `toBackup()` from Task 9.
- Produces:
```kotlin
// data/Settings.kt
data class AutoBackupState(val enabled: Boolean = false, val folder: String? = null, val lastAt: Long = 0, val failed: Boolean = false)
// Settings gains `val autoBackup: AutoBackupState`; keys "auto_backup", "auto_backup_folder", "auto_backup_last", "auto_backup_failed"
suspend fun SettingsStore.setAutoBackup(enabled: Boolean, folder: String?)
suspend fun SettingsStore.recordAutoBackup(ok: Boolean, at: Long)

// backup/AutoBackup.kt
interface BackupDir { fun names(): List<String>; fun write(name: String, text: String); fun delete(name: String) }
class DocumentBackupDir(context: Context, tree: Uri) : BackupDir   // via DocumentFile.fromTreeUri; throws if !exists()/!canWrite()
class FileBackupDir(dir: java.io.File) : BackupDir                 // for tests
fun autoName(date: LocalDate): String          // "did-i-eat-auto-2026-12-16.json"
fun filesToPrune(names: List<String>, keep: Int = 4): List<String>  // only ^did-i-eat-auto-\d{4}-\d{2}-\d{2}\.json$, oldest beyond `keep`
fun writeRotated(dir: BackupDir, json: String, today: LocalDate, keep: Int = 4)  // overwrites today's file if present, then prunes
object AutoBackup {
  const val WORK = "auto-backup"
  fun schedule(context: Context)   // enqueueUniquePeriodicWork(WORK, KEEP, 7 days) + a one-time run now
  fun cancel(context: Context)
  suspend fun runOnce(context: Context, dirFor: (String) -> BackupDir = { DocumentBackupDir(context, it.toUri()) }): Boolean  // records success/failure in settings
}
class AutoBackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params)  // runOnce → success, else Result.failure()
```

- [ ] **Step 1:** Add the dependencies:
  - `androidx.work:work-runtime-ktx` and `androidx.documentfile:documentfile` as `implementation`
  - `androidx.work:work-testing` as `androidTestImplementation`

  Use the latest stable versions listed in `https://dl.google.com/android/maven2/androidx/work/work-runtime-ktx/maven-metadata.xml` (and the equivalent for documentfile). Then run `./gradlew :app:compileDebugKotlin`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 2: Write the failing tests** in `AutoBackupTest`, using `FileBackupDir` on a `TemporaryFolder`:
  - `filesToPrune_keepsNewestFourAutoOnly`: 6 auto files plus `did-i-eat-2026-12-01.json` (a manual export) prunes exactly the 2 oldest auto files.
  - `writeRotated_sameDayOverwrites`: 2 writes on the same day give 1 file holding the second text.
  - `writeRotated_prunes`: 5 days of writes leave 4 files.
  - `runOnce_missingFolder_recordsFailure`: `dirFor` throws `IllegalStateException`, so `runOnce` returns `false` and doesn't crash.

  Test `runOnce` through a small seam: extract `suspend fun backupNow(json: suspend () -> String, folder: String?, dirFor: (String) -> BackupDir, today: LocalDate): Boolean` as a pure function, called by `runOnce`.
- [ ] **Step 3:** Run `--tests 'com.dideat.app.AutoBackupTest'`. Expected: FAIL.
- [ ] **Step 4:** Implement. `runOnce` builds the JSON with `app.repository.exportJson(app.settings.flow.first().toBackup())`. It catches every exception, records `failed = true`, and returns false.
- [ ] **Step 5:** In the Settings "Backup" card, add a "Weekly auto-backup" `Switch` row (48 dp):
  - **Turning it on** launches `rememberLauncherForActivityResult(OpenDocumentTree())`. When a folder is picked, call `contentResolver.takePersistableUriPermission(uri, READ or WRITE)`, then `setAutoBackup(true, uri.toString())`, then `AutoBackup.schedule`. If the user cancels, the switch stays off.
  - **Turning it off** calls `AutoBackup.cancel`, `releasePersistableUriPermission`, and `setAutoBackup(false, null)`.
  - **Status line:**
    - `"Last backup: 16 Dec · Downloads"` (the folder name comes from `DocumentFile.fromTreeUri(...).name`)
    - `"Waiting for the first backup"` before any run
    - when `failed`, in `outside`: `"Couldn't back up — pick the folder again"` with a "Pick folder" `TextButton` that relaunches the picker
  - **Card subtitle:** `"Your data lives on this phone. Weekly auto-backup saves a copy to a folder you choose."`
- [ ] **Step 6:** Run `./gradlew :app:testDebugUnitTest`. Expected: all PASS.

### Task 11: Full verification and install

**Files:**
- Modify: `app/src/androidTest/kotlin/com/dideat/app/SeedDemoData.kt` (seed about 4 months, so monthly bars, past months and patterns have data), `app/src/androidTest/kotlin/com/dideat/app/TodayTest.kt` or a new `InsightsTest.kt`

- [ ] **Step 1: Write the instrumented test** `InsightsTest.periodArrowsAndChartSwitch`. It seeds a meal 40 days ago and one today, then:
  - opens Insights and checks the title "December 2026"; ▶ is disabled
  - taps "Previous month" and expects "November 2026"
  - taps "Monthly" and expects text "Spend per month"
- [ ] **Step 2:** Start the emulator with `~/.local/bin/android-emulator` and wait for `sys.boot_completed`. Then run `ANDROID_SERIAL=emulator-5554 ./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest :app:lintDebug :app:assembleDebug`. Expected: BUILD SUCCESSFUL, zero failures in the unit and connected test XML reports, and no new lint errors.
- [ ] **Step 3:** Run the visual check on the emulator: install, seed with `am instrument -w -e seed true -e class com.dideat.app.SeedDemoData#seed com.dideat.app.test/androidx.test.runner.AndroidJUnitRunner`, then screenshot light and dark into `docs/screenshots/`:
  - Highlights
  - badges
  - Patterns
  - the budget card with a budget set
  - a past month
  - monthly charts
  - the 2025 heatmap
  - Settings auto-backup

  Turn auto-backup on to Downloads and confirm `did-i-eat-auto-<today>.json` appears (`adb shell ls /sdcard/Download`).
- [ ] **Step 4:** Tell the user to unlock the phone and be ready to tap Install. Then run `adb -s WGHMSOZXFM55L7MF install -r app/build/outputs/apk/debug/app-debug.apk`. Expected: `Success`. Launch it with `monkey -p com.dideat.app -c android.intent.category.LAUNCHER 1`, then confirm `pidof` returns a pid and there's no `FATAL EXCEPTION` in logcat. Do not take phone screenshots.
