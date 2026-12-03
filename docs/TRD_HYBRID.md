# Technical Requirements Document (TRD) — Cabs (Versi Hybrid: Kotlin Compose UI + Java Core)

| Atribut | Detail |
|---|---|
| **Nama Aplikasi** | **Cabs** (`com.example.fp_cabs`) |
| **Varian Arsitektur** | **Hybrid — UI Jetpack Compose (Kotlin) + Core Logic, 3 Sensor, API, Repo & ViewModel (Java)** |
| **Android Build** | AGP `9.5.3` · Gradle `9.6.0` · `minSdk 24` · `compileSdk/targetSdk 37` · Java 11 |
| **Concurrency & State** | Java `ExecutorService` + `LiveData` (`observeAsState()` di Compose Kotlin) |
| **Layanan Eksternal** | Firebase Auth (Email/Password), Cloud Firestore, Gemini 2.5 Flash API, Geoapify (Vector Tiles, Geocoding, Autocomplete, Routing) |
| **Dokumen Terkait** | [PRD.md](./PRD.md) · [DESIGN.md](./DESIGN.md) · [TRD_KOTLIN.md](./TRD_KOTLIN.md) *(versi alternatif Full Kotlin)* |

---

## 1. Gambaran Arsitektur Sistem (Hybrid Kotlin UI + Java Core)

**Cabs** versi **Hybrid** memisahkan bahasa secara bersih berdasarkan batas layer:
- **Layer UI (`ui/` & `MainActivity.kt`) ditulis dalam Kotlin** karena Jetpack Compose secara teknis mewajibkan Kotlin Compiler Plugin (`@Composable`).
- **Seluruh Layer Inti (`model/`, `sensor/`, `data/`, `domain/`, `viewmodel/`) ditulis dalam Java 11 murni**, sehingga seluruh logika penjadwalan AI, pemrosesan 3 sensor perangkat keras, panggilan REST API Gemini & Geoapify, akses Cloud Firestore, serta database lokal Room berada di kode Java.
- **Jembatan Java ↔ Kotlin**: ViewModel Java mengekspos `LiveData<UiState>` dan *single-event wrapper* `LiveData<Event<TripEvent>>` yang diobservasi secara idiomatis di Kotlin Compose melalui `observeAsState()`.

```mermaid
flowchart TB
    subgraph UI["Presentation Layer (Kotlin — Jetpack Compose Material 3)"]
        NAV["AppNavGraph.kt & BottomNav"]
        SCR["Screens (.kt): Auth | Chat | Preview | ActiveTrip | Camera | Album | Recap | Profile"]
        MAPW["MapLibreMapView.kt (AndroidView) & CameraPreview (AndroidView)"]
    end

    subgraph VM["State Layer (Java ViewModel)"]
        VMS["Java ViewModels + MutableLiveData<UiState> + ExecutorService"]
    end

    subgraph DOM["Domain & Sensor Layer (Java)"]
        SCH["ItineraryScheduler.java (CompletableFuture / ExecutorService)"]
        ENG["TripNavigationEngine.java & GeoGeometryUtils.java"]
        S1["Sensor 1: LocationTracker.java (GPS Listener)"]
        S2["Sensor 2: CompassSensorManager.java (Accel + Mag Listener)"]
        S3["Sensor 3: CameraCaptureManager.java (CameraX)"]
    end

    subgraph DATA["Data Layer (Java)"]
        AUTH["AuthRepository.java (Firebase Auth Task Listeners)"]
        FSTORE["ItineraryRepository.java (Cloud Firestore Task Listeners)"]
        ROOM["PhotoRepository.java (Room Java + Local JPEG Storage)"]
        GEM["GeminiApiClient.java (OkHttp + Gson)"]
        GEO["GeoapifyApiClient.java (OkHttp + Gson)"]
    end

    UI -->|observeAsState| VM
    VM --> DOM
    VM --> DATA
    SCH --> GEM
    SCH --> GEO
    ENG --> S1
    ENG --> S2
    S3 --> ROOM
```

---

## 2. Konfigurasi Build & Dependencies (AGP 9.5.3 — Hybrid)

> [!IMPORTANT]
> **Catatan Penting AGP 9.5.3 (*Built-in Kotlin*)**
> AGP 9 sudah menyertakan dukungan kompilasi Kotlin + Java bersama secara bawaan. **Jangan** menambahkan plugin `org.jetbrains.kotlin.android`. Cukup tambahkan:
> - `org.jetbrains.kotlin.plugin.compose` (Compose Compiler untuk layer UI Kotlin)
> - `com.google.gms.google-services` (Firebase)
> - Karena Entity & DAO Room ditulis dalam **Java**, Room compiler cukup memakai `annotationProcessor(libs.room.compiler)` standar **tanpa perlu plugin KSP**.

