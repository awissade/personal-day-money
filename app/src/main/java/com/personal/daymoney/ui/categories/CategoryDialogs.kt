package com.personal.daymoney.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.daymoney.data.local.entity.CategoryEntity
import com.personal.daymoney.domain.model.CategoryColorPalette
import com.personal.daymoney.domain.model.RepeatRule
import com.personal.daymoney.ui.components.ColorUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorDialog(
    existingCategory: CategoryEntity? = null,
    existingCount: Int = 0,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long,
        name: String,
        colorHex: String,
        defaultRecurrence: RepeatRule,
        defaultCustomIntervalDays: Int?
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    var name by remember(existingCategory) { mutableStateOf(existingCategory?.name ?: "") }
    var selectedColorHex by remember(existingCategory) {
        mutableStateOf(existingCategory?.colorHex ?: CategoryColorPalette.nextColor(existingCount))
    }
    // ONCE (RepeatRule.NONE) by default; optional toggle to MONTHLY, WEEKLY, DAILY, or CUSTOM below
    var defaultRecurrence by remember(existingCategory) {
        mutableStateOf(existingCategory?.defaultRecurrence ?: RepeatRule.NONE)
    }
    var customIntervalText by remember(existingCategory) {
        mutableStateOf((existingCategory?.defaultCustomIntervalDays ?: 7).toString())
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existingCategory == null) "New Category" else "Edit Category")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    label = { Text("Category Name") },
                    placeholder = { Text("e.g., Food, Room Rent, Electricity") },
                    isError = errorText != null,
                    supportingText = errorText?.let { err ->
                        { Text(err, color = MaterialTheme.colorScheme.error) }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Chart Color",
                    style = MaterialTheme.typography.titleMedium
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryColorPalette.colors.forEach { hex ->
                        val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                        val parsedColor = ColorUtils.parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(parsedColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedColorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected color",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Optional default recurrence section as you scroll down (ONCE by default)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Default Recurrence (Optional)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Defaults to Once. Pre-fills recurrence when adding a Bill in this category.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            RepeatRule.NONE,
                            RepeatRule.MONTHLY,
                            RepeatRule.WEEKLY,
                            RepeatRule.DAILY,
                            RepeatRule.CUSTOM
                        ).forEach { rule ->
                            FilterChip(
                                selected = defaultRecurrence == rule,
                                onClick = { defaultRecurrence = rule },
                                label = { Text(rule.categoryLabel) }
                            )
                        }
                    }

                    if (defaultRecurrence == RepeatRule.CUSTOM) {
                        OutlinedTextField(
                            value = customIntervalText,
                            onValueChange = { customIntervalText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Repeat every N days") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (existingCategory != null && onDelete != null) {
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = {
                            onDelete(existingCategory.id)
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Category")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        errorText = "Please enter a category name"
                        return@Button
                    }
                    onSave(
                        existingCategory?.id ?: 0L,
                        trimmed,
                        selectedColorHex,
                        defaultRecurrence,
                        customIntervalText.toIntOrNull()
                    )
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageCategoriesSheet(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSaveCategory: (
        existingId: Long,
        name: String,
        colorHex: String,
        defaultRecurrence: RepeatRule,
        defaultCustomIntervalDays: Int?
    ) -> Unit,
    onDeleteCategory: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manage Categories",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Reusable across Expenses, Bills, and Donut Stats",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New")
                }
            }

            if (categories.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No categories created yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Tap 'New' to add your custom categories (e.g., Food, Room Rent, Electricity, Internet) with distinct chart colors.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                categories.forEach { cat ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingCategory = cat }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(ColorUtils.parseHexColor(cat.colorHex))
                                )
                                Column {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val recLabel = if (cat.defaultRecurrence == RepeatRule.CUSTOM) {
                                        "Default: Every ${cat.defaultCustomIntervalDays ?: 7} days"
                                    } else {
                                        "Default: ${cat.defaultRecurrence.categoryLabel}"
                                    }
                                    Text(
                                        text = recLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row {
                                IconButton(onClick = { editingCategory = cat }) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Edit category",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Delete category",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showCreateDialog) {
        CategoryEditorDialog(
            existingCategory = null,
            existingCount = categories.size,
            onDismiss = { showCreateDialog = false },
            onSave = onSaveCategory
        )
    }

    editingCategory?.let { targetCat ->
        CategoryEditorDialog(
            existingCategory = targetCat,
            existingCount = categories.size,
            onDismiss = { editingCategory = null },
            onSave = onSaveCategory,
            onDelete = onDeleteCategory
        )
    }
}
