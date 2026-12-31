package com.personal.daymoney.ui.quickadd

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.model.AppPreferences
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.QuickAddTab
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.ResolvedTask
import com.personal.daymoney.domain.model.TransactionType
import com.personal.daymoney.ui.categories.CategoryEditorDialog
import com.personal.daymoney.ui.components.ColorUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

sealed class QuickAddEditTarget {
    data class CreateNew(
        val initialTab: QuickAddTab,
        val defaultDate: LocalDate
    ) : QuickAddEditTarget()

    data class EditTask(val task: ResolvedTask) : QuickAddEditTarget()
    data class EditBill(val bill: BillEntity, val referenceDate: LocalDate) : QuickAddEditTarget()
    data class EditTransaction(val transaction: TransactionEntity) : QuickAddEditTarget()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddSheet(
    target: QuickAddEditTarget,
    preferences: AppPreferences,
    availableBills: List<BillEntity>,
    availableCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onCreateCategoryInline: (
        name: String,
        colorHex: String,
        defaultRecurrence: RepeatRule,
        defaultCustomIntervalDays: Int?,
        onCreatedId: (Long) -> Unit
    ) -> Unit,
    onSaveTask: (
        existingId: Long,
        title: String,
        date: LocalDate,
        startTime: LocalTime,
        durationMinutes: Int?,
        description: String,
        repeatRule: RepeatRule,
        customIntervalDays: Int?,
        notifyEnabled: Boolean,
        notifyMinutesBefore: Int,
        isDone: Boolean
    ) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onSaveBill: (
        existingBill: BillEntity?,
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
    ) -> Unit,
    onDeleteBill: (Long) -> Unit,
    onSaveTransaction: (
        existingId: Long,
        type: TransactionType,
        amount: Double,
        date: LocalDate,
        linkedBillId: Long?,
        categoryId: Long?,
        description: String
    ) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val isEditing = target !is QuickAddEditTarget.CreateNew
    val initialTab = remember(target) {
        when (target) {
            is QuickAddEditTarget.CreateNew -> target.initialTab
            is QuickAddEditTarget.EditTask -> QuickAddTab.TASK
            is QuickAddEditTarget.EditBill -> QuickAddTab.BILL
            is QuickAddEditTarget.EditTransaction ->
                if (target.transaction.type == TransactionType.INCOME) QuickAddTab.INCOME else QuickAddTab.EXPENSE
        }
    }
    var selectedTab by remember(target) { mutableStateOf(initialTab) }

    val initialDate = remember(target) {
        when (target) {
            is QuickAddEditTarget.CreateNew -> target.defaultDate
            is QuickAddEditTarget.EditTask -> LocalDate.ofEpochDay(target.task.sourceTask.anchorDateEpochDay)
            is QuickAddEditTarget.EditBill -> LocalDate.ofEpochDay(target.bill.anchorDueDateEpochDay)
            is QuickAddEditTarget.EditTransaction -> LocalDate.ofEpochDay(target.transaction.dateEpochDay)
        }
    }
    var selectedDate by remember(target) { mutableStateOf(initialDate) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Inline Category Creation Dialog
    var showInlineCategoryDialog by remember { mutableStateOf(false) }

    // Task state
    val editingTask = (target as? QuickAddEditTarget.EditTask)?.task
    var taskTitle by remember(target) { mutableStateOf(editingTask?.title ?: "") }
    var taskTime by remember(target) {
        mutableStateOf(editingTask?.startTime ?: LocalTime.now().plusHours(1).withMinute(0))
    }
    var showTimePicker by remember { mutableStateOf(false) }
    var taskDurationText by remember(target) {
        mutableStateOf(editingTask?.durationMinutes?.toString() ?: "")
    }
    var taskDescription by remember(target) { mutableStateOf(editingTask?.description ?: "") }
    var taskRepeatRule by remember(target) { mutableStateOf(editingTask?.repeatRule ?: RepeatRule.NONE) }
    var taskCustomInterval by remember(target) {
        mutableStateOf((editingTask?.customIntervalDays ?: 2).toString())
    }
    var taskNotifyEnabled by remember(target) {
        mutableStateOf(editingTask?.notifyEnabled ?: preferences.taskNotificationsEnabled)
    }
    var taskNotifyLeadMinutes by remember(target) {
        mutableIntStateOf(editingTask?.notifyMinutesBefore ?: preferences.defaultTaskMinutesBefore)
    }

    // Bill state
    val editingBill = (target as? QuickAddEditTarget.EditBill)?.bill
    var billTitle by remember(target) { mutableStateOf(editingBill?.title ?: "") }
    var billCategoryId by remember(target) { mutableStateOf<Long?>(editingBill?.categoryId) }
    var billDescription by remember(target) { mutableStateOf(editingBill?.description ?: "") }
    var billDueDayText by remember(target) {
        mutableStateOf((editingBill?.dueDayOfMonth ?: initialDate.dayOfMonth).toString())
    }
    var billAmountType by remember(target) {
        mutableStateOf(editingBill?.amountType ?: BillAmountType.FIXED)
    }
    var billAmountMinText by remember(target) {
        mutableStateOf(editingBill?.amountMin?.let { trimTrailingZero(it) } ?: "")
    }
    var billAmountMaxText by remember(target) {
        mutableStateOf(editingBill?.amountMax?.let { trimTrailingZero(it) } ?: "")
    }
    var billRecurrence by remember(target) {
        mutableStateOf(editingBill?.recurrenceRule ?: RepeatRule.MONTHLY)
    }
    var billCustomIntervalText by remember(target) {
        mutableStateOf((editingBill?.customIntervalDays ?: 30).toString())
    }
    var billNotifyEnabled by remember(target) {
        mutableStateOf(editingBill?.notifyEnabled ?: preferences.billNotificationsEnabled)
    }
    var billNotifyDaysBefore by remember(target) {
        mutableIntStateOf(editingBill?.notifyDaysBefore ?: preferences.defaultBillDaysBefore)
    }

    // Transaction state
    val editingTx = (target as? QuickAddEditTarget.EditTransaction)?.transaction
    var txAmountText by remember(target) {
        mutableStateOf(editingTx?.amount?.let { trimTrailingZero(it) } ?: "")
    }
    var txCategoryId by remember(target) { mutableStateOf<Long?>(editingTx?.categoryId) }
    var txDescription by remember(target) { mutableStateOf(editingTx?.description ?: "") }
    var txLinkedBillId by remember(target) { mutableStateOf<Long?>(editingTx?.linkedBillId) }
    var billDropdownExpanded by remember { mutableStateOf(false) }

    var validationError by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = when (target) {
                    is QuickAddEditTarget.CreateNew -> "Quick Add"
                    is QuickAddEditTarget.EditTask -> "Edit Task"
                    is QuickAddEditTarget.EditBill -> "Edit Bill"
                    is QuickAddEditTarget.EditTransaction -> "Edit Transaction"
                },
                style = MaterialTheme.typography.titleLarge
            )

            val tabsToShow = when (target) {
                is QuickAddEditTarget.CreateNew -> QuickAddTab.entries
                is QuickAddEditTarget.EditTransaction -> listOf(QuickAddTab.INCOME, QuickAddTab.EXPENSE)
                is QuickAddEditTarget.EditTask -> listOf(QuickAddTab.TASK)
                is QuickAddEditTarget.EditBill -> listOf(QuickAddTab.BILL)
            }

            if (tabsToShow.size > 1) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabsToShow.forEachIndexed { index, tab ->
                        SegmentedButton(
                            selected = selectedTab == tab,
                            onClick = {
                                selectedTab = tab
                                validationError = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabsToShow.size)
                        ) {
                            Text(tab.label)
                        }
                    }
                }
            }

            // Shared Date Selector
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.CalendarToday, contentDescription = null)
                Spacer(modifier = Modifier.padding(4.dp))
                Text(
                    text = when (selectedTab) {
                        QuickAddTab.BILL -> "Anchor / Due Date: ${selectedDate.format(dateFormatter)}"
                        else -> "Date: ${selectedDate.format(dateFormatter)}"
                    }
                )
            }

            when (selectedTab) {
                QuickAddTab.TASK -> {
                    OutlinedTextField(
                        value = taskTitle,
                        onValueChange = {
                            taskTitle = it
                            validationError = null
                        },
                        label = { Text("Task Title") },
                        placeholder = { Text("e.g., Morning workout, Client call") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showTimePicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                        ) {
                            Icon(Icons.Outlined.AccessTime, contentDescription = null)
                            Spacer(modifier = Modifier.padding(4.dp))
                            Text("Start: ${taskTime.format(timeFormatter)}")
                        }

                        OutlinedTextField(
                            value = taskDurationText,
                            onValueChange = { taskDurationText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Duration (min)") },
                            placeholder = { Text("Optional") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(null to "No duration", 15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h").forEach { (mins, label) ->
                            val selected = (mins == null && taskDurationText.isBlank()) ||
                                (mins != null && taskDurationText == mins.toString())
                            FilterChip(
                                selected = selected,
                                onClick = { taskDurationText = mins?.toString() ?: "" },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = taskDescription,
                        onValueChange = { taskDescription = it },
                        label = { Text("Notes / Description (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Repeat Rule", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RepeatRule.entries.forEach { rule ->
                            FilterChip(
                                selected = taskRepeatRule == rule,
                                onClick = { taskRepeatRule = rule },
                                label = { Text(rule.label) }
                            )
                        }
                    }

                    if (taskRepeatRule == RepeatRule.CUSTOM) {
                        OutlinedTextField(
                            value = taskCustomInterval,
                            onValueChange = { taskCustomInterval = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Repeat every N days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Task Notification", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Alert before or at task start time",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = taskNotifyEnabled,
                            onCheckedChange = { taskNotifyEnabled = it }
                        )
                    }

                    if (taskNotifyEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to "At start",
                                5 to "5m before",
                                15 to "15m before",
                                30 to "30m before",
                                60 to "1h before"
                            ).forEach { (mins, label) ->
                                FilterChip(
                                    selected = taskNotifyLeadMinutes == mins,
                                    onClick = { taskNotifyLeadMinutes = mins },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                QuickAddTab.BILL -> {
                    // Reusable Categories Picker + Inline Create
                    CategoryPickerSection(
                        categories = availableCategories,
                        selectedCategoryId = billCategoryId,
                        onSelectCategory = { pickedCat ->
                            billCategoryId = pickedCat?.id
                            if (pickedCat != null && !isEditing) {
                                if (billTitle.isBlank()) {
                                    billTitle = pickedCat.name
                                }
                                billRecurrence = pickedCat.defaultRecurrence
                                pickedCat.defaultCustomIntervalDays?.let {
                                    billCustomIntervalText = it.toString()
                                }
                            }
                        },
                        onAddNewCategoryClick = { showInlineCategoryDialog = true }
                    )

                    OutlinedTextField(
                        value = billTitle,
                        onValueChange = {
                            billTitle = it
                            validationError = null
                        },
                        label = { Text("Bill Title") },
                        placeholder = { Text("e.g., Room Rent, Electricity, Internet") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        BillAmountType.entries.forEachIndexed { idx, type ->
                            SegmentedButton(
                                selected = billAmountType == type,
                                onClick = {
                                    billAmountType = type
                                    validationError = null
                                },
                                shape = SegmentedButtonDefaults.itemShape(idx, BillAmountType.entries.size)
                            ) {
                                Text("${type.label} Amount")
                            }
                        }
                    }

                    if (billAmountType == BillAmountType.FIXED) {
                        OutlinedTextField(
                            value = billAmountMinText,
                            onValueChange = {
                                billAmountMinText = it
                                validationError = null
                            },
                            label = { Text("Fixed Amount (${preferences.currencySymbol})") },
                            placeholder = { Text("e.g., 4000") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = billAmountMinText,
                                onValueChange = {
                                    billAmountMinText = it
                                    validationError = null
                                },
                                label = { Text("Min (${preferences.currencySymbol})") },
                                placeholder = { Text("220") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = billAmountMaxText,
                                onValueChange = {
                                    billAmountMaxText = it
                                    validationError = null
                                },
                                label = { Text("Max (${preferences.currencySymbol})") },
                                placeholder = { Text("1000") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text("Recurrence", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            RepeatRule.MONTHLY,
                            RepeatRule.NONE,
                            RepeatRule.WEEKLY,
                            RepeatRule.DAILY,
                            RepeatRule.CUSTOM
                        ).forEach { rule ->
                            FilterChip(
                                selected = billRecurrence == rule,
                                onClick = { billRecurrence = rule },
                                label = { Text(rule.categoryLabel) }
                            )
                        }
                    }

                    if (billRecurrence == RepeatRule.MONTHLY) {
                        OutlinedTextField(
                            value = billDueDayText,
                            onValueChange = { billDueDayText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Due Day of Month (1–31)") },
                            placeholder = { Text("e.g., 23") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (billRecurrence == RepeatRule.CUSTOM) {
                        OutlinedTextField(
                            value = billCustomIntervalText,
                            onValueChange = { billCustomIntervalText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Repeat every N days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = billDescription,
                        onValueChange = { billDescription = it },
                        label = { Text("Description / Notes") },
                        placeholder = { Text("e.g., Condo lease or meter account note") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Due-Date Reminder", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Notify ahead of bill due date",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = billNotifyEnabled,
                            onCheckedChange = { billNotifyEnabled = it }
                        )
                    }

                    if (billNotifyEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to "On due date",
                                1 to "1 day before",
                                2 to "2 days before",
                                3 to "3 days before"
                            ).forEach { (days, label) ->
                                FilterChip(
                                    selected = billNotifyDaysBefore == days,
                                    onClick = { billNotifyDaysBefore = days },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                QuickAddTab.INCOME, QuickAddTab.EXPENSE -> {
                    val isIncome = selectedTab == QuickAddTab.INCOME

                    if (!isIncome) {
                        CategoryPickerSection(
                            categories = availableCategories,
                            selectedCategoryId = txCategoryId,
                            onSelectCategory = { pickedCat ->
                                txCategoryId = pickedCat?.id
                            },
                            onAddNewCategoryClick = { showInlineCategoryDialog = true }
                        )
                    }

                    OutlinedTextField(
                        value = txAmountText,
                        onValueChange = {
                            txAmountText = it
                            validationError = null
                        },
                        label = {
                            Text(
                                if (isIncome) "Income Amount (${preferences.currencySymbol})"
                                else "Expense Amount (${preferences.currencySymbol})"
                            )
                        },
                        placeholder = { Text("0.00") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = txDescription,
                        onValueChange = {
                            txDescription = it
                            validationError = null
                        },
                        label = { Text("Custom Description / Note") },
                        placeholder = {
                            Text(
                                if (isIncome) "e.g., Monthly salary, Freelance project"
                                else "e.g., Pad Thai & iced tea, BTS Skytrain"
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!isIncome && availableBills.isNotEmpty()) {
                        val selectedBillTitle = availableBills.firstOrNull { it.id == txLinkedBillId }?.title
                            ?: "None (unlinked expense)"

                        ExposedDropdownMenuBox(
                            expanded = billDropdownExpanded,
                            onExpandedChange = { billDropdownExpanded = !billDropdownExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedBillTitle,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Linked Bill (Optional)") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = billDropdownExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = billDropdownExpanded,
                                onDismissRequest = { billDropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("None (unlinked expense)") },
                                    onClick = {
                                        txLinkedBillId = null
                                        billDropdownExpanded = false
                                    }
                                )
                                availableBills.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text(b.title) },
                                        onClick = {
                                            txLinkedBillId = b.id
                                            if (txCategoryId == null && b.categoryId != null) {
                                                txCategoryId = b.categoryId
                                            }
                                            billDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isEditing) {
                    OutlinedButton(
                        onClick = {
                            when (target) {
                                is QuickAddEditTarget.EditTask -> onDeleteTask(target.task.taskId)
                                is QuickAddEditTarget.EditBill -> onDeleteBill(target.bill.id)
                                is QuickAddEditTarget.EditTransaction -> onDeleteTransaction(target.transaction.id)
                                is QuickAddEditTarget.CreateNew -> Unit
                            }
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.padding(2.dp))
                        Text("Delete")
                    }
                }

                Button(
                    onClick = {
                        when (selectedTab) {
                            QuickAddTab.TASK -> {
                                if (taskTitle.trim().isEmpty()) {
                                    validationError = "Please enter a task title"
                                    return@Button
                                }
                                onSaveTask(
                                    editingTask?.taskId ?: 0L,
                                    taskTitle,
                                    selectedDate,
                                    taskTime,
                                    taskDurationText.toIntOrNull(),
                                    taskDescription,
                                    taskRepeatRule,
                                    taskCustomInterval.toIntOrNull(),
                                    taskNotifyEnabled,
                                    taskNotifyLeadMinutes,
                                    editingTask?.isDone ?: false
                                )
                                onDismiss()
                            }

                            QuickAddTab.BILL -> {
                                if (billTitle.trim().isEmpty()) {
                                    validationError = "Please enter a bill title"
                                    return@Button
                                }
                                val minAmt = billAmountMinText.replace(",", "").trim().toDoubleOrNull()
                                if (minAmt == null || minAmt < 0.0) {
                                    validationError = "Please enter a valid amount"
                                    return@Button
                                }
                                val maxAmt = if (billAmountType == BillAmountType.FIXED) {
                                    minAmt
                                } else {
                                    val parsedMax = billAmountMaxText.replace(",", "").trim().toDoubleOrNull()
                                    if (parsedMax == null || parsedMax < minAmt) {
                                        validationError = "Max amount must be at least Min amount"
                                        return@Button
                                    }
                                    parsedMax
                                }
                                val dueDay = if (billRecurrence == RepeatRule.MONTHLY) {
                                    (billDueDayText.toIntOrNull() ?: selectedDate.dayOfMonth).coerceIn(1, 31)
                                } else {
                                    selectedDate.dayOfMonth
                                }
                                onSaveBill(
                                    editingBill,
                                    billTitle,
                                    billDescription,
                                    selectedDate,
                                    dueDay,
                                    billAmountType,
                                    minAmt,
                                    maxAmt,
                                    billCategoryId,
                                    billRecurrence,
                                    billCustomIntervalText.toIntOrNull(),
                                    billNotifyEnabled,
                                    billNotifyDaysBefore
                                )
                                onDismiss()
                            }

                            QuickAddTab.INCOME, QuickAddTab.EXPENSE -> {
                                val amt = txAmountText.replace(",", "").trim().toDoubleOrNull()
                                if (amt == null || amt <= 0.0) {
                                    validationError = "Please enter an amount greater than 0"
                                    return@Button
                                }
                                if (txDescription.trim().isEmpty()) {
                                    validationError = "Please write a custom description / note"
                                    return@Button
                                }
                                val txType = if (selectedTab == QuickAddTab.INCOME) {
                                    TransactionType.INCOME
                                } else {
                                    TransactionType.EXPENSE
                                }
                                onSaveTransaction(
                                    editingTx?.id ?: 0L,
                                    txType,
                                    amt,
                                    selectedDate,
                                    if (txType == TransactionType.EXPENSE) txLinkedBillId else null,
                                    if (txType == TransactionType.EXPENSE) txCategoryId else null,
                                    txDescription
                                )
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isEditing) "Save Changes" else "Save ${selectedTab.label}")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showInlineCategoryDialog) {
        CategoryEditorDialog(
            existingCategory = null,
            existingCount = availableCategories.size,
            onDismiss = { showInlineCategoryDialog = false },
            onSave = { _, name, colorHex, defaultRecurrence, defaultCustomDays ->
                onCreateCategoryInline(name, colorHex, defaultRecurrence, defaultCustomDays) { createdId ->
                    if (selectedTab == QuickAddTab.BILL) {
                        billCategoryId = createdId
                        if (billTitle.isBlank()) billTitle = name
                        billRecurrence = defaultRecurrence
                        defaultCustomDays?.let { billCustomIntervalText = it.toString() }
                    } else if (selectedTab == QuickAddTab.EXPENSE) {
                        txCategoryId = createdId
                    }
                }
            }
        )
    }

    if (showDatePicker) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            selectedDate = picked
                            if (selectedTab == QuickAddTab.BILL && !isEditing) {
                                billDueDayText = picked.dayOfMonth.toString()
                            }
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = taskTime.hour,
            initialMinute = taskTime.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Task Start Time") },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        taskTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        showTimePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryPickerSection(
    categories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    onSelectCategory: (CategoryEntity?) -> Unit,
    onAddNewCategoryClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Category",
            style = MaterialTheme.typography.titleMedium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategoryId == null,
                onClick = { onSelectCategory(null) },
                label = { Text("None") }
            )

            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = { onSelectCategory(cat) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(ColorUtils.parseHexColor(cat.colorHex))
                        )
                    },
                    label = { Text(cat.name) }
                )
            }

            AssistChip(
                onClick = onAddNewCategoryClick,
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("New Category") }
            )
        }
    }
}

private fun trimTrailingZero(value: Double): String {
    val asLong = value.toLong()
    return if (kotlin.math.abs(value - asLong.toDouble()) < 0.0001) {
        asLong.toString()
    } else {
        value.toString()
    }
}
