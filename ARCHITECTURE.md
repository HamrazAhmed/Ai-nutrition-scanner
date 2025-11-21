# Architecture Specification — AI Nutrition Scanner

This document details the multi-pipeline computer vision architecture, OCR label extraction algorithms, remote database lookups, and data design powering the **AI Nutrition Scanner** Android application.

---

## 1. Architectural Philosophy

The application is built on three core pillars:

1. **Multi-Tier Recognition Fallback:** Users can scan a food product in whatever format is available:
   * **Barcode Scan:** Queries the public Open Food Facts database for instant, verified manufacturer nutrition facts.
   * **On-Device OCR:** Reads Nutrition Facts panels directly from the package label using Google ML Kit and proprietary heuristic regex parsing.
   * **Multimodal Vision AI:** Analyzes complex, folded, or non-standard ingredient labels via Google Gemini.
   * **Manual Entry:** Complete manual logging if the camera or packaging is damaged.
2. **Local-First & Offline Resilience:** On-device barcode decoding, on-device OCR, and local Room persistence operate without an internet connection. If offline, the app uses a built-in heuristic nutrition engine to calculate macro ratios and health scores.
3. **Data Privacy & Zero Cloud Cost:** No food consumption logs or personal dietary goals are transmitted to any central database. Backups sync to the user's personal Google Drive account.

---

## 2. Layered System Architecture

```mermaid
flowchart TD
    subgraph Presentation["Presentation Layer (Jetpack Compose + CameraX)"]
        SCAN[ScanScreen\nCameraX Preview & Target Reticle]
        DETAIL[ProductDetailScreen\nMacro Donut Charts & Ingredient Warnings]
        COMPARE[CompareScreen\nSide-by-Side Product Benchmarking]
        DIET[DietPlanScreen\nDaily Calorie & Macro Target Progress]
        VM[AppViewModel\nStateFlows & UDF Architecture]
    end

    subgraph VisionPipeline["Multi-Tier Ingestion & Vision Pipeline"]
        BC[BarcodeScannerUtil\nML Kit Barcode Scanning API]
        OCR[TextRecognitionUtil\nML Kit On-Device Text Recognition v2]
        PARSE[NutritionLabelParser\nHeuristic Regex Macro Extractor]
    end

    subgraph RemoteData["Remote Data Providers"]
        OFF[OpenFoodFactsClient\nPublic REST API v2]
        GEMINI[GeminiClient\nMultimodal Vision & AI Dietitian]
        DRIVE[GoogleDriveBackupClient\nUser-Scoped AppData Backup]
    end

    subgraph LocalPersistence["Local Persistence & Security"]
        ROOM[(Room Database\napp_nutrition_database.db)]
        SEC[SecurityManager\nKeyStore AES-256-GCM & PIN Guard]
    end

    SCAN -->|Frames| BC
    SCAN -->|Captured Photo| OCR
    SCAN -->|Captured Photo| GEMINI
    BC -->|Barcode EAN/UPC| OFF
    OFF -->|Product JSON| VM
    OCR -->|Text Blocks| PARSE
    PARSE -->|Extracted Macros| VM
    GEMINI -->|Structured AI Analysis| VM
    VM -->|Saves Product| ROOM
    VM -->|Syncs Backup| DRIVE
    SEC -->|Protects Database & Vault| ROOM
```

---

## 3. The Tri-Pipeline Ingestion Engine

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Camera as CameraX / UI
    participant MLKit as ML Kit Engine
    participant OFF as Open Food Facts API
    participant Parser as NutritionLabelParser
    participant Gemini as Gemini AI Service
    participant LocalDB as Room SQLite

    User->>Camera: Points Camera at Product
    alt Barcode Detected
        Camera->>MLKit: Decode Barcode (EAN-13, UPC-A, QR)
        MLKit-->>Camera: Barcode String (e.g. 737628064502)
        Camera->>OFF: GET /api/v2/product/{barcode}.json
        alt Found in Open Food Facts
            OFF-->>Camera: Complete Macros, Ingredients & Nutri-Score
            Camera->>LocalDB: Cache Product & Record Scan History
        else Not Found in OFF
            Camera->>User: Prompt to Scan Nutrition Facts Panel (OCR)
        end
    else Nutrition Facts Label Photographed
        Camera->>MLKit: Process Image (TextRecognition)
        MLKit-->>Parser: Raw Text Blocks & Bounding Boxes
        Parser->>Parser: Execute Regex Normalization & Parsing
        Parser-->>Camera: Extracted NutritionFacts (Calories, Protein, Carbs, Fat, Sodium)
        alt Gemini API Key Available
            Camera->>Gemini: Explain Product & Ingredient Safety
            Gemini-->>Camera: AI Insights, Additive Flags & Dietary Fit
        else Offline / No Key
            Camera->>Parser: Generate Local Algorithmic Macro Assessment
        end
        Camera->>LocalDB: Save Product & Add to Log
    end
