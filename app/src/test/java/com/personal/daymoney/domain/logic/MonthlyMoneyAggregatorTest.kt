package com.personal.daymoney.domain.logic

import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.BillOccurrenceEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthlyMoneyAggregatorTest {

    @Test
    fun `aggregates FIXED and RANGE pending bills into exact min max range and formats custom currencies`() {
        val dec2026 = YearMonth.of(2026, 12)

        val rentBill = BillEntity(
            id = 1L,
            title = "Room Rent",
            anchorDueDateEpochDay = LocalDate.of(2026, 12, 23).toEpochDay(),
            dueDayOfMonth = 23,
            amountType = BillAmountType.FIXED,
            amountMin = 4000.0,
            amountMax = 4000.0,
            recurrenceRule = RepeatRule.MONTHLY
        )
        val electricityBill = BillEntity(
            id = 2L,
            title = "Electricity",
            anchorDueDateEpochDay = LocalDate.of(2026, 12, 28).toEpochDay(),
            dueDayOfMonth = 28,
            amountType = BillAmountType.RANGE,
            amountMin = 220.0,
            amountMax = 1000.0,
            recurrenceRule = RepeatRule.MONTHLY
        )

        val resolvedPending = RecurrenceCalculator.resolveBillsForMonth(
            yearMonth = dec2026,
            bills = listOf(rentBill, electricityBill),
            occurrencesInMonth = emptyList()
        )

        val transactions = listOf(
            TransactionEntity(
                id = 10L,
                type = TransactionType.INCOME,
                amount = 35000.0,
                dateEpochDay = LocalDate.of(2026, 12, 1).toEpochDay(),
                description = "Monthly salary"
            ),
            TransactionEntity(
                id = 11L,
                type = TransactionType.EXPENSE,
                amount = 1500.0,
                dateEpochDay = LocalDate.of(2026, 12, 5).toEpochDay(),
                description = "Food & coffee"
            )
        )

        val summary = MonthlyMoneyAggregator.aggregate(
            yearMonth = dec2026,
            billsForMonth = resolvedPending,
            transactionsForMonth = transactions
        )

        assertEquals(35000.0, summary.totalIncome, 0.001)
        assertEquals(1500.0, summary.totalExpenses, 0.001)
        assertEquals(33500.0, summary.netBalance, 0.001)
        assertEquals(2, summary.pendingBillsCount)
        assertEquals(4220.0, summary.pendingBillsMin, 0.001)
        assertEquals(5000.0, summary.pendingBillsMax, 0.001)
        assertEquals(0.0, summary.paidBillsTotal, 0.001)

        // Verify CurrencyFormatter across THB, ฿, USD, $, MAD
        assertEquals("4,220 – 5,000 THB", CurrencyFormatter.formatRange(summary.pendingBillsMin, summary.pendingBillsMax, "THB"))
        assertEquals("฿4,220 – ฿5,000", CurrencyFormatter.formatRange(summary.pendingBillsMin, summary.pendingBillsMax, "฿"))
        assertEquals("$4,000", CurrencyFormatter.format(4000.0, "$"))
        assertEquals("4,000 MAD", CurrencyFormatter.format(4000.0, "MAD"))

        // Now mark Electricity PAID at 640 THB
        val paidElecOccurrence = BillOccurrenceEntity(
            id = 100L,
            billId = 2L,
            dueDateEpochDay = LocalDate.of(2026, 12, 28).toEpochDay(),
            status = BillStatus.PAID,
            actualPaid = 640.0,
            paidDateEpochDay = LocalDate.of(2026, 12, 28).toEpochDay(),
            linkedTransactionId = 12L
        )
        val updatedTransactions = transactions + TransactionEntity(
            id = 12L,
            type = TransactionType.EXPENSE,
            amount = 640.0,
            dateEpochDay = LocalDate.of(2026, 12, 28).toEpochDay(),
            linkedBillId = 2L,
            description = "Bill paid: Electricity"
        )
        val resolvedAfterPay = RecurrenceCalculator.resolveBillsForMonth(
            yearMonth = dec2026,
            bills = listOf(rentBill, electricityBill),
            occurrencesInMonth = listOf(paidElecOccurrence)
        )

        val summaryAfterPay = MonthlyMoneyAggregator.aggregate(
            yearMonth = dec2026,
            billsForMonth = resolvedAfterPay,
            transactionsForMonth = updatedTransactions
        )

        assertEquals(1, summaryAfterPay.pendingBillsCount)
        assertEquals(4000.0, summaryAfterPay.pendingBillsMin, 0.001)
        assertEquals(4000.0, summaryAfterPay.pendingBillsMax, 0.001)
        assertEquals(1, summaryAfterPay.paidBillsCount)
        assertEquals(640.0, summaryAfterPay.paidBillsTotal, 0.001)
        assertEquals(2140.0, summaryAfterPay.totalExpenses, 0.001)
        assertEquals(32860.0, summaryAfterPay.netBalance, 0.001)
    }
}
