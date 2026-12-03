# Product Requirements Document (PRD) — Cabs

| Atribut | Detail |
|---|---|
| **Nama Aplikasi** | **Cabs** (AI-Assisted Itinerary & Active Trip Companion) |
| **Package / Namespace** | `com.example.fp_cabs` |
| **Platform** | Android (`minSdk 24` / Android 7.0 – `targetSdk 37`) |
| **Versi Dokumen** | 1.0 (Baseline Plan) |
| **Dokumen Terkait** | [DESIGN.md](./DESIGN.md) (UI/UX Design System) · [TRD_KOTLIN.md](./TRD_KOTLIN.md) (Versi Full Kotlin) · [TRD_HYBRID.md](./TRD_HYBRID.md) (Versi Hybrid Kotlin + Java) |

---

## 1. Latar Belakang & Visi Produk

### 1.1 Masalah yang Diselesaikan
Merencanakan perjalanan (baik jalan-jalan 1 hari maupun liburan multi-hari) sering kali melelahkan karena pengguna harus berpindah-pindah antara banyak aplikasi: riset tempat di media sosial, menyusun jam jadwal di spreadsheet/notes, mengecek rute dan waktu tempuh di peta, lalu membuka kamera terpisah dan berakhir dengan foto-foto yang tercecer tanpa konteks perjalanan.

### 1.2 Visi Produk
**Cabs** menyatukan seluruh siklus perjalanan dalam **satu aplikasi Android yang simpel, modern, dan cerdas**:
1. **Rencanakan lewat obrolan AI** (*Gemini*) yang adaptif terhadap konteks dan preferensi pribadi pengguna.
2. **Validasi otomatis di dunia nyata** (*Geoapify* Geocoding & Routing) sehingga koordinat akurat dan jadwal realistis.
3. **Tinjau & sunting secara fleksibel** melalui tampilan Timeline, Tabel/Sheets, dan Peta Rute sebelum berangkat.
4. **Jalani perjalanan secara interaktif** ala Google Maps lengkap dengan penunjuk arah kompas real-time, deteksi kedatangan, penanganan keterlambatan/rute melenceng, dan kamera terintegrasi.
5. **Simpan kenangan secara otomatis** ke dalam **Album Itinerary** (`Saved` & `Finished`) yang merangkum rute, catatan, dan foto perjalanan.

### 1.3 Target Pengguna
- Mahasiswa, pekerja muda, *solo traveler*, maupun rombongan kecil yang ingin merencanakan *hangout* harian, kulineran, hingga liburan multi-hari tanpa repot menyusun jadwal manual dari nol.
- Pengguna yang menginginkan panduan navigasi terstruktur sepanjang perjalanan beserta rekap foto yang rapi per destinasi.

---

## 2. Spesifikasi 3 Sensor Wajib Android

Sebagai aplikasi mobile berbasis konteks fisik (sekaligus memenuhi kebutuhan 3 sensor perangkat keras), **Cabs** memanfaatkan 3 sensor utama secara fungsional dan terukur:

| No | Sensor | API / Sumber Hardware | Fungsi Utama di Cabs | Pemicu & Siklus Hidup |
|---|---|---|---|---|
| **1** | **GPS** | `FusedLocationProviderClient` (GPS + Network Fusion) | • Mengambil titik awal perjalanan opsional di AI Chat.<br>• Melacak posisi pengguna real-time di peta.<br>• Mendeteksi kedatangan di destinasi (**≤ 40m**).<br>• Mendeteksi keluar rute (**> 80m** selama ≥ 10 detik) untuk *auto re-route*. | • *One-shot* saat user menekan chip *"Gunakan Lokasi Saat Ini"* di Chat.<br>• *Continuous* hanya saat berada di layar **Active Trip** (otomatis berhenti saat keluar layar/pause untuk hemat baterai). |
| **2** | **Akselerometer + Magnetometer** | `Sensor.TYPE_ACCELEROMETER` + `Sensor.TYPE_MAGNETIC_FIELD` | • Menghitung sudut azimuth hadap perangkat (0°–360°) relatif terhadap Utara Sebenarnya (*True North*).<br>• Memutar **penunjuk arah (*heading cone*)** pengguna di peta MapLibre secara halus dan real-time. | • Aktif saat layar **Active Trip** tampil di *foreground*.<br>• Menggunakan *circular low-pass filter* agar tidak bergetar kasar dan otomatis *unregister* saat `onPause`. |
| **3** | **Kamera** | **CameraX** (`Preview` + `ImageCapture`) | • Mengambil foto in-app dari tombol kamera floating di peta navigasi maupun dari ikon kamera di Pop-up *Arrived at Destination*.<br>• Menautkan foto otomatis ke itinerary, hari, dan destinasi terkait untuk **Album Recap**. | • Aktif hanya saat pengguna membuka layar tangkap kamera (`CameraCaptureScreen`) dan langsung dilepas begitu selesai memotret atau menutup kamera. |

---

## 3. Alur Pengguna End-to-End (User Journey)

```mermaid
flowchart TD
    A["Launch App"] --> B{"Sudah Login?"}
    B -->|Belum| C["Login / Register\n(Firebase Email & Password)"]
    C --> D["Main Shell\n(Bottom Nav: Planner | Album | Profile)"]
    B -->|Sudah| D

    D --> E["1. AI Chat Planner\nTahap 1: Kapan, Di Mana, Ngapain"]
    E --> F["Tahap 2: Saran Awal +\nPertanyaan Personal Adaptif"]
    F --> G{"Puas dengan Draft?"}
    G -->|Diskusi / Revisi| F
    G -->|Generate Final Itinerary| H["Hybrid Scheduler\nGemini JSON -> Geoapify Geocode -> Routing per Hari -> Sync Jam"]

    H --> I["2. Preview Itinerary (Editable)\nTab 1: Timeline -> Sheets Table\nTab 2 (Swipe Kanan): Maps Preview"]
    I -->|Edit Notes / Jam / Urutan / Tempat| I
    I -->|Simpan| J["Album: Saved\n(Status: SAVED)"]
    I -->|Mulai Perjalanan| K["3. Perjalanan Rute Itinerary\n(Status: IN_PROGRESS, Notes Terkunci)"]
    J -->|Buka / Edit / Mulai / Resume| I
    J -->|Mulai / Resume Langsung| K

    K --> K1["MapLibre Fullscreen\nGPS + Heading Cone (Accel+Mag)\nBottom Sheet: Compact Timeline"]
    K1 -->|Floating Camera| CAM["CameraX Capture -> Simpan Lokal"]
    K1 -->|Off-Route > 80m| RR["Auto Re-route (Geoapify)"]
    K1 -->|Telat > 15m / Manual| LATE["Pop-up Keterlambatan\n1. Geser Jadwal\n2. Gemini AI Re-plan\n3. Skip Destinasi"]
    K1 -->|GPS <= 40m / Sudah Sampai| ARR["Pop-up Arrived at Destination\n- Ada Notes: Read-Only\n- Kosong: Search up this place\n- Ikon Kamera -> Album Recap"]

    ARR -->|Masih ada stop hari ini| K1
    ARR -->|Stop terakhir Hari X < Total Hari| DAY["Pop-up Hari X Selesai\n1. Istirahat & Simpan Progress\n2. Lanjut Hari X+1 Sekarang"]
    DAY -->|Istirahat| J
    DAY -->|Lanjut| K1

    ARR -->|Stop terakhir Hari Terakhir| FIN["Pop-up Itinerary Selesai!\nRecap Masuk Album"]
    K1 -->|Menu: Akhiri Perjalanan| FIN
    FIN --> L["Album: Finished\n(Recap Stats + Timeline + Galeri Foto Lokal)"]
```

---

## 4. Kebutuhan Fungsional (Functional Requirements)