```

---

## 4. Optical Label Parsing Algorithms (`NutritionLabelParser`)

When scanning printed Nutrition Facts panels, camera angles, fold distortions, and varying international packaging layouts make simple regex fragile. `NutritionLabelParser` implements multi-stage normalization:

1. **Noise Cleaning:** Strips stray punctuation, normalizes spacing, and converts localized decimal separators (e.g., `12,5 g` $\to$ `12.5 g`).
2. **Key Metric Anchoring:** Identifies anchor keywords using multilingual regex patterns:
   * **Energy/Calories:** `(?i)(calories|energy|energie|cal)\s*[:\-]?\s*(\d+)\s*(kcal)?`
   * **Protein:** `(?i)(protein|eiweiss|proteines)\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g`
   * **Total Fat:** `(?i)(total\s*fat|fat|lipides|fett)\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g`
   * **Carbohydrates:** `(?i)(total\s*carb(?:ohydrate)?s?|kohlenhydrate|glucides)\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g`
   * **Sugars:** `(?i)(sugars?|zucker|sucres)\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*g`
   * **Sodium/Salt:** `(?i)(sodium|salt|salz|sel)\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*(mg|g)`
3. **Serving Size Normalization:** Extracts serving reference weights (e.g., `"per 100g"` vs. `"per 1 bar (45g)"`) and scales macro quantities proportionally.
4. **Validation Check:** Ensures mathematical consistency ($\text{Total Fat} \ge \text{Saturated Fat}$, $\text{Total Carbs} \ge \text{Sugars}$).

---

## 5. Gemini Multimodal Analysis (`GeminiClient`)

If configured with a Google Gemini API key:
* **Endpoint:** `https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent`
* **JSON Schema Enforcement:** Generates strict JSON responses structured as:
  ```json
  {
    "summary": "High-protein snack with moderate saturated fat and zero added sugars.",
    "healthScore": 82,
    "dietaryFit": {
      "keto": "Compatible (3g net carbs)",
      "diabetic": "Safe (low glycemic index)",
      "vegan": "Not suitable (contains whey)"
    },
    "harmfulAdditives": [],
    "recommendation": "Great post-workout option. Drink extra water due to sodium content."
  }
  ```
* **Offline Fallback (`fallbackLocalExplanation`):** Computes calorie density, macronutrient energy distribution percentages, and identifies standard high-sugar / high-sodium thresholds deterministically.

---

## 6. Database Schema (`AppDatabase`)

```mermaid
erDiagram
    products ||--o{ scan_history : "records"
    products ||--o{ saved_products : "bookmarks"
    products ||--o{ daily_food_logs : "logged_in"
    diet_plans ||--o{ daily_food_logs : "tracks"

    products {
        string id PK
        string barcode
        string productName
        string brand
        string servingSize
        int calories
        float proteinG
        float carbsG
        float fatG
        float sugarG
        float fiberG
        float sodiumMg
        string ingredientsJson
        string source
        long createdAt
    }

    scan_history {
        string id PK
        string productId FK
        long scannedEpoch
    }

    saved_products {
        string id PK
        string productId FK
        string userNotes
        long savedEpoch
    }

    daily_food_logs {
        string id PK
        string productId FK
        string date
        float servingsConsumed
        int caloriesConsumed
        long loggedEpoch
    }

    diet_plans {
        string id PK
        string planName
        int targetCalories
        int targetProteinG
        int targetCarbsG
        int targetFatG
        boolean isActive
    }
```

---

## 7. Security & Backup Specifications

* **Hardware KeyStore:** Uses `AndroidKeyStore` with **AES-256-GCM** to encrypt cached user preferences and diet goals.
* **Biometric & PIN Guard:** Employs a customizable PIN with SHA-256 randomized hashing to protect personal food logs and medical dietary flags.
* **Google Drive Sync:** Backs up the SQLite database to the user's private Google Drive `appDataFolder` using OAuth2 `drive.appdata` scope.
