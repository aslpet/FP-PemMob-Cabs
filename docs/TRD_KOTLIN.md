# Technical Requirements Document (TRD) — Cabs (Versi Full Kotlin)

| Atribut | Detail |
|---|---|
| **Nama Aplikasi** | **Cabs** (`com.example.fp_cabs`) |
| **Varian Arsitektur** | **Full Kotlin + Jetpack Compose (100% Kotlin)** |
| **Android Build** | AGP `9.5.3` · Gradle `9.6.0` · `minSdk 24` · `compileSdk/targetSdk 37` · JVM Target 11 |
| **Concurrency & State** | Kotlin Coroutines (`suspend`, `async`, `Flow`) + `StateFlow` (`collectAsStateWithLifecycle`) |
| **Layanan Eksternal** | Firebase Auth (Email/Password), Cloud Firestore, Gemini 2.5 Flash API, Geoapify (Vector Tiles, Geocoding, Autocomplete, Routing) |
| **Dokumen Terkait** | [PRD.md](./PRD.md) · [DESIGN.md](./DESIGN.md) · [TRD_HYBRID.md](./TRD_HYBRID.md) *(versi alternatif Hybrid)* |

---

## 1. Gambaran Arsitektur Sistem (Full Kotlin)

**Cabs** versi **Full Kotlin** menerapkan arsitektur **Clean Layered MVVM** dengan satu bahasa pemrograman dari layer UI hingga layer hardware sensor dan jaringan. Seluruh aliran data bersifat reaktif (*Unidirectional Data Flow*) menggunakan `StateFlow` dan `SharedFlow` untuk *one-shot UI events* (dialog *Arrived*, *Running Late*, *Day Completed*, *Trip Completed*).

```mermaid
flowchart TB
    subgraph UI["Presentation Layer (Kotlin — Jetpack Compose Material 3)"]
        NAV["AppNavGraph & BottomNav"]
        SCR["Screens: Auth | Chat | Preview | ActiveTrip | Camera | Album | Recap | Profile"]
        MAPW["MapLibreMapView (AndroidView) & CameraPreview (AndroidView)"]
    end

    subgraph VM["State Layer (Kotlin ViewModel)"]
        VMS["ViewModels + StateFlow<UiState> + SharedFlow<UiEvent>\n(viewModelScope Coroutines)"]
    end

    subgraph DOM["Domain & Sensor Layer (Kotlin)"]
        SCH["ItineraryScheduler (suspend + parallel async)"]
        ENG["TripNavigationEngine & GeoGeometryUtils"]
        S1["Sensor 1: LocationTracker (GPS callbackFlow)"]
        S2["Sensor 2: CompassSensorManager (Accel + Mag StateFlow)"]
        S3["Sensor 3: CameraCaptureManager (CameraX)"]
    end

    subgraph DATA["Data Layer (Kotlin)"]
        AUTH["AuthRepository (Firebase Auth + await)"]
        FSTORE["ItineraryRepository (Cloud Firestore + snapshotFlow)"]
        ROOM["PhotoRepository (Room KTX + Local JPEG Storage)"]
        GEM["GeminiApiClient (OkHttp suspend + Gson)"]
        GEO["GeoapifyApiClient (OkHttp suspend + Gson)"]
    end

    UI -->|collectAsStateWithLifecycle| VM
    VM --> DOM
    VM --> DATA
    SCH --> GEM
    SCH --> GEO
    ENG --> S1
    ENG --> S2
    S3 --> ROOM
```

---

## 2. Konfigurasi Build & Dependencies (AGP 9.5.3 — Full Kotlin)

> [!IMPORTANT]
> **Catatan Penting AGP 9.5.3 (*Built-in Kotlin*)**
> AGP 9 sudah mengaktifkan dukungan Kotlin bawaan secara default. **Jangan** menambahkan plugin `org.jetbrains.kotlin.android` karena akan menyebabkan error duplikasi ekstensi Kotlin. Cukup tambahkan:
> - `org.jetbrains.kotlin.plugin.compose` (Compose Compiler)
> - `com.google.devtools.ksp` (versi **≥ `2.3.6`** untuk Room compiler di AGP 9)
> - `com.google.gms.google-services` (Firebase)

