package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppHeader
import com.example.ui.theme.Emerald40
import com.example.ui.viewmodel.AppViewModel

@Composable
fun OnboardingScreen(viewModel: AppViewModel) {
    val prefs by viewModel.userPreferences.collectAsState()

    var selectedGoal by remember(prefs.goal) { mutableStateOf(prefs.goal) }
    var selectedDiets by remember(prefs.dietaryPreferences) { mutableStateOf(prefs.dietaryPreferences) }
    var selectedAllergies by remember(prefs.allergies) { mutableStateOf(prefs.allergies) }

    Scaffold(
        topBar = {
            AppHeader(
                title = "Personalize Scanner",
                canNavigateBack = false,
                actions = {
                    TextButton(
                        onClick = { viewModel.completeOnboarding() },
                        modifier = Modifier.testTag("skip_onboarding_button")
                    ) {
                        Text("Skip")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Text(
                    text = "Tailor Your Nutrition Context",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "AI explanations will highlight what matters most to your routine. All preferences are optional and stored locally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Goal Selection Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "1. Primary Nutrition Goal",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        val goals = listOf(
                            "General Awareness",
                            "Higher Protein",
                            "Lower Sugar",
                            "Lower Sodium",
                            "Weight Management"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            goals.forEach { g ->
                                FilterChip(
                                    selected = selectedGoal == g,
                                    onClick = { selectedGoal = g },
                                    label = { Text(g) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Dietary Preferences
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "2. Dietary Preferences",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        val diets = listOf("Vegetarian", "Vegan", "Halal", "Gluten-Free", "Dairy-Free")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            diets.take(3).forEach { d ->
                                val isChecked = selectedDiets.contains(d)
                                FilterChip(
                                    selected = isChecked,
                                    onClick = {
                                        selectedDiets = if (isChecked) selectedDiets - d else selectedDiets + d
                                    },
                                    label = { Text(d) }
                                )
                            }
                        }
                    }
                }
            }

            // Allergens Checklist
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "3. Allergies to Highlight",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Potential allergen notices will be prominently displayed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        val commonAllergies = listOf("Milk", "Eggs", "Peanuts", "Tree Nuts", "Wheat", "Soy", "Fish", "Shellfish")
                        Column {
                            commonAllergies.chunked(3).forEach { rowList ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowList.forEach { allergy ->
                                        val isChecked = selectedAllergies.contains(allergy)
                                        FilterChip(
                                            selected = isChecked,
                                            onClick = {
                                                selectedAllergies = if (isChecked) selectedAllergies - allergy else selectedAllergies + allergy
                                            },
                                            label = { Text(allergy) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Finish Action
            item {
                Button(
                    onClick = {
                        viewModel.updateGoal(selectedGoal)
                        viewModel.updateDietaryPreferences(selectedDiets)
                        viewModel.updateAllergies(selectedAllergies)
                        viewModel.completeOnboarding()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("finish_onboarding_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Finish & Start Scanning", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
