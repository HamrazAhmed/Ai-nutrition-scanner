package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DietPlanItemEntity
import com.example.data.model.DietPlanWithItems
import com.example.ui.components.AppBottomNavigation
import com.example.ui.components.AppHeader
import com.example.ui.components.MacroDistributionBar
import com.example.ui.theme.CarbsColor
import com.example.ui.theme.Emerald30
import com.example.ui.theme.Emerald40
import com.example.ui.theme.FatColor
import com.example.ui.theme.ProteinColor
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.Screen

@Composable
fun DietPlanScreen(viewModel: AppViewModel) {
    val plans by viewModel.dietPlans.collectAsState()
    val activePlan by viewModel.activeDietPlan.collectAsState()
    val userPrefs by viewModel.userPreferences.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()
    val isGenerating by viewModel.isGeneratingDietPlan.collectAsState()

    var showAiDialog by remember { mutableStateOf(false) }
    var showCreateManualDialog by remember { mutableStateOf(false) }
    var editingMealItem by remember { mutableStateOf<DietPlanItemEntity?>(null) }
    var showAddMealDialog by remember { mutableStateOf(false) }
    var planToDelete by remember { mutableStateOf<DietPlanWithItems?>(null) }

    if (showCreateManualDialog) {
        CreateManualPlanDialog(
            defaultGoal = userPrefs.goal,
            onDismiss = { showCreateManualDialog = false },
            onCreate = { title, goal, targetCalories ->
                showCreateManualDialog = false
                viewModel.createManualDietPlan(title, goal, targetCalories) {
                    editingMealItem = null
                    showAddMealDialog = true
                }
            }
        )
    }

    if (showAiDialog) {
        AiDietPlanDialog(
            defaultGoal = userPrefs.goal,
            dietaryPreferences = userPrefs.dietaryPreferences,
            allergies = userPrefs.allergies,
            onDismiss = { showAiDialog = false },
            onGenerate = { goal, targetCalories, mealCount, customNotes ->
                showAiDialog = false
                viewModel.generateAiDietPlan(goal, targetCalories, mealCount, customNotes)
            }
        )
    }

    if (showAddMealDialog && activePlan != null) {
        val currentItems = activePlan!!.items
        val isEditing = editingMealItem != null
        AddEditMealDialog(
            existingItem = editingMealItem,
            nextSequenceNumber = currentItems.size + 1,
            maxSequenceNumber = if (isEditing) currentItems.size.coerceAtLeast(1) else currentItems.size + 1,
            recentProducts = allProducts,
            onDismiss = {
                showAddMealDialog = false
                editingMealItem = null
            },
            onSave = { slot, timeStr, timeMins, foodName, qty, seq, cal, p, c, f, notes ->
                viewModel.saveDietPlanMeal(
                    planId = activePlan!!.plan.id,
                    existingItemId = editingMealItem?.id,
                    mealSlot = slot,
                    scheduledTime = timeStr,
                    timeMinutes = timeMins,
                    foodName = foodName,
                    quantity = qty,
                    desiredSequence = seq,
                    calories = cal,
                    protein = p,
                    carbs = c,
                    fat = f,
                    notes = notes
                )
                showAddMealDialog = false
                editingMealItem = null
            }
        )
    }

    if (planToDelete != null) {
        val target = planToDelete!!
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            title = { Text("Delete Diet Plan?") },
            text = { Text("Remove \"${target.plan.title}\" and all its scheduled meals?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteDietPlan(target.plan.id)
                    planToDelete = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { planToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            AppHeader(
                title = "Diet Plan",
                canNavigateBack = false,
                actions = {
                    IconButton(
                        onClick = { showAiDialog = true },
                        modifier = Modifier.testTag("header_ai_diet_plan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Generate AI Diet Plan",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showCreateManualDialog = true },
                        modifier = Modifier.testTag("header_manual_diet_plan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "New Manual Diet Plan"
                        )
                    }
                }
            )
        },
        bottomBar = {
            AppBottomNavigation(
                currentScreen = Screen.DietPlan,
                onNavigate = { viewModel.navigateTo(it) }
            )
        },
        floatingActionButton = {
            if (activePlan != null) {
                FloatingActionButton(
                    onClick = {
                        editingMealItem = null
                        showAddMealDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_add_diet_meal")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Meal")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isGenerating) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Building your AI diet plan...",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Scheduling meal times, quantities, and sequence",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (plans.isEmpty() && !isGenerating) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    DietPlanEmptyHero(
                        onGenerateAi = { showAiDialog = true },
                        onCreateManual = { showCreateManualDialog = true }
                    )
                }
            } else if (activePlan != null) {
                // Plan Switcher Row
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(plans, key = { it.plan.id }) { planItem ->
                            val isSelected = planItem.plan.id == activePlan!!.plan.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.selectDietPlan(planItem.plan.id) },
                                leadingIcon = if (planItem.plan.isAiGenerated) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = "AI Generated",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(
                                        text = planItem.plan.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("plan_chip_${planItem.plan.id}")
                            )
                        }
                    }
                }

                // Active Plan Overview & Macro Totals
                item {
                    ActiveDietPlanSummaryCard(
                        planWithItems = activePlan!!,
                        onSortByTime = { viewModel.sortDietPlanByTime(activePlan!!.plan.id) },
                        onResetChecks = { viewModel.resetDietPlanChecklist(activePlan!!.plan.id) },
                        onDeletePlan = { planToDelete = activePlan }
                    )
                }

                // Quick action buttons for adding manually or generating another AI plan
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAiDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_generate_ai_plan_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Plan")
                        }
                        Button(
                            onClick = {
                                editingMealItem = null
                                showAddMealDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_meal_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Meal")
                        }
                    }
                }

                // Sequence Section Title
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily Meal Sequence (${activePlan!!.items.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Use arrows to reorder",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (activePlan!!.items.isEmpty()) {
                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RestaurantMenu,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No meals in this plan yet",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Add meals with scheduled time, quantity, and sequence order.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(onClick = {
                                    editingMealItem = null
                                    showAddMealDialog = true
                                }) {
                                    Text("Add First Meal")
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(activePlan!!.items, key = { _, item -> item.id }) { index, item ->
                        DietMealSequenceCard(
                            item = item,
                            isFirst = index == 0,
                            isLast = index == activePlan!!.items.lastIndex,
                            onToggleCompleted = { checked ->
                                viewModel.toggleMealCompleted(item.id, checked)
                            },
                            onMoveUp = {
                                viewModel.moveDietPlanItem(activePlan!!.plan.id, item.id, -1)
                            },
                            onMoveDown = {
                                viewModel.moveDietPlanItem(activePlan!!.plan.id, item.id, 1)
                            },
                            onEdit = {
                                editingMealItem = item
                                showAddMealDialog = true
                            },
                            onDelete = {
                                viewModel.deleteDietPlanItem(activePlan!!.plan.id, item.id)
                            }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun DietPlanEmptyHero(
    onGenerateAi: () -> Unit,
    onCreateManual: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diet_plan_empty_hero"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Emerald40, Emerald30)))
                    .padding(22.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.RestaurantMenu,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Build Your Daily Diet Plan",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Organize every meal with exact time, portion quantity, and step-by-step sequence — manually or generated by AI.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onGenerateAi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("empty_generate_ai_plan_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate Diet Plan with AI", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onCreateManual,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("empty_create_manual_plan_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Manual Diet Plan", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ActiveDietPlanSummaryCard(
    planWithItems: DietPlanWithItems,
    onSortByTime: () -> Unit,
    onResetChecks: () -> Unit,
    onDeletePlan: () -> Unit
) {
    val plan = planWithItems.plan
    val items = planWithItems.items
    val totalCalories = items.sumOf { it.calories ?: 0.0 }
    val totalProtein = items.sumOf { it.protein ?: 0.0 }
    val totalCarbs = items.sumOf { it.carbs ?: 0.0 }
    val totalFat = items.sumOf { it.fat ?: 0.0 }
    val completedCount = items.count { it.isCompleted }
    val progress = if (items.isNotEmpty()) completedCount.toFloat() / items.size.toFloat() else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_diet_plan_summary"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = plan.goal,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (plan.isAiGenerated) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = "AI Plan",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "AI",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = plan.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                IconButton(
                    onClick = onDeletePlan,
                    modifier = Modifier.testTag("delete_diet_plan_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete Plan",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Calorie & Macro Summary Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${totalCalories.toInt()} kcal planned",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (plan.targetCalories != null) {
                        Text(
                            text = "Target: ${plan.targetCalories} kcal/day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MacroMiniStat("P", "${totalProtein.toInt()}g", ProteinColor)
                    MacroMiniStat("C", "${totalCarbs.toInt()}g", CarbsColor)
                    MacroMiniStat("F", "${totalFat.toInt()}g", FatColor)
                }
            }

            if (totalProtein + totalCarbs + totalFat > 0.0) {
                Spacer(modifier = Modifier.height(12.dp))
                MacroDistributionBar(
                    proteinGrams = totalProtein,
                    carbsGrams = totalCarbs,
                    fatGrams = totalFat
                )
            }

            if (!plan.aiNotes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = plan.aiNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (items.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Progress: $completedCount / ${items.size} meals",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (items.size > 1) {
                            TextButton(onClick = onSortByTime) {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sort by Time", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (completedCount > 0) {
                            TextButton(onClick = onResetChecks) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}

@Composable
private fun MacroMiniStat(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = "$label $value",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DietMealSequenceCard(
    item: DietPlanItemEntity,
    isFirst: Boolean,
    isLast: Boolean,
    onToggleCompleted: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .testTag("diet_meal_card_${item.sequenceOrder}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isCompleted) 0.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Sequence Number Badge
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#${item.sequenceOrder}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Time + Meal Slot
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = "Scheduled Time",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = item.scheduledTime,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        Text(
                            text = item.mealSlot,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = item.foodName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Quantity: ${item.quantity}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Checkbox(
                    checked = item.isCompleted,
                    onCheckedChange = onToggleCompleted,
                    modifier = Modifier.testTag("meal_checkbox_${item.sequenceOrder}")
                )
            }

            if (!item.notes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Macros + Sequence & Edit Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (item.calories != null) {
                        Text(
                            text = "${item.calories.toInt()} kcal",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (item.protein != null || item.carbs != null || item.fat != null) {
                        Text(
                            text = "P:${item.protein?.toInt() ?: 0}g • C:${item.carbs?.toInt() ?: 0}g • F:${item.fat?.toInt() ?: 0}g",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = !isFirst,
                        modifier = Modifier.testTag("move_meal_up_${item.sequenceOrder}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowUpward,
                            contentDescription = "Move Earlier in Sequence",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = !isLast,
                        modifier = Modifier.testTag("move_meal_down_${item.sequenceOrder}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDownward,
                            contentDescription = "Move Later in Sequence",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_meal_${item.sequenceOrder}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit Meal",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_meal_${item.sequenceOrder}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Remove Meal",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