### 2.1 Daftar Dependencies (`gradle/libs.versions.toml`)
- **Plugins**:
  - `com.android.application` (`9.5.3`)
  - `org.jetbrains.kotlin.plugin.compose` (selaras versi Kotlin bawaan AGP 9)
  - `com.google.devtools.ksp` (`2.3.6+`)
  - `com.google.gms.google-services`
- **Jetpack Compose & Lifecycle**:
  - `androidx.compose:compose-bom`, `ui`, `ui-tooling-preview`, `material3`, `material-icons-extended`
  - `androidx.activity:activity-compose`
  - `androidx.navigation:navigation-compose`
  - `androidx.lifecycle:lifecycle-viewmodel-compose`, `lifecycle-runtime-compose` (`collectAsStateWithLifecycle`)
- **Coroutines**:
  - `org.jetbrains.kotlinx:kotlinx-coroutines-android`
  - `org.jetbrains.kotlinx:kotlinx-coroutines-play-services` *(memungkinkan `.await()` pada Firebase & FusedLocation)*
- **Firebase**:
  - `com.google.firebase:firebase-bom`, `firebase-auth`, `firebase-firestore`
- **Maps & GPS**:
  - `org.maplibre.gl:android-sdk`
  - `com.google.android.gms:play-services-location`
- **CameraX**:
  - `androidx.camera:camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`
- **Database Lokal (Room KTX)**:
  - `androidx.room:room-runtime`, `androidx.room:room-ktx`, `ksp(libs.room.compiler)`
- **Networking & Gambar**:
  - `com.squareup.okhttp3:okhttp`, `com.google.code.gson:gson`, `io.coil-kt:coil-compose`

### 2.2 Konfigurasi `app/build.gradle.kts` (API Keys & BuildFeatures)
API Key dibaca secara aman dari `local.properties` agar tidak pernah ter-hardcode di kode sumber:

```kotlin
import java.util.Properties

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example.fp_cabs"

    buildFeatures {
        compose = true
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.example.fp_cabs"
        minSdk = 24
        targetSdk = 37

        val geminiKey = localProps.getProperty("GEMINI_API_KEY", "")
        val geoapifyKey = localProps.getProperty("GEOAPIFY_API_KEY", "")
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiKey\"")
        buildConfigField("String", "GEOAPIFY_API_KEY", "\"$geoapifyKey\"")
    }
}
```

### 2.3 Manifest Permissions (`AndroidManifest.xml`)
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.CAMERA" />