### 2.1 Daftar Dependencies (`gradle/libs.versions.toml`)
- **Plugins**:
  - `com.android.application` (`9.5.3`)
  - `org.jetbrains.kotlin.plugin.compose` (selaras versi Kotlin bawaan AGP 9)
  - `com.google.gms.google-services`
- **Jetpack Compose & Java Interop**:
  - `androidx.compose:compose-bom`, `ui`, `ui-tooling-preview`, `material3`, `material-icons-extended`
  - `androidx.compose.runtime:runtime-livedata` *(jembatan `LiveData.observeAsState()`)*
  - `androidx.activity:activity-compose`
  - `androidx.navigation:navigation-compose`
  - `androidx.lifecycle:lifecycle-viewmodel`, `lifecycle-livedata`, `lifecycle-viewmodel-compose`
  - `androidx.annotation:annotation` *(`@NonNull` / `@Nullable` untuk keamanan interop Java → Kotlin)*
- **Firebase**:
  - `com.google.firebase:firebase-bom`, `firebase-auth`, `firebase-firestore`
- **Maps & GPS**:
  - `org.maplibre.gl:android-sdk`
  - `com.google.android.gms:play-services-location`
- **CameraX**:
  - `androidx.camera:camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`
- **Database Lokal (Room Java)**:
  - `androidx.room:room-runtime`, `annotationProcessor(libs.room.compiler)`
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

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // ...
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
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

*(Catatan Java Firestore: seluruh POJO model di `model/*.java` menyediakan public no-arg constructor + getter/setter standar agar serialisasi `DocumentSnapshot.toObject(...)` Firestore berjalan mulus.)*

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

### 3.3 Room Local Database (Java) & Penyimpanan Foto Lokal
- **Direktori file foto**: `{context.filesDir}/trip_photos/{uid}/{itineraryId}/photo_{timestamp}.jpg`
- **Tabel Room `trip_photos` (`TripPhotoEntity.java`)**:

| Kolom | Tipe Java | Keterangan |
|---|---|---|
| `id` | `long` (`@PrimaryKey(autoGenerate = true)`) | ID lokal foto |
| `uid` | `@NonNull String` (Indexed) | UID akun Firebase pemilik |
| `itineraryId` | `@NonNull String` (Indexed) | ID dokumen itinerary Firestore |
| `dayNumber` | `int` | Hari ke-berapa foto diambil (`1..N`) |
| `stopId` | `@Nullable String` | ID destinasi terkait (Arrival Popup atau stop aktif terdekat) |
| `stopName` | `@NonNull String` | Label nama destinasi untuk tampilan Recap |
| `filePath` | `@NonNull String` | Path absolut file `.jpg` lokal |
| `lat` / `lng` | `double` | Koordinat GPS saat foto diambil |
| `takenAt` | `long` | Epoch milliseconds |

- **DAO Pattern (`TripPhotoDao.java`)**:
  - `LiveData<List<TripPhotoEntity>> observePhotosByItinerary(String uid, String itineraryId);`
  - `long insertPhoto(TripPhotoEntity photo);` *(dipanggil di background `ExecutorService`)*
  - `void deletePhotoById(long id);`
  - `void deletePhotosByItinerary(String uid, String itineraryId);`
- **Penanganan Hapus & Multi-Device**:
  - Saat itinerary dihapus dari Album, `PhotoRepository.java` menjalankan penghapusan baris Room + folder `filesDir/trip_photos/{uid}/{itineraryId}/` di `ExecutorService`.
  - Saat membuka `TripRecapScreen.kt`, setiap `filePath` diverifikasi `new File(filePath).exists()`. Jika `photoCount > 0` di Firestore tetapi list file lokal kosong, UI menampilkan placeholder *"Foto perjalanan tersimpan di perangkat asal"*.

---

## 4. Kontrak API Eksternal & Algoritma Hybrid (Java)

### 4.1 Gemini API (`GeminiApiClient.java` — `gemini-2.5-flash`)
Endpoint REST via OkHttp sinkron di dalam `ExecutorService`:
`POST https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key={GEMINI_API_KEY}`

