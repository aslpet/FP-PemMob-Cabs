# CLAUDE.md — Cabs (FP Pemrograman Mobile, tim 3 orang)

Cabs adalah aplikasi Android untuk merencanakan perjalanan lewat chat AI (Gemini),
lalu memandu perjalanannya secara real-time (GPS, kompas, kamera). Package: `com.example.fp_cabs`.

## Arsitektur

- **UI: Kotlin + Jetpack Compose (Material 3)** di `app/src/main/java/com/example/fp_cabs/ui/`.
- **Inti: Java 11** di `model/`, `sensor/`, `data/`, `domain/`, `viewmodel/`, `util/`.
  Logika baru di lapisan ini ditulis dalam **Java**, bukan Kotlin.
- **State:** ViewModel Java mengekspos `LiveData<UiState>`, yang dibaca di Compose dengan `observeAsState()`.
  Event sekali jalan (navigasi, dialog) dibungkus `OneTimeEvent`.
  Kerja di background memakai `AppExecutors` + `ResultCallback`, bukan coroutine.
- **Dependency wiring:** manual di `CabsApp.java` (service locator). ViewModel baru wajib
  didaftarkan di `CabsViewModelFactory.java`.
- **Navigasi:** `ui/navigation/AppNavGraph.kt` + `Screen.kt`.
- **Backend:**
  - Firebase Auth (email/password), Firestore (`users/{uid}/itineraries/{id}`), dan Remote Config.
  - Room untuk metadata foto lokal; file JPEG disimpan di storage privat aplikasi.
  - Gemini & TomTom **tidak dipanggil langsung** dari app. Semua lewat proxy Cloudflare Worker
    di `proxy/` (TypeScript), yang memverifikasi Firebase ID token. URL proxy diambil dari
    Remote Config (`proxy_base_url`).
- **Domain yang bisa diuji tanpa Android:** `domain/TripNavigationEngine.java`
  (deteksi tiba ≤40 m, keluar rute >80 m, terlambat >15 menit) dan `domain/GeoGeometryUtils.java`.

## Setup & menjalankan

- **Android Studio minimal versi Rabbit.** Proyek memakai AGP 9.5.3. Android Studio Quail
  hanya mendukung sampai AGP 9.4.0, sehingga sync gagal dengan pesan "incompatible version".
  Perbarui Android Studio, jangan menurunkan versi AGP.
- **Proyek harus berada di drive Windows** (`C:\...`) dan dibuka langsung di Android Studio.
  Membuka proyek lewat `\\wsl.localhost\...` membuat sync gagal dengan
  `IOException: Incorrect function`, karena Gradle Windows tidak bisa mengunci file di folder WSL.
- **`app/google-services.json` tidak ada di repo (gitignored).** Semua anggota tim sudah
  diundang ke project Firebase `fp-cabs`. Unduh file ini sendiri lewat Firebase Console →
  Project settings → Your apps → Cabs, lalu taruh di folder `app/`. **Jangan di-commit.**
  Tanpa file ini aplikasi tetap bisa di-build, tapi berhenti di layar login.
- `local.properties` dibuat per komputer (berisi `sdk.dir`, opsional `PROXY_BASE_URL`,
  `TOMTOM_MAP_API_KEY`). Jangan di-commit.
- Gradle daemon memakai **JDK 25** (`gradle/gradle-daemon-jvm.properties`) dan akan
  mengunduhnya otomatis saat sync pertama.
- Build & test:
  - `gradlew assembleDebug` — build APK debug
  - `gradlew test` — unit test JVM (`app/src/test`)
  - `cd proxy && npm test` — test proxy (Node ≥ 22, menjalankan `.ts` langsung)
- Proxy: secret `GEMINI_API_KEY`, `GEMINI_API_KEY_FALLBACK`, `TOMTOM_API_KEY` disimpan di
  Cloudflare Workers Secrets (akun Cloudflare milik Rafi; anggota tim sudah diundang).
  Jangan mengubah secret tanpa koordinasi, karena AI dan peta di aplikasi semua anggota
  bisa langsung berhenti. Parameter Remote Config ada di `remote_config.json`, dan nilai
  `proxy_base_url` yang aktif diatur di Firebase Remote Config.
- **Proxy tidak terjangkau dari ISP tertentu.** Contohnya XL, yang memblokir `*.workers.dev`
  lewat DNS (alamat proxy diarahkan ke `blockpage.xlaxiata.id`). Gejalanya, chat AI gagal
  dengan pesan `failed to connect to cabs-api-proxy...workers.dev ... after 20000ms`.
  - Di laptop: nyalakan Cloudflare WARP (aplikasi 1.1.1.1, mode Private browsing).
  - Di emulator/HP: atur Settings → Network & internet → Private DNS → `one.one.one.one`.
    Emulator **tidak** ikut memakai DNS dari WARP, jadi langkah ini tetap perlu.
  - Solusi permanen (belum dilakukan): pasang custom domain untuk Worker `cabs-api-proxy`,
    lalu ganti `proxy_base_url` di Remote Config. Tanpa ini, demo bisa gagal di jaringan
    penguji.
