package com.personal.daymoney.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.personal.daymoney.domain.logic.CurrencyFormatter
import com.personal.daymoney.domain.logic.MonthlyStatsCalculator
import com.personal.daymoney.domain.model.DonutSlice
import com.personal.daymoney.domain.model.DonutSliceKind
import com.personal.daymoney.domain.model.MonthlyCircleStats
import com.personal.daymoney.ui.components.ColorUtils
import com.personal.daymoney.ui.theme.LocalFinanceColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StatsScreen(
    monthlyStatsList: List<MonthlyCircleStats>,
    currencySymbol: String,
    onOpenManageCategories: () -> Unit,
    onSetCarryoverIntoMonth: (targetMonth: YearMonth, enabled: Boolean, amount: Double) -> Unit
) {
    var inspectedSelection by remember { mutableStateOf<Pair<MonthlyCircleStats, DonutSlice>?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Monthly Stats",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Tap any colored ring slice or legend item to inspect",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(onClick = onOpenManageCategories) {
                Icon(
                    Icons.Outlined.Category,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Categories")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            items(
                items = monthlyStatsList,
                key = { "stats_month_${it.yearMonth}" }
            ) { monthStats ->
                MonthlyCircleCard(
                    stats = monthStats,
                    currencySymbol = currencySymbol,
                    selectedSliceId = inspectedSelection
                        ?.takeIf { it.first.yearMonth == monthStats.yearMonth }
                        ?.second?.id,
                    onSliceTapped = { slice ->
                        inspectedSelection = monthStats to slice
                    },
                    onToggleIncomingCarryover = { enable ->
                        val amt = if (monthStats.previousMonthAvailableToCarry > 0.0) {
                            monthStats.previousMonthAvailableToCarry
                        } else {
                            monthStats.carryoverFromPrevious
                        }
                        onSetCarryoverIntoMonth(monthStats.yearMonth, enable, amt)
                    },
                    onToggleOutgoingCarryover = { enable ->
                        onSetCarryoverIntoMonth(
                            monthStats.yearMonth.plusMonths(1),
                            enable,
                            monthStats.remainingRest
                        )
                    }
                )
            }
        }
    }

    inspectedSelection?.let { (monthStats, slice) ->
        SliceDetailBottomSheet(
            monthStats = monthStats,
            slice = slice,
            currencySymbol = currencySymbol,
            onDismiss = { inspectedSelection = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthlyCircleCard(
    stats: MonthlyCircleStats,
    currencySymbol: String,
    selectedSliceId: String?,
    onSliceTapped: (DonutSlice) -> Unit,
    onToggleIncomingCarryover: (Boolean) -> Unit,
    onToggleOutgoingCarryover: (Boolean) -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
    val shortMonthFormatter = remember { DateTimeFormatter.ofPattern("MMM yyyy") }
    val prevMonthLabel = stats.yearMonth.minusMonths(1).format(shortMonthFormatter)
    val nextMonthLabel = stats.yearMonth.plusMonths(1).format(shortMonthFormatter)

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Monthly Summary Header
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stats.yearMonth.format(monthFormatter),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryMetricBox(
                        label = "Available",
                        value = CurrencyFormatter.format(stats.totalAvailable, currencySymbol),
                        subLabel = if (stats.carryoverEnabled) {
                            "${CurrencyFormatter.formatNumber(stats.newIncome)} + ${CurrencyFormatter.formatNumber(stats.carryoverFromPrevious)} carry"
                        } else null,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricBox(
                        label = "Spent",
                        value = CurrencyFormatter.format(stats.totalSpent, currencySymbol),
                        valueColor = financeColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricBox(
                        label = "Remaining",
                        value = CurrencyFormatter.format(stats.rawNetRemaining, currencySymbol),
                        valueColor = if (stats.rawNetRemaining >= 0.0) financeColors.income else financeColors.expense,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Explicit Carryover Option FROM Previous Month (when available or currently enabled)
                if (stats.previousMonthAvailableToCarry > 0.0 || stats.carryoverEnabled) {
                    val carryAmt = if (stats.carryoverEnabled) {
                        stats.carryoverFromPrevious
                    } else {
                        stats.previousMonthAvailableToCarry
                    }
                    if (stats.carryoverEnabled) {
                        AssistChip(
                            onClick = { onToggleIncomingCarryover(false) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = ColorUtils.parseHexColor("#0284C7"),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    "Carried +${CurrencyFormatter.format(carryAmt, currencySymbol)} from $prevMonthLabel (Undo)"
                                )
                            }
                        )
                    } else {
                        OutlinedButton(
                            onClick = { onToggleIncomingCarryover(true) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Outlined.SubdirectoryArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Carry over ${CurrencyFormatter.format(carryAmt, currencySymbol)} from $prevMonthLabel"
                            )
                        }
                    }
                }
            }

            // 2. Custom Compose Canvas Donut Chart (Clean visual — no floating numbers/percentages on the ring)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val emptyRingColor = MaterialTheme.colorScheme.surfaceVariant

                Canvas(
                    modifier = Modifier
                        .size(220.dp)
                        .pointerInput(stats.slices) {
                            detectTapGestures { tapOffset ->
                                val strokePx = 36.dp.toPx()
                                val diameter = minOf(size.width, size.height).toFloat() - strokePx
                                val centerRadius = diameter / 2f
                                val innerR = centerRadius - strokePx / 2f
                                val outerR = centerRadius + strokePx / 2f
                                val hit = MonthlyStatsCalculator.hitTestDonutSlice(
                                    slices = stats.slices,
                                    tapX = tapOffset.x,
                                    tapY = tapOffset.y,
                                    centerX = size.width / 2f,
                                    centerY = size.height / 2f,
                                    innerRadius = innerR,
                                    outerRadius = outerR
                                )
                                if (hit != null) {
                                    onSliceTapped(hit)
                                }
                            }
                        }
                ) {
                    val baseStrokePx = 34.dp.toPx()
                    val selectedStrokePx = 40.dp.toPx()
                    val inset = selectedStrokePx / 2f + 4.dp.toPx()
                    val arcDiameter = minOf(size.width, size.height) - inset * 2f
                    val topLeft = Offset(
                        x = (size.width - arcDiameter) / 2f,
                        y = (size.height - arcDiameter) / 2f
                    )
                    val arcSize = Size(arcDiameter, arcDiameter)

                    if (stats.slices.isEmpty()) {
                        drawArc(
                            color = emptyRingColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = baseStrokePx, cap = StrokeCap.Butt)
                        )
                    } else {
                        val gapDegrees = if (stats.slices.size > 1) 1.4f else 0f
                        stats.slices.forEach { slice ->
                            val sliceColor = ColorUtils.parseHexColor(slice.colorHex)
                            val isSelected = slice.id == selectedSliceId
                            val effectiveGap = if (slice.sweepAngleDegrees > gapDegrees * 2f) gapDegrees else 0f
                            val drawStart = -90f + slice.startAngleDegrees + (effectiveGap / 2f)
                            val drawSweep = (slice.sweepAngleDegrees - effectiveGap).coerceAtLeast(0.5f)

                            drawArc(
                                color = sliceColor,
                                startAngle = drawStart,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(
                                    width = if (isSelected) selectedStrokePx else baseStrokePx,
                                    cap = StrokeCap.Butt
                                )
                            )
                        }
                    }
                }

                if (stats.slices.isEmpty()) {
                    Text(
                        text = "No activity yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 3. Compact Color Legend underneath (strictly Color Dot + Category/Slice Name; tap to inspect)
            if (stats.slices.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    stats.slices.forEach { slice ->
                        val isSelected = slice.id == selectedSliceId
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            1.5.dp,
                                            ColorUtils.parseHexColor(slice.colorHex),
                                            RoundedCornerShape(20.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onSliceTapped(slice) }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(ColorUtils.parseHexColor(slice.colorHex))
                            )
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 4. Carryover Action Button into Next Month (when Remaining > 0)
            if (stats.remainingRest > 0.0) {
                HorizontalDivider()
                if (stats.carriedToNextMonthEnabled) {
                    FilledTonalButton(
                        onClick = { onToggleOutgoingCarryover(false) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Carried ${CurrencyFormatter.format(stats.remainingRest, currencySymbol)} into $nextMonthLabel (Tap to undo)"
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = { onToggleOutgoingCarryover(true) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Outlined.SubdirectoryArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Carry over ${CurrencyFormatter.format(stats.remainingRest, currencySymbol)} into $nextMonthLabel"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricBox(
    label: String,
    value: String,
    subLabel: String? = null,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
        if (subLabel != null) {
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliceDetailBottomSheet(
    monthStats: MonthlyCircleStats,
    slice: DonutSlice,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val financeColors = LocalFinanceColors.current
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy") }
    val dayFormatter = remember { DateTimeFormatter.ofPattern("dd MMM yyyy") }
    val sliceColor = ColorUtils.parseHexColor(slice.colorHex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Color Dot + Category/Slice Name + Month
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(sliceColor)
                )
                Column {
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = monthStats.yearMonth.format(monthFormatter),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Total & % of Month's Total Summary Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        val amountLabel = when (slice.kind) {
                            DonutSliceKind.CATEGORY, DonutSliceKind.UNCATEGORIZED -> "Total Spent"
                            DonutSliceKind.REMAINING_INCOME -> "Unspent New Income"
                            DonutSliceKind.CARRYOVER -> "Carried Over Rest"
                        }
                        Text(
                            text = amountLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CurrencyFormatter.format(slice.amount, currencySymbol),
                            style = MaterialTheme.typography.headlineMedium,
                            color = sliceColor
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Share of Month",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f%%", slice.percentageOfTotal),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (
                            (slice.kind == DonutSliceKind.CATEGORY || slice.kind == DonutSliceKind.UNCATEGORIZED) &&
                            monthStats.totalAvailable > 0.0 &&
                            monthStats.totalSpent > 0.0
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f%% of spending", slice.percentageOfSpent),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Individual Transactions in this Category with Balance Left at That Exact Moment
            when (slice.kind) {
                DonutSliceKind.CARRYOVER -> {
                    Text(
                        text = "Carried over explicitly from ${monthStats.yearMonth.minusMonths(1).format(monthFormatter)}'s remaining balance.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    val sectionHeading = if (slice.kind == DonutSliceKind.REMAINING_INCOME) {
                        "Income Entries (${slice.transactions.size})"
                    } else {
                        "Transactions in ${slice.label} (${slice.transactions.size})"
                    }
                    Text(
                        text = sectionHeading,
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (slice.transactions.isEmpty()) {
                        Text(
                            text = "No transactions recorded.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        slice.transactions.forEach { item ->
                            val tx = item.transaction
                            val dateStr = LocalDate.ofEpochDay(tx.dateEpochDay).format(dayFormatter)
                            val isExpense = slice.kind != DonutSliceKind.REMAINING_INCOME

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = tx.description,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = dateStr,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = CurrencyFormatter.format(
                                                amount = if (isExpense) -tx.amount else tx.amount,
                                                currency = currencySymbol,
                                                showPlusForPositive = !isExpense
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isExpense) financeColors.expense else financeColors.income
                                        )
                                        Text(
                                            text = "Balance left: ${CurrencyFormatter.format(item.balanceAfter, currencySymbol)}",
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

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