#### Mode 1 — Chat Interaktif Adaptif (`sendChatTurn(history, callback)`)
- Mengirim `systemInstruction` berbahasa Indonesia + `contents[]` (riwayat percakapan `user` & `model`).
- Aturan `systemInstruction`:
  1. Tahap awal: tanyakan 3 input utama secara ramah — **Kapan**, **Di mana**, **Ngapain**.
  2. Setelah 3 input lengkap: berikan **saran rencana awal ringkas** + ajukan 2–4 pertanyaan personalisasi yang **adaptif dan relevan** dengan konteks (misalnya — *hanya sebagai contoh, bukan checklist kaku* — budget, mood, pace/waktu luang, moda transport, titik awal, pantangan kuliner, atau teman perjalanan).
  3. Mengembalikan JSON terstruktur ringan yang diparse Gson ke `AiChatResponse.java`:
     - `String replyText` — teks balasan natural untuk bubble AI.
     - `List<String> quickReplies` — maks 3–4 saran jawaban singkat kontekstual.
     - `boolean suggestGpsStartPoint` — apakah relevan menampilkan chip *"Gunakan Lokasi GPS Saya"*.
     - `boolean readyToFinalize` — menjadi `true` setelah 3 input utama + saran awal diberikan sehingga tombol *"Buat Final Itinerary"* aktif.

#### Mode 2 — Final Itinerary Generation (`generateStructuredItinerary(history, startPoint)`)
Menggunakan `generationConfig.responseMimeType = "application/json"` dengan `responseSchema` ketat agar Gemini menghasilkan daftar destinasi per hari (`dayNumber = 1..totalDays`), `searchQuery` yang jelas untuk Geoapify (misal `"Rawon Setan Embong Malang Surabaya"`), jam mulai–selesai, durasi, estimasi biaya, dan `notes` opsional (boleh kosong `""` jika tidak ada catatan khusus).

#### Mode 3 — Mid-Trip AI Re-plan (`replanRemainingStops(currentLoc, nowTime, remainingStops, prefs)`)
Dipanggil saat user terlambat > 15 menit (atau menekan *"Sesuaikan Jadwal"*) dan memilih **"Minta AI Sesuaikan"**:
- Input: koordinat GPS saat ini, jam saat ini (`HH:mm`), sisa destinasi hari ini, preferensi awal.
- Output JSON: rekomendasi sisa destinasi yang sudah dioptimalkan (mempersingkat durasi, menukar urutan, atau mengganti destinasi terlalu jauh dengan alternatif terdekat) + `reasonSummary` singkat untuk persetujuan pengguna.

---

### 4.2 Geoapify API (`GeoapifyApiClient.java`)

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

### 4.3 Algoritma `ItineraryScheduler.java` (`ExecutorService`)
Dijalankan di background thread pool (`Executors.newFixedThreadPool(4)`) dan mengembalikan hasil melalui `SchedulerCallback` (dengan pembaruan progres tahap demi tahap via `MutableLiveData.postValue(...)`):
1. Panggil `geminiApiClient.generateStructuredItinerary(chatHistory, startPoint)`.
2. Geocode kota tujuan terlebih dahulu untuk titik bias `(cityLat, cityLng)`.
3. **Verifikasi Koordinat**: Untuk setiap `ItineraryStop`, panggil `geoapifyApiClient.geocodePlace(stop.getSearchQuery(), cityLat, cityLng)` (dapat dijalankan paralel dengan `ExecutorService.invokeAll(...)`). Jika gagal, retry otomatis dengan `stop.getName() + ", " + itinerary.getCity()`.
4. Kelompokkan `stops` per `dayNumber` (`1..totalDays`).
5. **Per-Day Routing**: Untuk setiap hari `d`, panggil `geoapifyApiClient.fetchRoute(waypointsDayD, mode)`:
   - Simpan `encodedPolyline`, `distanceMeters`, dan `durationSeconds` ke `dayRoutes.put(String.valueOf(d), route)`.
   - **Normalisasi Jam**: Iterasi segmen `i → i+1`, isi `travelDistanceFromPrevM` & `travelDurationFromPrevMin`. Jika `stop[i+1].startTime < prevStop.endTime + travelDuration + 5 min`, geser `startTime` & `endTime` secara proporsional.
6. Kembalikan objek `Itinerary` final ke layar **Preview** (langkah 4–5 juga dipanggil ulang otomatis setiap kali pengguna mengubah urutan/menambah/menghapus destinasi di Edit Mode).

---

## 5. Spesifikasi Teknis 3 Sensor Wajib & Navigation Engine (Java)

