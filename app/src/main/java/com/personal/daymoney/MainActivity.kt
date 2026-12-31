package com.personal.daymoney

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.personal.daymoney.domain.logic.CurrencyFormatter
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.QuickAddTab
import com.personal.daymoney.domain.model.ResolvedBill
import com.personal.daymoney.ui.DayMoneyViewModel
import com.personal.daymoney.ui.calendar.DayTimelineScreen
import com.personal.daymoney.ui.calendar.MonthCalendarScreen
import com.personal.daymoney.ui.categories.ManageCategoriesSheet
import com.personal.daymoney.ui.money.MoneyDashboardScreen
import com.personal.daymoney.ui.quickadd.MarkBillPaidDialog
import com.personal.daymoney.ui.quickadd.QuickAddEditTarget
import com.personal.daymoney.ui.quickadd.QuickAddSheet
import com.personal.daymoney.ui.settings.SettingsScreen
import com.personal.daymoney.ui.stats.StatsScreen
import com.personal.daymoney.ui.theme.DayMoneyTheme
import kotlinx.coroutines.launch

private enum class MainDestination(val label: String) {
    CALENDAR("Calendar"),
    MONEY("Money"),
    STATS("Stats"),
    SETTINGS("Settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as DayMoneyApp

        setContent {
            val vm: DayMoneyViewModel = viewModel(
                factory = DayMoneyViewModel.Factory(applicationContext, app.container)
            )
            PersonalDayMoneyRoot(vm = vm)
        }
    }
}

