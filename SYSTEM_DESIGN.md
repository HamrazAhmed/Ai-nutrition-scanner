# System Design — AI Nutrition Scanner

**AI Nutrition Scanner** is an offline-resilient Android food intelligence platform built with **Kotlin, Jetpack Compose, CameraX, Google ML Kit (Barcode & Text Recognition v2), OkHttp/Retrofit, Room SQLite, and Android Credential Manager**. It combines barcode lookups, optical nutrition panel extraction, multimodal AI evaluation, and authenticated Google Drive backup.

---

## 1. System Goals & Design Principles

1. **Multi-Tier Recognition Fallback:** Guarantees scan resilience across packaging types—falling back seamlessly from Barcode (`OpenFoodFactsClient`) -> On-Device OCR (`TextRecognitionUtil` + `NutritionLabelParser`) -> Multimodal Vision (`GeminiClient`) -> Manual Entry.
2. **Offline-First Persistence & Heuristic Scoring:** On-device ML Kit barcode/OCR models and local Room SQLite (`app_nutrition_database.db`) run without internet. When offline or keyless, `GeminiClient` falls back deterministically to macro-ratio and threshold scoring.
3. **Hardened Auth & Scoped Cloud Sync:** Supports Local Guest Mode alongside Android Credential Manager Google Sign-In (`GoogleAuthHelper`) and user-scoped Google Drive v3 (`drive.file`) backup (`GoogleDriveBackupClient`).

---

## 2. High-Level Component Architecture

```mermaid
flowchart TD
    subgraph UI["Presentation Layer (Jetpack Compose + CameraX)"]
        SCAN["ScanScreen & OcrReviewScreen"]
        DETAIL["ProductDetailScreen & CompareScreen"]
        DIET["DietPlanScreen & HistoryScreen & SavedScreen"]
        SET["SettingsScreen & AppLockScreen"]
        VM["AppViewModel (StateFlows + UDF)"]
    end

    subgraph Vision["On-Device Vision & Parsing Pipeline"]
        BC["BarcodeScannerUtil (ML Kit)"]
        OCR["TextRecognitionUtil (ML Kit v2)"]
        PARSER["NutritionLabelParser (Multilingual Regex + Scaling)"]
    end

    subgraph Remote["External Integrations (Optional / On-Demand)"]
        OFF["OpenFoodFactsClient (v2 REST API)"]
        GEM["GeminiClient (Multimodal Analysis + Local Fallback)"]
        AUTH["GoogleAuthHelper (Credential Manager + AuthorizationClient)"]
        GDRIVE["GoogleDriveBackupClient (Drive REST v3, drive.file)"]
    end

    subgraph Storage["Local Persistence & Security"]
        REPO["NutritionRepository"]
        DB[("AppDatabase (Room SQLite)")]
        SEC["SecurityManager (Salted PBKDF2 PIN + KeyStore AES-GCM)"]
    end

    UI --> VM --> REPO
    SCAN --> BC & OCR
    BC --> OFF
    OCR --> PARSER
    VM --> GEM & AUTH & GDRIVE
    REPO --> DB & SEC
```

---

## 3. Core Ingestion & Analysis Pipelines

### 3.1 Tri-Pipeline Food Capture Flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Scan as ScanScreen / CameraX
    participant ML as ML Kit (Barcode / OCR)
    participant OFF as OpenFoodFactsClient
    participant Parser as NutritionLabelParser
    participant AI as GeminiClient
    participant DB as NutritionRepository / Room

    User->>Scan: Scans food package
    alt Barcode Detected (EAN / UPC)
        Scan->>ML: BarcodeScannerUtil.scan()
        ML-->>Scan: barcode
        Scan->>OFF: GET /api/v2/product/{barcode}.json
        OFF-->>DB: Store verified macros & ingredients
    else Label Photo Captured
        Scan->>ML: TextRecognitionUtil.recognize()
        ML-->>Parser: Raw OCR lines
        Parser->>Parser: Clean localized decimals + anchor macros + scale serving weight
        Parser-->>AI: Extracted NutritionFacts
        alt GEMINI_API_KEY configured & online
            AI->>AI: POST /v1beta/models/gemini-flash-latest:generateContent
        else Offline / Keyless
            AI->>AI: Deterministic macro balance & additive heuristic fallback
        end
        AI-->>DB: Persist product & log entry
    end
```

### 3.2 Multilingual Label Normalization (`NutritionLabelParser`)
- Cleans OCR artifacts and normalizes European/international comma decimals (`12,5 g` -> `12.5 g`).
- Extracts Calories/kcal, Protein, Total Fat, Carbohydrates, Sugars, Fiber, and Sodium across multilingual label anchors (`calories/energie`, `protein/eiweiss/proteines`, `fat/lipides/fett`, etc.).
- Validates internal macro bounds and scales values proportionally when switching between `"per 100g"` and `"per serving"` quantities.

---

## 4. Security, Auth & Google Drive Sync

### 4.1 Authentication & Placeholder Protection (`GoogleAuthHelper`)
- Uses `androidx.credentials.CredentialManager` with cryptographic 24-byte `SecureRandom` nonces for Google ID Token sign-in.
- Explicitly guards against unconfigured placeholder client IDs (`YOUR_GOOGLE_WEB_CLIENT_ID...` in `strings.xml`), gracefully directing contributors to Local Mode when not configured.
- Authorizes Drive access on demand via Play Services `AuthorizationClient` with minimal scopes (`drive.file`, `userinfo.email`, `userinfo.profile`).

### 4.2 Cryptographic Controls (`SecurityManager`)
- Uses **salted PIN hashing** and cryptographic salt key derivation (hardened against unsalted/static-key attacks).
- Secures sensitive local logs and user preferences via **AndroidKeyStore AES-256-GCM**.

### 4.3 Google Drive Backup (`GoogleDriveBackupClient`)
- Queries `https://www.googleapis.com/drive/v3/files` for `ai_nutrition_scanner_backup.json` (`trashed = false`).
- Uploads or updates the user's serialized database snapshot using `drive.file` least-privilege scope via OkHttp.

---

## 5. Architectural Trade-Offs & Production Notes

- **BYOK Configuration:** Contributors can run barcode scanning (`Open Food Facts`) and on-device OCR (`ML Kit`) immediately out of the box with zero secrets. Generative AI explanations require `GEMINI_API_KEY` in `.env`, and Google Drive OAuth requires configuring `default_web_client_id` in `app/src/main/res/values/strings.xml`.
- **Least-Privilege Drive Scope:** Using `drive.file` restricts access strictly to backup files created by the app rather than granting broad read access to a user's personal Google Drive.
