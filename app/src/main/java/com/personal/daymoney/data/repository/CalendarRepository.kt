package com.personal.daymoney.data.repository

import com.personal.daymoney.data.local.dao.BillDao
import com.personal.daymoney.data.local.dao.TaskDao
import com.personal.daymoney.data.local.entity.TaskCompletionEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.domain.logic.RecurrenceCalculator
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.DayCalendarSummary
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.ResolvedTask
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.YearMonth

class CalendarRepository(
    private val taskDao: TaskDao,
    private val billDao: BillDao
) {

    fun observeMonthSummaries(yearMonth: YearMonth): Flow<Map<LocalDate, DayCalendarSummary>> {
        val firstDay = yearMonth.atDay(1)
        val lastDay = yearMonth.atEndOfMonth()
        val startEpoch = firstDay.toEpochDay()
        val endEpoch = lastDay.toEpochDay()

        return combine(
            taskDao.observeAllTasks(),
            taskDao.observeCompletionsInRange(startEpoch, endEpoch),
            billDao.observeActiveBills(),
            billDao.observeOccurrencesInRange(startEpoch, endEpoch)
        ) { tasks, completions, bills, billOccurrences ->
            val completionsByDateAndTask = completions.associateBy { it.dateEpochDay to it.taskId }
            val billOccByBillAndDate = billOccurrences.associateBy { it.billId to it.dueDateEpochDay }

            val summaries = LinkedHashMap<LocalDate, DayCalendarSummary>()
            val totalDays = yearMonth.lengthOfMonth()
            for (offset in 0 until totalDays) {
                val date = firstDay.plusDays(offset.toLong())
                val epoch = date.toEpochDay()

                var totalTasks = 0
                var completedTasks = 0
                for (task in tasks) {
                    if (RecurrenceCalculator.taskOccursOnDate(task, date)) {
                        totalTasks++
                        val done = if (task.repeatRule == RepeatRule.NONE) {
                            completionsByDateAndTask[epoch to task.id]?.isCompleted ?: task.isDone
                        } else {
                            completionsByDateAndTask[epoch to task.id]?.isCompleted ?: false
                        }
                        if (done) completedTasks++
                    }
                }

                val dayBills = RecurrenceCalculator.resolveBillsForDate(date, bills, billOccByBillAndDate)
                val pendingBills = dayBills.count { it.status == BillStatus.PENDING }
                val paidBills = dayBills.count { it.status == BillStatus.PAID }

                summaries[date] = DayCalendarSummary(
                    date = date,
                    totalTasksCount = totalTasks,
                    completedTasksCount = completedTasks,
                    pendingBillsCount = pendingBills,
                    paidBillsCount = paidBills
                )
            }
            summaries
        }
    }

    fun observeTasksForDate(date: LocalDate): Flow<List<ResolvedTask>> {
        val epoch = date.toEpochDay()
        return combine(
            taskDao.observeAllTasks(),
            taskDao.observeCompletionsForDate(epoch)
        ) { tasks, completions ->
            val completionMap = completions.associateBy { it.taskId }
            RecurrenceCalculator.resolveTasksForDate(date, tasks, completionMap)
        }
    }

    suspend fun saveTask(task: TaskEntity): Long {
        return if (task.id == 0L) {
            taskDao.insertTask(task)
        } else {
            taskDao.updateTask(task)
            task.id
        }
    }

    suspend fun toggleTaskDone(resolvedTask: ResolvedTask, isDone: Boolean) {
        val epochDay = resolvedTask.date.toEpochDay()
        taskDao.upsertCompletion(
            TaskCompletionEntity(
                taskId = resolvedTask.taskId,
                dateEpochDay = epochDay,
                isCompleted = isDone
            )
        )
        if (resolvedTask.repeatRule == RepeatRule.NONE) {
            taskDao.updateTask(resolvedTask.sourceTask.copy(isDone = isDone))
        }
    }

    suspend fun toggleTaskNotification(resolvedTask: ResolvedTask, enabled: Boolean) {
        taskDao.updateTask(resolvedTask.sourceTask.copy(notifyEnabled = enabled))
    }

    suspend fun deleteTask(taskId: Long) {
        taskDao.deleteTaskById(taskId)
    }

    suspend fun getAllTasksOnce(): List<TaskEntity> = taskDao.getAllTasksOnce()
}
