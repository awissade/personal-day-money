package com.personal.daymoney.domain.logic

import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.MonthlyMoneySummary
import com.personal.daymoney.domain.model.ResolvedBill
import com.personal.daymoney.domain.model.TransactionType
import java.time.YearMonth
import kotlin.math.max
import kotlin.math.min

object MonthlyMoneyAggregator {

    fun aggregate(
        yearMonth: YearMonth,
        billsForMonth: List<ResolvedBill>,
        transactionsForMonth: List<TransactionEntity>,
        carryoverIn: Double = 0.0,
        carryoverEnabled: Boolean = false,
        previousMonthRemaining: Double = 0.0,
        nextMonthCarryoverEnabled: Boolean = false
    ): MonthlyMoneySummary {
        val totalIncome = transactionsForMonth
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }

        val effectiveCarryover = if (carryoverEnabled) carryoverIn.coerceAtLeast(0.0) else 0.0
        val totalAvailable = totalIncome + effectiveCarryover

        val totalExpenses = transactionsForMonth
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }

        val netBalance = totalAvailable - totalExpenses

        val pendingBills = billsForMonth.filter { it.status == BillStatus.PENDING }
        val paidBills = billsForMonth.filter { it.status == BillStatus.PAID }

        val pendingMin = pendingBills.sumOf { bill ->
            when (bill.amountType) {
                BillAmountType.FIXED -> bill.amountMin
                BillAmountType.RANGE -> min(bill.amountMin, bill.amountMax)
            }
        }

        val pendingMax = pendingBills.sumOf { bill ->
            when (bill.amountType) {
                BillAmountType.FIXED -> bill.amountMin
                BillAmountType.RANGE -> max(bill.amountMin, bill.amountMax)
            }
        }

        val paidTotal = paidBills.sumOf { bill ->
            bill.actualPaid ?: bill.amountMin
        }

        return MonthlyMoneySummary(
            yearMonth = yearMonth,
            totalIncome = totalIncome,
            carryoverIn = effectiveCarryover,
            carryoverEnabled = carryoverEnabled && effectiveCarryover > 0.0,
            previousMonthRemaining = previousMonthRemaining.coerceAtLeast(0.0),
            nextMonthCarryoverEnabled = nextMonthCarryoverEnabled,
            totalAvailable = totalAvailable,
            totalExpenses = totalExpenses,
            netBalance = netBalance,
            pendingBillsMin = pendingMin,
            pendingBillsMax = pendingMax,
            pendingBillsCount = pendingBills.size,
            paidBillsTotal = paidTotal,
            paidBillsCount = paidBills.size,
            billsForMonth = billsForMonth,
            transactionsForMonth = transactionsForMonth
        )
    }
}