### FR-01: Autentikasi Akun & Profil
- **Tujuan**: Mengelola identitas pengguna agar seluruh itinerary tersimpan aman per akun di Cloud Firestore.
- **Fitur**:
  - **Register**: Daftar menggunakan Nama, Email, dan Password (minimal 6 karakter) via Firebase Authentication.
  - **Login**: Masuk menggunakan Email dan Password dengan pesan error yang ramah pengguna (misal email tidak ditemukan, password salah, atau tidak ada koneksi internet).
  - **Auto-Session**: Jika pengguna sudah login sebelumnya, langsung masuk ke *Main Shell* tanpa login ulang.
  - **Profil & Pengaturan**: Menampilkan nama, email akun aktif, indikator status izin 3 sensor (GPS, Kamera, Kompas), ringkasan jumlah itinerary (`Saved` & `Finished`), pilihan tema (*Sistem / Light / Dark*), dan tombol **Logout**.
- **Acceptance Criteria**:
  - Pengguna tidak bisa mengakses fitur utama sebelum terautentikasi.
  - Data itinerary akun A tidak pernah tampil di akun B.

---

### FR-02: AI Chat Planner (Percakapan Pembuatan Itinerary)
- **Tujuan**: Memandu pengguna membangun rencana perjalanan melalui percakapan alami yang terstruktur bersama Gemini.
- **Alur 3 Tahap**:
  1. **Tahap 1 — Input Utama (Wajib)**:
     - Saat sesi chat baru dibuka, AI menyapa singkat dan menanyakan 3 informasi inti:
       - **Kapan** (tanggal, jam mulai/selesai, atau jumlah hari jika multi-hari).
       - **Di mana** (kota, daerah, atau kawasan tujuan).
       - **Ngapain** (tujuan utama, jenis aktivitas, atau tempat impian).
     - Pengguna bisa menjawab ketiganya sekaligus dalam satu pesan atau satu per satu.
  2. **Tahap 2 — Saran Awal + Pertanyaan Personalisasi Adaptif**:
     - Setelah 3 input utama terpenuhi, AI memberikan **gambaran/saran rencana awal** secara ringkas.
     - AI kemudian mengajukan pertanyaan lanjutan untuk personalisasi yang **adaptif dan kontekstual** sesuai jenis perjalanan pengguna (bukan checklist kaku). *Contoh* aspek yang mungkin ditanyakan jika relevan: waktu luang/pace, budget, mood/vibe, moda transportasi, titik awal keberangkatan, preferensi kuliner/pantangan, atau teman perjalanan (sendiri/keluarga/pasangan).
     - UI menampilkan *quick-reply chips* kontekstual (opsional untuk di-tap) serta chip pintas **"Gunakan Lokasi GPS Saya"** jika pengguna ingin memakai posisi GPS saat ini sebagai titik awal.
  3. **Tahap 3 — Iterasi & Finalisasi**:
     - Pengguna dapat merevisi saran AI secara bebas di chat (misal *"ganti tempat makan malamnya yang lebih murah"* atau *"tambahkan hari ke-2 ke daerah pantai"*).
     - Tombol **"Finalisasi Itinerary"** aktif segera setelah AI memiliki informasi minimum (3 input utama + saran awal). Saat ditekan, sistem menjalankan **FR-03** dan mengarahkan ke layar Preview.
- **Sesi Chat Baru**:
  - Tersedia tombol **"Chat Baru"** untuk mereset sesi percakapan saat ingin membuat itinerary baru.
- **Acceptance Criteria**:
  - AI tidak langsung loncat membuat jadwal final sebelum 3 input utama terkumpul dan saran awal diberikan.
  - AI mendukung permintaan **1 hari** maupun **multi-hari** secara natural.

---

