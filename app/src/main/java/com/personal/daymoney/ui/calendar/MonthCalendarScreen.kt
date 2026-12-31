package com.personal.daymoney.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.daymoney.domain.logic.CurrencyFormatter
import com.personal.daymoney.domain.model.DayCalendarSummary
import com.personal.daymoney.ui.theme.LocalFinanceColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun MonthCalendarScreen(
    yearMonth: YearMonth,
    selectedDate: LocalDate,
    summaries: Map<LocalDate, DayCalendarSummary>,
    currencySymbol: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onDayClick: (LocalDate) -> Unit
) {
    val today = remember { LocalDate.now() }
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
    val financeColors = LocalFinanceColors.current
    val currencyBadge = remember(currencySymbol) { CurrencyFormatter.badgeLabel(currencySymbol) }

    val firstDayOfMonth = yearMonth.atDay(1)
    val leadingEmptyCells = firstDayOfMonth.dayOfWeek.value - 1 // Monday = 0 .. Sunday = 6
    val daysInMonth = yearMonth.lengthOfMonth()
    val totalCells = ((leadingEmptyCells + daysInMonth + 6) / 7) * 7

    val totalMonthTasks = remember(summaries) { summaries.values.sumOf { it.totalTasksCount } }
    val pendingMonthBills = remember(summaries) { summaries.values.sumOf { it.pendingBillsCount } }
    val paidMonthBills = remember(summaries) { summaries.values.sumOf { it.paidBillsCount } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Month Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviousMonth) {
                    Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous month")
                }
                Text(
                    text = yearMonth.format(monthFormatter),
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(onClick = onNextMonth) {
                    Icon(Icons.Outlined.ChevronRight, contentDescription = "Next month")
                }
            }

            AssistChip(
                onClick = onJumpToToday,
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Today,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("Today") }
            )
        }

        // Calendar Grid Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Weekday Header
                val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdays.forEach { dayName ->
                        Text(
                            text = dayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp)
                        )
                    }
                }

                // Weeks
                val weeksCount = totalCells / 7
                for (week in 0 until weeksCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (dayIdx in 0 until 7) {
                            val cellIndex = week * 7 + dayIdx
                            val dayNumber = cellIndex - leadingEmptyCells + 1
                            if (dayNumber in 1..daysInMonth) {
                                val cellDate = yearMonth.atDay(dayNumber)
                                val summary = summaries[cellDate]
                                DayGridCell(
                                    date = cellDate,
                                    isToday = cellDate == today,
                                    isSelected = cellDate == selectedDate,
                                    summary = summary,
                                    currencyBadge = currencyBadge,
                                    onClick = { onDayClick(cellDate) },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(64.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Legend & Monthly Snapshot
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Tap any day to open its timeline & pay due bills",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = "$totalMonthTasks tasks",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(financeColors.pendingBillContainer)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = currencyBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = financeColors.pendingBill
                            )
                        }
                        Text(
                            text = "$pendingMonthBills pending bills",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    if (paidMonthBills > 0) {
                        Text(
                            text = "• $paidMonthBills paid",
                            style = MaterialTheme.typography.bodyMedium,
                            color = financeColors.paidBill,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(72.dp))
    }
}

@Composable
private fun DayGridCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    summary: DayCalendarSummary?,
    currencyBadge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val shape = RoundedCornerShape(12.dp)

    val containerBg = when {
        isToday -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        isSelected -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }

    val borderModifier = when {
        isToday -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, shape)
        isSelected -> Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), shape)
        else -> Modifier
    }

    Column(
        modifier = modifier
            .height(64.dp)
            .clip(shape)
            .background(containerBg)
            .then(borderModifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top row: Day number + optional Bill due badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 2.dp)
            )

            if (summary != null && summary.hasBills) {
                val isPending = summary.hasPendingBills
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            if (isPending) financeColors.pendingBillContainer
                            else financeColors.paidBillContainer
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = currencyBadge,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPending) financeColors.pendingBill else financeColors.paidBill
                    )
                }
            }
        }

        // Bottom row: Task indicator dots
        val totalTasks = summary?.totalTasksCount ?: 0
        val completedTasks = summary?.completedTasksCount ?: 0
        if (totalTasks > 0) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 2.dp)
            ) {
                val dotsToShow = minOf(totalTasks, 3)
                val activeTasks = totalTasks - completedTasks
                for (i in 0 until dotsToShow) {
                    val isDotActive = i < activeTasks
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDotActive) MaterialTheme.colorScheme.primary
                                else financeColors.paidBill.copy(alpha = 0.7f)
                            )
                    )
                }
                if (totalTasks > 3) {
                    Text(
                        text = "+",
                        fontSize = 9.sp,
                        lineHeight = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(5.dp))
        }
    }
}