<uses-feature android:name="android.hardware.camera.any" android:required="false" />
<uses-feature android:name="android.hardware.sensor.accelerometer" android:required="false" />
<uses-feature android:name="android.hardware.sensor.compass" android:required="false" />
```

---

## 3. Desain Database & Penyimpanan

### 3.1 Cloud Firestore (Cloud Sync per Akun)
Struktur koleksi:
- `users/{uid}` — profil ringkas pengguna (`displayName`, `email`, `createdAt`).
- `users/{uid}/itineraries/{itineraryId}` — dokumen itinerary lengkap (mendukung *single-day* maupun *multi-days*):

```json
{
  "id": "itin_20261214_abc123",
  "userId": "firebase_uid_xyz",
  "title": "Liburan & Kuliner Surabaya",
  "city": "Surabaya",
  "startDate": "2026-12-14",
  "endDate": "2026-12-15",
  "totalDays": 2,
  "transportMode": "motorcycle",
  "totalEstimatedBudget": 350000,
  "status": "SAVED",
  "currentDayNumber": 1,
  "currentStopIndex": 0,
  "totalDistanceMeters": 24800,
  "totalDurationSeconds": 3960,
  "photoCount": 0,
  "createdAt": 1797200000000,
  "updatedAt": 1797200500000,
  "finishedAt": null,
  "dayRoutes": {
    "1": {
      "dayNumber": 1,
      "date": "2026-12-14",
      "distanceMeters": 12500,
      "durationSeconds": 1920,
      "encodedPolyline": "[[112.7378,-7.2345], [112.7412,-7.2410]]"
    }
  },
  "stops": [
    {
      "id": "stop_1",
      "dayNumber": 1,
      "order": 1,
      "name": "Kota Lama Surabaya",
      "address": "Jl. Rajawali, Krembangan, Surabaya",
      "category": "Wisata Sejarah",
      "lat": -7.2345,
      "lng": 112.7378,
      "startTime": "09:00",
      "endTime": "10:30",
      "durationMinutes": 90,
      "travelDistanceFromPrevM": 0,
      "travelDurationFromPrevMin": 0,
      "estimatedCost": 0,
      "notes": "Datang pagi biar tidak terlalu panas dan bagus untuk foto.",
      "status": "UPCOMING",
      "actualArrivedAt": null
    }
  ]
}
```

**Enum Status Itinerary**: `SAVED` | `IN_PROGRESS` | `FINISHED`  
**Enum Status Stop**: `UPCOMING` | `ACTIVE` | `DONE` | `SKIPPED`

*(Catatan Kotlin Firestore: seluruh `data class` yang diserialisasi ke Firestore wajib memiliki nilai default di semua parameter agar menghasilkan no-arg constructor secara otomatis.)*

### 3.2 Firestore Security Rules
```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;

      match /itineraries/{itineraryId} {
        allow read, write: if request.auth != null && request.auth.uid == userId;
      }
    }
  }
}
```

### 3.3 Room Local Database (KTX) & Penyimpanan Foto Lokal
- **Direktori file foto**: `{context.filesDir}/trip_photos/{uid}/{itineraryId}/photo_{timestamp}.jpg`
- **Tabel Room `trip_photos` (`TripPhotoEntity.kt`)**:

| Kolom | Tipe Kotlin | Keterangan |
|---|---|---|
| `id` | `Long` (`@PrimaryKey(autoGenerate = true)`) | ID lokal foto |
| `uid` | `String` (`index = true`) | UID akun Firebase pemilik |
| `itineraryId` | `String` (`index = true`) | ID dokumen itinerary Firestore |
| `dayNumber` | `Int` | Hari ke-berapa foto diambil (`1..N`) |
| `stopId` | `String?` | ID destinasi terkait (Arrival Popup atau stop aktif terdekat) |
| `stopName` | `String` | Label nama destinasi untuk tampilan Recap |
| `filePath` | `String` | Path absolut file `.jpg` lokal |
| `lat` / `lng` | `Double` | Koordinat GPS saat foto diambil |
| `takenAt` | `Long` | Epoch milliseconds |

- **DAO Pattern (`TripPhotoDao.kt`)**:
  - `observePhotosByItinerary(uid: String, itineraryId: String): Flow<List<TripPhotoEntity>>`
  - `suspend fun insertPhoto(photo: TripPhotoEntity): Long`
  - `suspend fun deletePhotoById(id: Long)`
  - `suspend fun deletePhotosByItinerary(uid: String, itineraryId: String)`
- **Penanganan Hapus & Multi-Device**:
  - Saat itinerary dihapus dari Album, `PhotoRepository` menghapus baris Room + folder `filesDir/trip_photos/{uid}/{itineraryId}/` di `Dispatchers.IO`.
  - Saat membuka `TripRecapScreen`, setiap path diverifikasi `File(filePath).exists()`. Jika `photoCount > 0` di Firestore tetapi list file lokal kosong, UI menampilkan placeholder *"Foto perjalanan tersimpan di perangkat asal"*.

---

## 4. Kontrak API Eksternal & Algoritma Hybrid

### 4.1 Gemini API (`gemini-2.5-flash`)
Endpoint REST:
`POST https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key={GEMINI_API_KEY}`

#### Mode 1 — Chat Interaktif Adaptif (`suspend fun sendChatTurn(...)`)
- Mengirim `systemInstruction` berbahasa Indonesia + `contents[]` (riwayat percakapan `user` & `model`).
- Aturan `systemInstruction`:
  1. Tahap awal: tanyakan 3 input utama secara ramah — **Kapan**, **Di mana**, **Ngapain**.
  2. Setelah 3 input lengkap: berikan **saran rencana awal ringkas** + ajukan 2–4 pertanyaan personalisasi yang **adaptif dan relevan** dengan konteks (misalnya — *hanya sebagai contoh, bukan checklist kaku* — budget, mood, pace/waktu luang, moda transport, titik awal, pantangan kuliner, atau teman perjalanan).
  3. Mengembalikan JSON terstruktur ringan:
     - `replyText: String` — teks balasan natural untuk bubble AI.
     - `quickReplies: List<String>` — maks 3–4 saran jawaban singkat kontekstual.
     - `suggestGpsStartPoint: Boolean` — apakah relevan menampilkan chip *"Gunakan Lokasi GPS Saya"*.
     - `readyToFinalize: Boolean` — menjadi `true` setelah 3 input utama + saran awal diberikan sehingga tombol *"Buat Final Itinerary"* aktif.

#### Mode 2 — Final Itinerary Generation (`suspend fun generateStructuredItinerary(...)`)
Menggunakan `generationConfig.responseMimeType = "application/json"` dengan `responseSchema` ketat agar Gemini menghasilkan daftar destinasi per hari (`dayNumber = 1..totalDays`), `searchQuery` yang jelas untuk Geoapify (misal `"Rawon Setan Embong Malang Surabaya"`), jam mulai–selesai, durasi, estimasi biaya, dan `notes` opsional (boleh kosong `""` jika tidak ada catatan khusus).

#### Mode 3 — Mid-Trip AI Re-plan (`suspend fun replanRemainingStops(...)`)
Dipanggil saat user terlambat > 15 menit (atau menekan *"Sesuaikan Jadwal"*) dan memilih **"Minta AI Sesuaikan"**:
- Input: koordinat GPS saat ini, jam saat ini (`HH:mm`), sisa destinasi hari ini, preferensi awal.
- Output JSON: rekomendasi sisa destinasi yang sudah dioptimalkan (mempersingkat durasi, menukar urutan, atau mengganti destinasi terlalu jauh dengan alternatif terdekat) + `reasonSummary` singkat untuk persetujuan pengguna.

---

### 4.2 Geoapify API

| Fitur | Endpoint Geoapify | Parameter Kunci |
|---|---|---|
| **Map Vector Tiles** | `https://maps.geoapify.com/v1/styles/{style}/style.json?apiKey={KEY}` | `style`: `osm-bright` (Light) atau `dark-matter` (Dark) |
| **Geocoding (Verifikasi Stop)** | `GET https://api.geoapify.com/v1/geocode/search` | `text=<searchQuery>`, `bias=proximity:<cityLng>,<cityLat>`, `limit=1`, `lang=id`, `apiKey={KEY}` |
| **Autocomplete (Tambah Stop di Edit Mode)** | `GET https://api.geoapify.com/v1/geocode/autocomplete` | `text=<inputUser>`, `bias=proximity:<cityLng>,<cityLat>`, `limit=5`, `apiKey={KEY}` |
| **Routing (Per Hari & Re-route)** | `GET https://api.geoapify.com/v1/routing` | `waypoints=lat1,lng1\|lat2,lng2\|...`, `mode=<mode>`, `apiKey={KEY}` |