### FR-03: Algoritma Penjadwalan Otomatis Hybrid (Gemini + Geoapify)
- **Tujuan**: Menghasilkan jadwal yang cerdas secara konteks sekaligus akurat secara geografis dan waktu tempuh.
- **Aturan Bisnis Pipeline**:
  1. **Structured Scheduling (Gemini)**: Mengubah seluruh konteks percakapan menjadi struktur JSON yang valid berisi metadata trip (`title`, `city`, `startDate`, `endDate`, `totalDays`, `transportMode`, `totalEstimatedBudget`) dan daftar `stops` per hari (`dayNumber`, `order`, `name`, `searchQuery`, `category`, `startTime`, `endTime`, `durationMinutes`, `estimatedCost`, `notes`).
     - *Catatan khusus*: Field `notes` boleh diisi oleh AI bila ada tips penting (misal *"beli tiket online dulu"* atau *"menu andalan rawon"*), atau dibiarkan kosong bila tidak perlu — dan sepenuhnya bisa ditambah/diedit/dikosongkan oleh pengguna di halaman Preview.
  2. **Coordinate Verification (Geoapify Geocoding)**: Setiap `stop` diverifikasi ke Geoapify Geocoding API dengan bias lokasi kota tujuan untuk mendapatkan `(lat, lng)` dan alamat asli. Jika query spesifik gagal, sistem mencoba fallback query berbasis `name + city`. Destinasi yang tetap tidak ditemukan lokasinya diberi penanda agar pengguna bisa mengganti/menghapusnya di Preview.
  3. **Per-Day Routing (Geoapify Routing)**: Rute dihitung **per hari** (`dayNumber = 1..totalDays`) berdasarkan urutan destinasi di hari tersebut dan moda transportasi pengguna (`drive`, `motorcycle`, `walk`, `bicycle`, `transit` dengan fallback aman ke `drive` bila rute transit tidak tersedia di wilayah tersebut).
  4. **Time Normalization**: Setelah jarak dan durasi perjalanan nyata antar destinasi diperoleh dari Geoapify, algoritma menyesuaikan jam mulai dan selesai destinasi berikutnya jika estimasi waktu tempuh nyata lebih besar dari jeda awal, sehingga jadwal bebas dari bentrok waktu yang mustahil.
- **Acceptance Criteria**:
  - Tidak ada koordinat halusinasi (`0.0, 0.0` atau keluar kota ekstrem tanpa peringatan).
  - Rute multi-hari dipisah rapi per hari tanpa garis rute lintas hari yang tidak relevan.

---

### FR-04: Preview Itinerary (2 Tab Swipeable) & Fitur Edit
- **Tujuan**: Memungkinkan pengguna meninjau keseluruhan jadwal dalam bentuk visual, tabel detail, maupun peta rute — serta menyunting itinerary sebelum disimpan atau dimulai.
- **Struktur 2 Tab (`HorizontalPager` — dapat di-swipe kiri/kanan)**:
  1. **Tab 1 — Sheets Itinerary Detail**:
     - Jika **Multi-Hari**, tampil **Day Filter Chips** di bagian atas (`Semua | Hari 1 | Hari 2 | ...`). Jika **1 Hari**, bagian filter hari disembunyikan agar bersih.
     - **Bagian Atas — Visual Timeline**: Kartu destinasi vertikal bernomor urut (jam mulai–selesai, nama tempat, kategori, estimasi biaya, pratinjau notes jika ada) yang dihubungkan garis penghubung berisi ikon moda transport, jarak, dan durasi perjalanan Geoapify.
     - **Bagian Bawah (Scroll Lanjutan) — Sheets / Tabel Detail**: Ketika pengguna terus melakukan *scroll* melewati destinasi terakhir pada timeline, langsung tersambung ke bagian **Tabel Detail ala Spreadsheet** yang dapat digeser horizontal (`No`, `Hari` *(jika multi-hari)*, `Waktu`, `Destinasi`, `Kategori`, `Durasi`, `Transport`, `Est. Biaya`, `Catatan`).
     - Tersedia tombol pintas kecil **"Lompat ke Tabel ↓"** di bagian atas Tab 1 agar pengguna langsung menyadari keberadaan tampilan tabel di bawah timeline.
  2. **Tab 2 (Swipe ke Kanan) — Maps Preview**:
     - Menampilkan peta interaktif **MapLibre** (Geoapify Vector Tiles) dengan pin destinasi bernomor urut (`1, 2, 3...`), polyline rute, dan kartu ringkasan (jumlah destinasi, total jarak, total estimasi waktu tempuh).
     - Jika **Multi-Hari**, tampil **Day Selector Chips** (`Hari 1 | Hari 2 | ... | Semua`) di atas peta (default menampilkan `Hari 1` agar garis rute tidak saling menumpuk kusut; opsi `Semua` menampilkan tiap hari dengan warna garis berbeda).
