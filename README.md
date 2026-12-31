# Personal Day Calendar & Money Manager

A **100% offline, single-user native Android app** built for personal daily planning and money management on Samsung / Android phones — **no backend, no login, no ads, no cloud sync**.

It unifies two tightly linked apps into one clean Material 3 interface:
1. **Calendar & Day Timeline** — Month grid with task dots & bill badges, plus a chronological multi-task daily timeline with due-bill banners.
2. **Money Manager & Bills Dashboard** — Income, expenses, and recurring `FIXED` or `RANGE` bills linked directly to calendar dates.

---

## Key Features

- **Month & Day Calendar:**
  - Month grid displaying task indicators and due-bill currency badges (e.g., Rent on the 23rd).
  - Day View showing **Bills due today** at the top with a one-tap **Mark Paid** action (prompts exact amount for range bills and automatically records a linked expense transaction) above **chronological time-slotted tasks**.
  - Support for multiple tasks per day with start time, optional duration, notes, per-day completion checkbox, repeat rules (`none`, `daily`, `weekly`, `monthly`, `custom`), and per-task notifications.
- **Unified Quick Add Sheet:**
  - One-tap modal bottom sheet to add or edit a **Task**, **Bill**, **Income**, or **Expense**.
- **Custom Categories (Full CRUD, No Budget Caps):**
  - Fresh installs start 100% clean with zero pre-seeded bills. Create reusable categories (`Food`, `Room Rent`, `Electricity`, `Internet`, etc.) with distinct chart colors and optional default recurrence (`Once` by default, or `Monthly`/`Weekly`/`Daily`/`Custom`), selectable or creatable inline inside Quick Add.
- **Linked Bills (`FIXED` & `RANGE`), Balance Snapshots & Monthly Carryover:**
  - Supports fixed and variable range recurring bills, recording the exact **`balanceAfter`** left right after every payment (recalculated automatically if earlier entries change).
  - Explicit per-month **Carryover ("Rest from Previous Month")** option adding previous month's remaining balance into the next month's Total Available (`New Income + Carryover`).
- **4th Bottom Tab — `Stats` (Interactive Monthly Donut Dashboard):**
  - Vertically scrollable month-by-month Custom Compose `Canvas` donut charts showing **Total Available** (`Remaining Income` in green + `Carryover` in distinct sky-blue + proportional colored spending category arcs) with a clean compact legend and tap-to-inspect transaction breakdown.
- **Full Customization & Offline Privacy:**
  - **Theme Switcher:** `Dark Mode`, `Light Mode`, or `Follow System` (instant apply).
  - **Custom Currency:** Defaults to `THB (฿)` on first launch; type any currency code or symbol (`THB`, `USD`, `MAD`, `฿`, `$`) in Settings.
  - **Granular Notifications:** Global + per-item toggles for task start/lead-time alerts and bill due-date alerts (1, 2, or 3 days prior) with Android 13+ runtime permission support.
  - Edit or delete any task, bill, transaction, or recurrence rule at any time.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **Local Storage:** Room (SQLite) with Kotlin `Flow` + Jetpack DataStore (Preferences)
- **Background Reminders:** `AlarmManager` (exact/time-slotted tasks + `BOOT_COMPLETED` receiver) & `WorkManager` (daily bill due-date check)
- **Architecture:** Clean MVVM + Repository Pattern
- **Testing:** JUnit 4, Kotlin Coroutines Test, Room In-Memory DAO tests (Robolectric)

See [PROJECT_MAP.md](PROJECT_MAP.md) for the complete module tree, database schema, recurrence engine design, and APK release pipeline.

---

## Build & Test Commands

```bash
# 1. Run unit & Room DAO tests (DAOs, recurring dates, FIXED + RANGE money aggregation)
./gradlew testDebugUnitTest

# 2. Build installable APK for phone installation
./gradlew assembleDebug
```

Output APK location during CI/release packaging:
`app/build/outputs/apk/debug/app-debug.apk` (published automatically to a direct HTTPS phone download link on every milestone).