**Mapping Moda Transportasi ke Geoapify `mode`**:
- Mobil → `drive`
- Motor → `motorcycle`
- Jalan Kaki → `walk`
- Sepeda → `bicycle`
- Transportasi Umum → `transit` *(fallback otomatis ke `drive` apabila Geoapify mengembalikan no-route di wilayah tersebut)*

### 4.3 Algoritma `ItineraryScheduler.kt` (Parallel Coroutines)
Dijalankan di `withContext(Dispatchers.IO)` dengan `coroutineScope`:
1. Panggil `geminiApiClient.generateStructuredItinerary(chatHistory, startPoint)`.
2. Geocode kota tujuan terlebih dahulu untuk titik bias `(cityLat, cityLng)`.
3. **Parallel Geocoding**: `stops.map { stop -> async { verifyStopCoordinate(stop, cityBias) } }.awaitAll()` — memverifikasi koordinat seluruh destinasi secara paralel (jauh lebih cepat daripada sekuensial!). Jika query spesifik gagal, retry otomatis dengan `"${stop.name}, ${itinerary.city}"`.
4. Kelompokkan `stops` per `dayNumber` (`1..totalDays`).
5. **Per-Day Routing**: `days.map { day -> async { geoapifyApiClient.fetchRoute(waypointsDay, mode) } }.awaitAll()`:
   - Simpan `encodedPolyline`, `distanceMeters`, dan `durationSeconds` ke `dayRoutes[day]`.
   - **Normalisasi Jam**: Iterasi segmen `i → i+1`, isi `travelDistanceFromPrevM` & `travelDurationFromPrevMin`. Jika `stop[i+1].startTime < prevStop.endTime + travelDuration + 5 min`, geser `startTime` & `endTime` secara proporsional.