- **Fitur Edit Itinerary (Aktif di Preview & Album → Saved sebelum Start)**:
  - Pengguna dapat menyunting:
    - **Judul itinerary**.
    - **Notes pada tiap destinasi**: tambah, ubah, atau kosongkan notes. *(Aturan penting: notes yang ada di sini akan menjadi notes final yang tampil read-only di Pop-up Arrived saat perjalanan berlangsung; jika dikosongkan, Pop-up Arrived akan menampilkan tombol "Search up this place".)*
    - **Jam mulai/selesai, durasi kunjungan, dan estimasi biaya** per destinasi.
    - **Struktur destinasi**: hapus destinasi, geser urutan (*move up / move down* dalam hari yang sama), atau tambah destinasi baru melalui pencarian lokasi **Geoapify Geocoding/Autocomplete**.
  - Apabila urutan atau daftar destinasi berubah, rute Geoapify pada hari yang terdampak **dihitung ulang otomatis** (dengan indikator loading halus) agar durasi di Tab 1 dan polyline di Tab 2 tetap sinkron.
- **Aksi Utama (Bottom Action Bar)**:
  - **Simpan (`Save`)**: Menyimpan itinerary ke Cloud Firestore milik akun dengan status `SAVED` → masuk ke **Album → Saved** (masih bisa dibuka & diedit lagi kapan saja).
  - **Mulai (`Start`)**: Menyimpan itinerary dengan status `IN_PROGRESS` (mengunci notes menjadi *read-only*) → langsung berpindah ke layar **Perjalanan Rute Itinerary (FR-05)**.

---

### FR-05: Perjalanan Rute Itinerary (Active Trip Mode)
- **Tujuan**: Memandu pengguna menjalani itinerary secara real-time di lapangan layaknya Google Maps yang terintegrasi dengan jadwal dan album foto.
- **Tampilan Utama**:
  - **Peta Fullscreen (MapLibre)**:
    - Menampilkan lokasi **GPS** real-time pengguna + **arah hadap (*heading cone*)** dari sensor **Akselerometer + Magnetometer**.
    - Menampilkan polyline rute aktif menuju destinasi target saat ini serta pin seluruh destinasi pada hari aktif (dibedakan warna menurut status: `DONE`, `ACTIVE`, `UPCOMING`, `SKIPPED`).
  - **Top Navigation Banner**: Nama destinasi tujuan saat ini, jarak tersisa real-time, estimasi waktu tiba (ETA), indikator hari (jika multi-hari), badge arah kompas, serta menu opsi atas **"Akhiri Perjalanan"**.
  - **Floating Controls di Sisi Peta**:
    - **Tombol Kamera (Primary FAB)**: Langsung membuka CameraX untuk memotret momen kapan saja di perjalanan; foto otomatis masuk ke album recap itinerary ini (ter-tag pada destinasi aktif/terdekat).
    - **Tombol Recenter / Compass Follow**: Memusatkan kamera peta kembali ke lokasi pengguna atau mengaktifkan rotasi peta mengikuti kompas.
  - **Expandable Bottom Sheet (Scroll Up/Down)**:
    - Saat posisi terlipat (*peek*): menampilkan ringkasan destinasi aktif, jadwal vs ETA, dan tombol aksi cepat (**"Sudah Sampai"**, **"Lewati"**, **"Sesuaikan Jadwal"**).
    - Saat ditarik ke atas (*expanded*): menampilkan **Compact Vertical Timeline** seluruh destinasi hari ini lengkap dengan status visual tiap titik, jam, dan ringkasan notes (*read-only*).

