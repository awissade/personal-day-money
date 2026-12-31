package com.personal.daymoney.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.personal.daymoney.domain.model.AppPreferences
import com.personal.daymoney.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "day_money_settings")

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.dataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val GLOBAL_NOTIFICATIONS = booleanPreferencesKey("global_notifications")
        val TASK_NOTIFICATIONS = booleanPreferencesKey("task_notifications")
        val DEFAULT_TASK_MINUTES_BEFORE = intPreferencesKey("default_task_minutes_before")
        val BILL_NOTIFICATIONS = booleanPreferencesKey("bill_notifications")
        val DEFAULT_BILL_DAYS_BEFORE = intPreferencesKey("default_bill_days_before")
    }

    val preferencesFlow: Flow<AppPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.FOLLOW_SYSTEM.name
            val themeMode = runCatching { ThemeMode.valueOf(themeName) }
                .getOrDefault(ThemeMode.FOLLOW_SYSTEM)
            val currency = prefs[Keys.CURRENCY_SYMBOL]?.takeIf { it.isNotBlank() } ?: "THB"

            AppPreferences(
                themeMode = themeMode,
                currencySymbol = currency,
                globalNotificationsEnabled = prefs[Keys.GLOBAL_NOTIFICATIONS] ?: true,
                taskNotificationsEnabled = prefs[Keys.TASK_NOTIFICATIONS] ?: true,
                defaultTaskMinutesBefore = prefs[Keys.DEFAULT_TASK_MINUTES_BEFORE] ?: 15,
                billNotificationsEnabled = prefs[Keys.BILL_NOTIFICATIONS] ?: true,
                defaultBillDaysBefore = prefs[Keys.DEFAULT_BILL_DAYS_BEFORE] ?: 1
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCurrencySymbol(symbol: String) {
        val cleaned = symbol.trim().ifEmpty { "THB" }
        dataStore.edit { it[Keys.CURRENCY_SYMBOL] = cleaned }
    }

    suspend fun setGlobalNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.GLOBAL_NOTIFICATIONS] = enabled }
    }

    suspend fun setTaskNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.TASK_NOTIFICATIONS] = enabled }
    }

    suspend fun setDefaultTaskMinutesBefore(minutes: Int) {
        dataStore.edit { it[Keys.DEFAULT_TASK_MINUTES_BEFORE] = minutes.coerceIn(0, 1440) }
    }

    suspend fun setBillNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BILL_NOTIFICATIONS] = enabled }
    }

    suspend fun setDefaultBillDaysBefore(days: Int) {
        dataStore.edit { it[Keys.DEFAULT_BILL_DAYS_BEFORE] = days.coerceIn(0, 30) }
    }
}