6. Kembalikan objek `Itinerary` final ke layar **Preview** (langkah 4–5 juga dipanggil ulang otomatis setiap kali pengguna mengubah urutan/menambah/menghapus destinasi di Edit Mode).

---

## 5. Spesifikasi Teknis 3 Sensor Wajib & Navigation Engine (Kotlin)

### 5.1 Sensor 1 — GPS (`LocationTracker.kt`)
- Menggunakan `FusedLocationProviderClient` dibungkus dalam `callbackFlow<Location>` pada `ActiveTripScreen`:
  - `LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2500L).setMinUpdateIntervalMillis(1500L).setMinUpdateDistanceMeters(3f).build()`.
  - `awaitClose { fusedClient.removeLocationUpdates(callback) }` memastikan sensor GPS otomatis berhenti begitu flow berhenti dikoleksi (saat keluar layar / `Lifecycle.State.STARTED` berakhir).
- Fungsi `suspend fun getCurrentLocationOnce(): Location?` menggunakan `fusedClient.getCurrentLocation(...).await()` untuk chip GPS di AI Chat.

### 5.2 Sensor 2 — Akselerometer + Magnetometer (`CompassSensorManager.kt`)
- Membungkus `SensorManager` dalam `callbackFlow<Float>` (azimuth `0f..360f`):
  - Mendaftarkan secara eksplisit **`Sensor.TYPE_ACCELEROMETER`** dan **`Sensor.TYPE_MAGNETIC_FIELD`** (`SensorManager.SENSOR_DELAY_UI`).
  - Menghitung `SensorManager.getRotationMatrix(R, I, gravity, geomagnetic)` dan `SensorManager.getOrientation(R, orientation)`.
  - Menambahkan koreksi deklinasi *True North* via `GeomagneticField` saat koordinat GPS tersedia.
  - Menerapkan *circular low-pass filter*:
    ```kotlin
    val delta = ((targetDeg - currentDeg + 540f) % 360f) - 180f
    val smoothedDeg = (currentDeg + 0.18f * delta + 360f) % 360f
    ```
  - Emit hanya jika `abs(delta) >= 1.5f` dan otomatis `sensorManager.unregisterListener(listener)` di `awaitClose`.

### 5.3 Sensor 3 — Kamera (`CameraCaptureManager.kt`)
- Menggunakan **CameraX** (`ProcessCameraProvider`, `Preview`, `ImageCapture` dengan `CAPTURE_MODE_MINIMIZE_LATENCY`).
- Mematuhi aturan *immutable builder chaining* CameraX (selalu assign hasil builder sebelum `.build()`).
- Menulis langsung ke `filesDir/trip_photos/{uid}/{itineraryId}/photo_{timestamp}.jpg` melalui `ImageCapture.OutputFileOptions.Builder(file).build()`, lalu menyimpan metadata ke Room (`PhotoRepository.saveCapturedPhoto(...)`) di `Dispatchers.IO`.

### 5.4 Engine Navigasi & Edge Case (`TripNavigationEngine.kt` & `GeoGeometryUtils.kt`)
Konstanta default yang disepakati:
- `ARRIVAL_RADIUS_METERS = 40.0` (**≤ 40 meter**)
- `OFF_ROUTE_THRESHOLD_METERS = 80.0` (**> 80 meter**)
- `OFF_ROUTE_SUSTAINED_MS = 10_000L` (**≥ 10 detik**)
- `REROUTE_COOLDOWN_MS = 20_000L` (**20 detik**)
- `LATE_THRESHOLD_MINUTES = 15` (**> 15 menit**)