- **Pop-up "Arrived at Destination"**:
  - **Pemicu**:
    1. Otomatis saat lokasi GPS pengguna masuk dalam radius **≤ 40 meter** dari koordinat destinasi aktif (dipicu sekali per destinasi).
    2. Manual saat pengguna menekan tombol **"Sudah Sampai"** (berguna saat sinyal GPS di dalam gedung/mall meleset).
  - **Isi & Aturan Ketat (Read-Only Notes)**:
    - Menampilkan nama destinasi, alamat singkat, dan waktu tiba aktual.
    - **Notes TIDAK dapat diedit atau ditambah di pop-up ini** (sumber tunggal notes berasal dari itinerary sebelum perjalanan dimulai):
      - **Jika destinasi memiliki notes**: tampilkan kotak notes secara *read-only*.
      - **Jika destinasi TIDAK memiliki notes (kosong)**: tampilkan tombol **"Search up this place"** yang langsung membuka mesin pencari bawaan perangkat (`Intent.ACTION_WEB_SEARCH` / browser pencarian untuk `"<Nama Tempat> <Kota>"`).
    - **Tombol Ikon Kamera**: Membuka CameraX untuk langsung mengambil foto di tempat tersebut; foto langsung masuk ke album recap itinerary ini (ter-tag persis ke destinasi ini) dan menampilkan jumlah foto yang sudah diambil di lokasi ini.
    - **Tombol Aksi Lanjut**: Menandai destinasi sebagai `DONE` dan melanjutkan navigasi ke destinasi berikutnya.

- **Penanganan Edge Case Perjalanan**:
  1. **Keluar Rute (*Off-Route*)**:
     - Jika jarak posisi GPS pengguna ke segmen polyline rute aktif **> 80 meter** secara konsisten selama **≥ 10 detik**, sistem menampilkan banner kecil *"Menghitung ulang rute..."* dan memanggil **Geoapify Routing API** dari posisi GPS terbaru menuju destinasi aktif (*cooldown* 20 detik untuk menjaga efisiensi baterai & kuota API).
  2. **Destinasi Terlewat (*Skipped*)**:
     - Jika pengguna menekan **"Lewati"** (atau memilih skip dari dialog keterlambatan), destinasi ditandai `SKIPPED`, dan rute langsung dihitung ulang menuju destinasi berikutnya.
  3. **Terlambat dari Jadwal (*Running Late*)**:
     - Sistem memantau secara berkala: apabila `waktuSekarang + ETA_ke_destinasi_aktif > jamJadwalMulai + 15 menit` (dipicu maksimal 1x per destinasi agar tidak mengganggu) ATAU pengguna menekan tombol **"Sesuaikan Jadwal"** secara manual, muncul **Pop-up Penyesuaian Jadwal** dengan **3 opsi**:
       1. **Geser Jadwal & Re-route**: Tetap menuju destinasi yang sama, lalu seluruh jam jadwal destinasi tersisa pada hari itu digeser otomatis sesuai durasi keterlambatan + rute diperbarui.
       2. **Minta AI Sesuaikan (Gemini AI Re-plan)**: Mengirim posisi GPS saat ini, jam sekarang, sisa destinasi hari ini, dan konteks preferensi awal ke Gemini agar AI menyarankan penyesuaian cerdas (misal memangkas durasi singgah, menukar urutan, atau mengganti destinasi dengan alternatif terdekat yang masih sesuai mood/budget), lalu divalidasi ulang via Geoapify sebelum diterapkan dengan persetujuan pengguna.
       3. **Skip Destinasi Ini**: Menandai destinasi aktif `SKIPPED` dan langsung re-route ke destinasi berikutnya.

