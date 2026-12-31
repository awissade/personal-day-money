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
- **Linked Bills (`FIXED` & `RANGE`) & Money Dashboard:**
  - Supports fixed recurring bills (e.g., *Room Rent: `4,000 THB` on the 23rd*) and variable range bills (e.g., *Electricity: `220 – 1,000 THB` monthly*).
  - Monthly/Yearly filterable dashboard displaying **Total Income**, **Total Expenses**, **Net Balance**, **Pending Bills Range** (e.g., `4,220 – 5,000 THB`), **Paid Bills**, and **Recent Transactions** with custom user notes.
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