### 5.1 Sensor 1 — GPS (`LocationTracker.java`)
- Menggunakan `FusedLocationProviderClient` dengan interface `LocationUpdateListener`:
  - `LocationRequest`: `Priority.PRIORITY_HIGH_ACCURACY`, interval `2500L`, minInterval `1500L`, `minUpdateDistanceMeters = 3f`.
  - Lifecycle: dipanggil `startTracking(listener)` dari `DisposableEffect` di `ActiveTripScreen.kt` dan `stopTracking()` saat `onDispose` / `ON_PAUSE`.
- Fungsi `getCurrentLocationOnce(OnLocationResult callback)` dipakai oleh chip GPS di AI Chat.

### 5.2 Sensor 2 — Akselerometer + Magnetometer (`CompassSensorManager.java`)
- Mengimplementasikan `SensorEventListener` dan mendaftarkan secara eksplisit 2 sensor perangkat keras melalui `SensorManager`:
  - `Sensor.TYPE_ACCELEROMETER` (`SensorManager.SENSOR_DELAY_UI`)
  - `Sensor.TYPE_MAGNETIC_FIELD` (`SensorManager.SENSOR_DELAY_UI`)
- Perhitungan orientasi:
  1. Simpan pembacaan `gravity[3]` dan `geomagnetic[3]` dengan low-pass filter (`alpha = 0.2f`).
  2. Panggil `SensorManager.getRotationMatrix(R, I, gravity, geomagnetic)` lalu `SensorManager.getOrientation(R, orientation)`.
  3. Tambahkan koreksi deklinasi *True North* via `new GeomagneticField(...).getDeclination()` saat koordinat GPS tersedia.
  4. Terapkan *circular low-pass filter* untuk mengatasi batas `359° ↔ 0°`:
     ```java
     float delta = ((targetDeg - currentDeg + 540f) % 360f) - 180f;
     float smoothedDeg = (currentDeg + 0.18f * delta + 360f) % 360f;
     ```
  5. Kirim ke `CompassListener.onAzimuthChanged(smoothedDeg)` hanya jika `Math.abs(delta) >= 1.5f` dan wajib memanggil `sensorManager.unregisterListener(this)` pada `stop()`.

### 5.3 Sensor 3 — Kamera (`CameraCaptureManager.java`)
- Menggunakan **CameraX** (`ProcessCameraProvider`, `Preview`, `ImageCapture` dengan `CAPTURE_MODE_MINIMIZE_LATENCY`).
- Mematuhi aturan *immutable builder chaining* CameraX (selalu assign hasil builder sebelum `.build()`).
- Menulis langsung ke `filesDir/trip_photos/{uid}/{itineraryId}/photo_{timestamp}.jpg` melalui `ImageCapture.OutputFileOptions.Builder(file).build()`, lalu memanggil `PhotoRepository.saveCapturedPhoto(...)` pada `ExecutorService` dan meneruskan notifikasi hasil ke `MainLooper`.

### 5.4 Engine Navigasi & Edge Case (`TripNavigationEngine.java` & `GeoGeometryUtils.java`)
Konstanta default yang disepakati:
- `ARRIVAL_RADIUS_METERS = 40.0` (**≤ 40 meter**)
- `OFF_ROUTE_THRESHOLD_METERS = 80.0` (**> 80 meter**)
- `OFF_ROUTE_SUSTAINED_MS = 10_000L` (**≥ 10 detik**)
- `REROUTE_COOLDOWN_MS = 20_000L` (**20 detik**)
- `LATE_THRESHOLD_MINUTES = 15` (**> 15 menit**)

Logika inti:
1. **Arrival Geofence (`≤ 40m`)**: Jarak Haversine ke destinasi aktif ≤ 40m (dipicu maksimal 1x per stop) → post event `ShowArrivalDialog(stop)` dengan `stop.getNotes()` bersifat **read-only**.
2. **Off-Route (`> 80m` selama `≥ 10s`)**: Jarak minimum titik GPS ke segmen polyline rute aktif > 80m selama ≥ 10 detik + melewati *cooldown* 20 detik → panggil `geoapifyApiClient.fetchRoute(currentLocation, targetStop)`.
3. **Running Late (`> 15 menit`)**: `nowMinutes + etaMinutes > scheduledStartMinutes + 15` (1x per stop) → post event `ShowDelayDialog(delayMinutes)` dengan 3 opsi (*Geser Jadwal*, *Gemini AI Re-plan*, *Skip*).
4. **Shift Schedule**: Menambahkan `delayMinutes` ke `startTime` & `endTime` destinasi aktif serta seluruh destinasi `UPCOMING` tersisa di `currentDayNumber`.
5. **Transisi Hari & Selesai**:
   - Destinasi terakhir hari ini selesai & `currentDayNumber < totalDays` → post event `ShowDayCompletedDialog(currentDayNumber)`.
   - Destinasi terakhir hari terakhir selesai (atau menu *"Akhiri Perjalanan"*) → status Firestore menjadi `FINISHED` → post event `ShowTripCompletedDialog`.