- **Transisi Multi-Days, Resume & Penyelesaian Perjalanan**:
  - **Akhir Hari (Khusus Multi-Hari, `hariAktif < totalHari`)**:
    - Setelah destinasi terakhir di Hari ke-`X` selesai (`DONE`/`SKIPPED`), muncul **Pop-up "Hari X Selesai!"** dengan 2 pilihan:
      1. **Istirahat & Simpan Progress**: Menyimpan `currentDayIndex = X + 1` dan status tetap `IN_PROGRESS` di Firestore, lalu kembali ke **Album → Saved**.
      2. **Lanjut Hari X+1 Sekarang**: Langsung memuat rute & timeline Hari ke-`X+1` di layar Active Trip.
  - **Resume Perjalanan**:
    - Jika aplikasi ditutup di tengah perjalanan (atau setelah memilih *Istirahat*), itinerary muncul di **Album → Saved** dengan badge *"Sedang Berjalan · Hari X"* dan tombol **"Lanjutkan Perjalanan"** yang langsung mengembalikan ke destinasi aktif terakhir.
  - **Akhiri Perjalanan Lebih Awal**:
    - Pengguna dapat memilih menu **"Akhiri Perjalanan"** di pojok kanan atas Active Trip (dengan dialog konfirmasi). Destinasi yang belum dikunjungi ditandai `SKIPPED` dan perjalanan langsung diselesaikan agar foto & progres yang sudah terkumpul tetap tersimpan sebagai recap.
  - **Penyelesaian Itinerary (Akhir Hari Terakhir / Early Finish)**:
    - Status itinerary di Firestore diperbarui menjadi `FINISHED` beserta `finishedAt`.
    - Muncul **Pop-up "Itinerary Selesai!"** yang menampilkan ringkasan singkat (destinasi dikunjungi, total foto diambil, jarak tempuh) dan menginformasikan bahwa recap telah masuk ke Album → menekan tombol **"Lihat Album Recap"** langsung mengarahkan ke halaman Recap di **Album → Finished**.

---

### FR-06: Kamera In-App & Penyimpanan Foto Lokal
- **Tujuan**: Menangkap kenangan perjalanan secara instan tanpa keluar dari aplikasi Cabs.
- **Aturan Bisnis**:
  - Foto diambil menggunakan **CameraX** (`Preview` + `ImageCapture`, dukungan ganti kamera depan/belakang dan flash).
  - File `.jpg` disimpan di direktori privat aplikasi (`filesDir/trip_photos/{uid}/{itineraryId}/`) agar aman, tidak memerlukan izin penyimpanan eksternal kompleks di Android 10–17, dan otomatis terisolasi per akun.
  - Metadata foto (`photoId`, `uid`, `itineraryId`, `dayNumber`, `stopId`, `stopName`, `filePath`, `lat`, `lng`, `takenAt`) disimpan di database **Room** lokal.
  - Jumlah foto per itinerary dapat disinkronkan sebagai angka ringkasan (`photoCount`) ke Firestore tanpa mengunggah file gambar ke cloud.

---

