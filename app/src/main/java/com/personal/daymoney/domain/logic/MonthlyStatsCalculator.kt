package com.personal.daymoney.domain.logic

import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.MonthlyCarryoverEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.model.CategoryColorPalette
import com.personal.daymoney.domain.model.DonutSlice
import com.personal.daymoney.domain.model.DonutSliceKind
import com.personal.daymoney.domain.model.MonthlyCircleStats
import com.personal.daymoney.domain.model.TransactionType
import com.personal.daymoney.domain.model.TransactionWithSnapshot
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object MonthlyStatsCalculator {

    private val chronologicalComparator = compareBy<TransactionEntity> { it.dateEpochDay }
        .thenBy { if (it.type == TransactionType.INCOME) 0 else 1 }
        .thenBy { it.createdAt }
        .thenBy { it.id }

    /**
     * Deterministically computes `balanceAfter` for every transaction in a single month,
     * starting from `carryoverAmount` (when carryover is enabled for that month, otherwise 0.0).
     *
     * Example:
     * - Starting available = 10,000 THB (Income) -> pay 4,000 THB Rent -> balanceAfter = 6,000 THB.
     * - Pay another 6,000 THB -> balanceAfter = 0 THB.
     */
    fun computeChronologicalSnapshots(
        carryoverAmount: Double,
        monthTransactions: List<TransactionEntity>
    ): List<TransactionEntity> {
        var runningBalance = carryoverAmount.coerceAtLeast(0.0)
        return monthTransactions
            .sortedWith(chronologicalComparator)
            .map { tx ->
                runningBalance += if (tx.type == TransactionType.INCOME) tx.amount else -tx.amount
                tx.copy(balanceAfter = runningBalance)
            }
    }

    /**
     * Builds month-by-month circular stats (current month + active/historical months, newest first)
     * with accurate sequential carryover math, per-payment `balanceAfter` snapshots, and 360-degree donut arcs.
     */
    fun buildAllMonthlyStats(
        currentMonth: YearMonth,
        allTransactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        carryovers: List<MonthlyCarryoverEntity>
    ): List<MonthlyCircleStats> {
        val categoriesById = categories.associateBy { it.id }
        val carryoversByMonth = carryovers.associateBy { it.yearMonth }

        val txByMonth: Map<YearMonth, List<TransactionEntity>> = allTransactions.groupBy { tx ->
            YearMonth.from(LocalDate.ofEpochDay(tx.dateEpochDay))
        }

        // Collect all months to compute sequentially from earliest to latest
        val activeMonths = mutableSetOf<YearMonth>()
        activeMonths.add(currentMonth)
        activeMonths.addAll(txByMonth.keys)
        carryovers.filter { it.enabled }.forEach { c ->
            runCatching { YearMonth.parse(c.yearMonth) }.getOrNull()?.let { activeMonths.add(it) }
            runCatching { YearMonth.parse(c.sourceYearMonth) }.getOrNull()?.let { activeMonths.add(it) }
        }

        val earliest = activeMonths.minOrNull() ?: currentMonth
        val latest = maxOf(currentMonth, activeMonths.maxOrNull() ?: currentMonth)

        // Walk forward chronologically so each month's remaining balance is available to its successor
        val computedAscending = mutableListOf<MonthlyCircleStats>()
        var cursor = earliest
        var previousRemaining = 0.0

        while (!cursor.isAfter(latest)) {
            val monthKey = cursor.toString() // ISO "YYYY-MM"
            val nextMonthKey = cursor.plusMonths(1).toString()

            val carryoverRecord = carryoversByMonth[monthKey]
            val isCarryoverEnabled = carryoverRecord?.enabled == true
            val effectiveCarryover = if (isCarryoverEnabled) {
                // If previous month was computed directly before cursor and had positive rest, keep synced;
                // otherwise fall back to stored carryover amount.
                if (previousRemaining > 0.0) previousRemaining else carryoverRecord!!.amount.coerceAtLeast(0.0)
            } else {
                0.0
            }

            val nextCarryoverRecord = carryoversByMonth[nextMonthKey]
            val isCarriedToNext = nextCarryoverRecord?.enabled == true

            val rawMonthTx = txByMonth[cursor].orEmpty()
            val stats = buildSingleMonthStats(
                yearMonth = cursor,
                monthTransactions = rawMonthTx,
                categoriesById = categoriesById,
                carryoverFromPrevious = effectiveCarryover,
                carryoverEnabled = isCarryoverEnabled && effectiveCarryover > 0.0,
                previousMonthAvailableToCarry = previousRemaining,
                carriedToNextMonthEnabled = isCarriedToNext
            )

            // Only surface months that are currentMonth, have transactions, or have active carryover
            if (cursor == currentMonth || rawMonthTx.isNotEmpty() || stats.carryoverEnabled || isCarriedToNext) {
                computedAscending.add(stats)
            }

            previousRemaining = stats.remainingRest
            cursor = cursor.plusMonths(1)
        }

        return computedAscending.sortedByDescending { it.yearMonth }
    }

    fun buildSingleMonthStats(
        yearMonth: YearMonth,
        monthTransactions: List<TransactionEntity>,
        categoriesById: Map<Long, CategoryEntity>,
        carryoverFromPrevious: Double,
        carryoverEnabled: Boolean,
        previousMonthAvailableToCarry: Double = 0.0,
        carriedToNextMonthEnabled: Boolean = false
    ): MonthlyCircleStats {
        val cleanCarryover = if (carryoverEnabled) carryoverFromPrevious.coerceAtLeast(0.0) else 0.0
        val snapshots = computeChronologicalSnapshots(cleanCarryover, monthTransactions)

        val newIncome = snapshots
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }

        val totalAvailable = newIncome + cleanCarryover

        val expenseSnapshots = snapshots.filter { it.type == TransactionType.EXPENSE }
        val totalSpent = expenseSnapshots.sumOf { it.amount }

        val rawNetRemaining = totalAvailable - totalSpent
        val remainingRest = max(0.0, rawNetRemaining)

        // Circle denominator represents Total Available (New Income + Carryover).
        // If user spent more than Total Available (or hasn't logged income yet), denominator expands to totalSpent
        // so category spending proportions still render cleanly around 360 degrees.
        val circleTotal = when {
            totalAvailable > 0.0 && totalSpent <= totalAvailable -> totalAvailable
            totalSpent > 0.0 -> totalSpent
            else -> 0.0
        }

        // Partition expenses by categoryId (null or deleted category -> Uncategorized)
        val expensesByCategoryKey: Map<Long?, List<TransactionEntity>> = expenseSnapshots.groupBy { tx ->
            tx.categoryId?.takeIf { categoriesById.containsKey(it) }
        }

        data class RawSegment(
            val id: String,
            val kind: DonutSliceKind,
            val categoryId: Long?,
            val label: String,
            val colorHex: String,
            val amount: Double,
            val transactions: List<TransactionWithSnapshot>
        )

        val rawSegments = mutableListOf<RawSegment>()

        // 1. Spending Category slices (ordered largest spent first)
        val categoryEntries = expensesByCategoryKey.entries
            .map { (catId, txList) ->
                val cat = catId?.let { categoriesById[it] }
                val sum = txList.sumOf { it.amount }
                val txViews = txList
                    .sortedWith(compareByDescending<TransactionEntity> { it.dateEpochDay }.thenByDescending { it.createdAt }.thenByDescending { it.id })
                    .map { tx ->
                        TransactionWithSnapshot(
                            transaction = tx,
                            balanceAfter = tx.balanceAfter ?: 0.0,
                            categoryName = cat?.name,
                            categoryColorHex = cat?.colorHex
                        )
                    }
                if (cat != null) {
                    RawSegment(
                        id = "cat_${cat.id}",
                        kind = DonutSliceKind.CATEGORY,
                        categoryId = cat.id,
                        label = cat.name,
                        colorHex = cat.colorHex,
                        amount = sum,
                        transactions = txViews
                    )
                } else {
                    RawSegment(
                        id = "uncategorized",
                        kind = DonutSliceKind.UNCATEGORIZED,
                        categoryId = null,
                        label = "Uncategorized",
                        colorHex = CategoryColorPalette.UNCATEGORIZED_HEX,
                        amount = sum,
                        transactions = txViews
                    )
                }
            }
            .filter { it.amount > 0.0 }
            .sortedByDescending { it.amount }

        rawSegments.addAll(categoryEntries)

        // 2. Remaining / Unspent Balance slices:
        // Separate Remaining New Income (Green) from Previous-Month Carryover (Distinct Sky Blue)
        // so e.g. 10,000 new income + 1,000 carryover = 11,000 circle displays both distinctly!
        if (remainingRest > 0.0001) {
            val carryoverRemaining = min(cleanCarryover, remainingRest)
            val newIncomeRemaining = max(0.0, remainingRest - carryoverRemaining)

            val incomeTxViews = snapshots
                .filter { it.type == TransactionType.INCOME }
                .sortedByDescending { it.dateEpochDay }
                .map { tx ->
                    TransactionWithSnapshot(
                        transaction = tx,
                        balanceAfter = tx.balanceAfter ?: 0.0,
                        categoryName = "Income",
                        categoryColorHex = CategoryColorPalette.UNSPENT_INCOME_HEX
                    )
                }

            if (newIncomeRemaining > 0.0001) {
                rawSegments.add(
                    RawSegment(
                        id = "remaining_income",
                        kind = DonutSliceKind.REMAINING_INCOME,
                        categoryId = null,
                        label = "Remaining Income",
                        colorHex = CategoryColorPalette.UNSPENT_INCOME_HEX,
                        amount = newIncomeRemaining,
                        transactions = incomeTxViews
                    )
                )
            }

            if (carryoverRemaining > 0.0001) {
                rawSegments.add(
                    RawSegment(
                        id = "carryover",
                        kind = DonutSliceKind.CARRYOVER,
                        categoryId = null,
                        label = "Carryover (${yearMonth.minusMonths(1)})",
                        colorHex = CategoryColorPalette.CARRYOVER_SLICE_HEX,
                        amount = carryoverRemaining,
                        transactions = emptyList()
                    )
                )
            }
        }

        // Convert raw segments into 360-degree DonutSlices starting at 12 o'clock (0f clockwise offset)
        val slices = mutableListOf<DonutSlice>()
        if (circleTotal > 0.0 && rawSegments.isNotEmpty()) {
            var currentStart = 0f
            rawSegments.forEachIndexed { index, seg ->
                val pctOfTotal = (seg.amount / circleTotal) * 100.0
                val pctOfSpent = if (
                    (seg.kind == DonutSliceKind.CATEGORY || seg.kind == DonutSliceKind.UNCATEGORIZED) &&
                    totalSpent > 0.0
                ) {
                    (seg.amount / totalSpent) * 100.0
                } else {
                    0.0
                }
                val sweep = if (index == rawSegments.lastIndex) {
                    (360f - currentStart).coerceAtLeast(0f)
                } else {
                    ((seg.amount / circleTotal) * 360.0).toFloat().coerceIn(0f, 360f)
                }
                slices.add(
                    DonutSlice(
                        id = seg.id,
                        kind = seg.kind,
                        categoryId = seg.categoryId,
                        label = seg.label,
                        colorHex = seg.colorHex,
                        amount = seg.amount,
                        percentageOfTotal = pctOfTotal,
                        percentageOfSpent = pctOfSpent,
                        startAngleDegrees = currentStart,
                        sweepAngleDegrees = sweep,
                        transactions = seg.transactions
                    )
                )
                currentStart += sweep
            }
        }

        return MonthlyCircleStats(
            yearMonth = yearMonth,
            newIncome = newIncome,
            carryoverFromPrevious = cleanCarryover,
            carryoverEnabled = carryoverEnabled && cleanCarryover > 0.0,
            previousMonthAvailableToCarry = previousMonthAvailableToCarry.coerceAtLeast(0.0),
            carriedToNextMonthEnabled = carriedToNextMonthEnabled,
            totalAvailable = totalAvailable,
            totalSpent = totalSpent,
            remainingRest = remainingRest,
            rawNetRemaining = rawNetRemaining,
            slices = slices
        )
    }

    /**
     * Hit-tests a tap `(tapX, tapY)` against a donut ring centered at `(centerX, centerY)`
     * where slice `startAngleDegrees == 0f` corresponds to 12 o'clock (-90° in standard Canvas coordinates)
     * advancing clockwise.
     */
    fun hitTestDonutSlice(
        slices: List<DonutSlice>,
        tapX: Float,
        tapY: Float,
        centerX: Float,
        centerY: Float,
        innerRadius: Float,
        outerRadius: Float
    ): DonutSlice? {
        if (slices.isEmpty()) return null
        val dx = tapX - centerX
        val dy = tapY - centerY
        val dist = hypot(dx, dy)
        if (dist < innerRadius * 0.72f || dist > outerRadius * 1.18f) {
            return null
        }
        val rawCanvasAngle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val clockwiseFromTop = ((rawCanvasAngle + 90f) % 360f + 360f) % 360f

        return slices.firstOrNull { slice ->
            slice.sweepAngleDegrees > 0f &&
                clockwiseFromTop >= slice.startAngleDegrees &&
                clockwiseFromTop <= (slice.startAngleDegrees + slice.sweepAngleDegrees + 0.05f)
        }
    }
}
