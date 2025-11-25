# AI Nutrition Scanner

> **An intelligent, local-first food scanner and nutritional companion for Android.**  
> Scan barcodes for instant Open Food Facts data, extract printed Nutrition Facts panels with on-device OCR, and decode complex ingredients using multimodal AI—all with zero tracking and local-first privacy.

[![Platform](https://img.shields.io/badge/Platform-Android_7.0+_(API_24+)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![UI](https://img.shields.io/badge/UI-Jetpack_Compose_Material_3-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Camera](https://img.shields.io/badge/Camera-CameraX-FF6F00?logo=google&logoColor=white)](https://developer.android.com/training/camerax)
[![ML Kit](https://img.shields.io/badge/Vision-Google_ML_Kit_(Barcode_+_OCR)-4285F4?logo=google&logoColor=white)](https://developers.google.com/ml-kit)
[![Database](https://img.shields.io/badge/Database-Room_SQLite_(Local)-003B57?logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

---

## Why AI Nutrition Scanner?

Deciphering modern food labels is exhausting:
* Serving sizes are manipulated to hide high calorie densities.
* Added sugars are disguised under 60+ chemical names.
* Misleading claims (*"Low Fat"*, *"All Natural"*, *"Zero Added Sugar\*"*) hide unhealthy additives.

**AI Nutrition Scanner** turns your phone camera into a real-time nutritional decoder. Point it at a barcode or nutrition table, and it immediately translates confusing numbers into actionable dietary insights.

---

## Features at a Glance

### Real-Time Dual Camera Scanner (CameraX)
* **Instant Barcode Lookup:** Scans standard food barcodes (EAN-13, EAN-8, UPC-A, UPC-E, QR Code) and instantly retrieves manufacturer-verified ingredients, macros, and Nutri-Score ratings via the free, open **Open Food Facts** database.
* **On-Device OCR Label Reader:** Package has no barcode or isn't in the database? Switch to OCR mode. Powered by **Google ML Kit Text Recognition v2**, it captures the printed "Nutrition Facts" box and automatically parses Calories, Protein, Total Carbs, Sugars, Total Fat, Fiber, and Sodium.

### Gemini Multimodal AI Dietitian
* **Plain-English Explanations:** Explains the health trade-offs of the food product without medical jargon.
* **Dietary Compatibility Checks:** Automatically flags whether the product fits your specific dietary lifestyle (**Keto**, **Diabetic / Low Glycemic**, **Vegan**, **Gluten-Free**, **Low Sodium**, **High Protein**).
* **Additive & Preservative Flags:** Identifies hidden artificial sweeteners, nitrates, and hydrogenated trans fats.
* **Offline Fallback:** If no Gemini API key is configured, the app runs a built-in heuristic calculator to evaluate calorie density and macro balance.

### Side-by-Side Product Comparison
* Stuck choosing between two brands of yogurt, cereal, or protein bars?
* Select two or more scanned products to view a clean side-by-side comparison table highlighting differences in calories, protein, sugar, and ingredient quality.

### Daily Calorie & Macro Planner
* Set personalized daily calorie, protein, carbohydrate, and fat targets.
* Log scanned foods to your daily diary with custom serving sizes.
* Real-time progress bars monitor your daily intake balance.

### 100% Local-First Privacy
* **Zero Telemetry or Central Servers:** Your food logs, body goals, and scanner history live entirely on your phone.
* **Biometric & PIN Lock:** Protect personal dietary and health logs with an encrypted PIN.
* **Google Drive Backup:** Sync your database directly to your personal Google Drive account (`drive.appdata`).

---

## Directly Runnable Out of the Box?

> **YES! The app is 100% directly runnable out of the box.**

* **Barcode Scanning:** Works immediately via the public Open Food Facts API (100% free, no key required).
* **Nutrition Label OCR:** Runs completely on-device using Google ML Kit (100% offline, no key required).
* **Local Database & Diary:** Persists directly to your device's local SQLite database.
* **AI Explanations:** Runs an on-device heuristic assessment if no external AI key is supplied.

---

## What Do You Need to Supply? (BYOK)

| Component | Status | Notes |
|---|---|---|
| **Barcode Scanner & OCR Reader** | **Included (Zero Setup)** | Powered by on-device Google ML Kit. |
| **Open Food Facts API Lookups** | **Included (Zero Setup)** | Public open REST API. Free forever. |
| **Local Room Database & Macro Diary** | **Included (Zero Setup)** | Stored locally in SQLite. |
| **Google Gemini API Key** | **Optional** | For live generative AI ingredient summaries. Grab a free key from [Google AI Studio](https://aistudio.google.com/). |
| **Google Drive Cloud Backup** | **Optional** | Uses your personal Google account for encrypted backups (configure `default_web_client_id` in `app/src/main/res/values/strings.xml`). |

---

## Quickstart: Running the App Locally

### Prerequisites
* [Android Studio](https://developer.android.com/studio) (Koala, Ladybug, or newer).
* Android SDK (API 24 or newer).
* Physical Android device with a camera (or an emulator with a virtual camera enabled).

### Step 1: Clone the Repository
```bash
git clone https://github.com/HamrazAhmed/Ai-nutrition-scanner.git
cd Ai-nutrition-scanner
```

### Step 2: Configure Environment Variables (Optional)
If you want to enable Google Gemini AI analysis:
1. Create a `.env` file in the project root:
   ```bash
   cp .env.example .env
   ```
2. Open `.env` and set your key:
   ```env
   GEMINI_API_KEY=AIzaSyYourActualKeyHere
   ```
*(If left blank, barcode scanning, ML Kit OCR, and local macro assessments still work 100%!)*

### Step 3: Open in Android Studio & Run
1. Open Android Studio, click **Open**, and select this folder.
2. Wait for Gradle sync to complete.
3. Select your device and press **Run** (`Shift + F10`).

### Step 4 (Alternative): Build APK from Terminal
```bash
# On Linux / macOS:
./gradlew assembleDebug

# On Windows (PowerShell):
.\gradlew.bat assembleDebug
```
The compiled debug APK will be generated at:  
`app/build/outputs/apk/debug/app-debug.apk`

---

## Architecture & Codebase

The project is structured according to **Clean Architecture**:

```
app/src/main/java/com/example/
├── MainActivity.kt               # Single Activity host with Edge-to-Edge display
├── data/
│   ├── local/                    # Room Database, DAOs, Converters, and Entities
│   ├── model/                    # ProductEntity, NutritionFacts, AIAnalysis
│   ├── remote/                   # OpenFoodFactsClient, GeminiClient, GoogleDriveBackupClient
│   ├── repository/               # NutritionRepository (single source of truth)
│   └── security/                 # KeyStore AES-256-GCM encryption & PIN security
├── ui/
│   ├── components/               # Macro donut charts, ingredient chips, camera reticles
│   ├── screens/                  # ScanScreen, OcrReviewScreen, ProductDetailScreen,
│   │                             # CompareScreen, DietPlanScreen, HistoryScreen, SettingsScreen
│   ├── theme/                    # Material 3 typography and dynamic color scheme
│   └── viewmodel/                # AppViewModel (StateFlow & coroutine coordination)
└── util/
    ├── BarcodeScannerUtil.kt     # Google ML Kit barcode decoder
    ├── TextRecognitionUtil.kt    # Google ML Kit OCR text engine
    └── NutritionLabelParser.kt   # Multilingual regex parser for nutrition facts panels
```

 For full system design, vision pipeline architecture, and security flows, see **[SYSTEM_DESIGN.md](SYSTEM_DESIGN.md)**, **[ARCHITECTURE.md](ARCHITECTURE.md)**, and **[USER_MANUAL.md](USER_MANUAL.md)**.

---

## Security & Privacy Practices

* **No Food Data Profiling:** No central logging or selling of your eating habits to third-party advertisers.
* **Scoped Google Drive Backup:** Uses Google's restricted `drive.file` scope (`GoogleDriveBackupClient`) so the app can only access its own backup file.
* **Complete Data Ownership:** You can wipe your history or export your entire log at any time.

---

## Contributing

Contributions, bug reports, and suggestions are welcome!
1. Fork the Project.
2. Create your Feature Branch (`git checkout -b feature/NewFeature`).
3. Commit your Changes (`git commit -m 'Add NewFeature'`).
4. Push to the Branch (`git push origin feature/NewFeature`).
5. Open a Pull Request.

---

## License

Distributed under the **MIT License**. See `LICENSE` for more information.
