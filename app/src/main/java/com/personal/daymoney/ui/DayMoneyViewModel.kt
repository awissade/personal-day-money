package com.personal.daymoney.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.personal.daymoney.AppContainer
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.model.AppPreferences
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.DayCalendarSummary
import com.personal.daymoney.domain.model.MonthlyCircleStats
import com.personal.daymoney.domain.model.MonthlyMoneySummary
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.ResolvedBill
import com.personal.daymoney.domain.model.ResolvedTask
import com.personal.daymoney.domain.model.ThemeMode
import com.personal.daymoney.domain.model.TransactionType
import com.personal.daymoney.notifications.BillReminderWorker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class DayMoneyViewModel(
    private val appContext: Context,
    private val container: AppContainer
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = container.preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppPreferences()
        )

    private val _calendarMonth = MutableStateFlow(YearMonth.now())
    val calendarMonth: StateFlow<YearMonth> = _calendarMonth.asStateFlow()

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _moneyMonth = MutableStateFlow(YearMonth.now())
    val moneyMonth: StateFlow<YearMonth> = _moneyMonth.asStateFlow()

    val allCategories: StateFlow<List<CategoryEntity>> = container.moneyRepository.observeAllCategories()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val monthSummaries: StateFlow<Map<LocalDate, DayCalendarSummary>> = _calendarMonth
        .flatMapLatest { month -> container.calendarRepository.observeMonthSummaries(month) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    val dayTasks: StateFlow<List<ResolvedTask>> = _selectedDate
        .flatMapLatest { date -> container.calendarRepository.observeTasksForDate(date) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val dayBills: StateFlow<List<ResolvedBill>> = _selectedDate
        .flatMapLatest { date -> container.moneyRepository.observeBillsForDate(date) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val dayTransactions: StateFlow<List<TransactionEntity>> = _selectedDate
        .flatMapLatest { date -> container.moneyRepository.observeTransactionsForDate(date) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val monthlyMoneySummary: StateFlow<MonthlyMoneySummary> = _moneyMonth
        .flatMapLatest { month -> container.moneyRepository.observeMonthlySummary(month) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MonthlyMoneySummary(
                yearMonth = YearMonth.now(),
                totalIncome = 0.0,
                totalExpenses = 0.0,
                netBalance = 0.0,
                pendingBillsMin = 0.0,
                pendingBillsMax = 0.0,
                pendingBillsCount = 0,
                paidBillsTotal = 0.0,
                paidBillsCount = 0,
                billsForMonth = emptyList(),
                transactionsForMonth = emptyList()
            )
        )

    val monthlyCircleStatsList: StateFlow<List<MonthlyCircleStats>> = _moneyMonth
        .flatMapLatest { month ->
            val refMonth = maxOf(YearMonth.now(), month)
            container.moneyRepository.observeAllMonthlyCircleStats(refMonth)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val allBills: StateFlow<List<BillEntity>> = container.moneyRepository.observeAllBills()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    // Calendar navigation
    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        val ym = YearMonth.from(date)
        if (_calendarMonth.value != ym) {
            _calendarMonth.value = ym
        }
    }

    fun previousCalendarMonth() {
        _calendarMonth.value = _calendarMonth.value.minusMonths(1)
    }

    fun nextCalendarMonth() {
        _calendarMonth.value = _calendarMonth.value.plusMonths(1)
    }

    fun jumpToToday() {
        val today = LocalDate.now()
        _selectedDate.value = today
        _calendarMonth.value = YearMonth.from(today)
    }

    // Money dashboard month/year navigation
    fun previousMoneyMonth() {
        _moneyMonth.value = _moneyMonth.value.minusMonths(1)
    }

    fun nextMoneyMonth() {
        _moneyMonth.value = _moneyMonth.value.plusMonths(1)
    }

    fun selectMoneyMonth(yearMonth: YearMonth) {
        _moneyMonth.value = yearMonth
    }

    // Category CRUD actions
    fun saveCategory(
        existingId: Long = 0L,
        name: String,
        colorHex: String,
        defaultRecurrence: RepeatRule = RepeatRule.NONE,
        defaultCustomIntervalDays: Int? = null,
        onSavedId: ((Long) -> Unit)? = null
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val savedId = container.moneyRepository.saveCategory(
                CategoryEntity(
                    id = existingId,
                    name = trimmed,
                    colorHex = colorHex,
                    defaultRecurrence = defaultRecurrence,
                    defaultCustomIntervalDays = defaultCustomIntervalDays
                )
            )
            onSavedId?.invoke(savedId)
        }
    }

    fun deleteCategory(categoryId: Long) {
        viewModelScope.launch {
            container.moneyRepository.deleteCategory(categoryId)
        }
    }

    // Carryover ("Rest from Previous Month") explicit toggle
    fun setCarryoverIntoMonth(
        targetMonth: YearMonth,
        enabled: Boolean,
        carryoverAmount: Double
    ) {
        viewModelScope.launch {
            container.moneyRepository.setCarryoverIntoMonth(
                targetMonth = targetMonth,
                enabled = enabled,
                carryoverAmount = carryoverAmount
            )
        }
    }

    // Task actions
    fun saveTask(
        existingId: Long = 0L,
        title: String,
        date: LocalDate,
        startTime: LocalTime,
        durationMinutes: Int?,
        description: String,
        repeatRule: RepeatRule,
        customIntervalDays: Int?,
        notifyEnabled: Boolean,
        notifyMinutesBefore: Int,
        isDone: Boolean = false
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val entity = TaskEntity(
                id = existingId,
                title = cleanTitle,
                anchorDateEpochDay = date.toEpochDay(),
                startTimeMinutes = startTime.hour * 60 + startTime.minute,
                durationMinutes = durationMinutes?.takeIf { it > 0 },
                description = description.trim(),
                isDone = isDone,
                repeatRule = repeatRule,
                customIntervalDays = if (repeatRule == RepeatRule.CUSTOM) {
                    (customIntervalDays ?: 2).coerceAtLeast(1)
                } else null,
                notifyEnabled = notifyEnabled,
                notifyMinutesBefore = notifyMinutesBefore.coerceIn(0, 1440)
            )
            val savedId = container.calendarRepository.saveTask(entity)
            container.reminderScheduler.syncTaskAlarm(entity.copy(id = savedId))
        }
    }

    fun toggleTaskDone(task: ResolvedTask, isDone: Boolean) {
        viewModelScope.launch {
            container.calendarRepository.toggleTaskDone(task, isDone)
            container.reminderScheduler.syncTaskAlarm(
                if (task.repeatRule == RepeatRule.NONE) task.sourceTask.copy(isDone = isDone)
                else task.sourceTask
            )
        }
    }

    fun toggleTaskNotification(task: ResolvedTask, enabled: Boolean) {
        viewModelScope.launch {
            container.calendarRepository.toggleTaskNotification(task, enabled)
            container.reminderScheduler.syncTaskAlarm(task.sourceTask.copy(notifyEnabled = enabled))
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            container.reminderScheduler.cancelTaskAlarm(taskId)
            container.calendarRepository.deleteTask(taskId)
        }
    }

    // Bill actions
    fun saveBill(
        existingBill: BillEntity? = null,
        title: String,
        description: String,
        dueDate: LocalDate,
        dueDayOfMonth: Int,
        amountType: BillAmountType,
        amountMin: Double,
        amountMax: Double,
        categoryId: Long?,
        recurrenceRule: RepeatRule,
        customIntervalDays: Int?,
        notifyEnabled: Boolean,
        notifyDaysBefore: Int
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            val effectiveAnchorDate = if (recurrenceRule == RepeatRule.MONTHLY) {
                val ym = YearMonth.from(dueDate)
                ym.atDay(minOf(dueDayOfMonth.coerceIn(1, 31), ym.lengthOfMonth()))
            } else {
                dueDate
            }
            val entity = BillEntity(
                id = existingBill?.id ?: 0L,
                title = cleanTitle,
                description = description.trim(),
                anchorDueDateEpochDay = effectiveAnchorDate.toEpochDay(),
                dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31),
                amountType = amountType,
                amountMin = amountMin.coerceAtLeast(0.0),
                amountMax = if (amountType == BillAmountType.FIXED) {
                    amountMin.coerceAtLeast(0.0)
                } else {
                    maxOf(amountMin, amountMax).coerceAtLeast(0.0)
                },
                actualPaid = existingBill?.actualPaid,
                status = existingBill?.status ?: BillStatus.PENDING,
                categoryId = categoryId,
                recurrenceRule = recurrenceRule,
                customIntervalDays = if (recurrenceRule == RepeatRule.CUSTOM) {
                    (customIntervalDays ?: 30).coerceAtLeast(1)
                } else null,
                notifyEnabled = notifyEnabled,
                notifyDaysBefore = notifyDaysBefore.coerceIn(0, 30),
                isActive = true
            )
            container.moneyRepository.saveBill(entity)
            BillReminderWorker.runImmediateCheck(appContext)
        }
    }

    fun deleteBill(billId: Long) {
        viewModelScope.launch {
            container.moneyRepository.deleteBill(billId)
        }
    }

    fun markBillPaid(
        resolvedBill: ResolvedBill,
        actualPaidAmount: Double,
        paidDate: LocalDate = resolvedBill.dueDate,
        note: String? = null
    ) {
        viewModelScope.launch {
            container.moneyRepository.markBillPaid(
                resolvedBill = resolvedBill,
                actualPaidAmount = actualPaidAmount.coerceAtLeast(0.0),
                paidDate = paidDate,
                note = note
            )
        }
    }

    fun markBillUnpaid(resolvedBill: ResolvedBill) {
        viewModelScope.launch {
            container.moneyRepository.markBillUnpaid(resolvedBill)
        }
    }

    // Transaction actions
    fun saveTransaction(
        existingId: Long = 0L,
        type: TransactionType,
        amount: Double,
        date: LocalDate,
        linkedBillId: Long?,
        categoryId: Long?,
        description: String
    ) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            val cleanDesc = description.trim().ifEmpty {
                if (type == TransactionType.INCOME) "Income" else "Expense"
            }
            container.moneyRepository.saveTransaction(
                TransactionEntity(
                    id = existingId,
                    type = type,
                    amount = amount,
                    dateEpochDay = date.toEpochDay(),
                    linkedBillId = linkedBillId,
                    categoryId = if (type == TransactionType.EXPENSE) categoryId else null,
                    description = cleanDesc
                )
            )
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            container.moneyRepository.deleteTransaction(transactionId)
        }
    }

    // Settings actions
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            container.preferencesRepository.setThemeMode(mode)
        }
    }

    fun setCurrencySymbol(symbol: String) {
        viewModelScope.launch {
            container.preferencesRepository.setCurrencySymbol(symbol)
        }
    }

    fun setGlobalNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setGlobalNotificationsEnabled(enabled)
            container.reminderScheduler.rescheduleAllTaskAlarms()
            if (enabled) BillReminderWorker.runImmediateCheck(appContext)
        }
    }

    fun setTaskNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setTaskNotificationsEnabled(enabled)
            container.reminderScheduler.rescheduleAllTaskAlarms()
        }
    }

    fun setDefaultTaskMinutesBefore(minutes: Int) {
        viewModelScope.launch {
            container.preferencesRepository.setDefaultTaskMinutesBefore(minutes)
        }
    }

    fun setBillNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setBillNotificationsEnabled(enabled)
            if (enabled) BillReminderWorker.runImmediateCheck(appContext)
        }
    }

    fun setDefaultBillDaysBefore(days: Int) {
        viewModelScope.launch {
            container.preferencesRepository.setDefaultBillDaysBefore(days)
        }
    }

    class Factory(
        private val appContext: Context,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DayMoneyViewModel(appContext, container) as T
        }
    }
}
