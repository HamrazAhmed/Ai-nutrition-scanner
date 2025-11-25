# User Manual — AI Nutrition Scanner

Welcome to **AI Nutrition Scanner**! This guide shows you how to scan your meals with your phone camera, instantly estimate calories and macronutrients, and track your daily nutrition goals.

---

## 1. Quick Start & Setup

1. **Install and Open:** Launch the app on your Android device.
2. **Camera Permission:** Tap **Allow** when prompted for camera access so the app can scan your food.
3. **Set Your Daily Targets:**
   - Go to **Profile / Goals**.
   - Enter your target daily calories (e.g., 2,000 kcal) and macro split (e.g., 150g Protein, 200g Carbs, 65g Fat).
4. **Gemini API Key (BYOK):**
   - Since the AI runs using Google's vision models, enter your own free Gemini API key in **Settings > API Key**.
   - *(You can get a free key in 30 seconds at [aistudio.google.com](https://aistudio.google.com)).*

---

## 2. Daily User Flow

```text
Point Camera at your plate or snack
  ↓
Tap "Scan Food" (or pick photo from gallery)
  ↓
Review AI Macro Breakdown (Calories, Protein, Carbs, Fats)
  ↓
Adjust portion size if needed and tap "Add to Daily Log"
```

---

## 3. Scanning Meals Step-by-Step

### Step 1: Taking a Good Food Photo
- Point your phone camera directly above your plate.
- Ensure good lighting so all items (e.g., rice, chicken, vegetables) are visible.
- Tap the **Shutter Button** (or tap the **Gallery** icon to pick an existing photo).

### Step 2: Reviewing AI Detection
Within seconds, the AI identifies the items on your plate and provides:
- **Food Name & Description:** e.g., *Grilled Chicken Breast with White Rice and Steamed Broccoli*.
- **Estimated Portion:** e.g., *150g Chicken, 1 cup Rice*.
- **Macronutrient Breakdown:**
  - Calories (kcal)
  - Protein (g)
  - Carbohydrates (g)
  - Dietary Fats (g)
  - Dietary Fiber (g)

### Step 3: Adjusting & Confirming
- If you ate a larger or smaller portion, adjust the **Portion Slider** (e.g., 1.5x or 0.5x).
- Select the meal type: **Breakfast**, **Lunch**, **Dinner**, or **Snack**.
- Tap **Save to Diary**.

---

## 4. Daily Dashboard & Progress

- **Remaining Calories:** The top circular ring shows:
  $$\text{Remaining} = \text{Target Calories} - \text{Total Consumed Today}$$
- **Macro Bars:** Visual color-coded progress bars show your progress toward your daily protein, carb, and fat goals.
- **Meal Timeline:** Scroll down to see all meals logged today with their photo thumbnails and timestamps.

---

## 5. Tips for Best Accuracy
- **Separate Items:** If eating a complex mixed dish, take a clear photo showing the different ingredients.
- **Nutrition Labels:** You can also point your camera directly at the "Nutrition Facts" panel on packaged foods for instant scanning.
- **Offline Fallback:** If you have no internet connection, you can manually type your meal name and calories using the **Manual Entry (+)** button.
