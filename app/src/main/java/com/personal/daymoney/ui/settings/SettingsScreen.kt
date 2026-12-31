package com.personal.daymoney.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.daymoney.domain.logic.CurrencyFormatter
import com.personal.daymoney.domain.model.AppPreferences
import com.personal.daymoney.domain.model.ThemeMode
import com.personal.daymoney.notifications.NotificationHelper

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    onOpenManageCategories: () -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onCurrencyChanged: (String) -> Unit,
    onGlobalNotificationsChanged: (Boolean) -> Unit,
    onTaskNotificationsChanged: (Boolean) -> Unit,
    onDefaultTaskMinutesChanged: (Int) -> Unit,
    onBillNotificationsChanged: (Boolean) -> Unit,
    onDefaultBillDaysChanged: (Int) -> Unit
) {
    val context = LocalContext.current
    var hasSystemNotificationPerm by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSystemNotificationPerm = granted || NotificationHelper.hasNotificationPermission(context)
    }

    var currencyText by remember(preferences.currencySymbol) {
        mutableStateOf(preferences.currencySymbol)
    }

    LaunchedEffect(preferences.currencySymbol) {
        if (currencyText.trim() != preferences.currencySymbol) {
            currencyText = preferences.currencySymbol
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings & Customization",
            style = MaterialTheme.typography.headlineMedium
        )

        // 1. Theme Switcher (3 options applied immediately)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Appearance Theme", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Applies immediately across Calendar and Money Manager.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val modes = listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.FOLLOW_SYSTEM)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = preferences.themeMode == mode,
                            onClick = { onThemeModeChanged(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size)
                        ) {
                            Text(
                                text = when (mode) {
                                    ThemeMode.DARK -> "Dark"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.FOLLOW_SYSTEM -> "System"
                                }
                            )
                        }
                    }
                }
            }
        }

        // 2. Custom Currency Setting (Default THB / ฿)
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Currency Display", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Defaults to THB (฿). Type any currency code or symbol (e.g., THB, USD, MAD, ฿, $) to update formatting app-wide.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = currencyText,
                    onValueChange = { input ->
                        currencyText = input
                        if (input.isNotBlank()) {
                            onCurrencyChanged(input.trim())
                        }
                    },
                    label = { Text("Currency Code or Symbol") },
                    placeholder = { Text("THB") },
                    singleLine = true,
                    supportingText = {
                        val previewSingle = CurrencyFormatter.format(4000.0, currencyText.ifBlank { "THB" })
                        val previewRange = CurrencyFormatter.formatRange(220.0, 1000.0, currencyText.ifBlank { "THB" })
                        Text("Live preview: $previewSingle • Range: $previewRange")
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("THB", "฿", "USD", "$", "MAD", "EUR").forEach { preset ->
                        FilterChip(
                            selected = preferences.currencySymbol == preset,
                            onClick = {
                                currencyText = preset
                                onCurrencyChanged(preset)
                            },
                            label = { Text(preset) }
                        )
                    }
                }
            }
        }

        // 3. Granular Notification Controls
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Granular Notification Controls", style = MaterialTheme.typography.titleMedium)

                if (!hasSystemNotificationPerm) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Android Notification Permission Required",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Allow notifications so task schedule alerts and bill due reminders can appear on your phone.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Button(
                                        onClick = {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    ) {
                                        Text("Grant Permission")
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                ) {
                                    Text("System Settings")
                                }
                            }
                        }
                    }
                }

                // Master Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("All Notifications (Master)", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Global switch for all task and bill alerts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.globalNotificationsEnabled,
                        onCheckedChange = onGlobalNotificationsChanged
                    )
                }

                HorizontalDivider()

                // Task Alerts Toggle & Default Lead Time
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Task Schedule Alerts", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Notify at start time or X minutes before (also toggleable per task)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.taskNotificationsEnabled,
                        enabled = preferences.globalNotificationsEnabled,
                        onCheckedChange = onTaskNotificationsChanged
                    )
                }

                if (preferences.globalNotificationsEnabled && preferences.taskNotificationsEnabled) {
                    Text(
                        text = "Default lead time for new tasks:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            0 to "At start",
                            5 to "5m before",
                            15 to "15m before",
                            30 to "30m before",
                            60 to "1h before"
                        ).forEach { (mins, label) ->
                            FilterChip(
                                selected = preferences.defaultTaskMinutesBefore == mins,
                                onClick = { onDefaultTaskMinutesChanged(mins) },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Bill Due-Date Alerts Toggle & Default Lead Days
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bill Due-Date Alerts", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Remind ahead of pending bill due dates (also toggleable per bill)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.billNotificationsEnabled,
                        enabled = preferences.globalNotificationsEnabled,
                        onCheckedChange = onBillNotificationsChanged
                    )
                }

                if (preferences.globalNotificationsEnabled && preferences.billNotificationsEnabled) {
                    Text(
                        text = "Default reminder timing for new bills:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            0 to "On due date",
                            1 to "1 day before",
                            2 to "2 days before",
                            3 to "3 days before"
                        ).forEach { (days, label) ->
                            FilterChip(
                                selected = preferences.defaultBillDaysBefore == days,
                                onClick = { onDefaultBillDaysChanged(days) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Custom Categories Management Shortcut
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Custom Spending Categories", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Create, recolor, edit, or delete reusable categories for Bills, Expenses, and Monthly Donut Stats.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onOpenManageCategories) {
                    Text("Manage Categories")
                }
            }
        }

        // 5. Offline Privacy Guarantee Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "100% Offline & Private • v1.1.0",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "All calendar tasks, custom categories, bills, and money transactions stay strictly on your Samsung phone in a local Room SQLite database. Zero internet permission, zero cloud sync, zero ads.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(72.dp))
    }
}
