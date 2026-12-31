package com.personal.daymoney.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personal.daymoney.data.local.AppDatabase
import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.CategoryEntity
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
import org.junit.Assert.assertNull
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

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var calendarRepository: CalendarRepository
    private lateinit var moneyRepository: MoneyRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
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
    fun `fresh database starts completely clean with zero hardcoded bills or categories`() = runTest {
        assertTrue(moneyRepository.observeAllBills().first().isEmpty())
        assertTrue(moneyRepository.observeAllCategories().first().isEmpty())
    }

    @Test
    fun `Category CRUD supports default ONCE recurrence vs MONTHLY and preserves transactions on delete`() = runTest {
        val foodId = moneyRepository.saveCategory(
            CategoryEntity(
                name = "Food",
                colorHex = "#FB8C00"
                // defaultRecurrence defaults to RepeatRule.NONE (ONCE)
            )
        )
        val rentId = moneyRepository.saveCategory(
            CategoryEntity(
                name = "Room Rent",
                colorHex = "#E53935",
                defaultRecurrence = RepeatRule.MONTHLY
            )
        )

        val categories = moneyRepository.observeAllCategories().first()
        assertEquals(2, categories.size)
        val food = categories.first { it.id == foodId }
        val rent = categories.first { it.id == rentId }
        assertEquals(RepeatRule.NONE, food.defaultRecurrence)
        assertEquals("Once", food.defaultRecurrence.categoryLabel)
        assertEquals(RepeatRule.MONTHLY, rent.defaultRecurrence)

        // Update Food color & name
        moneyRepository.saveCategory(food.copy(name = "Food & Drinks", colorHex = "#F59E0B"))
        assertEquals("Food & Drinks", database.categoryDao().getCategoryById(foodId)?.name)

        // Record an expense in Food & Drinks, then delete category -> expense survives with categoryId = null
        val txId = moneyRepository.saveTransaction(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                amount = 140.0,
                dateEpochDay = LocalDate.of(2026, 12, 10).toEpochDay(),
                categoryId = foodId,
                description = "Pad Thai & iced tea"
            )
        )
        moneyRepository.deleteCategory(foodId)

        val survivingTx = database.transactionDao().getTransactionById(txId)
        assertNotNull(survivingTx)
        assertEquals("Pad Thai & iced tea", survivingTx!!.description)
        assertNull(survivingTx.categoryId)
    }

    @Test
    fun `balanceAfter persists in SQLite and recalculates when earlier transactions or carryover change`() = runTest {
        val march = YearMonth.of(2026, 3)
        val april = YearMonth.of(2026, 4)

        val rentCatId = moneyRepository.saveCategory(
            CategoryEntity(name = "Room Rent", colorHex = "#E53935", defaultRecurrence = RepeatRule.MONTHLY)
        )

        // March: 10,000 income, 9,000 spent -> 1,000 remaining
        moneyRepository.saveTransaction(
            TransactionEntity(
                type = TransactionType.INCOME,
                amount = 10000.0,
                dateEpochDay = LocalDate.of(2026, 3, 1).toEpochDay(),
                description = "March Salary"
            )
        )
        moneyRepository.saveTransaction(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                amount = 9000.0,
                dateEpochDay = LocalDate.of(2026, 3, 20).toEpochDay(),
                description = "March Living"
            )
        )

        // April: 10,000 income, 4,000 Room Rent payment -> initially 6,000 left
        val aprilIncomeId = moneyRepository.saveTransaction(
            TransactionEntity(
                type = TransactionType.INCOME,
                amount = 10000.0,
                dateEpochDay = LocalDate.of(2026, 4, 1).toEpochDay(),
                description = "April Salary"
            )
        )
        val aprilRentTxId = moneyRepository.saveTransaction(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                amount = 4000.0,
                dateEpochDay = LocalDate.of(2026, 4, 23).toEpochDay(),
                categoryId = rentCatId,
                description = "April Room Rent"
            )
        )

        assertEquals(6000.0, database.transactionDao().getTransactionById(aprilRentTxId)!!.balanceAfter!!, 0.001)

        // User explicitly enables 1,000 THB carryover from March into April ->
        // Total available becomes 11,000, so balanceAfter after 4,000 Rent updates to 7,000!
        moneyRepository.setCarryoverIntoMonth(targetMonth = april, enabled = true, carryoverAmount = 1000.0)
        assertEquals(7000.0, database.transactionDao().getTransactionById(aprilRentTxId)!!.balanceAfter!!, 0.001)

        val aprilSummary = moneyRepository.observeMonthlySummary(april).first()
        assertEquals(11000.0, aprilSummary.totalAvailable, 0.001)
        assertEquals(7000.0, aprilSummary.netBalance, 0.001)

        // Now edit earlier April income from 10,000 to 3,000 (so available = 3,000 + 1,000 = 4,000) ->
        // Paying 4,000 Room Rent recalculates balanceAfter to 0.0!
        val existingIncome = database.transactionDao().getTransactionById(aprilIncomeId)!!
        moneyRepository.saveTransaction(existingIncome.copy(amount = 3000.0))
        assertEquals(0.0, database.transactionDao().getTransactionById(aprilRentTxId)!!.balanceAfter!!, 0.001)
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

        calendarRepository.toggleTaskDone(tasksDec23[1], true)

        val existingTask = database.taskDao().getTaskById(id1)
        assertNotNull(existingTask)
        calendarRepository.saveTask(existingTask!!.copy(title = "Updated Deep work block"))

        val afterEditDec23 = calendarRepository.observeTasksForDate(dec23).first()
        assertEquals("Updated Deep work block", afterEditDec23[1].title)
        assertTrue(afterEditDec23[1].isDone)

        val dec24Tasks = calendarRepository.observeTasksForDate(dec23.plusDays(1)).first()
        assertEquals(1, dec24Tasks.size)
        assertFalse(dec24Tasks[0].isDone)
    }

    @Test
    fun `MoneyRepository marks categorized range bill paid atomically with categoryId and balanceAfter`() = runTest {
        val dec2026 = YearMonth.of(2026, 12)
        val jan2027 = YearMonth.of(2027, 1)

        val elecCatId = moneyRepository.saveCategory(
            CategoryEntity(name = "Electricity", colorHex = "#F59E0B", defaultRecurrence = RepeatRule.MONTHLY)
        )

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
                categoryId = elecCatId,
                recurrenceRule = RepeatRule.MONTHLY
            )
        )
        moneyRepository.saveTransaction(
            TransactionEntity(
                type = TransactionType.INCOME,
                amount = 10000.0,
                dateEpochDay = LocalDate.of(2026, 12, 1).toEpochDay(),
                description = "December paycheck"
            )
        )

        val initialDec = moneyRepository.observeMonthlySummary(dec2026).first()
        assertEquals(4220.0, initialDec.pendingBillsMin, 0.001)
        assertEquals(5000.0, initialDec.pendingBillsMax, 0.001)

        val elecDec = initialDec.billsForMonth.first { it.title == "Electricity" }
        moneyRepository.markBillPaid(
            resolvedBill = elecDec,
            actualPaidAmount = 785.0,
            paidDate = LocalDate.of(2026, 12, 28),
            note = "PEA December bill"
        )

        val updatedDec = moneyRepository.observeMonthlySummary(dec2026).first()
        val recordedExpense = updatedDec.transactionsForMonth.first { it.type == TransactionType.EXPENSE }
        assertEquals("PEA December bill", recordedExpense.description)
        assertEquals(elecDec.billId, recordedExpense.linkedBillId)
        assertEquals(elecCatId, recordedExpense.categoryId)
        assertEquals(9215.0, recordedExpense.balanceAfter!!, 0.001)

        val janSummary = moneyRepository.observeMonthlySummary(jan2027).first()
        assertEquals(BillStatus.PENDING, janSummary.billsForMonth.first { it.title == "Electricity" }.status)
    }

    @Test
    fun `Room MIGRATION_1_2 upgrades v1 database cleanly preserving existing bills and transactions`() = runTest {
        val dbName = "migration_v1_to_v2_test.db"
        context.deleteDatabase(dbName)

        // 1. Build a v1 SQLite database matching exact v1.0.0 schema and seed rows
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            db.version = 1
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `tasks` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `title` TEXT NOT NULL,
                    `anchorDateEpochDay` INTEGER NOT NULL,
                    `startTimeMinutes` INTEGER NOT NULL,
                    `durationMinutes` INTEGER,
                    `description` TEXT NOT NULL,
                    `isDone` INTEGER NOT NULL,
                    `repeatRule` TEXT NOT NULL,
                    `customIntervalDays` INTEGER,
                    `endDateEpochDay` INTEGER,
                    `notifyEnabled` INTEGER NOT NULL,
                    `notifyMinutesBefore` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_anchorDateEpochDay` ON `tasks` (`anchorDateEpochDay`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `task_completions` (
                    `taskId` INTEGER NOT NULL,
                    `dateEpochDay` INTEGER NOT NULL,
                    `isCompleted` INTEGER NOT NULL,
                    PRIMARY KEY(`taskId`, `dateEpochDay`),
                    FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_completions_taskId` ON `task_completions` (`taskId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_task_completions_dateEpochDay` ON `task_completions` (`dateEpochDay`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `bills` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `title` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `anchorDueDateEpochDay` INTEGER NOT NULL,
                    `dueDayOfMonth` INTEGER NOT NULL,
                    `amountType` TEXT NOT NULL,
                    `amountMin` REAL NOT NULL,
                    `amountMax` REAL NOT NULL,
                    `actualPaid` REAL,
                    `status` TEXT NOT NULL,
                    `recurrenceRule` TEXT NOT NULL,
                    `customIntervalDays` INTEGER,
                    `notifyEnabled` INTEGER NOT NULL,
                    `notifyDaysBefore` INTEGER NOT NULL,
                    `isActive` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bills_anchorDueDateEpochDay` ON `bills` (`anchorDueDateEpochDay`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `bill_occurrences` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `billId` INTEGER NOT NULL,
                    `dueDateEpochDay` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `actualPaid` REAL,
                    `paidDateEpochDay` INTEGER,
                    `linkedTransactionId` INTEGER,
                    FOREIGN KEY(`billId`) REFERENCES `bills`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bill_occurrences_billId_dueDateEpochDay` ON `bill_occurrences` (`billId`, `dueDateEpochDay`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bill_occurrences_dueDateEpochDay` ON `bill_occurrences` (`dueDateEpochDay`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `transactions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `type` TEXT NOT NULL,
                    `amount` REAL NOT NULL,
                    `dateEpochDay` INTEGER NOT NULL,
                    `linkedBillId` INTEGER,
                    `description` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    FOREIGN KEY(`linkedBillId`) REFERENCES `bills`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_dateEpochDay` ON `transactions` (`dateEpochDay`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_linkedBillId` ON `transactions` (`linkedBillId`)")

            db.execSQL(
                """
                INSERT INTO `bills` (`id`, `title`, `description`, `anchorDueDateEpochDay`, `dueDayOfMonth`,
                    `amountType`, `amountMin`, `amountMax`, `actualPaid`, `status`, `recurrenceRule`,
                    `customIntervalDays`, `notifyEnabled`, `notifyDaysBefore`, `isActive`, `createdAt`)
                VALUES (1, 'Legacy Rent', 'v1 bill', 20810, 23, 'FIXED', 4000.0, 4000.0, NULL, 'PENDING', 'MONTHLY', NULL, 1, 1, 1, 1000)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO `transactions` (`id`, `type`, `amount`, `dateEpochDay`, `linkedBillId`, `description`, `createdAt`)
                VALUES (1, 'EXPENSE', 150.0, 20810, 1, 'Legacy Coffee', 2000)
                """.trimIndent()
            )
        } finally {
            db.close()
        }

        // 2. Open with Room v2 using ONLY MIGRATION_1_2 (NO fallbackToDestructiveMigration!)
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val migratedBill = migratedDb.billDao().getBillById(1L)
            assertNotNull(migratedBill)
            assertEquals("Legacy Rent", migratedBill!!.title)
            assertNull(migratedBill.categoryId)

            val migratedTx = migratedDb.transactionDao().getTransactionById(1L)
            assertNotNull(migratedTx)
            assertEquals("Legacy Coffee", migratedTx!!.description)
            assertNull(migratedTx.balanceAfter)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
