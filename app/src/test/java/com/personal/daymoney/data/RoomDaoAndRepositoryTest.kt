package com.personal.daymoney.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personal.daymoney.data.local.AppDatabase
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.data.local.entity.TransactionEntity
import com.personal.daymoney.data.repository.CalendarRepository
import com.personal.daymoney.data.repository.MoneyRepository
import com.personal.daymoney.domain.model.BillAmountType
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class RoomDaoAndRepositoryTest {

    private lateinit var database: AppDatabase
    private lateinit var calendarRepository: CalendarRepository
    private lateinit var moneyRepository: MoneyRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        calendarRepository = CalendarRepository(database.taskDao(), database.billDao())
        moneyRepository = MoneyRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `CalendarRepository persists multiple tasks per day and preserves completions across edits`() = runTest {
        val dec23 = LocalDate.of(2026, 12, 23)

        val id1 = calendarRepository.saveTask(
            TaskEntity(
                title = "Deep work block",
                anchorDateEpochDay = dec23.toEpochDay(),
                startTimeMinutes = 10 * 60,
                durationMinutes = 90,
                repeatRule = RepeatRule.DAILY
            )
        )
        calendarRepository.saveTask(
            TaskEntity(
                title = "Morning espresso",
                anchorDateEpochDay = dec23.toEpochDay(),
                startTimeMinutes = 7 * 60 + 30,
                repeatRule = RepeatRule.NONE
            )
        )

        val tasksDec23 = calendarRepository.observeTasksForDate(dec23).first()
        assertEquals(2, tasksDec23.size)
        assertEquals("Morning espresso", tasksDec23[0].title)
        assertEquals("Deep work block", tasksDec23[1].title)

        // Mark recurring task done on Dec 23
        calendarRepository.toggleTaskDone(tasksDec23[1], true)

        // Edit the recurring task title -> must NOT wipe Dec 23 completion via cascade!
        val existingTask = database.taskDao().getTaskById(id1)
        assertNotNull(existingTask)
        calendarRepository.saveTask(existingTask!!.copy(title = "Updated Deep work block"))

        val afterEditDec23 = calendarRepository.observeTasksForDate(dec23).first()
        assertEquals("Updated Deep work block", afterEditDec23[1].title)
        assertTrue(afterEditDec23[1].isDone)

        // Dec 24 occurrence remains pending
        val dec24Tasks = calendarRepository.observeTasksForDate(dec23.plusDays(1)).first()
        assertEquals(1, dec24Tasks.size)
        assertFalse(dec24Tasks[0].isDone)
    }

    @Test
    fun `MoneyRepository marks range bill paid atomically creating linked expense and isolating monthly cycles`() = runTest {
        val dec2026 = YearMonth.of(2026, 12)
        val jan2027 = YearMonth.of(2027, 1)

        moneyRepository.saveBill(
            BillEntity(
                title = "Room Rent",
                anchorDueDateEpochDay = LocalDate.of(2026, 12, 23).toEpochDay(),
                dueDayOfMonth = 23,
                amountType = BillAmountType.FIXED,
                amountMin = 4000.0,
                amountMax = 4000.0,
                recurrenceRule = RepeatRule.MONTHLY
            )
        )
        moneyRepository.saveBill(
            BillEntity(
                title = "Electricity",
                anchorDueDateEpochDay = LocalDate.of(2026, 12, 28).toEpochDay(),
                dueDayOfMonth = 28,
                amountType = BillAmountType.RANGE,
                amountMin = 220.0,
                amountMax = 1000.0,
                recurrenceRule = RepeatRule.MONTHLY
            )
        )
        moneyRepository.saveTransaction(
            TransactionEntity(
                type = TransactionType.INCOME,
                amount = 50000.0,
                dateEpochDay = LocalDate.of(2026, 12, 1).toEpochDay(),
                description = "December paycheck"
            )
        )

        // Initial Dec 2026 summary: Pending range 4,220 .. 5,000
        val initialDec = moneyRepository.observeMonthlySummary(dec2026).first()
        assertEquals(4220.0, initialDec.pendingBillsMin, 0.001)
        assertEquals(5000.0, initialDec.pendingBillsMax, 0.001)
        assertEquals(0.0, initialDec.totalExpenses, 0.001)

        // Month calendar summary on Dec 23 shows 1 pending bill
        val calDec = calendarRepository.observeMonthSummaries(dec2026).first()
        assertEquals(1, calDec[LocalDate.of(2026, 12, 23)]?.pendingBillsCount)

        // Mark Electricity paid with exact amount 785.0 on Dec 28
        val elecDec = initialDec.billsForMonth.first { it.title == "Electricity" }
        moneyRepository.markBillPaid(
            resolvedBill = elecDec,
            actualPaidAmount = 785.0,
            paidDate = LocalDate.of(2026, 12, 28),
            note = "PEA December bill"
        )

        val updatedDec = moneyRepository.observeMonthlySummary(dec2026).first()
        assertEquals(1, updatedDec.pendingBillsCount)
        assertEquals(4000.0, updatedDec.pendingBillsMin, 0.001)
        assertEquals(4000.0, updatedDec.pendingBillsMax, 0.001)
        assertEquals(1, updatedDec.paidBillsCount)
        assertEquals(785.0, updatedDec.paidBillsTotal, 0.001)
        assertEquals(785.0, updatedDec.totalExpenses, 0.001)
        assertEquals(49215.0, updatedDec.netBalance, 0.001)

        val recordedExpense = updatedDec.transactionsForMonth.first { it.type == TransactionType.EXPENSE }
        assertEquals("PEA December bill", recordedExpense.description)
        assertEquals(elecDec.billId, recordedExpense.linkedBillId)

        // Next month (January 2027) must still have BOTH bills pending (4,220 .. 5,000)
        val janSummary = moneyRepository.observeMonthlySummary(jan2027).first()
        assertEquals(2, janSummary.pendingBillsCount)
        assertEquals(4220.0, janSummary.pendingBillsMin, 0.001)
        assertEquals(5000.0, janSummary.pendingBillsMax, 0.001)
        assertEquals(BillStatus.PENDING, janSummary.billsForMonth.first { it.title == "Electricity" }.status)

        // Undo payment in December -> restores pending range & removes auto-logged expense
        val paidElecDec = updatedDec.billsForMonth.first { it.title == "Electricity" }
        moneyRepository.markBillUnpaid(paidElecDec)

        val revertedDec = moneyRepository.observeMonthlySummary(dec2026).first()
        assertEquals(2, revertedDec.pendingBillsCount)
        assertEquals(4220.0, revertedDec.pendingBillsMin, 0.001)
        assertEquals(0.0, revertedDec.totalExpenses, 0.001)
    }
}
