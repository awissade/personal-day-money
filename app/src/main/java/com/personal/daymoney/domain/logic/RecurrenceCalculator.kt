package com.personal.daymoney.domain.logic

import com.personal.daymoney.data.local.entity.BillEntity
import com.personal.daymoney.data.local.entity.BillOccurrenceEntity
import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.data.local.entity.TaskCompletionEntity
import com.personal.daymoney.data.local.entity.TaskEntity
import com.personal.daymoney.domain.model.BillStatus
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.domain.model.ResolvedBill
import com.personal.daymoney.domain.model.ResolvedTask
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

object RecurrenceCalculator {

    fun occursOnDate(
        anchorDate: LocalDate,
        targetDate: LocalDate,
        repeatRule: RepeatRule,
        customIntervalDays: Int? = null,
        endDate: LocalDate? = null,
        preferredDayOfMonth: Int? = null
    ): Boolean {
        if (endDate != null && targetDate.isAfter(endDate)) return false

        return when (repeatRule) {
            RepeatRule.NONE -> targetDate == anchorDate
            RepeatRule.DAILY -> !targetDate.isBefore(anchorDate)
            RepeatRule.WEEKLY -> {
                if (targetDate.isBefore(anchorDate)) false
                else ChronoUnit.DAYS.between(anchorDate, targetDate) % 7L == 0L
            }
            RepeatRule.MONTHLY -> {
                val anchorMonth = YearMonth.from(anchorDate)
                val targetMonth = YearMonth.from(targetDate)
                if (targetMonth.isBefore(anchorMonth)) {
                    false
                } else {
                    val desiredDay = (preferredDayOfMonth ?: anchorDate.dayOfMonth).coerceIn(1, 31)
                    val clampedDay = minOf(desiredDay, targetMonth.lengthOfMonth())
                    val occurrenceInMonth = targetMonth.atDay(clampedDay)
                    targetDate == occurrenceInMonth &&
                        !targetDate.isBefore(anchorDate.withDayOfMonth(minOf(desiredDay, anchorMonth.lengthOfMonth())))
                }
            }
            RepeatRule.CUSTOM -> {
                if (targetDate.isBefore(anchorDate)) false
                else {
                    val step = (customIntervalDays ?: 1).coerceAtLeast(1).toLong()
                    ChronoUnit.DAYS.between(anchorDate, targetDate) % step == 0L
                }
            }
        }
    }

    fun taskOccursOnDate(task: TaskEntity, targetDate: LocalDate): Boolean {
        val anchor = LocalDate.ofEpochDay(task.anchorDateEpochDay)
        val end = task.endDateEpochDay?.let { LocalDate.ofEpochDay(it) }
        return occursOnDate(
            anchorDate = anchor,
            targetDate = targetDate,
            repeatRule = task.repeatRule,
            customIntervalDays = task.customIntervalDays,
            endDate = end
        )
    }

    fun billOccursOnDate(bill: BillEntity, targetDate: LocalDate): Boolean {
        if (!bill.isActive) return false
        val anchor = LocalDate.ofEpochDay(bill.anchorDueDateEpochDay)
        return occursOnDate(
            anchorDate = anchor,
            targetDate = targetDate,
            repeatRule = bill.recurrenceRule,
            customIntervalDays = bill.customIntervalDays,
            preferredDayOfMonth = if (bill.recurrenceRule == RepeatRule.MONTHLY) bill.dueDayOfMonth else null
        )
    }

    fun resolveTasksForDate(
        date: LocalDate,
        tasks: List<TaskEntity>,
        completionsForDate: Map<Long, TaskCompletionEntity>
    ): List<ResolvedTask> {
        return tasks
            .filter { taskOccursOnDate(it, date) }
            .map { task ->
                val isCompleted = if (task.repeatRule == RepeatRule.NONE) {
                    completionsForDate[task.id]?.isCompleted ?: task.isDone
                } else {
                    completionsForDate[task.id]?.isCompleted ?: false
                }
                val safeMinutes = task.startTimeMinutes.coerceIn(0, 23 * 60 + 59)
                ResolvedTask(
                    taskId = task.id,
                    title = task.title,
                    date = date,
                    startTime = LocalTime.of(safeMinutes / 60, safeMinutes % 60),
                    durationMinutes = task.durationMinutes,
                    description = task.description,
                    isDone = isCompleted,
                    repeatRule = task.repeatRule,
                    customIntervalDays = task.customIntervalDays,
                    notifyEnabled = task.notifyEnabled,
                    notifyMinutesBefore = task.notifyMinutesBefore,
                    sourceTask = task
                )
            }
            .sortedWith(compareBy<ResolvedTask> { it.startTime }.thenBy { it.taskId })
    }

    fun resolveBillsForDate(
        date: LocalDate,
        bills: List<BillEntity>,
        occurrencesByBillAndDate: Map<Pair<Long, Long>, BillOccurrenceEntity>,
        categoriesById: Map<Long, CategoryEntity> = emptyMap()
    ): List<ResolvedBill> {
        val epochDay = date.toEpochDay()
        return bills
            .filter { billOccursOnDate(it, date) }
            .map { bill ->
                val occ = occurrencesByBillAndDate[bill.id to epochDay]
                val status = occ?.status
                    ?: if (bill.recurrenceRule == RepeatRule.NONE) bill.status else BillStatus.PENDING
                val actualPaid = occ?.actualPaid
                    ?: if (bill.recurrenceRule == RepeatRule.NONE && bill.status == BillStatus.PAID) bill.actualPaid else null
                val category = bill.categoryId?.let { categoriesById[it] }
                ResolvedBill(
                    billId = bill.id,
                    occurrenceId = occ?.id,
                    title = bill.title,
                    description = bill.description,
                    dueDate = date,
                    amountType = bill.amountType,
                    amountMin = bill.amountMin,
                    amountMax = bill.amountMax,
                    actualPaid = actualPaid,
                    status = status,
                    paidDate = occ?.paidDateEpochDay?.let { LocalDate.ofEpochDay(it) },
                    linkedTransactionId = occ?.linkedTransactionId,
                    categoryId = category?.id ?: bill.categoryId,
                    categoryName = category?.name,
                    categoryColorHex = category?.colorHex,
                    recurrenceRule = bill.recurrenceRule,
                    customIntervalDays = bill.customIntervalDays,
                    notifyEnabled = bill.notifyEnabled,
                    notifyDaysBefore = bill.notifyDaysBefore,
                    sourceBill = bill
                )
            }
            .sortedWith(compareBy<ResolvedBill> { it.dueDate }.thenBy { it.billId })
    }

    fun resolveBillsForMonth(
        yearMonth: YearMonth,
        bills: List<BillEntity>,
        occurrencesInMonth: List<BillOccurrenceEntity>,
        categoriesById: Map<Long, CategoryEntity> = emptyMap()
    ): List<ResolvedBill> {
        val occMap = occurrencesInMonth.associateBy { it.billId to it.dueDateEpochDay }
        val result = mutableListOf<ResolvedBill>()
        val firstDay = yearMonth.atDay(1)
        val totalDays = yearMonth.lengthOfMonth()
        for (offset in 0 until totalDays) {
            val day = firstDay.plusDays(offset.toLong())
            result.addAll(resolveBillsForDate(day, bills, occMap, categoriesById))
        }
        return result.sortedWith(compareBy<ResolvedBill> { it.dueDate }.thenBy { it.billId })
    }
}
