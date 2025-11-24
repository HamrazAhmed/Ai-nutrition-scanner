package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DietPlanItemEntity
import com.example.data.model.ProductEntity
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateManualPlanDialog(
    defaultGoal: String,
    onDismiss: () -> Unit,
    onCreate: (title: String, goal: String, targetCalories: Int?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedGoal by remember { mutableStateOf(defaultGoal.ifBlank { "Balanced Nutrition" }) }
    var caloriesText by remember { mutableStateOf("2000") }

    val goals = listOf("Higher Protein", "Weight Management", "Balanced Nutrition", "Lower Sugar", "Muscle Gain")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Create Manual Diet Plan",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Name your plan, then add meals with time, quantity, and sequence order.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Plan Name") },
                    placeholder = { Text("e.g., Weekday Clean Eating") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_plan_title_input")
                )

                Text(
                    text = "Primary Goal",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    goals.forEach { goal ->
                        FilterChip(
                            selected = selectedGoal == goal,
                            onClick = { selectedGoal = goal },
                            label = { Text(goal) }
                        )
                    }
                }

                OutlinedTextField(
                    value = caloriesText,
                    onValueChange = { caloriesText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Daily Target Calories (optional)") },
                    suffix = { Text("kcal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cal = caloriesText.toIntOrNull()
                    onCreate(title.ifBlank { "$selectedGoal Plan" }, selectedGoal, cal)
                },
                modifier = Modifier.testTag("confirm_create_manual_plan_button")
            ) {
                Text("Create Plan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiDietPlanDialog(
    defaultGoal: String,
    dietaryPreferences: List<String>,
    allergies: List<String>,
    onDismiss: () -> Unit,
    onGenerate: (goal: String, targetCalories: Int, mealCount: Int, customNotes: String) -> Unit
) {
    var selectedGoal by remember { mutableStateOf(defaultGoal.ifBlank { "Higher Protein" }) }
    var targetCalories by remember { mutableIntStateOf(2000) }
    var mealCount by remember { mutableIntStateOf(4) }
    var customNotes by remember { mutableStateOf("") }

    val goals = listOf("Higher Protein", "Weight Management", "Balanced Nutrition", "Lower Sugar", "Muscle Gain")
    val caloriePresets = listOf(1600, 1800, 2000, 2200, 2500)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Generate AI Diet Plan",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "AI builds a timed, portioned meal sequence tailored to your preferences.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (dietaryPreferences.isNotEmpty() || allergies.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            if (dietaryPreferences.isNotEmpty()) {
                                Text(
                                    text = "Diet: ${dietaryPreferences.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (allergies.isNotEmpty()) {
                                Text(
                                    text = "Avoiding: ${allergies.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Goal",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    goals.forEach { goal ->
                        FilterChip(
                            selected = selectedGoal == goal,
                            onClick = { selectedGoal = goal },
                            label = { Text(goal) }
                        )
                    }
                }

                Text(
                    text = "Daily Calorie Target",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    caloriePresets.forEach { cal ->
                        FilterChip(
                            selected = targetCalories == cal,
                            onClick = { targetCalories = cal },
                            label = { Text("$cal kcal") }
                        )
                    }
                }

                Text(
                    text = "Meals in Sequence",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 4, 5).forEach { count ->
                        FilterChip(
                            selected = mealCount == count,
                            onClick = { mealCount = count },
                            label = { Text("$count meals") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = customNotes,
                    onValueChange = { customNotes = it },
                    label = { Text("Custom Notes (optional)") },
                    placeholder = { Text("e.g., 10-min prep, no spicy food, high fiber") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_plan_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(selectedGoal, targetCalories, mealCount, customNotes) },
                modifier = Modifier.testTag("confirm_generate_ai_plan_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Generate & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditMealDialog(
    existingItem: DietPlanItemEntity?,
    nextSequenceNumber: Int,
    maxSequenceNumber: Int,
    recentProducts: List<ProductEntity>,
    onDismiss: () -> Unit,
    onSave: (
        mealSlot: String,
        scheduledTime: String,
        timeMinutes: Int,
        foodName: String,
        quantity: String,
        desiredSequence: Int,
        calories: Double?,
        protein: Double?,
        carbs: Double?,
        fat: Double?,
        notes: String?
    ) -> Unit
) {
    var foodName by remember { mutableStateOf(existingItem?.foodName ?: "") }
    var quantity by remember { mutableStateOf(existingItem?.quantity ?: "1 serving") }
    var mealSlot by remember { mutableStateOf(existingItem?.mealSlot ?: "Breakfast") }
    var timeMinutes by remember { mutableIntStateOf(existingItem?.timeMinutes ?: (8 * 60)) }
    var sequenceNumber by remember {
        mutableIntStateOf(existingItem?.sequenceOrder ?: nextSequenceNumber)
    }
    var caloriesText by remember { mutableStateOf(existingItem?.calories?.toInt()?.toString() ?: "") }
    var proteinText by remember { mutableStateOf(existingItem?.protein?.toString()?.removeSuffix(".0") ?: "") }
    var carbsText by remember { mutableStateOf(existingItem?.carbs?.toString()?.removeSuffix(".0") ?: "") }
    var fatText by remember { mutableStateOf(existingItem?.fat?.toString()?.removeSuffix(".0") ?: "") }
    var notes by remember { mutableStateOf(existingItem?.notes ?: "") }
    var showTimePicker by remember { mutableStateOf(false) }

    val mealSlots = listOf("Breakfast", "Morning Snack", "Lunch", "Afternoon Snack", "Dinner", "Evening")
    val quickQuantities = listOf("1 serving", "100g", "150g", "1 bowl", "1 cup")
    val quickTimes = listOf(
        "08:00 AM" to 8 * 60,
        "12:30 PM" to (12 * 60 + 30),
        "04:00 PM" to 16 * 60,
        "07:30 PM" to (19 * 60 + 30)
    )

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = (timeMinutes / 60).coerceIn(0, 23),
            initialMinute = (timeMinutes % 60).coerceIn(0, 59),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Meal Time", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                Button(onClick = {
                    timeMinutes = pickerState.hour * 60 + pickerState.minute
                    showTimePicker = false
                }) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingItem == null) "Add Meal to Plan" else "Edit Meal",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick-fill from scanned / saved products
                if (recentProducts.isNotEmpty() && existingItem == null) {
                    Text(
                        text = "Pick from Scanned Foods",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(recentProducts.take(8)) { prod ->
                            SuggestionChip(
                                onClick = {
                                    foodName = prod.name
                                    quantity = prod.servingSize ?: "1 serving"
                                    caloriesText = prod.nutritionFacts.calories?.toInt()?.toString() ?: ""
                                    proteinText = prod.nutritionFacts.protein?.toString()?.removeSuffix(".0") ?: ""
                                    carbsText = prod.nutritionFacts.carbohydrates?.toString()?.removeSuffix(".0") ?: ""
                                    fatText = prod.nutritionFacts.fat?.toString()?.removeSuffix(".0") ?: ""
                                },
                                label = { Text(prod.name, maxLines = 1) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = foodName,
                    onValueChange = { foodName = it },
                    label = { Text("Food / Meal Name *") },
                    placeholder = { Text("e.g., Oatmeal with Almonds & Chia") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meal_food_name_input")
                )

                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Quantity / Portion *") },
                    placeholder = { Text("e.g., 1 bowl (250g)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meal_quantity_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickQuantities.forEach { q ->
                        SuggestionChip(
                            onClick = { quantity = q },
                            label = { Text(q) }
                        )
                    }
                }

                // Scheduled Time & Sequence Number Row
                Text(
                    text = "Time & Sequence",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meal_time_picker_button")
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = "Pick Time", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(formatMinutesTo12Hour(timeMinutes))
                    }

                    // Sequence stepper
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (sequenceNumber > 1) sequenceNumber-- },
                                enabled = sequenceNumber > 1
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Earlier in sequence")
                            }
                            Text(
                                text = "#$sequenceNumber",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { if (sequenceNumber < maxSequenceNumber) sequenceNumber++ },
                                enabled = sequenceNumber < maxSequenceNumber
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Later in sequence")
                            }
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickTimes.forEach { (label, mins) ->
                        FilterChip(
                            selected = timeMinutes == mins,
                            onClick = { timeMinutes = mins },
                            label = { Text(label) }
                        )
                    }
                }

                Text(
                    text = "Meal Slot",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    mealSlots.forEach { slot ->
                        FilterChip(
                            selected = mealSlot == slot,
                            onClick = { mealSlot = slot },
                            label = { Text(slot) }
                        )
                    }
                }

                Text(
                    text = "Nutrition (optional)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = caloriesText,
                        onValueChange = { caloriesText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("kcal") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = proteinText,
                        onValueChange = { proteinText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("P (g)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = carbsText,
                        onValueChange = { carbsText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("C (g)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fatText,
                        onValueChange = { fatText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("F (g)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Prep Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        mealSlot,
                        formatMinutesTo12Hour(timeMinutes),
                        timeMinutes,
                        foodName,
                        quantity.ifBlank { "1 serving" },
                        sequenceNumber,
                        caloriesText.toDoubleOrNull(),
                        proteinText.toDoubleOrNull(),
                        carbsText.toDoubleOrNull(),
                        fatText.toDoubleOrNull(),
                        notes.ifBlank { null }
                    )
                },
                enabled = foodName.isNotBlank(),
                modifier = Modifier.testTag("save_meal_item_button")
            ) {
                Text(if (existingItem == null) "Save Meal" else "Update Meal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

fun formatMinutesTo12Hour(totalMinutes: Int): String {
    val normalized = ((totalMinutes % (24 * 60)) + (24 * 60)) % (24 * 60)
    val hour24 = normalized / 60
    val minute = normalized % 60
    val amPm = if (hour24 < 12) "AM" else "PM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%02d:%02d %s", hour12, minute, amPm)
}
