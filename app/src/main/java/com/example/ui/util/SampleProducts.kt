package com.example.ui.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

object SampleProducts {

    private val sampleBarcodes = listOf(
        "737628064502",  // Thai Kitchen Peanut Sauce
        "3017620422003", // Nutella
        "041196910759",  // Clif Bar Chocolate Chip
        "028400040112"   // Lay's Classic Potato Chips
    )

    private var currentIndex = 0

    fun getSampleBarcode(): String {
        val barcode = sampleBarcodes[currentIndex % sampleBarcodes.size]
        currentIndex++
        return barcode
    }

    fun createSampleNutritionBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val normalPaint = Paint().apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 4f
        }

        var y = 60f
        canvas.drawText("Nutrition Facts", 30f, y, textPaint)
        y += 30f
        canvas.drawLine(30f, y, 570f, y, linePaint)
        y += 40f

        canvas.drawText("Serving size: 1 bar (45g)", 30f, y, normalPaint)
        y += 40f
        linePaint.strokeWidth = 10f
        canvas.drawLine(30f, y, 570f, y, linePaint)
        y += 50f

        textPaint.textSize = 38f
        canvas.drawText("Calories 230", 30f, y, textPaint)
        textPaint.textSize = 28f
        y += 30f
        linePaint.strokeWidth = 6f
        canvas.drawLine(30f, y, 570f, y, linePaint)
        y += 45f

        canvas.drawText("Total Fat 8g", 30f, y, textPaint)
        y += 40f
        canvas.drawText("   Saturated Fat 2.5g", 30f, y, normalPaint)
        y += 40f
        canvas.drawText("   Trans Fat 0g", 30f, y, normalPaint)
        y += 40f
        canvas.drawText("Sodium 180mg", 30f, y, textPaint)
        y += 40f
        canvas.drawText("Total Carbohydrate 24g", 30f, y, textPaint)
        y += 40f
        canvas.drawText("   Dietary Fiber 5g", 30f, y, normalPaint)
        y += 40f
        canvas.drawText("   Total Sugars 7g", 30f, y, normalPaint)
        y += 40f
        canvas.drawText("Protein 20g", 30f, y, textPaint)
        y += 40f

        linePaint.strokeWidth = 4f
        canvas.drawLine(30f, y, 570f, y, linePaint)
        y += 40f
        normalPaint.textSize = 20f
        canvas.drawText("Ingredients: Soy protein isolate, whey, oats, cocoa, sea salt.", 30f, y, normalPaint)

        return bitmap
    }

    fun createSampleIngredientsBitmap(): Bitmap {
        val bitmap = Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 24f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        var y = 60f
        val boldPaint = Paint().apply {
            color = Color.BLACK
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        canvas.drawText("INGREDIENTS LIST:", 30f, y, boldPaint)
        y += 45f
        canvas.drawText("Rolled oats, organic cane sugar, dark chocolate chips,", 30f, y, paint)
        y += 35f
        canvas.drawText("cocoa butter, sunflower lecithin, vanilla extract,", 30f, y, paint)
        y += 35f
        canvas.drawText("almonds, wheat flour, sea salt. Contains: Almonds, Wheat.", 30f, y, paint)

        return bitmap
    }
}