Logika inti:
1. **Arrival Geofence (`≤ 40m`)**: Haversine distance ke destinasi aktif ≤ 40m (dipicu maksimal 1x per stop) → emit `TripEvent.ShowArrivalDialog(stop)` dengan `stop.notes` bersifat **read-only**.
2. **Off-Route (`> 80m` selama `≥ 10s`)**: Jarak minimum titik GPS ke segmen polyline rute aktif > 80m selama ≥ 10 detik + melewati *cooldown* 20 detik → panggil `geoapifyApiClient.fetchRoute(currentLocation, targetStop)`.
3. **Running Late (`> 15 menit`)**: `nowMinutes + etaMinutes > scheduledStartMinutes + 15` (1x per stop) → emit `TripEvent.ShowDelayDialog(delayMinutes)` dengan 3 opsi (*Geser Jadwal*, *Gemini AI Re-plan*, *Skip*).
4. **Shift Schedule**: Menambahkan `delayMinutes` ke `startTime` & `endTime` destinasi aktif serta seluruh destinasi `UPCOMING` tersisa di `currentDayNumber`.
5. **Transisi Hari & Selesai**:
   - Destinasi terakhir hari ini selesai & `currentDayNumber < totalDays` → emit `TripEvent.ShowDayCompletedDialog(currentDayNumber)`.
   - Destinasi terakhir hari terakhir selesai (atau menu *"Akhiri Perjalanan"*) → status Firestore menjadi `FINISHED` → emit `TripEvent.ShowTripCompletedDialog`.

---

## 6. Struktur Package (Full Kotlin)

```text
app/src/main/java/com/example/fp_cabs/
├── MainActivity.kt                        Entry point Compose (enableEdgeToEdge) + AppNavGraph
├── CabsApp.kt                             Application class + Dependency Container sederhana
├── model/
│   ├── Itinerary.kt                       (Itinerary, ItineraryStatus, DayRoute)
│   ├── ItineraryStop.kt                   (ItineraryStop, StopStatus)
│   ├── ChatMessage.kt                     (ChatMessage, ChatRole, AiChatResponse)
│   ├── RouteResult.kt                     (RouteResult, RouteLeg, GeoPoint)
│   └── TripUiState.kt                     (TripUiState, TripEvent sealed interface)
├── sensor/
│   ├── LocationTracker.kt                 [Sensor 1: GPS] FusedLocationProviderClient + callbackFlow
│   ├── CompassSensorManager.kt            [Sensor 2: Accel + Mag] RotationMatrix + Low-Pass Filter
│   └── CameraCaptureManager.kt            [Sensor 3: CameraX] Preview + ImageCapture
├── data/
│   ├── remote/
│   │   ├── GeminiApiClient.kt             (sendChatTurn, generateStructuredItinerary, replanRemainingStops)
│   │   └── GeoapifyApiClient.kt           (geocodePlace, autocompletePlaces, fetchRoute)
│   ├── local/
│   │   ├── TripPhotoEntity.kt
│   │   ├── TripPhotoDao.kt
│   │   ├── AppLocalDatabase.kt
│   │   └── LocalPhotoStorage.kt
│   └── repository/
│       ├── AuthRepository.kt              (Firebase Auth Email/Password + await)
│       ├── ItineraryRepository.kt         (Firestore CRUD users/{uid}/itineraries/{id})
│       └── PhotoRepository.kt             (Room Flow + Local JPEG cleanup)
├── domain/
│   ├── ItineraryScheduler.kt              (Gemini -> Parallel Geocode -> Per-Day Routing -> Sync Jam)
│   ├── TripNavigationEngine.kt            (Arrival <=40m, Off-route >80m, Late >15m, Shift, Day/Trip End)
│   └── GeoGeometryUtils.kt                (Haversine, Point-to-Segment distance, Circular angle smoothing)
├── viewmodel/
│   ├── AuthViewModel.kt                   (StateFlow<AuthUiState>)
│   ├── ChatPlannerViewModel.kt            (StateFlow<ChatUiState>)
│   ├── PreviewViewModel.kt                (StateFlow<PreviewUiState> + Edit & Re-route)
│   ├── ActiveTripViewModel.kt             (StateFlow<TripUiState> + SharedFlow<TripEvent>)
│   └── AlbumViewModel.kt                  (StateFlow<AlbumUiState> — Saved, Finished, Recap)
└── ui/
    ├── theme/                             (Color.kt, Type.kt, Theme.kt — Clean Mono & Ocean Teal)
    ├── navigation/                        (Screen.kt, AppNavGraph.kt)
    ├── auth/                              (LoginScreen.kt, RegisterScreen.kt)
    ├── chat/                              (ChatPlannerScreen.kt)
    ├── preview/                           (PreviewItineraryScreen.kt, TimelineTab.kt, SheetsTableSection.kt, EditStopBottomSheet.kt, MapPreviewTab.kt)
    ├── trip/                              (ActiveTripScreen.kt, ArrivalDialog.kt, DelayAdjustmentDialog.kt, DayCompletedDialog.kt, TripCompletedDialog.kt, CameraCaptureScreen.kt)
    ├── album/                             (AlbumScreen.kt, TripRecapScreen.kt, PhotoViewerDialog.kt)
    ├── profile/                           (ProfileScreen.kt)
    └── components/                        (MapLibreMapView.kt, CompactTimeline.kt, DayFilterChips.kt, LoadingOverlay.kt)
```

