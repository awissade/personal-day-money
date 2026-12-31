package com.personal.daymoney.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.personal.daymoney.data.local.AppDatabase
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.data.preferences.UserPreferencesRepository
import com.personal.daymoney.domain.logic.RecurrenceCalculator
import com.personal.daymoney.domain.model.RepeatRule
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    suspend fun syncTaskAlarm(task: TaskEntity) {
        val prefs = UserPreferencesRepository(context).preferencesFlow.first()
        if (!prefs.globalNotificationsEnabled || !prefs.taskNotificationsEnabled || !task.notifyEnabled) {
            cancelTaskAlarm(task.id)
            return
        }
        if (task.repeatRule == RepeatRule.NONE && task.isDone) {
            cancelTaskAlarm(task.id)
            return
        }

        val now = LocalDateTime.now()
        val nextTrigger = findNextTriggerDateTime(task, now)
        if (nextTrigger == null) {
            cancelTaskAlarm(task.id)
            return
        }

        val triggerMillis = nextTrigger.first
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val pendingIntent = buildTaskPendingIntent(
            taskId = task.id,
            occurrenceEpochDay = nextTrigger.second.toEpochDay()
        )

        val am = alarmManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
            }
        }
    }

    fun cancelTaskAlarm(taskId: Long) {
        val intent = Intent(context, TaskAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            taskRequestCode(taskId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager?.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    suspend fun rescheduleAllTaskAlarms() {
        val db = AppDatabase.getInstance(context)
        val tasks = db.taskDao().getAllTasksOnce()
        val prefs = UserPreferencesRepository(context).preferencesFlow.first()
        for (task in tasks) {
            if (!prefs.globalNotificationsEnabled || !prefs.taskNotificationsEnabled || !task.notifyEnabled) {
                cancelTaskAlarm(task.id)
            } else {
                syncTaskAlarm(task)
            }
        }
    }

    private fun findNextTriggerDateTime(
        task: TaskEntity,
        now: LocalDateTime
    ): Pair<LocalDateTime, LocalDate>? {
        val safeMinutes = task.startTimeMinutes.coerceIn(0, 23 * 60 + 59)
        val startTime = LocalTime.of(safeMinutes / 60, safeMinutes % 60)
        val startDate = now.toLocalDate()

        for (offset in 0..370) {
            val date = startDate.plusDays(offset.toLong())
            if (RecurrenceCalculator.taskOccursOnDate(task, date)) {
                val taskDateTime = LocalDateTime.of(date, startTime)
                val triggerDateTime = taskDateTime.minusMinutes(task.notifyMinutesBefore.toLong())
                if (triggerDateTime.isAfter(now)) {
                    return triggerDateTime to date
                }
            }
        }
        return null
    }

    private fun buildTaskPendingIntent(taskId: Long, occurrenceEpochDay: Long): PendingIntent {
        val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
            putExtra(TaskAlarmReceiver.EXTRA_TASK_ID, taskId)
            putExtra(TaskAlarmReceiver.EXTRA_OCCURRENCE_EPOCH_DAY, occurrenceEpochDay)
        }
        return PendingIntent.getBroadcast(
            context,
            taskRequestCode(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun taskRequestCode(taskId: Long): Int = (100_000L + (taskId % 800_000L)).toInt()
}
