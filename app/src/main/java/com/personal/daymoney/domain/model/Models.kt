package com.personal.daymoney.domain.model

import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

enum class RepeatRule(val label: String, val categoryLabel: String) {
    NONE("Does not repeat", "Once"),
    DAILY("Daily", "Daily"),
    WEEKLY("Weekly", "Weekly"),
    MONTHLY("Monthly", "Monthly"),
    CUSTOM("Custom (every N days)", "Custom (every N days)")
}

enum class BillAmountType(val label: String) {
    FIXED("Fixed"),
    RANGE("Range")
}

enum class BillStatus(val label: String) {
    PENDING("Pending"),
    PAID("Paid")
}

enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense")
}

enum class ThemeMode(val label: String) {
    DARK("Dark Mode"),
    LIGHT("Light Mode"),
    FOLLOW_SYSTEM("Follow System")
}

enum class QuickAddTab(val label: String) {
    TASK("Task"),
    BILL("Bill"),
    INCOME("Income"),
    EXPENSE("Expense")
}

object CategoryColorPalette {
    // Distinct colors chosen so none clash with the Emerald Green (#16A34A) unspent income slice
    // or Sky Cyan (#0284C7) carryover slice in the Stats donut chart.
    val colors: List<String> = listOf(
        "#E53935", // Crimson Red (e.g., Room Rent)
        "#FB8C00", // Tangerine Orange (e.g., Food)
        "#F59E0B", // Warm Amber (e.g., Electricity)
        "#6366F1", // Indigo (e.g., Internet)
        "#EC4899", // Rose Pink
        "#8B5CF6", // Vivid Violet
        "#3B82F6", // Royal Blue
        "#14B8A6", // Deep Teal
        "#D97706", // Ochre Gold
        "#A855F7", // Orchid Purple
        "#F43F5E", // Coral Red
        "#64748B"  // Cool Slate
    )

    const val UNSPENT_INCOME_HEX = "#16A34A"     // Green for unspent new income
    const val CARRYOVER_SLICE_HEX = "#0284C7"    // Distinct Sky Blue accent for previous-month carryover
    const val UNCATEGORIZED_HEX = "#78716C"      // Neutral Stone for uncategorized expenses

    fun nextColor(existingCount: Int): String = colors[existingCount % colors.size]
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.FOLLOW_SYSTEM,
    val currencySymbol: String = "THB",
    val globalNotificationsEnabled: Boolean = true,
    val taskNotificationsEnabled: Boolean = true,
    val defaultTaskMinutesBefore: Int = 15,
    val billNotificationsEnabled: Boolean = true,
    val defaultBillDaysBefore: Int = 1
)

data class ResolvedTask(
    val taskId: Long,
    val title: String,
    val date: LocalDate,
    val startTime: LocalTime,
    val durationMinutes: Int?,
    val description: String,
    val isDone: Boolean,
    val repeatRule: RepeatRule,
    val customIntervalDays: Int?,
    val notifyEnabled: Boolean,
    val notifyMinutesBefore: Int,
    val sourceTask: TaskEntity
)

data class ResolvedBill(
    val billId: Long,
    val occurrenceId: Long?,
    val title: String,
    val description: String,
    val dueDate: LocalDate,
    val amountType: BillAmountType,
    val amountMin: Double,
    val amountMax: Double,
    val actualPaid: Double?,
    val status: BillStatus,
    val paidDate: LocalDate?,
    val linkedTransactionId: Long?,
    val categoryId: Long? = null,
    val categoryName: String? = null,
    val categoryColorHex: String? = null,
    val recurrenceRule: RepeatRule,
    val customIntervalDays: Int?,
    val notifyEnabled: Boolean,
    val notifyDaysBefore: Int,
    val sourceBill: BillEntity
)

data class DayCalendarSummary(
    val date: LocalDate,
    val totalTasksCount: Int = 0,
    val completedTasksCount: Int = 0,
    val pendingBillsCount: Int = 0,
    val paidBillsCount: Int = 0
) {
    val hasBills: Boolean get() = (pendingBillsCount + paidBillsCount) > 0
    val hasPendingBills: Boolean get() = pendingBillsCount > 0
}

data class MonthlyMoneySummary(
    val yearMonth: YearMonth,
    val totalIncome: Double,
    val carryoverIn: Double = 0.0,
    val carryoverEnabled: Boolean = false,
    val previousMonthRemaining: Double = 0.0,
    val nextMonthCarryoverEnabled: Boolean = false,
    val totalAvailable: Double = totalIncome + carryoverIn,
    val totalExpenses: Double,
    val netBalance: Double,
    val pendingBillsMin: Double,
    val pendingBillsMax: Double,
    val pendingBillsCount: Int,
    val paidBillsTotal: Double,
    val paidBillsCount: Int,
    val billsForMonth: List<ResolvedBill>,
    val transactionsForMonth: List<TransactionEntity>
)

enum class DonutSliceKind {
    CATEGORY,
    UNCATEGORIZED,
    REMAINING_INCOME,
    CARRYOVER
}

data class TransactionWithSnapshot(
    val transaction: TransactionEntity,
    val balanceAfter: Double,
    val categoryName: String?,
    val categoryColorHex: String?
)

data class DonutSlice(
    val id: String,
    val kind: DonutSliceKind,
    val categoryId: Long?,
    val label: String,
    val colorHex: String,
    val amount: Double,
    val percentageOfTotal: Double,
    val percentageOfSpent: Double,
    val startAngleDegrees: Float,
    val sweepAngleDegrees: Float,
    val transactions: List<TransactionWithSnapshot>
)

data class MonthlyCircleStats(
    val yearMonth: YearMonth,
    val newIncome: Double,
    val carryoverFromPrevious: Double,
    val carryoverEnabled: Boolean,
    val previousMonthAvailableToCarry: Double,
    val carriedToNextMonthEnabled: Boolean,
    val totalAvailable: Double,
    val totalSpent: Double,
    val remainingRest: Double,
    val rawNetRemaining: Double,
    val slices: List<DonutSlice>
)