### FR-07: Album Itinerary (`Saved` & `Finished`) & Trip Recap
- **Tujuan**: Menjadi pustaka pribadi untuk itinerary yang masih direncanakan/berjalan serta kenangan perjalanan yang sudah selesai.
- **Struktur 2 Tab**:
  1. **Tab `Saved`**:
     - Menampilkan seluruh itinerary akun dengan status `SAVED` maupun `IN_PROGRESS` (diurutkan berdasarkan terbaru, dengan `IN_PROGRESS` diprioritaskan di atas disertai badge *"Sedang Berjalan · Hari X"*).
     - Aksi per kartu:
       - Ketuk kartu → buka **Preview Itinerary** (bisa diedit jika `SAVED`, atau dilihat & dilanjutkan jika `IN_PROGRESS`).
       - Tombol cepat **Mulai / Lanjutkan** → langsung ke Active Trip.
       - Menu **Hapus** (dengan konfirmasi; menghapus dokumen Firestore + foto lokal terkait jika ada).
  2. **Tab `Finished`**:
     - Menampilkan seluruh itinerary dengan status `FINISHED` lengkap dengan thumbnail foto pertama (jika ada di perangkat ini), tanggal selesai, kota, jumlah destinasi selesai, dan jumlah foto.
     - Ketuk kartu → membuka **Trip Recap Screen**:
       - Ringkasan statistik perjalanan (tanggal/durasi hari, total destinasi `DONE` vs `SKIPPED`, total jarak tempuh).
       - Log kronologis destinasi per hari lengkap dengan status kunjungan dan notes itinerary (*read-only*).
       - **Galeri Foto Recap**: grid foto dikelompokkan/dilabeli berdasarkan Hari & Nama Destinasi + waktu pengambilan. Ketuk foto untuk tampilan *fullscreen* (zoom/swipe antar foto & opsi hapus foto lokal).
       - **Penanganan Multi-Device**: jika `photoCount > 0` di Firestore tetapi file lokal tidak ditemukan di perangkat saat ini, tampilkan kartu informasi lembut *"Foto perjalanan tersimpan di perangkat tempat foto diambil"*.

---

## 5. Kebutuhan Non-Fungsional (Non-Functional Requirements)

| Kategori | Target & Standar |
|---|---|
| **Performa & Responsivitas** | • UI berjalan lancar 60fps; tidak ada operasi jaringan/DB/file di *Main Thread*.<br>• Peta MapLibre menggunakan *Vector Tiles* Geoapify agar tajam pada semua tingkat zoom dan ringan data. |
| **Efisiensi Baterai & Sensor** | • GPS dan sensor Akselerometer+Magnetometer **hanya aktif** saat layar Active Trip aktif di *foreground*, dan otomatis berhenti saat `onPause`/`onDestroy`.<br>• Auto re-route dibatasi *cooldown* minimal 20 detik agar tidak memboroskan kuota Geoapify & baterai. |
| **Keamanan & Privasi** | • API Key **Gemini** dan **Geoapify** disimpan di `local.properties` (di-ignore Git) dan diakses lewat `BuildConfig`.<br>• Firestore Security Rules membatasi akses baca/tulis ketat hanya untuk pemilik `request.auth.uid`.<br>• Izin GPS dan Kamera diminta secara kontekstual (*just-in-time*) dengan penjelasan ramah jika ditolak. |
| **Ketahanan Error (*Resilience*)** | • Jika koneksi internet terputus saat di Active Trip, peta/timeline tetap terbaca dari state memori, kamera tetap bisa mengambil foto lokal, dan pesan status ramah ditampilkan hingga sinyal kembali.<br>• Kegagalan geocoding pada satu destinasi tidak menggagalkan seluruh itinerary (menampilkan fallback & opsi edit). |
| **Portabilitas Arsitektur** | • Seluruh kebutuhan di PRD ini berlaku identik untuk versi **Full Kotlin + Compose** ([TRD_KOTLIN.md](./TRD_KOTLIN.md)) maupun versi **Hybrid Kotlin Compose + Java** ([TRD_HYBRID.md](./TRD_HYBRID.md)). |

---

## 6. Batasan Ruang Lingkup (Out of Scope v1.0)
Fitur berikut sengaja **tidak** masuk cakupan v1.0 agar aplikasi tetap fokus, stabil, dan cepat diselesaikan:
- Unggah/sinkronisasi file foto ke Firebase Storage (cloud photo backup).
- Login pihak ketiga selain Email/Password (seperti Google Sign-In/Apple Sign-In).
- Berbagi/kolaborasi edit itinerary secara real-time antar banyak pengguna.
- Navigasi suara *turn-by-turn* (*Text-to-Speech* berbahasa Indonesia) dan *offline map tile download*.
- Pemesanan tiket/hotel atau pembayaran di dalam aplikasi.
