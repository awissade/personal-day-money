package com.personal.daymoney.domain.model

import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

enum class RepeatRule(val label: String) {
    NONE("Does not repeat"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    CUSTOM("Custom (every N days)")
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