- Lokasi GPS bawaan emulator ada di California (37.422, -122.084). Untuk mencoba fitur GPS,
  ubah lewat Extended controls → Location.

## Aturan yang mudah terlewat

- **Firestore rules ketat.** `firestore.rules` memakai `hasOnly([...])` untuk field `Itinerary`.
  Firestore menyimpan **setiap getter publik** sebagai field, jadi:
  - menambah getter atau field di `Itinerary.java` → tambahkan juga namanya di `firestore.rules`,
    kalau tidak, semua penyimpanan itinerary akan ditolak;
  - getter turunan/hasil hitungan diberi `@Exclude`.
- Perpindahan status itinerary dibatasi rules: `SAVED → IN_PROGRESS → FINISHED`, tidak bisa mundur.
- **Tipografi** (`ui/theme/Type.kt`):
  - Font Plus Jakarta Sans (judul & tombol) dan Inter (body & label), dibundel di `res/font`.
    Lisensi OFL ada di `licenses/fonts/`.
  - Semua 15 role Material 3 sudah didefinisikan. Selalu pakai `MaterialTheme.typography.*`,
    jangan menulis `fontSize`/`fontFamily` langsung di layar.
  - Angka tabular `TABULAR_NUMS` hanya untuk label dan sel tabel. Di Inter, `tnum` ikut
    melebarkan tanda baca (misalnya "-"), jadi teks berupa kalimat harus memakai role `body*`,
    bukan `label*`.
- **Warna** hanya dari token di `ui/theme/Color.kt` (Clean Mono & Ocean Teal), lewat
  `MaterialTheme.colorScheme`. Warna khusus AI memakai `AiAccent`.
- **Dokumen di `docs/` sebagian sudah usang:** masih menyebut Geoapify dan Gemini 2.5,
  padahal kode memakai **TomTom** dan model Gemini dari Remote Config. Kalau ada perbedaan,
  yang benar adalah kode.

## Bug yang diketahui (belum diperbaiki)

1. `PreviewViewModel.recalculateAffectedDay`: hasil hitung ulang rute menimpa `workingItinerary`
   dengan salinan lama, sehingga editan selama loading (notes, jam) hilang.
2. `ItineraryScheduler`: lokasi yang gagal di-geocode diberi koordinat pusat kota, lalu tetap
   ikut dihitung dalam rute, sehingga polyline melenceng.
3. `AppNavGraph`: `popUpTo(Screen.Album.route)` saat membuka Recap tidak berefek kalau Album
   tidak ada di back stack, sehingga tombol Back kembali ke Active Trip yang sudah selesai.

Sudah diperbaiki: deteksi "terlambat" di `TripNavigationEngine.evaluateLocation` kini hanya aktif
kalau hari aktif memang dijadwalkan hari ini (`startDate` + nomor hari, lewat `isDayScheduledOn`).
Kalau `startDate` kosong atau tidak valid, keterlambatan lebih dari 180 menit diabaikan.
Routing ulang saat rute aktif kosong di `ActiveTripViewModel` kini diberi jeda 30 detik dan
tidak dikirim selagi permintaan sebelumnya masih berjalan.

Jarak yang benar-benar ditempuh (GPS) disimpan **lokal** di `TraveledDistanceStore`
(SharedPreferences), bukan di Firestore, supaya tidak perlu mengubah `firestore.rules`.

## Fokus tim saat ini

Merapikan **tampilan (UI)** dengan acuan pola dari Mobbin. Ambil pola tata letaknya, bukan
menyalin tampilan satu aplikasi secara utuh. Fondasi tipografi sudah selesai.
Berikutnya: ikon aplikasi (masih ikon bawaan template), onboarding, dan empty state.

## Alur kerja git (tim 3 orang)

- Tim commit langsung ke `main`. Selalu **pull dulu** sebelum mulai kerja dan sebelum push,
  supaya tidak menimpa pekerjaan anggota lain. Untuk perubahan besar atau berisiko,
  pertimbangkan branch + Pull Request.
- Commit dari akun masing-masing supaya kontribusi tiap orang terlihat. Gaya pesan commit:
  `feat:`, `fix:`, `docs:`, dan seterusnya, dalam bahasa Inggris.
- Jangan commit `local.properties`, `google-services.json`, atau perubahan `.idea/`
  (misalnya `misc.xml`, `markdown.xml`, `vcs.xml`). Android Studio mengubah atau men-*stage*
  file ini secara otomatis, jadi periksa daftar file sebelum commit.
- `gradlew` tersimpan di git tanpa izin eksekusi (`100644`). Di Linux/WSL jalankan dengan
  `bash gradlew`.
- Belum ada `.gitattributes`. Jaga file tetap berformat LF.
