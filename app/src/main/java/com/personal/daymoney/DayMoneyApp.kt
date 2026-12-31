package com.personal.daymoney

import android.app.Application
import com.personal.daymoney.data.local.AppDatabase
import com.personal.daymoney.data.preferences.UserPreferencesRepository
import com.personal.daymoney.data.repository.CalendarRepository
import com.personal.daymoney.data.repository.MoneyRepository
import com.personal.daymoney.notifications.BillReminderWorker
import com.personal.daymoney.notifications.NotificationHelper
import com.personal.daymoney.notifications.ReminderScheduler

class AppContainer(context: Application) {
    val database: AppDatabase = AppDatabase.getInstance(context)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(context)
    val calendarRepository: CalendarRepository = CalendarRepository(
        taskDao = database.taskDao(),
        billDao = database.billDao()
    )
    val moneyRepository: MoneyRepository = MoneyRepository(database = database)
    val reminderScheduler: ReminderScheduler = ReminderScheduler(context)
}

class DayMoneyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        BillReminderWorker.enqueuePeriodic(this)
    }
}
