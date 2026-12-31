package com.personal.daymoney.data.repository

import androidx.room.withTransaction
import com.personal.daymoney.data.local.AppDatabase
import com.personal.daymoney.data.local.dao.BillDao
import com.personal.daymoney.data.local.dao.CarryoverDao
import com.personal.daymoney.data.local.dao.CategoryDao
import com.personal.daymoney.data.local.dao.TransactionDao
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.BillOccurrenceEntity
import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.MonthlyCarryoverEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.logic.MonthlyMoneyAggregator
import com.personal.daymoney.domain.logic.MonthlyStatsCalculator
import com.personal.daymoney.domain.logic.RecurrenceCalculator
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.MonthlyCircleStats
import com.personal.daymoney.domain.model.MonthlyMoneySummary
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.ResolvedBill
import com.personal.daymoney.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

class MoneyRepository(
    private val database: AppDatabase,
    private val billDao: BillDao = database.billDao(),
    private val transactionDao: TransactionDao = database.transactionDao(),
    private val categoryDao: CategoryDao = database.categoryDao(),
    private val carryoverDao: CarryoverDao = database.carryoverDao()
) {

    fun observeAllCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()

    fun observeAllBills(): Flow<List<BillEntity>> = billDao.observeAllBills()

    fun observeAllCarryovers(): Flow<List<MonthlyCarryoverEntity>> = carryoverDao.observeAllCarryovers()

    fun observeBillsForDate(date: LocalDate): Flow<List<ResolvedBill>> {
        val epoch = date.toEpochDay()
        return combine(
            billDao.observeActiveBills(),
            billDao.observeOccurrencesForDate(epoch),
            categoryDao.observeAllCategories()
        ) { bills, occurrences, categories ->
            val occMap = occurrences.associateBy { it.billId to it.dueDateEpochDay }
            val catMap = categories.associateBy { it.id }
            RecurrenceCalculator.resolveBillsForDate(date, bills, occMap, catMap)
        }
    }

    fun observeTransactionsForDate(date: LocalDate): Flow<List<TransactionEntity>> =
        transactionDao.observeTransactionsForDate(date.toEpochDay())

    fun observeMonthlySummary(yearMonth: YearMonth): Flow<MonthlyMoneySummary> {
        val startEpoch = yearMonth.atDay(1).toEpochDay()
        val endEpoch = yearMonth.atEndOfMonth().toEpochDay()

        return combine(
            billDao.observeActiveBills(),
            billDao.observeOccurrencesInRange(startEpoch, endEpoch),
            transactionDao.observeAllTransactions(),
            categoryDao.observeAllCategories(),
            carryoverDao.observeAllCarryovers()
        ) { bills, occurrences, allTransactions, categories, carryovers ->
            val catMap = categories.associateBy { it.id }
            val resolvedBills = RecurrenceCalculator.resolveBillsForMonth(
                yearMonth = yearMonth,
                bills = bills,
                occurrencesInMonth = occurrences,
                categoriesById = catMap
            )

            val allMonthlyStats = MonthlyStatsCalculator.buildAllMonthlyStats(
                currentMonth = yearMonth,
                allTransactions = allTransactions,
                categories = categories,
                carryovers = carryovers
            )
            val thisMonthStats = allMonthlyStats.firstOrNull { it.yearMonth == yearMonth }
            val effectiveCarryover = thisMonthStats?.carryoverFromPrevious ?: 0.0
            val isCarryoverEnabled = thisMonthStats?.carryoverEnabled ?: false
            val prevRemaining = thisMonthStats?.previousMonthAvailableToCarry ?: 0.0
            val nextCarryEnabled = thisMonthStats?.carriedToNextMonthEnabled ?: false

            val rawMonthTx = allTransactions.filter { it.dateEpochDay in startEpoch..endEpoch }
            val snapshotsById = MonthlyStatsCalculator
                .computeChronologicalSnapshots(effectiveCarryover, rawMonthTx)
                .associateBy { it.id }

            val enrichedMonthTx = rawMonthTx.map { tx ->
                snapshotsById[tx.id] ?: tx
            }

            MonthlyMoneyAggregator.aggregate(
                yearMonth = yearMonth,
                billsForMonth = resolvedBills,
                transactionsForMonth = enrichedMonthTx,
                carryoverIn = effectiveCarryover,
                carryoverEnabled = isCarryoverEnabled,
                previousMonthRemaining = prevRemaining,
                nextMonthCarryoverEnabled = nextCarryEnabled
            )
        }
    }

    fun observeAllMonthlyCircleStats(referenceMonth: YearMonth = YearMonth.now()): Flow<List<MonthlyCircleStats>> {
        return combine(
            transactionDao.observeAllTransactions(),
            categoryDao.observeAllCategories(),
            carryoverDao.observeAllCarryovers()
        ) { allTransactions, categories, carryovers ->
            MonthlyStatsCalculator.buildAllMonthlyStats(
                currentMonth = referenceMonth,
                allTransactions = allTransactions,
                categories = categories,
                carryovers = carryovers
            )
        }
    }

    // Category CRUD (No monthly budget caps per spec; defaultRecurrence = RepeatRule.NONE / ONCE)
    suspend fun saveCategory(category: CategoryEntity): Long {
        val clean = category.copy(
            name = category.name.trim(),
            defaultCustomIntervalDays = if (category.defaultRecurrence == RepeatRule.CUSTOM) {
                (category.defaultCustomIntervalDays ?: 7).coerceAtLeast(1)
            } else null
        )
        return if (clean.id == 0L) {
            categoryDao.insertCategory(clean)
        } else {
            categoryDao.updateCategory(clean)
            clean.id
        }
    }

    suspend fun deleteCategory(categoryId: Long) {
        categoryDao.deleteCategoryById(categoryId)
    }

    // Carryover Toggle ("Rest from Previous Month" -> targetMonth)
    suspend fun setCarryoverIntoMonth(
        targetMonth: YearMonth,
        enabled: Boolean,
        carryoverAmount: Double
    ) {
        val sourceMonth = targetMonth.minusMonths(1)
        database.withTransaction {
            if (enabled && carryoverAmount > 0.0) {
                carryoverDao.upsertCarryover(
                    MonthlyCarryoverEntity(
                        yearMonth = targetMonth.toString(),
                        sourceYearMonth = sourceMonth.toString(),
                        amount = carryoverAmount,
                        enabled = true,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else {
                carryoverDao.deleteCarryoverForMonth(targetMonth.toString())
            }
            recalculateBalancesFromMonthLocked(targetMonth)
        }
    }

    // Bills CRUD
    suspend fun saveBill(bill: BillEntity): Long {
        val normalizedMax = if (bill.amountType == BillAmountType.FIXED) {
            bill.amountMin
        } else {
            maxOf(bill.amountMin, bill.amountMax)
        }
        val normalizedMin = if (bill.amountType == BillAmountType.FIXED) {
            bill.amountMin
        } else {
            minOf(bill.amountMin, bill.amountMax)
        }
        val cleanBill = bill.copy(
            amountMin = normalizedMin,
            amountMax = normalizedMax
        )
        return if (cleanBill.id == 0L) {
            billDao.insertBill(cleanBill)
        } else {
            billDao.updateBill(cleanBill)
            cleanBill.id
        }
    }

    suspend fun deleteBill(billId: Long) {
        billDao.deleteBillById(billId)
    }

    // Transactions CRUD with automatic chronological `balanceAfter` recalculation
    suspend fun saveTransaction(transaction: TransactionEntity): Long {
        return database.withTransaction {
            val previousMonth = if (transaction.id > 0L) {
                transactionDao.getTransactionById(transaction.id)?.let { old ->
                    YearMonth.from(LocalDate.ofEpochDay(old.dateEpochDay))
                }
            } else null

            val savedId = if (transaction.id == 0L) {
                transactionDao.insertTransaction(transaction)
            } else {
                transactionDao.updateTransaction(transaction)
                transaction.id
            }

            val newMonth = YearMonth.from(LocalDate.ofEpochDay(transaction.dateEpochDay))
            val startRecalcMonth = if (previousMonth != null && previousMonth.isBefore(newMonth)) {
                previousMonth
            } else {
                newMonth
            }
            recalculateBalancesFromMonthLocked(startRecalcMonth)
            savedId
        }
    }

    suspend fun deleteTransaction(transactionId: Long) {
        database.withTransaction {
            val existing = transactionDao.getTransactionById(transactionId)
            transactionDao.deleteTransactionById(transactionId)
            if (existing != null) {
                val month = YearMonth.from(LocalDate.ofEpochDay(existing.dateEpochDay))
                recalculateBalancesFromMonthLocked(month)
            }
        }
    }

    /**
     * Marks a due bill occurrence as PAID with the exact paid amount, atomically records (or updates)
     * a linked EXPENSE transaction (inheriting `categoryId`), and computes `balanceAfter`.
     */
    suspend fun markBillPaid(
        resolvedBill: ResolvedBill,
        actualPaidAmount: Double,
        paidDate: LocalDate = resolvedBill.dueDate,
        note: String? = null
    ) {
        val dueEpoch = resolvedBill.dueDate.toEpochDay()
        val paidEpoch = paidDate.toEpochDay()
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Bill paid: ${resolvedBill.title}"

        database.withTransaction {
            val existingOcc = billDao.getOccurrence(resolvedBill.billId, dueEpoch)
            val existingTxId = existingOcc?.linkedTransactionId
            val existingTx = existingTxId?.let { transactionDao.getTransactionById(it) }

            val txId = if (existingTx != null) {
                transactionDao.updateTransaction(
                    existingTx.copy(
                        type = TransactionType.EXPENSE,
                        amount = actualPaidAmount,
                        dateEpochDay = paidEpoch,
                        linkedBillId = resolvedBill.billId,
                        categoryId = resolvedBill.categoryId ?: existingTx.categoryId,
                        description = cleanNote
                    )
                )
                existingTx.id
            } else {
                transactionDao.insertTransaction(
                    TransactionEntity(
                        type = TransactionType.EXPENSE,
                        amount = actualPaidAmount,
                        dateEpochDay = paidEpoch,
                        linkedBillId = resolvedBill.billId,
                        categoryId = resolvedBill.categoryId,
                        description = cleanNote
                    )
                )
            }

            if (existingOcc != null) {
                billDao.updateOccurrence(
                    existingOcc.copy(
                        status = BillStatus.PAID,
                        actualPaid = actualPaidAmount,
                        paidDateEpochDay = paidEpoch,
                        linkedTransactionId = txId
                    )
                )
            } else {
                billDao.insertOccurrence(
                    BillOccurrenceEntity(
                        billId = resolvedBill.billId,
                        dueDateEpochDay = dueEpoch,
                        status = BillStatus.PAID,
                        actualPaid = actualPaidAmount,
                        paidDateEpochDay = paidEpoch,
                        linkedTransactionId = txId
                    )
                )
            }

            if (resolvedBill.recurrenceRule == RepeatRule.NONE) {
                billDao.getBillById(resolvedBill.billId)?.let { bill ->
                    billDao.updateBill(
                        bill.copy(
                            status = BillStatus.PAID,
                            actualPaid = actualPaidAmount
                        )
                    )
                }
            }

            recalculateBalancesFromMonthLocked(YearMonth.from(paidDate))
        }
    }

    /**
     * Reverts a PAID bill occurrence back to PENDING, removes its auto-recorded expense transaction,
     * and recalculates `balanceAfter` snapshots for that month.
     */
    suspend fun markBillUnpaid(resolvedBill: ResolvedBill) {
        val dueEpoch = resolvedBill.dueDate.toEpochDay()
        database.withTransaction {
            val existingOcc = billDao.getOccurrence(resolvedBill.billId, dueEpoch)
            val oldPaidMonth = existingOcc?.paidDateEpochDay?.let {
                YearMonth.from(LocalDate.ofEpochDay(it))
            } ?: YearMonth.from(resolvedBill.dueDate)

            existingOcc?.linkedTransactionId?.let { txId ->
                transactionDao.deleteTransactionById(txId)
            }
            billDao.deleteOccurrence(resolvedBill.billId, dueEpoch)

            if (resolvedBill.recurrenceRule == RepeatRule.NONE) {
                billDao.getBillById(resolvedBill.billId)?.let { bill ->
                    billDao.updateBill(
                        bill.copy(
                            status = BillStatus.PENDING,
                            actualPaid = null
                        )
                    )
                }
            }

            recalculateBalancesFromMonthLocked(oldPaidMonth)
        }
    }

    /**
     * Recalculates and persists `balanceAfter` for `startMonth` (and cascades forward to any
     * consecutive month that has an active carryover enabled from its predecessor).
     */
    private suspend fun recalculateBalancesFromMonthLocked(startMonth: YearMonth) {
        var cursor = startMonth
        var safetyCounter = 0

        while (safetyCounter < 36) {
            safetyCounter++
            val carryRecord = carryoverDao.getCarryoverForMonth(cursor.toString())
            val effectiveCarryover = if (carryRecord?.enabled == true) {
                carryRecord.amount.coerceAtLeast(0.0)
            } else {
                0.0
            }

            val mStart = cursor.atDay(1).toEpochDay()
            val mEnd = cursor.atEndOfMonth().toEpochDay()
            val rawTx = transactionDao.getTransactionsInRangeChronologicalOnce(mStart, mEnd)
            val computed = MonthlyStatsCalculator.computeChronologicalSnapshots(effectiveCarryover, rawTx)

            val changed = computed.filterIndexed { idx, updated ->
                val prev = rawTx[idx].balanceAfter
                prev == null || abs(prev - (updated.balanceAfter ?: 0.0)) > 0.0001
            }
            if (changed.isNotEmpty()) {
                transactionDao.updateTransactions(changed)
            }

            val monthIncome = computed.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val monthSpent = computed.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            val newRemaining = (monthIncome + effectiveCarryover - monthSpent).coerceAtLeast(0.0)

            val nextMonth = cursor.plusMonths(1)
            val nextCarry = carryoverDao.getCarryoverForMonth(nextMonth.toString())
            if (nextCarry?.enabled == true) {
                if (newRemaining > 0.0) {
                    carryoverDao.upsertCarryover(
                        nextCarry.copy(
                            amount = newRemaining,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                } else {
                    carryoverDao.deleteCarryoverForMonth(nextMonth.toString())
                }
                cursor = nextMonth
            } else {
                break
            }
        }
    }
}
