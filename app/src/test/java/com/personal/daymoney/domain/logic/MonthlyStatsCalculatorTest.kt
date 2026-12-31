package com.personal.daymoney.domain.logic

import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.MonthlyCarryoverEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.model.CategoryColorPalette
import com.personal.daymoney.domain.model.DonutSliceKind
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.cos
import kotlin.math.sin

class MonthlyStatsCalculatorTest {

    @Test
    fun `balanceAfter snapshots record exact remaining balance after each payment`() {
        // Example 1: 10,000 THB available -> pay 4,000 THB Room Rent -> 6,000 THB left
        val txList1 = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.INCOME,
                amount = 10000.0,
                dateEpochDay = LocalDate.of(2026, 4, 1).toEpochDay(),
                description = "Monthly Income",
                createdAt = 100L
            ),
            TransactionEntity(
                id = 2L,
                type = TransactionType.EXPENSE,
                amount = 4000.0,
                dateEpochDay = LocalDate.of(2026, 4, 23).toEpochDay(),
                description = "Room Rent",
                createdAt = 200L
            )
        )

        val snapshots1 = MonthlyStatsCalculator.computeChronologicalSnapshots(0.0, txList1)
        assertEquals(10000.0, snapshots1[0].balanceAfter!!, 0.001)
        assertEquals(6000.0, snapshots1[1].balanceAfter!!, 0.001)

        // Example 2: 4,000 THB available -> pay 4,000 THB -> 0 THB left
        val txList2 = listOf(
            TransactionEntity(
                id = 3L,
                type = TransactionType.INCOME,
                amount = 4000.0,
                dateEpochDay = LocalDate.of(2026, 5, 1).toEpochDay(),
                description = "Budget",
                createdAt = 100L
            ),
            TransactionEntity(
                id = 4L,
                type = TransactionType.EXPENSE,
                amount = 4000.0,
                dateEpochDay = LocalDate.of(2026, 5, 2).toEpochDay(),
                description = "Room Rent",
                createdAt = 200L
            )
        )
        val snapshots2 = MonthlyStatsCalculator.computeChronologicalSnapshots(0.0, txList2)
        assertEquals(0.0, snapshots2[1].balanceAfter!!, 0.001)
    }

    @Test
    fun `carryover adds previous month rest to next month totalAvailable and renders distinct donut slice`() {
        val march = YearMonth.of(2026, 3)
        val april = YearMonth.of(2026, 4)

        val rentCat = CategoryEntity(
            id = 1L,
            name = "Room Rent",
            colorHex = "#E53935",
            defaultRecurrence = RepeatRule.MONTHLY
        )
        val foodCat = CategoryEntity(
            id = 2L,
            name = "Food",
            colorHex = "#FB8C00",
            defaultRecurrence = RepeatRule.NONE // ONCE by default
        )

        val transactions = listOf(
            // March: 10,000 income, 9,000 spent -> 1,000 remaining
            TransactionEntity(
                id = 1L,
                type = TransactionType.INCOME,
                amount = 10000.0,
                dateEpochDay = LocalDate.of(2026, 3, 1).toEpochDay(),
                description = "March Salary"
            ),
            TransactionEntity(
                id = 2L,
                type = TransactionType.EXPENSE,
                amount = 9000.0,
                dateEpochDay = LocalDate.of(2026, 3, 15).toEpochDay(),
                categoryId = 1L,
                description = "March Expenses"
            ),
            // April: 10,000 new income + 4,000 Rent + 1,500 Food
            TransactionEntity(
                id = 3L,
                type = TransactionType.INCOME,
                amount = 10000.0,
                dateEpochDay = LocalDate.of(2026, 4, 1).toEpochDay(),
                description = "April Salary"
            ),
            TransactionEntity(
                id = 4L,
                type = TransactionType.EXPENSE,
                amount = 4000.0,
                dateEpochDay = LocalDate.of(2026, 4, 10).toEpochDay(),
                categoryId = 1L,
                description = "April Room Rent"
            ),
            TransactionEntity(
                id = 5L,
                type = TransactionType.EXPENSE,
                amount = 1500.0,
                dateEpochDay = LocalDate.of(2026, 4, 12).toEpochDay(),
                categoryId = 2L,
                description = "Pad Thai & iced tea"
            )
        )

        // 1. Without explicit carryover enabled -> April totalAvailable = 10,000 (not forced)
        val withoutCarry = MonthlyStatsCalculator.buildAllMonthlyStats(
            currentMonth = april,
            allTransactions = transactions,
            categories = listOf(rentCat, foodCat),
            carryovers = emptyList()
        )
        val aprilNoCarry = withoutCarry.first { it.yearMonth == april }
        assertEquals(1000.0, aprilNoCarry.previousMonthAvailableToCarry, 0.001)
        assertEquals(0.0, aprilNoCarry.carryoverFromPrevious, 0.001)
        assertEquals(10000.0, aprilNoCarry.totalAvailable, 0.001)

        // 2. With explicit carryover enabled for April -> 10,000 income + 1,000 carryover = 11,000 totalAvailable
        val carryovers = listOf(
            MonthlyCarryoverEntity(
                yearMonth = april.toString(),
                sourceYearMonth = march.toString(),
                amount = 1000.0,
                enabled = true
            )
        )
        val withCarry = MonthlyStatsCalculator.buildAllMonthlyStats(
            currentMonth = april,
            allTransactions = transactions,
            categories = listOf(rentCat, foodCat),
            carryovers = carryovers
        )
        val aprilStats = withCarry.first { it.yearMonth == april }
        assertEquals(11000.0, aprilStats.totalAvailable, 0.001)
        assertEquals(5500.0, aprilStats.totalSpent, 0.001)
        assertEquals(5500.0, aprilStats.remainingRest, 0.001)

        // Verify 4 distinct slices summing to 360 degrees:
        // Room Rent (4,000), Food (1,500), Remaining Income (4,500 green), Carryover (1,000 sky blue)
        assertEquals(4, aprilStats.slices.size)
        val totalSweep = aprilStats.slices.sumOf { it.sweepAngleDegrees.toDouble() }
        assertEquals(360.0, totalSweep, 0.05)

        val rentSlice = aprilStats.slices.first { it.label == "Room Rent" }
        assertEquals(DonutSliceKind.CATEGORY, rentSlice.kind)
        assertEquals((4000.0 / 11000.0) * 100.0, rentSlice.percentageOfTotal, 0.01)
        // Balance left right after paying 4,000 Rent out of 11,000 available = 7,000
        assertEquals(7000.0, rentSlice.transactions.first().balanceAfter, 0.001)

        val foodSlice = aprilStats.slices.first { it.label == "Food" }
        // Balance left right after paying 1,500 Food after Rent = 5,500
        assertEquals(5500.0, foodSlice.transactions.first().balanceAfter, 0.001)

        val greenSlice = aprilStats.slices.first { it.kind == DonutSliceKind.REMAINING_INCOME }
        assertEquals(CategoryColorPalette.UNSPENT_INCOME_HEX, greenSlice.colorHex)
        assertEquals(4500.0, greenSlice.amount, 0.001)

        val carrySlice = aprilStats.slices.first { it.kind == DonutSliceKind.CARRYOVER }
        assertEquals(CategoryColorPalette.CARRYOVER_SLICE_HEX, carrySlice.colorHex)
        assertEquals(1000.0, carrySlice.amount, 0.001)

        // Verify Canvas hit-testing hits the midpoint of the Room Rent slice
        val midClockwiseDeg = rentSlice.startAngleDegrees + (rentSlice.sweepAngleDegrees / 2f)
        val rad = Math.toRadians((midClockwiseDeg - 90f).toDouble())
        val tapX = 100f + (80f * cos(rad)).toFloat()
        val tapY = 100f + (80f * sin(rad)).toFloat()
        val hit = MonthlyStatsCalculator.hitTestDonutSlice(
            slices = aprilStats.slices,
            tapX = tapX,
            tapY = tapY,
            centerX = 100f,
            centerY = 100f,
            innerRadius = 60f,
            outerRadius = 98f
        )
        assertNotNull(hit)
        assertEquals("Room Rent", hit!!.label)
    }
}
