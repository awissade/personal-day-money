package com.personal.daymoney.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.logic.CurrencyFormatter
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.QuickAddTab
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.ResolvedBill
import com.personal.daymoney.domain.model.ResolvedTask
import com.personal.daymoney.domain.model.TransactionType
import com.personal.daymoney.ui.theme.LocalFinanceColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DayTimelineScreen(
    date: LocalDate,
    dueBills: List<ResolvedBill>,
    tasks: List<ResolvedTask>,
    dayTransactions: List<TransactionEntity>,
    currencySymbol: String,
    onBackToMonth: () -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenQuickAdd: (QuickAddTab) -> Unit,
    onMarkBillPaidClick: (ResolvedBill) -> Unit,
    onMarkBillUnpaidClick: (ResolvedBill) -> Unit,
    onEditBillClick: (ResolvedBill) -> Unit,
    onToggleTaskDone: (ResolvedTask, Boolean) -> Unit,
    onToggleTaskNotification: (ResolvedTask, Boolean) -> Unit,
    onEditTaskClick: (ResolvedTask) -> Unit,
    onEditTransactionClick: (TransactionEntity) -> Unit
) {
    val headerFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy") }
    val timeFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val financeColors = LocalFinanceColors.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Day View Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackToMonth) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to Month")
                }
                Column {
                    Text(
                        text = date.format(headerFormatter),
                        style = MaterialTheme.typography.titleLarge
                    )
                    val completedCount = tasks.count { it.isDone }
                    Text(
                        text = "${tasks.size} tasks ($completedCount done) • ${dueBills.size} bills due",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviousDay) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous day")
                }
                IconButton(onClick = onNextDay) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Next day")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Bills Due on This Date (Displayed at the very top per spec)
            if (dueBills.isNotEmpty()) {
                item(key = "header_bills") {
                    Text(
                        text = "Bills Due Today",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(
                    items = dueBills,
                    key = { "bill_${it.billId}_${it.dueDate.toEpochDay()}" }
                ) { bill ->
                    val isPaid = bill.status == BillStatus.PAID
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isPaid) financeColors.paidBillContainer
                            else financeColors.pendingBillContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditBillClick(bill) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPaid) Icons.Outlined.CheckCircle else Icons.Outlined.Payments,
                                        contentDescription = null,
                                        tint = if (isPaid) financeColors.paidBill else financeColors.pendingBill,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = bill.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                val amountText = CurrencyFormatter.formatBillDisplay(bill, currencySymbol)
                                val typeLabel = if (bill.amountType == BillAmountType.RANGE && !isPaid) {
                                    "Range bill • $amountText"
                                } else if (isPaid) {
                                    "Paid • $amountText"
                                } else {
                                    "Fixed bill • $amountText"
                                }
                                Text(
                                    text = typeLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isPaid) financeColors.paidBill else financeColors.pendingBill
                                )
                                if (bill.description.isNotBlank()) {
                                    Text(
                                        text = bill.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            if (!isPaid) {
                                Button(
                                    onClick = { onMarkBillPaidClick(bill) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Text("Mark Paid")
                                }
                            } else {
                                TextButton(onClick = { onMarkBillUnpaidClick(bill) }) {
                                    Text("Undo")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Time-Slotted Chronological Tasks Section
            item(key = "header_tasks") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Day Timeline",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { onOpenQuickAdd(QuickAddTab.TASK) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Add Task") }
                        )
                        AssistChip(
                            onClick = { onOpenQuickAdd(QuickAddTab.EXPENSE) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Expense") }
                        )
                    }
                }
            }

            if (tasks.isEmpty()) {
                item(key = "empty_tasks") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No tasks scheduled for this day",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Add multiple time-slotted tasks, set reminders, or schedule recurring routines.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FilledTonalButton(onClick = { onOpenQuickAdd(QuickAddTab.TASK) }) {
                                Icon(Icons.Outlined.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Schedule Task")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = tasks,
                    key = { "task_${it.taskId}_${it.date.toEpochDay()}" }
                ) { task ->
                    TaskTimelineCard(
                        task = task,
                        timeFormatter = timeFormatter,
                        onToggleDone = { checked -> onToggleTaskDone(task, checked) },
                        onToggleNotification = { enabled -> onToggleTaskNotification(task, enabled) },
                        onClick = { onEditTaskClick(task) }
                    )
                }
            }

            // 3. Linked Money Activity on This Date
            if (dayTransactions.isNotEmpty()) {
                item(key = "header_day_tx") {
                    Text(
                        text = "Money Activity on This Day",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(
                    items = dayTransactions,
                    key = { "day_tx_${it.id}" }
                ) { tx ->
                    val isIncome = tx.type == TransactionType.INCOME
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditTransactionClick(tx) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.description,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                if (tx.linkedBillId != null) {
                                    Text(
                                        text = "Linked Bill Payment",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = CurrencyFormatter.format(
                                        amount = if (isIncome) tx.amount else -tx.amount,
                                        currency = currencySymbol,
                                        showPlusForPositive = true
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isIncome) financeColors.income else financeColors.expense
                                )
                                if (tx.balanceAfter != null) {
                                    Text(
                                        text = "Left: ${CurrencyFormatter.format(tx.balanceAfter, currencySymbol)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskTimelineCard(
    task: ResolvedTask,
    timeFormatter: DateTimeFormatter,
    onToggleDone: (Boolean) -> Unit,
    onToggleNotification: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (task.isDone) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (task.isDone) 0.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Time & Duration Column
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(62.dp)
            ) {
                Text(
                    text = task.startTime.format(timeFormatter),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary
                )
                if (task.durationMinutes != null && task.durationMinutes > 0) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = formatDurationShort(task.durationMinutes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Checkbox(
                checked = task.isDone,
                onCheckedChange = onToggleDone
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface
                )

                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (task.repeatRule != RepeatRule.NONE) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Repeat,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        val repeatText = if (task.repeatRule == RepeatRule.CUSTOM) {
                            "Every ${task.customIntervalDays ?: 2} days"
                        } else {
                            task.repeatRule.label
                        }
                        Text(
                            text = repeatText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            IconButton(onClick = { onToggleNotification(!task.notifyEnabled) }) {
                Icon(
                    imageVector = if (task.notifyEnabled) Icons.Outlined.NotificationsActive
                    else Icons.Outlined.NotificationsOff,
                    contentDescription = "Toggle task notification",
                    tint = if (task.notifyEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

private fun formatDurationShort(minutes: Int): String {
    return if (minutes < 60) {
        "${minutes}m"
    } else if (minutes % 60 == 0) {
        "${minutes / 60}h"
    } else {
        "${minutes / 60}h ${minutes % 60}m"
    }
}
