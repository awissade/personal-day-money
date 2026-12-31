package com.personal.daymoney.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.personal.daymoney.data.local.AppDatabase
import com.personal.daymoney.data.preferences.UserPreferencesRepository
import com.personal.daymoney.domain.logic.CurrencyFormatter
import com.personal.daymoney.domain.logic.RecurrenceCalculator
import com.personal.daymoney.domain.model.BillStatus
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

class BillReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesRepository(applicationContext).preferencesFlow.first()
        if (!prefs.globalNotificationsEnabled || !prefs.billNotificationsEnabled) {
            return Result.success()
        }

        val db = AppDatabase.getInstance(applicationContext)
        val billDao = db.billDao()
        val activeBills = billDao.getActiveBillsOnce().filter { it.notifyEnabled }
        if (activeBills.isEmpty()) return Result.success()

        val today = LocalDate.now()
        val horizonEnd = today.plusDays(14)
        val occurrences = billDao.getOccurrencesInRangeOnce(
            today.toEpochDay(),
            horizonEnd.toEpochDay()
        ).associateBy { it.billId to it.dueDateEpochDay }

        val stampPrefs = applicationContext.getSharedPreferences("bill_alert_stamps", Context.MODE_PRIVATE)

        for (offset in 0..14) {
            val checkDate = today.plusDays(offset.toLong())
            val resolvedBills = RecurrenceCalculator.resolveBillsForDate(checkDate, activeBills, occurrences)
            for (bill in resolvedBills) {
                if (bill.status != BillStatus.PENDING || !bill.notifyEnabled) continue
                val daysUntil = ChronoUnit.DAYS.between(today, bill.dueDate).toInt()
                if (daysUntil == bill.notifyDaysBefore || daysUntil == 0) {
                    val stampKey = "bill_${bill.billId}_due_${bill.dueDate.toEpochDay()}_ notified_${today.toEpochDay()}"
                    if (!stampPrefs.getBoolean(stampKey, false)) {
                        val amountText = CurrencyFormatter.formatBillDisplay(bill, prefs.currencySymbol)
                        val whenText = when (daysUntil) {
                            0 -> "Due today"
                            1 -> "Due tomorrow"
                            else -> "Due in $daysUntil days (${bill.dueDate})"
                        }
                        NotificationHelper.postNotification(
                            context = applicationContext,
                            channelId = NotificationHelper.CHANNEL_BILLS,
                            notificationId = (500_000L + (bill.billId * 31L + (bill.dueDate.toEpochDay() % 1000L)) % 400_000L).toInt(),
                            title = "Bill Reminder: ${bill.title}",
                            body = "$whenText • $amountText"
                        )
                        stampPrefs.edit().putBoolean(stampKey, true).apply()
                    }
                }
            }
        }

        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "daily_bill_due_reminder_worker"

        fun enqueuePeriodic(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<BillReminderWorker>(12, TimeUnit.HOURS)
                    .build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }

        fun runImmediateCheck(context: Context) {
            runCatching {
                val request = OneTimeWorkRequestBuilder<BillReminderWorker>().build()
                WorkManager.getInstance(context).enqueue(request)
            }
        }
    }
}
