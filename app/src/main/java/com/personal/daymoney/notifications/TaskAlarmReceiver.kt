package com.personal.daymoney.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personal.daymoney.data.local.AppDatabase
import com.personal.daymoney.data.preferences.UserPreferencesRepository
import com.personal.daymoney.domain.model.RepeatRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class TaskAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return
        val occurrenceEpochDay = intent.getLongExtra(
            EXTRA_OCCURRENCE_EPOCH_DAY,
            LocalDate.now().toEpochDay()
        )

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context).preferencesFlow.first()
                val db = AppDatabase.getInstance(context)
                val taskDao = db.taskDao()
                val task = taskDao.getTaskById(taskId) ?: return@launch

                if (prefs.globalNotificationsEnabled && prefs.taskNotificationsEnabled && task.notifyEnabled) {
                    val completion = taskDao.getCompletion(taskId, occurrenceEpochDay)
                    val isAlreadyDone = completion?.isCompleted
                        ?: (task.repeatRule == RepeatRule.NONE && task.isDone)

                    if (!isAlreadyDone) {
                        val safeMinutes = task.startTimeMinutes.coerceIn(0, 23 * 60 + 59)
                        val timeStr = LocalTime.of(safeMinutes / 60, safeMinutes % 60)
                            .format(DateTimeFormatter.ofPattern("HH:mm"))
                        val leadText = if (task.notifyMinutesBefore > 0) {
                            "Starts at $timeStr (in ${task.notifyMinutesBefore} min)"
                        } else {
                            "Scheduled for $timeStr"
                        }
                        val body = if (task.description.isNotBlank()) {
                            "$leadText • ${task.description}"
                        } else {
                            leadText
                        }

                        NotificationHelper.postNotification(
                            context = context,
                            channelId = NotificationHelper.CHANNEL_TASKS,
                            notificationId = (200_000L + (task.id % 700_000L)).toInt(),
                            title = task.title,
                            body = body
                        )
                    }
                }

                // Schedule next occurrence if recurring
                if (task.repeatRule != RepeatRule.NONE) {
                    ReminderScheduler(context).syncTaskAlarm(task)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_OCCURRENCE_EPOCH_DAY = "extra_occurrence_epoch_day"
    }
}
