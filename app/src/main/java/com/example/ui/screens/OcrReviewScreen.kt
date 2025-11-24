package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppHeader
import com.example.ui.components.SourceBadge
import com.example.ui.viewmodel.AppViewModel

@Composable
fun OcrReviewScreen(viewModel: AppViewModel) {
    val pendingData by viewModel.pendingOcrData.collectAsState()

    var productName by remember(pendingData) { mutableStateOf(pendingData?.productName ?: "Scanned Product") }
    var brand by remember(pendingData) { mutableStateOf(pendingData?.brand ?: "") }
    var servingSize by remember(pendingData) { mutableStateOf(pendingData?.servingSize ?: "1 serving (45g)") }
    var calories by remember(pendingData) { mutableStateOf(pendingData?.calories?.toString() ?: "230") }
    var protein by remember(pendingData) { mutableStateOf(pendingData?.protein?.toString() ?: "20") }
    var carbs by remember(pendingData) { mutableStateOf(pendingData?.carbohydrates?.toString() ?: "24") }
    var fat by remember(pendingData) { mutableStateOf(pendingData?.fat?.toString() ?: "8") }
    var satFat by remember(pendingData) { mutableStateOf(pendingData?.saturatedFat?.toString() ?: "2.5") }
    var transFat by remember(pendingData) { mutableStateOf(pendingData?.transFat?.toString() ?: "0") }
    var sugar by remember(pendingData) { mutableStateOf(pendingData?.sugar?.toString() ?: "7") }
    var fiber by remember(pendingData) { mutableStateOf(pendingData?.fiber?.toString() ?: "5") }
    var sodium by remember(pendingData) { mutableStateOf(pendingData?.sodium?.toString() ?: "180") }
    var ingredientsText by remember(pendingData) {
        mutableStateOf(pendingData?.ingredients?.joinToString(", ") ?: "")
    }

    Scaffold(
        topBar = {
            AppHeader(
                title = "Review Extracted Label",
                canNavigateBack = true,
                onBackClick = { viewModel.navigateBack() }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "We read these values from the label",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "OCR can occasionally misread digits. Review and adjust any values before confirming.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SourceBadge(source = "LABEL_OCR")
            }

            item {
                OutlinedTextField(
                    value = productName,
                    onValueChange = { productName = it },
                    label = { Text("Product Name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ocr_input_product_name")
                )
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text("Brand (Optional)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_brand")
                    )
                    OutlinedTextField(
                        value = servingSize,
                        onValueChange = { servingSize = it },
                        label = { Text("Serving Size") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_serving_size")
                    )
                }
            }

            item {
                Text(
                    text = "Key Nutritional Facts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = calories,
                        onValueChange = { calories = it },
                        label = { Text("Calories (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_calories")
                    )
                    OutlinedTextField(
                        value = protein,
                        onValueChange = { protein = it },
                        label = { Text("Protein (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_protein")
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = carbs,
                        onValueChange = { carbs = it },
                        label = { Text("Carbohydrates (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_carbs")
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = it },
                        label = { Text("Total Fat (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_fat")
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = sugar,
                        onValueChange = { sugar = it },
                        label = { Text("Sugars (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_sugar")
                    )
                    OutlinedTextField(
                        value = fiber,
                        onValueChange = { fiber = it },
                        label = { Text("Fiber (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_fiber")
                    )
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = satFat,
                        onValueChange = { satFat = it },
                        label = { Text("Saturated Fat (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sodium,
                        onValueChange = { sodium = it },
                        label = { Text("Sodium (mg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ocr_input_sodium")
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = ingredientsText,
                    onValueChange = { ingredientsText = it },
                    label = { Text("Ingredients (comma separated)") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ocr_input_ingredients")
                )
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val ingList = if (ingredientsText.isNotBlank()) {
                            ingredientsText.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }
                        } else emptyList()

                        viewModel.confirmOcrProduct(
                            name = productName,
                            brand = brand,
                            servingSize = servingSize,
                            calories = calories.toDoubleOrNull(),
                            protein = protein.toDoubleOrNull(),
                            carbs = carbs.toDoubleOrNull(),
                            fat = fat.toDoubleOrNull(),
                            satFat = satFat.toDoubleOrNull(),
                            transFat = transFat.toDoubleOrNull(),
                            sugar = sugar.toDoubleOrNull(),
                            fiber = fiber.toDoubleOrNull(),
                            sodium = sodium.toDoubleOrNull(),
                            ingredients = ingList
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("ocr_confirm_save_button")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Confirm & View Product", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
