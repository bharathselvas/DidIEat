# "Did I Eat?" — Android meal, eating-out & snack tracker (Design)

## Context
Personal Android app for one user. Problems to solve, weighted **equally**:
1. **Skipping meals** — see which days breakfast/lunch/dinner get skipped (heatmaps + counts).
2. **Food spending** — what eating outside and snacks cost.
3. **Snacks & sugar** — how many snacks are bought and their sugar/nutrition.

Success = logging takes seconds a day, so the data stays complete and trustworthy, and the dashboard answers all three questions at a glance.

## Goals
- Log each meal as **Home / Outside / Skipped** (unlogged is a distinct 4th state).
- Outside meals: **multiple food items**, each with a **manually entered price**, plus optional **place**. App remembers **food names and places** (autocomplete) — **never prices**.
- Home meals: one tap, no extra data.
- Snacks: log **any time**, via **barcode scan or manual entry**; record **quantity, price paid, and nutrition** (sugar, calories, fat, salt, etc.) totalled per pack × quantity.
- Heatmaps: per meal (B/L/D) and combined.
- Analysis: skip counts, eating-out spending, snack spending, sugar/nutrition trends, health ratio (home vs outside).

## Non-goals
- No accounts, cloud sync, or server. No iOS. No calorie counting for home meals. No meal planning/recipes.

## Anti-goals (failure even if it "works")
- Logging feels like a chore → data gaps → stats lie.
- "Forgot to log" counted as "skipped".
- Needing internet to log anything.

## Approaches considered
| Option | Trade-off | Decision |
|---|---|---|
| **Native Kotlin + Jetpack Compose** | Android only; best ML Kit scanning, notification action buttons, widgets, Room | **Chosen by user** |
| Flutter | iOS possible later; widgets/notification actions clunkier via plugins | Rejected |
| PWA | Unreliable camera scan & background reminders on Android | Dropped |

## Tech stack (builder's call where marked)
- Kotlin, Jetpack Compose, Material 3, single-activity, Navigation Compose.
- **Room** (local DB), **DataStore** (settings), **Hilt** for DI *(builder's call)*.
- **ML Kit Barcode Scanning** + **CameraX** preview.
- **Open Food Facts** API (`https://world.openfoodfacts.org/api/v2/product/{barcode}`) via Retrofit/Ktor; set a generic User-Agent like `DidIEat/1.0 (personal app)` — no personal email.
- **WorkManager / AlarmManager** for reminders; notification actions for one-tap logging.
- **Glance** home-screen widget (phase 2).
- Charts: custom Compose Canvas heatmap (GitHub-style grid); Vico for line/bar charts *(builder's call)*.
- minSdk 26, targetSdk latest.

## Data model (Room)
- `MealLog(date: LocalDate, mealType: BREAKFAST|LUNCH|DINNER, status: HOME|OUTSIDE|SKIPPED, placeId: Long?, loggedAt: Instant)` — PK (date, mealType). No row = **Not logged**.
- `OutsideItem(id, date, mealType, foodNameId, price: Long minor-units)` — many per outside meal.
- `FoodName(id, name unique-ci, useCount, lastUsed)` — autocomplete source, no price.
- `Place(id, name unique-ci, useCount, lastUsed)`.
- `Product(barcode PK?, id, name, brand, packSizeG, per100g: sugar, kcal, fat, satFat, salt, protein, carbs, imageUrl?, source: OFF|MANUAL)` — cached after first lookup; manual products have null barcode.
- `SnackPurchase(id, productId, quantity, pricePaid: Long, purchasedAt: Instant)`.
- Nutrition totals computed = per100g × packSizeG/100 × quantity (null-safe: missing values shown as "—", excluded from totals with a "partial data" note).

## Screens
1. **Today (home)** — three meal cards (B/L/D) with Home / Outside / Skip buttons; past-day picker to fix missed days; "+ Snack" FAB (scan / manual).
2. **Outside meal sheet** — repeating rows: food name (autocomplete) + price; optional place (autocomplete); total shown.
3. **Snack add** — camera scanner → lookup (cache → OFF) → confirm screen (name, nutrition preview, quantity stepper, price). Not found / offline → manual form (name, optional pack size & nutrition) and barcode is saved so next scan reuses it.
4. **Dashboard (balanced)** — three equal sections:
   - *Meals:* combined heatmap (0–3 meals eaten, grey = not logged) + per-meal heatmap tabs; skip counts week/month/all-time; current streaks.
   - *Spending:* outside + snack spend per week/month, avg outside meal cost, top dishes, top places, home-vs-outside ratio trend.
   - *Snacks:* snacks bought per week/month, sugar & kcal trend, top snacks, sugar per week vs a user-set limit (optional).
5. **History** — calendar/list of days, edit any day's meals, outside items, snacks.
6. **Settings** — reminder times per meal (on/off), currency symbol, export/import backup, manage saved food names/places/products.

## Visual design ("beautiful UI" — user request)
- **Material 3 Expressive** feel, with **dynamic color** on Android 12+ and a hand-tuned warm fallback palette (food-friendly: saffron/amber primary, leafy green for Home, coral for Outside, slate for Skipped, soft grey for Not logged). Full **dark mode**.
- Each meal has a consistent color and icon everywhere: Breakfast ☀ amber, Lunch 🍲 orange, Dinner 🌙 indigo.
- **Today screen**: large rounded meal cards with an illustrated icon, a greeting ("Good evening — dinner time?"), and a ring showing today's progress (x/3 logged). The card fills with the status color, with a springy animation and a haptic tick when you log.
- **Heatmaps**: rounded-square cells, smooth color ramp, month labels, tap a cell for that day's detail in a bottom sheet; per-meal tabs with animated transitions.
- **Dashboard**: hero stat tiles (big numbers + small sparkline), cards with generous spacing, charts in the app's palette, and number count-up on first load.
- **Scanner**: full-bleed camera with an animated scan frame; the product card slides up showing the image, a sugar badge (green/amber/red by g/100g) and a nutrition chip row.
- Typography: Material 3 type scale with a rounded display font (e.g. Nunito/Outfit) for headings and numbers; body in the default sans.
- Motion: shared-element transitions between list and detail; skeleton loaders while looking up products. Respect the "reduce motion" system setting.
- Edge-to-edge layout, predictive back, and touch targets of at least 48dp; content descriptions for accessibility.

## Reminders
- Daily notification per meal at user-set time (defaults 10:00 / 15:00 / 22:00) only if that meal isn't logged yet.
- Actions: **Home**, **Skipped**, **Outside →** (opens outside sheet). Reschedule after reboot (BOOT_COMPLETED) and timezone change.

## Backup
- Export full DB to JSON file via Storage Access Framework; import with replace-confirm. (Phone-only data otherwise dies with the phone.)

## Phasing
- **Phase 1 (MVP):** Today screen, meal logging, outside items + autocomplete, meal heatmaps & skip stats, reminders.
- **Phase 2:** Snacks (scan + manual + OFF cache), nutrition, spending/snack dashboards.
- **Phase 3:** Widget, backup/export, history editing polish, sugar limit.

## Left to the builder
Package name, module layout, exact colors/theme, chart library, DI framework, test framework details.

## Verification
- Unit tests: stat calculations (skip counts treat not-logged separately, streaks, nutrition totals with missing data, spending aggregates), Room DAOs (in-memory DB).
- UI tests (Compose) for logging flows.
- Manual on device/emulator: log meals across several days, check heatmaps; scan a real packet (and an unknown barcode → manual); airplane mode logging; reminder fires and notification action logs the meal; export → wipe → import restores data.
