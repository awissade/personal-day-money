# PROJECT_MAP.md — Personal Day Calendar & Money Manager

## 1. Product Vision & Principles
- **100% Offline, Single-User Native Android App** tailored for Samsung phones (Android 8.0+ / API 26+ up to Android 15/16 / API 35–36).
- **Zero External Runtime Dependencies:** No backend, no login/accounts, no cloud sync, no analytics, no ads, and no `INTERNET` permission inside `AndroidManifest.xml`.
- **Two Linked Apps in One Unified Experience:**
  1. **Calendar & Day Timeline** — Month overview + chronological multi-task daily planner + due bills banner.
  2. **Money Manager & Bills Dashboard** — Income, expenses, and recurring Fixed/Range bills linked directly to calendar dates and transactions.

---

## 2. Architecture (Clean MVVM + Repository Pattern)

```text
app/src/main/java/com/personal/daymoney/
├── DayMoneyApp.kt                     # Application class (notification channels, WorkManager init)
├── MainActivity.kt                    # Single-Activity Compose host observing Theme & Currency flows
├── data/
│   ├── local/
│   │   ├── AppDatabase.kt             # Room SQLite database + type converters
│   │   ├── entity/
│   │   │   ├── TaskEntity.kt          # Scheduled task definition & recurrence rule
│   │   │   ├── TaskCompletionEntity.kt# Per-date completion state for recurring & single tasks
│   │   │   ├── BillEntity.kt          # Bill definition (FIXED / RANGE, due date, recurrence)
│   │   │   ├── BillOccurrenceEntity.kt# Per-cycle status (PENDING / PAID, actualPaid, paidDate)
│   │   │   └── TransactionEntity.kt   # Income / Expense record (optional linkedBillId + custom note)
│   │   └── dao/
│   │       ├── TaskDao.kt             # Reactive Flow queries for tasks & per-day completions
│   │       ├── BillDao.kt             # Reactive Flow queries for bills & cycle occurrences
│   │       └── TransactionDao.kt      # Reactive Flow queries for date/month transactions
│   ├── preferences/
│   │   └── UserPreferencesRepository.kt # DataStore: ThemeMode, CurrencySymbol (default THB/฿), Notification prefs
│   └── repository/
│       ├── CalendarRepository.kt      # Combines TaskDao + RecurrenceCalculator for Month & Day views
│       └── MoneyRepository.kt         # Combines BillDao + TransactionDao + Mark-Paid atomic transaction
├── domain/
│   ├── model/                         # Clean UI/Domain models (DaySummary, ResolvedTask, ResolvedBill, MonthlyMoneySummary)
│   └── logic/
│       ├── RecurrenceCalculator.kt    # Pure Kotlin date math (NONE, DAILY, WEEKLY, MONTHLY, CUSTOM + month-end clamping)
│       ├── MonthlyMoneyAggregator.kt  # Totals Income, Expenses, Net Balance, Pending Range [min..max], Paid Bills
│       └── CurrencyFormatter.kt       # App-wide currency display using user's custom code/symbol
├── notifications/
│   ├── NotificationChannels.kt        # Separate channels for Task Reminders & Bill Due Alerts
│   ├── ReminderScheduler.kt           # AlarmManager scheduler for task lead-time alerts
│   ├── TaskAlarmReceiver.kt           # BroadcastReceiver posting task notifications
│   ├── BootCompletedReceiver.kt       # Reschedules upcoming task alarms after device reboot
│   └── BillReminderWorker.kt          # WorkManager periodic check for bills due in N days (1, 2, or 3)
└── ui/
    ├── theme/                         # Material 3 Light, Dark, and Follow System dynamic/curated themes
    ├── navigation/                    # Bottom Navigation (Calendar, Money, Settings) + Day Detail route + Quick Add FAB
    ├── calendar/
    │   ├── MonthCalendarScreen.kt     # Calendar grid with task dots & bill currency badges
    │   └── DayTimelineScreen.kt       # Top: Due Bills ("Mark Paid") | Main: Chronological multi-task timeline
    ├── money/
    │   ├── MoneyDashboardScreen.kt    # Month/Year filter, Summary cards (Income, Expense, Net, Pending Range, Paid), Recent Transactions
    │   └── BillsListSheetOrSection.kt # Manage all Fixed & Range recurring/one-off bills
    ├── quickadd/
    │   ├── QuickAddSheet.kt           # Unified BottomSheet with 4-way toggle: Task | Bill | Income | Expense
    │   └── MarkBillPaidDialog.kt      # Prompts exact actualPaid amount for RANGE bills (or confirms FIXED) -> logs Expense
    └── settings/
        └── SettingsScreen.kt          # Theme Switcher (3 modes), Custom Currency Input, Granular Notification Controls
```

