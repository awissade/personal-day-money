package com.personal.daymoney.data.repository

import androidx.room.withTransaction
import com.personal.daymoney.data.local.AppDatabase
import com.personal.daymoney.data.local.dao.BillDao
import com.personal.daymoney.data.local.dao.TransactionDao
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.BillOccurrenceEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.domain.logic.MonthlyMoneyAggregator
import com.personal.daymoney.domain.logic.RecurrenceCalculator
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.MonthlyMoneySummary
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.ResolvedBill
import com.personal.daymoney.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.YearMonth

class MoneyRepository(
    private val database: AppDatabase,
    private val billDao: BillDao = database.billDao(),
    private val transactionDao: TransactionDao = database.transactionDao()
) {

    fun observeAllBills(): Flow<List<BillEntity>> = billDao.observeAllBills()

    fun observeBillsForDate(date: LocalDate): Flow<List<ResolvedBill>> {
        val epoch = date.toEpochDay()
        return combine(
            billDao.observeActiveBills(),
            billDao.observeOccurrencesForDate(epoch)
        ) { bills, occurrences ->
            val occMap = occurrences.associateBy { it.billId to it.dueDateEpochDay }
            RecurrenceCalculator.resolveBillsForDate(date, bills, occMap)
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
            transactionDao.observeTransactionsInRange(startEpoch, endEpoch)
        ) { bills, occurrences, transactions ->
            val resolvedBills = RecurrenceCalculator.resolveBillsForMonth(
                yearMonth = yearMonth,
                bills = bills,
                occurrencesInMonth = occurrences
            )
            MonthlyMoneyAggregator.aggregate(
                yearMonth = yearMonth,
                billsForMonth = resolvedBills,
                transactionsForMonth = transactions
            )
        }
    }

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

    suspend fun saveTransaction(transaction: TransactionEntity): Long {
        return if (transaction.id == 0L) {
            transactionDao.insertTransaction(transaction)
        } else {
            transactionDao.updateTransaction(transaction)
            transaction.id
        }
    }

    suspend fun deleteTransaction(transactionId: Long) {
        transactionDao.deleteTransactionById(transactionId)
    }

    /**
     * Marks a due bill occurrence as PAID with the exact paid amount, and atomically records
     * (or updates) a linked EXPENSE transaction on paidDate.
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
        }
    }

    /**
     * Reverts a PAID bill occurrence back to PENDING and removes its auto-recorded expense transaction.
     */
    suspend fun markBillUnpaid(resolvedBill: ResolvedBill) {
        val dueEpoch = resolvedBill.dueDate.toEpochDay()
        database.withTransaction {
            val existingOcc = billDao.getOccurrence(resolvedBill.billId, dueEpoch)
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
        }
    }

    /**
     * Helper to seed the user's common example bills (Room Rent 4,000 fixed on 23rd, Electricity 220-1,000 range)
     * in 1 tap whenever desired.
     */
    suspend fun addStarterExampleBills(referenceMonth: YearMonth = YearMonth.now()) {
        val day23 = minOf(23, referenceMonth.lengthOfMonth())
        val due23 = referenceMonth.atDay(day23)
        val day28 = minOf(28, referenceMonth.lengthOfMonth())
        val due28 = referenceMonth.atDay(day28)

        saveBill(
            BillEntity(
                title = "Room Rent",
                description = "Monthly room rent due on the 23rd",
                anchorDueDateEpochDay = due23.toEpochDay(),
                dueDayOfMonth = 23,
                amountType = BillAmountType.FIXED,
                amountMin = 4000.0,
                amountMax = 4000.0,
                recurrenceRule = RepeatRule.MONTHLY,
                notifyEnabled = true,
                notifyDaysBefore = 2
            )
        )
        saveBill(
            BillEntity(
                title = "Electricity",
                description = "Monthly electricity utility bill",
                anchorDueDateEpochDay = due28.toEpochDay(),
                dueDayOfMonth = 28,
                amountType = BillAmountType.RANGE,
                amountMin = 220.0,
                amountMax = 1000.0,
                recurrenceRule = RepeatRule.MONTHLY,
                notifyEnabled = true,
                notifyDaysBefore = 1
            )
        )
    }
}