---

## 7. Panduan Langkah-demi-Langkah Setup Kredensial

Lakukan 4 langkah berikut sebelum menjalankan aplikasi pertama kali di emulator atau HP fisik:

### Langkah 1 — Setup Firebase (Gratis di Spark Plan)
1. Buka [Firebase Console](https://console.firebase.google.com/) → klik **Add project** → beri nama `Cabs`.
2. Klik ikon **Android** (*Add app*):
   - **Android package name**: `com.example.fp_cabs` *(wajib persis sama dengan `applicationId`)*.
   - **App nickname**: `Cabs`.
   - Klik **Register app** → unduh **`google-services.json`**.
3. Pindahkan `google-services.json` ke `c:\Kuliah\Sem5\Pemmob\FP\app\google-services.json`. *(Tambahkan `app/google-services.json` ke `.gitignore` bila repo publik.)*
4. Buka **Build → Authentication → Get started → Sign-in method → Email/Password** → aktifkan **Enable** → **Save**.
5. Buka **Build → Firestore Database → Create database** → pilih lokasi terdekat (`asia-southeast2` Jakarta / `asia-southeast1` Singapore) → pilih **Start in production mode** → buka tab **Rules**, tempel **Firestore Security Rules** dari Bagian 3.2, lalu klik **Publish**.

### Langkah 2 — Dapatkan Gemini API Key
1. Buka [Google AI Studio — API Keys](https://aistudio.google.com/apikey) dan login akun Google.
2. Klik **Create API key** → salin API key.

### Langkah 3 — Dapatkan Geoapify API Key
1. Daftar/login di [Geoapify MyProjects](https://myprojects.geoapify.com/) *(free tier 3.000 credits/hari untuk Map Tiles, Geocoding, Autocomplete, dan Routing dalam 1 key)*.
2. Klik **Add a new project** → beri nama `Cabs` → salin **API Key**.

### Langkah 4 — Simpan API Key ke `local.properties`
Tambahkan dua baris berikut di bagian paling bawah file `c:\Kuliah\Sem5\Pemmob\FP\local.properties` (sudah diabaikan oleh `.gitignore`):
```properties
GEMINI_API_KEY=AIzaSyxxxxxxxxxxxxxxxxxxxxxxxxxxxx
GEOAPIFY_API_KEY=xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
```
Lakukan **Gradle Sync** agar `BuildConfig.GEMINI_API_KEY` dan `BuildConfig.GEOAPIFY_API_KEY` otomatis tersedia.

---

## 8. Tahapan Eksekusi (Implementation Roadmap)

| Fase | Fokus Pekerjaan | Output Terukur |
|---|---|---|
| **Fase 1** | Setup Gradle (AGP 9 + Compose + KSP + Firebase + MapLibre + CameraX + Room KTX + OkHttp/Gson), Manifest, `BuildConfig`, Theme **Clean Mono & Ocean Teal**, & Navigation Shell | Build debug sukses + bottom nav 3 tab + Light/Dark theme aktif |
| **Fase 2** | Auth & Data Layer: Data classes, `AuthRepository`, `ItineraryRepository` (Firestore), Room Local Photo DB, `LoginScreen`, `RegisterScreen`, & `ProfileScreen` | Register/Login/Logout berhasil + isolasi data Firestore terverifikasi |
| **Fase 3** | AI Chat & Hybrid Scheduler: `GeminiApiClient`, `GeoapifyApiClient`, `ItineraryScheduler` (parallel Coroutines, single-day & multi-day), `ChatPlannerViewModel`, & `ChatPlannerScreen` | Chat 3 input → saran adaptif → finalisasi itinerary tervalidasi koordinat & rute |
| **Fase 4** | Preview, Editing & Album Saved: `MapLibreMapView`, `PreviewItineraryScreen` (Tab 1 Timeline→Sheets + Edit Mode + Day Chips + Tab 2 Maps Preview), & `AlbumScreen` | Edit notes/jadwal/urutan + hitung ulang rute otomatis + simpan ke Firestore `SAVED` |
| **Fase 5** | 3 Sensor & Active Trip: `LocationTracker`, `CompassSensorManager`, `CameraCaptureManager`, `TripNavigationEngine`, `ActiveTripScreen`, `CameraCaptureScreen`, & 4 Dialogs (`Arrival`, `Delay`, `DayCompleted`, `TripCompleted`) | Navigasi real-time GPS + heading cone kompas + kamera recap + edge cases telat/off-route/skip |
| **Fase 6** | Album Finished Recap, Unit Tests & End-to-End QA: `TripRecapScreen`, `PhotoViewerDialog`, Unit Tests, & Testing Emulator + HP Fisik | Seluruh unit test hijau, APK debug bersih, seluruh alur PRD lolos verifikasi |

---

## 9. Rencana Pengujian & Verifikasi

### 9.1 Automated Unit Tests (Kotlin JUnit)
```powershell
.\gradlew.bat testDebugUnitTest
```
1. **`GeoGeometryUtilsTest.kt`**: Haversine distance, radius kedatangan **≤ 40m** (`39.9m` vs `40.1m`), point-to-segment *off-route* **> 80m**, dan *circular low-pass smoothing* `359° ↔ 1°`.
2. **`ItinerarySchedulerTest.kt`**: Parsing JSON Gemini (1 hari & 3 hari), parsing GeoJSON Geoapify, dan normalisasi jam jadwal per hari.
3. **`TripNavigationEngineTest.kt`**: Deteksi keterlambatan (`> 15 menit`), *shift schedule*, transisi status stop (`UPCOMING` → `ACTIVE` → `DONE`/`SKIPPED`), transisi antar hari (*DayCompleted*), dan penyelesaian trip (*TripCompleted*).

### 9.2 Build Verification
```powershell
.\gradlew.bat assembleDebug
```

### 9.3 Manual End-to-End QA Checklist (Emulator & HP Fisik)
- [ ] **Auth & Isolasi Akun**: Register akun A & B, pastikan itinerary masing-masing terisolasi di Firestore.
- [ ] **AI Chat Adaptif**: Uji 1 hari dan multi-hari, uji chip *"Gunakan Lokasi GPS Saya"*, pastikan pertanyaan personalisasi adaptif (tidak kaku).
- [ ] **Preview & Edit Mode**:
  - [ ] Scroll Tab 1 melewati kartu terakhir timeline → tersambung mulus ke Sheets/Tabel.
  - [ ] Edit notes pada destinasi #1 (isi teks) dan kosongkan notes pada destinasi #2.
  - [ ] Ubah urutan / tambah destinasi baru → pastikan rute di Tab 2 MapLibre terbarui otomatis.
  - [ ] Swipe ke Tab 2 & uji Day Chips untuk itinerary multi-hari.
- [ ] **3 Sensor di Active Trip**:
  - [ ] **GPS**: Simulasi rute lewat *Android Studio Emulator → Extended Controls → Location* (atau HP fisik): verifikasi *auto re-route* saat > 80m selama ≥ 10 detik dan Pop-up *Arrived* otomatis saat ≤ 40m.
  - [ ] **Akselerometer + Magnetometer**: Putar HP fisik 360° → verifikasi *heading cone* di peta berputar halus.
  - [ ] **Kamera (CameraX)**: Ambil foto dari Floating Camera FAB dan dari ikon kamera di Pop-up *Arrived*.
- [ ] **Arrival Read-Only & Edge Cases**:
  - [ ] Destinasi #1 (ada notes) → tampil notes **read-only** tanpa kolom edit.
  - [ ] Destinasi #2 (notes kosong) → tampil tombol **"Search up this place"** dan membuka search engine perangkat.
  - [ ] Uji Pop-up *Running Late* → tes opsi *Geser Jadwal*, *Gemini AI Re-plan*, dan *Skip*.
  - [ ] Uji Multi-Day *Istirahat & Simpan Progress* → verifikasi muncul di Album `Saved` dengan badge *"Sedang Berjalan"* dan bisa di-**Resume**.
  - [ ] Uji *Akhiri Perjalanan* & penyelesaian destinasi terakhir → Pop-up Recap → otomatis masuk ke **Album → Finished** dengan galeri foto lokal lengkap & *fullscreen viewer*.