@Composable
private fun PersonalDayMoneyRoot(vm: DayMoneyViewModel) {
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val calendarMonth by vm.calendarMonth.collectAsStateWithLifecycle()
    val selectedDate by vm.selectedDate.collectAsStateWithLifecycle()
    val monthSummaries by vm.monthSummaries.collectAsStateWithLifecycle()
    val dayTasks by vm.dayTasks.collectAsStateWithLifecycle()
    val dayBills by vm.dayBills.collectAsStateWithLifecycle()
    val dayTransactions by vm.dayTransactions.collectAsStateWithLifecycle()
    val moneySummary by vm.monthlyMoneySummary.collectAsStateWithLifecycle()
    val monthlyStatsList by vm.monthlyCircleStatsList.collectAsStateWithLifecycle()
    val allBills by vm.allBills.collectAsStateWithLifecycle()
    val allCategories by vm.allCategories.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainDestination.CALENDAR) }
    var isDayDetailOpen by rememberSaveable { mutableStateOf(false) }

    var quickAddTarget by remember { mutableStateOf<QuickAddEditTarget?>(null) }
    var billPendingPaymentPrompt by remember { mutableStateOf<ResolvedBill?>(null) }
    var showManageCategoriesSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = currentTab == MainDestination.CALENDAR && isDayDetailOpen) {
        isDayDetailOpen = false
    }

    val handleMarkBillPaidAction: (ResolvedBill) -> Unit = { bill ->
        if (bill.amountType == BillAmountType.RANGE) {
            billPendingPaymentPrompt = bill
        } else {
            vm.markBillPaid(
                resolvedBill = bill,
                actualPaidAmount = bill.amountMin,
                paidDate = bill.dueDate
            )
            coroutineScope.launch {
                val formatted = CurrencyFormatter.format(bill.amountMin, preferences.currencySymbol)
                val result = snackbarHostState.showSnackbar(
                    message = "Paid ${bill.title} ($formatted) & logged expense",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    vm.markBillUnpaid(bill)
                }
            }
        }
    }

    DayMoneyTheme(themeMode = preferences.themeMode) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentTab == MainDestination.CALENDAR,
                        onClick = { currentTab = MainDestination.CALENDAR },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == MainDestination.CALENDAR) {
                                    Icons.Filled.CalendarMonth
                                } else {
                                    Icons.Outlined.CalendarMonth
                                },
                                contentDescription = "Calendar"
                            )
                        },
                        label = { Text("Calendar") }
                    )
                    NavigationBarItem(
                        selected = currentTab == MainDestination.MONEY,
                        onClick = { currentTab = MainDestination.MONEY },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == MainDestination.MONEY) {
                                    Icons.Filled.AccountBalanceWallet
                                } else {
                                    Icons.Outlined.AccountBalanceWallet
                                },
                                contentDescription = "Money"
                            )
                        },
                        label = { Text("Money") }
                    )
                    NavigationBarItem(
                        selected = currentTab == MainDestination.STATS,
                        onClick = { currentTab = MainDestination.STATS },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == MainDestination.STATS) {
                                    Icons.Filled.PieChart
                                } else {
                                    Icons.Outlined.PieChart
                                },
                                contentDescription = "Stats"
                            )
                        },
                        label = { Text("Stats") }
                    )
                    NavigationBarItem(
                        selected = currentTab == MainDestination.SETTINGS,
                        onClick = { currentTab = MainDestination.SETTINGS },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == MainDestination.SETTINGS) {
                                    Icons.Filled.Settings
                                } else {
                                    Icons.Outlined.Settings
                                },
                                contentDescription = "Settings"
                            )
                        },
                        label = { Text("Settings") }
                    )
                }
            },
            floatingActionButton = {
                if (currentTab != MainDestination.SETTINGS) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            val defaultTab = when (currentTab) {
                                MainDestination.CALENDAR -> QuickAddTab.TASK
                                MainDestination.MONEY, MainDestination.STATS -> QuickAddTab.EXPENSE
                                MainDestination.SETTINGS -> QuickAddTab.TASK
                            }
                            quickAddTarget = QuickAddEditTarget.CreateNew(
                                initialTab = defaultTab,
                                defaultDate = selectedDate
                            )
                        },
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        text = { Text("Quick Add") }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentTab) {
                    MainDestination.CALENDAR -> {
                        if (!isDayDetailOpen) {
                            MonthCalendarScreen(
                                yearMonth = calendarMonth,
                                selectedDate = selectedDate,
                                summaries = monthSummaries,
                                currencySymbol = preferences.currencySymbol,
                                onPreviousMonth = vm::previousCalendarMonth,
                                onNextMonth = vm::nextCalendarMonth,
                                onJumpToToday = vm::jumpToToday,
                                onDayClick = { clickedDate ->
                                    vm.selectDate(clickedDate)
                                    isDayDetailOpen = true
                                }
                            )
                        } else {
                            DayTimelineScreen(
                                date = selectedDate,
                                dueBills = dayBills,
                                tasks = dayTasks,
                                dayTransactions = dayTransactions,
                                currencySymbol = preferences.currencySymbol,
                                onBackToMonth = { isDayDetailOpen = false },
                                onPreviousDay = { vm.selectDate(selectedDate.minusDays(1)) },
                                onNextDay = { vm.selectDate(selectedDate.plusDays(1)) },
                                onOpenQuickAdd = { tab ->
                                    quickAddTarget = QuickAddEditTarget.CreateNew(
                                        initialTab = tab,
                                        defaultDate = selectedDate
                                    )
                                },
                                onMarkBillPaidClick = handleMarkBillPaidAction,
                                onMarkBillUnpaidClick = vm::markBillUnpaid,
                                onEditBillClick = { resolvedBill ->
                                    quickAddTarget = QuickAddEditTarget.EditBill(
                                        bill = resolvedBill.sourceBill,
                                        referenceDate = resolvedBill.dueDate
                                    )
                                },
                                onToggleTaskDone = vm::toggleTaskDone,
                                onToggleTaskNotification = vm::toggleTaskNotification,
                                onEditTaskClick = { resolvedTask ->
                                    quickAddTarget = QuickAddEditTarget.EditTask(resolvedTask)
                                },
                                onEditTransactionClick = { tx ->
                                    quickAddTarget = QuickAddEditTarget.EditTransaction(tx)
                                }
                            )
                        }
                    }

                    MainDestination.MONEY -> {
                        MoneyDashboardScreen(
                            summary = moneySummary,
                            allBills = allBills,
                            allCategories = allCategories,
                            currencySymbol = preferences.currencySymbol,
                            onPreviousMonth = vm::previousMoneyMonth,
                            onNextMonth = vm::nextMoneyMonth,
                            onSelectYearMonth = vm::selectMoneyMonth,
                            onOpenQuickAdd = { tab ->
                                val targetDate = if (moneySummary.yearMonth == java.time.YearMonth.from(selectedDate)) {
                                    selectedDate
                                } else {
                                    moneySummary.yearMonth.atDay(1)
                                }
                                quickAddTarget = QuickAddEditTarget.CreateNew(
                                    initialTab = tab,
                                    defaultDate = targetDate
                                )
                            },
                            onOpenManageCategories = { showManageCategoriesSheet = true },
                            onSetCarryoverIntoMonth = vm::setCarryoverIntoMonth,
                            onMarkBillPaidClick = handleMarkBillPaidAction,
                            onMarkBillUnpaidClick = vm::markBillUnpaid,
                            onEditBillClick = { resolvedBill ->
                                quickAddTarget = QuickAddEditTarget.EditBill(
                                    bill = resolvedBill.sourceBill,
                                    referenceDate = resolvedBill.dueDate
                                )
                            },
                            onEditTransactionClick = { tx ->
                                quickAddTarget = QuickAddEditTarget.EditTransaction(tx)
                            }
                        )
                    }

                    MainDestination.STATS -> {
                        StatsScreen(
                            monthlyStatsList = monthlyStatsList,
                            currencySymbol = preferences.currencySymbol,
                            onOpenManageCategories = { showManageCategoriesSheet = true },
                            onSetCarryoverIntoMonth = vm::setCarryoverIntoMonth
                        )
                    }

                    MainDestination.SETTINGS -> {
                        SettingsScreen(
                            preferences = preferences,
                            onOpenManageCategories = { showManageCategoriesSheet = true },
                            onThemeModeChanged = vm::setThemeMode,
                            onCurrencyChanged = vm::setCurrencySymbol,
                            onGlobalNotificationsChanged = vm::setGlobalNotificationsEnabled,
                            onTaskNotificationsChanged = vm::setTaskNotificationsEnabled,
                            onDefaultTaskMinutesChanged = vm::setDefaultTaskMinutesBefore,
                            onBillNotificationsChanged = vm::setBillNotificationsEnabled,
                            onDefaultBillDaysChanged = vm::setDefaultBillDaysBefore
                        )
                    }
                }
            }
        }

        quickAddTarget?.let { activeTarget ->
            QuickAddSheet(
                target = activeTarget,
                preferences = preferences,
                availableBills = allBills,
                availableCategories = allCategories,
                onDismiss = { quickAddTarget = null },
                onCreateCategoryInline = { name, colorHex, defaultRecurrence, defaultCustomDays, onCreatedId ->
                    vm.saveCategory(
                        existingId = 0L,
                        name = name,
                        colorHex = colorHex,
                        defaultRecurrence = defaultRecurrence,
                        defaultCustomIntervalDays = defaultCustomDays,
                        onSavedId = onCreatedId
                    )
                },
                onSaveTask = { existingId, title, date, startTime, duration, desc, repeat, customDays, notify, leadMins, isDone ->
                    vm.saveTask(
                        existingId = existingId,
                        title = title,
                        date = date,
                        startTime = startTime,
                        durationMinutes = duration,
                        description = desc,
                        repeatRule = repeat,
                        customIntervalDays = customDays,
                        notifyEnabled = notify,
                        notifyMinutesBefore = leadMins,
                        isDone = isDone
                    )
                },
                onDeleteTask = vm::deleteTask,
                onSaveBill = { existingBill, title, desc, dueDate, dueDay, amtType, minAmt, maxAmt, catId, rec, customDays, notify, daysBefore ->
                    vm.saveBill(
                        existingBill = existingBill,
                        title = title,
                        description = desc,
                        dueDate = dueDate,
                        dueDayOfMonth = dueDay,
                        amountType = amtType,
                        amountMin = minAmt,
                        amountMax = maxAmt,
                        categoryId = catId,
                        recurrenceRule = rec,
                        customIntervalDays = customDays,
                        notifyEnabled = notify,
                        notifyDaysBefore = daysBefore
                    )
                },
                onDeleteBill = vm::deleteBill,
                onSaveTransaction = { existingId, type, amount, date, linkedBillId, catId, desc ->
                    vm.saveTransaction(
                        existingId = existingId,
                        type = type,
                        amount = amount,
                        date = date,
                        linkedBillId = linkedBillId,
                        categoryId = catId,
                        description = desc
                    )
                },
                onDeleteTransaction = vm::deleteTransaction
            )
        }

        if (showManageCategoriesSheet) {
            ManageCategoriesSheet(
                categories = allCategories,
                onDismiss = { showManageCategoriesSheet = false },
                onSaveCategory = { existingId, name, colorHex, defaultRecurrence, customDays ->
                    vm.saveCategory(
                        existingId = existingId,
                        name = name,
                        colorHex = colorHex,
                        defaultRecurrence = defaultRecurrence,
                        defaultCustomIntervalDays = customDays
                    )
                },
                onDeleteCategory = vm::deleteCategory
            )
        }

        billPendingPaymentPrompt?.let { billToPay ->
            MarkBillPaidDialog(
                bill = billToPay,
                currency = preferences.currencySymbol,
                defaultPaidDate = billToPay.dueDate,
                onDismiss = { billPendingPaymentPrompt = null },
                onConfirmPaid = { actualAmount, paidDate, note ->
                    vm.markBillPaid(
                        resolvedBill = billToPay,
                        actualPaidAmount = actualAmount,
                        paidDate = paidDate,
                        note = note
                    )
                    billPendingPaymentPrompt = null
                    coroutineScope.launch {
                        val formatted = CurrencyFormatter.format(actualAmount, preferences.currencySymbol)
                        snackbarHostState.showSnackbar(
                            message = "Paid ${billToPay.title} ($formatted) & logged expense",
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            )
        }
    }
}