---

## 3. Data Model & Schema Details

### 3.1 `tasks` (`TaskEntity`) & `task_completions` (`TaskCompletionEntity`)
| Field | Type | Description |
|---|---|---|
| `id` | `Long` (PK, auto) | Unique task identifier |
| `title` | `String` | Task title |
| `anchorDateEpochDay` | `Long` | `LocalDate.toEpochDay()` of initial/scheduled date |
| `startTimeMinutes` | `Int` | Minutes from midnight (`0..1439`) for chronological sorting |
| `durationMinutes` | `Int?` | Optional duration in minutes |
| `description` | `String` | User notes / details |
| `isDone` | `Boolean` | Completion flag for non-recurring tasks (`NONE`) |
| `repeatRule` | `RepeatRule` | `NONE`, `DAILY`, `WEEKLY`, `MONTHLY`, `CUSTOM` |
| `customIntervalDays` | `Int?` | Step in days (or bitmask/interval) when `repeatRule == CUSTOM` |
| `notifyEnabled` | `Boolean` | Per-task notification toggle |
| `notifyMinutesBefore` | `Int` | `0` (at start time) or `X` minutes before |

- **`task_completions` (`taskId`, `dateEpochDay`, `isCompleted`)**: Tracks per-day checkbox state so checking off a recurring task today only marks today's occurrence done without affecting tomorrow.

### 3.2 `bills` (`BillEntity`) & `bill_occurrences` (`BillOccurrenceEntity`)
| Field | Type | Description |
|---|---|---|
| `id` | `Long` (PK, auto) | Unique bill ID |
| `title` | `String` | e.g., `"Room Rent"`, `"Electricity"` |
| `description` | `String` | Notes / payment details |
| `anchorDueDateEpochDay` | `Long` | Initial due date (e.g., 23rd of month) |
| `dueDayOfMonth` | `Int` | Target day of month (`1..31`, clamped cleanly to month length) |
| `amountType` | `BillAmountType` | `FIXED` or `RANGE` |
| `amountMin` | `Double` | Exact amount when `FIXED`; minimum estimate when `RANGE` (e.g., `220.0`) |
| `amountMax` | `Double` | Equals `amountMin` when `FIXED`; maximum estimate when `RANGE` (e.g., `1000.0`) |
| `recurrenceRule` | `RepeatRule` | `MONTHLY` (default), `NONE`, `WEEKLY`, `CUSTOM` |
| `customIntervalDays` | `Int?` | Custom interval when `recurrenceRule == CUSTOM` |
| `notifyEnabled` | `Boolean` | Per-bill due alert toggle |
| `notifyDaysBefore` | `Int` | Lead days before due date (`1`, `2`, `3`, etc.) |
| `isActive` | `Boolean` | Active or archived |

- **`bill_occurrences` (`id`, `billId`, `periodKey` e.g. `"2026-12"` or `dueDateEpochDay`, `status` (`PENDING` | `PAID`), `actualPaid` (`Double?`), `paidDateEpochDay` (`Long?`), `linkedTransactionId` (`Long?`))**:
  - Guarantees every monthly/recurring cycle has its own `PENDING` / `PAID` status and nullable `actualPaid` amount.
  - **"Mark Paid" Atomic Flow:**
    1. If `FIXED` (e.g., Room Rent `4,000 THB`), pre-fills `4000.0` (editable if needed).
    2. If `RANGE` (e.g., Electricity `220 – 1,000 THB`), prompts user for exact amount paid.
    3. Atomically marks occurrence `status = PAID`, stores `actualPaid`, and inserts an `EXPENSE` row in `transactions` on that date with `linkedBillId = bill.id` and customizable description (e.g., `"Paid bill: Electricity"`).

### 3.3 `transactions` (`TransactionEntity`)
| Field | Type | Description |
|---|---|---|
| `id` | `Long` (PK, auto) | Unique transaction ID |
| `type` | `TransactionType` | `INCOME` or `EXPENSE` |
| `amount` | `Double` | Positive monetary value |
| `dateEpochDay` | `Long` | Calendar date (`LocalDate.toEpochDay()`) |
| `linkedBillId` | `Long?` | Optional FK to `bills.id` (SET NULL on bill delete) |
| `description` | `String` | Custom description / note written by the user |
| `createdAt` | `Long` | Epoch millis for deterministic tie-breaker ordering |