---

## 6. Pola Interop Java ↔ Kotlin & Struktur Package

### 6.1 Aturan Kebersihan Interop
1. **Anotasi Nullability Wajib**: Semua field/method publik di class Java diberi `@NonNull` atau `@Nullable` (`androidx.annotation.*`) agar Kotlin tidak memperlakukannya sebagai *platform type* (`String!`).
2. **Immutable Snapshot untuk Compose**: Setiap kali state berubah di ViewModel Java, buat objek snapshot baru `UiState` (atau salinan list `Collections.unmodifiableList(...)`) sebelum memanggil `liveData.postValue(newState)` agar Jetpack Compose mendeteksi rekomposisi secara akurat.
3. **One-Shot Events**: Dialog *Arrived*, *Running Late*, *Day Completed*, dan *Trip Completed* dibungkus dalam class utilitas `OneTimeEvent<T>` (`getContentIfNotHandled()`) di Java agar tidak muncul berulang saat rotasi layar / rekomposisi.

### 6.2 Struktur Package (`[Kotlin]` vs `[Java]`)

```text
app/src/main/java/com/example/fp_cabs/
├── MainActivity.kt                        [Kotlin] Entry point Compose (enableEdgeToEdge) + AppNavGraph
├── CabsApp.java                           [Java]   Application class + Service Locator / AppContainer
├── util/
│   ├── ResultCallback.java                [Java]   Generic async callback (onSuccess / onError)
│   └── OneTimeEvent.java                  [Java]   Wrapper event sekali konsumsi untuk LiveData
├── model/
│   ├── Itinerary.java                     [Java]   POJO Firestore (no-arg constructor + getter/setter)
│   ├── ItineraryStop.java                 [Java]   POJO destinasi (dayNumber, notes, status, coords)
│   ├── DayRoute.java                      [Java]   POJO rute per hari (polyline, distance, duration)
│   ├── ChatMessage.java                   [Java]   POJO pesan chat + quickReplies
│   ├── AiChatResponse.java                [Java]   POJO respons terstruktur chat Gemini
│   ├── RouteResult.java                   [Java]   POJO hasil Geoapify Routing
│   └── TripUiState.java                   [Java]   Immutable snapshot state untuk ActiveTripScreen
├── sensor/
│   ├── LocationTracker.java               [Java]   [Sensor 1: GPS] FusedLocationProviderClient
│   ├── CompassSensorManager.java          [Java]   [Sensor 2: Accel + Mag] RotationMatrix + Low-Pass
│   └── CameraCaptureManager.java          [Java]   [Sensor 3: CameraX] Preview + ImageCapture
├── data/
│   ├── remote/
│   │   ├── GeminiApiClient.java           [Java]   OkHttp + Gson (Chat, Structured JSON, AI Re-plan)
│   │   └── GeoapifyApiClient.java         [Java]   OkHttp + Gson (Geocode, Autocomplete, Routing)
│   ├── local/
│   │   ├── TripPhotoEntity.java           [Java]   Room @Entity
│   │   ├── TripPhotoDao.java              [Java]   Room @Dao (LiveData + write methods)
│   │   ├── AppLocalDatabase.java          [Java]   Room @Database singleton
│   │   └── LocalPhotoStorage.java         [Java]   Manajemen direktori file JPEG lokal
│   └── repository/
│       ├── AuthRepository.java            [Java]   Firebase Auth Email/Password
│       ├── ItineraryRepository.java       [Java]   Firestore CRUD users/{uid}/itineraries/{id}
│       └── PhotoRepository.java           [Java]   Room + LocalPhotoStorage via ExecutorService
├── domain/
│   ├── ItineraryScheduler.java            [Java]   Gemini -> Geocode -> Per-Day Routing -> Sync Jam
│   ├── TripNavigationEngine.java          [Java]   Arrival <=40m, Off-route >80m, Late >15m, Shift
│   └── GeoGeometryUtils.java              [Java]   Haversine, Point-to-Segment, Circular smoothing
├── viewmodel/
│   ├── AuthViewModel.java                 [Java]   LiveData<AuthUiState>
│   ├── ChatPlannerViewModel.java          [Java]   LiveData<ChatUiState>
│   ├── PreviewViewModel.java              [Java]   LiveData<PreviewUiState> + Edit & Re-route
│   ├── ActiveTripViewModel.java           [Java]   LiveData<TripUiState> + LiveData<OneTimeEvent<...>>
│   └── AlbumViewModel.java                [Java]   LiveData<AlbumUiState> (Saved, Finished, Recap)
└── ui/                                    [Kotlin] 100% Jetpack Compose Material 3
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
Lakukan **Gradle Sync** agar `BuildConfig.GEMINI_API_KEY` dan `BuildConfig.GEOAPIFY_API_KEY` otomatis tersedia untuk kode Java maupun Kotlin.

---

## 8. Tahapan Eksekusi (Implementation Roadmap)

| Fase | Fokus Pekerjaan | Output Terukur |
|---|---|---|
| **Fase 1** | Setup Gradle (AGP 9 + Compose + `runtime-livedata` + Firebase + MapLibre + CameraX + Room Java `annotationProcessor` + OkHttp/Gson), Manifest, `BuildConfig`, Theme **Clean Mono & Ocean Teal** (Kotlin), & Navigation Shell (Kotlin) | Build hybrid Java+Kotlin sukses + bottom nav 3 tab + Light/Dark theme aktif |
| **Fase 2** | Auth & Data Layer (Java) + Auth UI (Kotlin): POJO Models, `AuthRepository.java`, `ItineraryRepository.java`, Room Local Photo DB (Java), `LoginScreen.kt`, `RegisterScreen.kt`, & `ProfileScreen.kt` | Register/Login/Logout berhasil + isolasi data Firestore terverifikasi |
| **Fase 3** | AI Chat & Hybrid Scheduler: `GeminiApiClient.java`, `GeoapifyApiClient.java`, `ItineraryScheduler.java`, `ChatPlannerViewModel.java`, & `ChatPlannerScreen.kt` | Chat 3 input → saran adaptif → finalisasi itinerary tervalidasi koordinat & rute |
| **Fase 4** | Preview, Editing & Album Saved: `MapLibreMapView.kt`, `PreviewViewModel.java`, `PreviewItineraryScreen.kt` (Tab 1 Timeline→Sheets + Edit Mode + Day Chips + Tab 2 Maps Preview), & `AlbumScreen.kt` | Edit notes/jadwal/urutan + hitung ulang rute otomatis + simpan ke Firestore `SAVED` |
| **Fase 5** | 3 Sensor (Java) & Active Trip (Kotlin UI): `LocationTracker.java`, `CompassSensorManager.java`, `CameraCaptureManager.java`, `TripNavigationEngine.java`, `ActiveTripViewModel.java`, `ActiveTripScreen.kt`, `CameraCaptureScreen.kt`, & 4 Dialogs | Navigasi real-time GPS + heading cone kompas + kamera recap + edge cases telat/off-route/skip |
| **Fase 6** | Album Finished Recap, Unit Tests (Java) & End-to-End QA: `TripRecapScreen.kt`, `PhotoViewerDialog.kt`, JUnit Tests, & Testing Emulator + HP Fisik | Seluruh unit test hijau, APK debug bersih, seluruh alur PRD lolos verifikasi |

---

## 9. Rencana Pengujian & Verifikasi

### 9.1 Automated Unit Tests (Java JUnit)
```powershell
.\gradlew.bat testDebugUnitTest
```
1. **`GeoGeometryUtilsTest.java`**: Haversine distance, radius kedatangan **≤ 40m** (`39.9m` vs `40.1m`), point-to-segment *off-route* **> 80m**, dan *circular low-pass smoothing* `359° ↔ 1°`.
2. **`ItinerarySchedulerTest.java`**: Parsing JSON Gemini (1 hari & 3 hari), parsing GeoJSON Geoapify, dan normalisasi jam jadwal per hari.
3. **`TripNavigationEngineTest.java`**: Deteksi keterlambatan (`> 15 menit`), *shift schedule*, transisi status stop (`UPCOMING` → `ACTIVE` → `DONE`/`SKIPPED`), transisi antar hari (*DayCompleted*), dan penyelesaian trip (*TripCompleted*).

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