---

## 4. Screens & User Flows

1. **Month Calendar View (`MonthCalendarScreen`)**
   - Month/Year header with quick prev/next month & "Today" jump.
   - 7-column calendar grid:
     - **Task Indicator:** Subtle dots showing scheduled tasks count/presence on that date.
     - **Bill Due Badge:** Distinct currency pill/badge on dates with due bills (e.g., Day 23 showing pending/paid color state).
   - Tap any day cell → opens **Day View** for that `LocalDate`.
2. **Day View (`DayTimelineScreen`)**
   - **Due Bills Card Banner (Top):** Lists all bills due on this date, showing fixed amount or min–max range, status badge (`PENDING` / `PAID`), and a one-tap **"Mark Paid"** button (plus edit/unpay menu).
   - **Time-Slotted Tasks Timeline:** Chronologically sorted tasks (`08:00`, `10:30`, `14:00`, etc.) with start time, optional duration chip, title, notes preview, repeat icon, notification bell toggle, done checkbox, and tap-to-edit / swipe-or-menu delete.
   - **Quick Add FAB:** Opens `QuickAddSheet` defaulted to the viewed date.
3. **Unified Quick Add / Edit Sheet (`QuickAddSheet`)**
   - Segmented selector: **`Task` | `Bill` | `Income` | `Expense`**.
   - Full edit & delete support for any existing Task, Bill, Transaction, or recurrence rule.
4. **Money Manager & Dashboard (`MoneyDashboardScreen`)**
   - Month/Year filter bar (`< Month YYYY >`).
   - Hero Summary Card: **Net Balance**, **Total Income**, **Total Expenses**.
   - Bills Breakdown Card:
     - **Pending Bills Range:** Sums `FIXED` + `RANGE` min/max (e.g., `4,220 – 5,000 THB` when Room Rent `4,000` and Electricity `220 – 1,000` are pending; collapses to single exact figure if all pending bills are fixed).
     - **Paid Bills Total:** Sums `actualPaid` across all `PAID` bills in the selected month.
     - Quick access list of monthly bills with one-tap **Mark Paid**, **Add Bill**, **Edit**, or **Delete**.
   - **Recent Transactions List:** Chronological list of `INCOME` and `EXPENSE` entries for the selected month showing date, custom user note, linked bill tag (if any), and formatted signed currency amount.
5. **Settings (`SettingsScreen`)**
   - **Theme Switcher:** `Dark Mode` | `Light Mode` | `Follow System` (applies immediately).
   - **Currency Setting:** Defaults to `THB` / `฿`; free-text field allowing any code or symbol (`THB`, `USD`, `MAD`, `฿`, `$`) applied reactively across all screens.
   - **Granular Notification Controls:**
     - Runtime Android 13+ (`POST_NOTIFICATIONS`) permission check & prompt button.
     - Global Notifications master switch.
     - Task Alerts switch + default lead time (`At start time`, `5 min`, `15 min`, `30 min`, `60 min` before).
     - Bill Due-Date Alerts switch + lead days (`1`, `2`, or `3` days before due date).

---

## 5. Verification, Build & Phone-Only Delivery Pipeline

Every milestone / release executes this exact 4-stage pipeline:
1. **Automated Unit & DAO Tests (`./gradlew testDebugUnitTest`):**
   - Room DAO CRUD & reactive `Flow` emission tests (in-memory Room DB via Robolectric).
   - `RecurrenceCalculatorTest`: daily, weekly, monthly (including 28/29/30/31 month-end edge cases), and custom intervals.
   - `MonthlyMoneyAggregatorTest`: `INCOME`, `EXPENSE`, `Net Balance`, `FIXED` + `RANGE` pending min/max aggregation (verifying `4,000` + `220..1,000` = `4,220..5,000`), and `Mark Paid` state transitions.
2. **APK Build (`./gradlew assembleDebug`):**
   - Compiles signed installable debug APK (`personal-day-money-v<version>.apk`) ready for direct sideloading on Samsung phones.
3. **HTTPS Artifact Upload:**
   - Publishes the `.apk` to a direct, unauthenticated HTTPS URL (e.g., GitHub Releases asset on a dedicated public release repository or Cloudflare R2/Workers public URL).
4. **Phone-Ready Delivery Summary:**
   - Single direct clickable HTTPS download link tested with `curl -I` (`HTTP 200/302` + `application/vnd.android.package-archive` / `application/octet-stream`).
   - Exact APK version string & file size in MB.
   - Concise 2–3 line changelog.
