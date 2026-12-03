# UI/UX Design System — Cabs (`Clean Mono & Ocean Teal`)

| Atribut | Detail |
|---|---|
| **Nama Aplikasi** | **Cabs** |
| **Tema Visual** | **Clean Mono & Ocean Teal** *(Minimalist Neutral + Purposeful Accent)* |
| **Framework UI** | Jetpack Compose + Material 3 (`androidx.compose.material3`) |
| **Mode Tampilan** | Light Mode & Dark Mode (mengikuti sistem + opsi manual di Profile) |
| **Dokumen Terkait** | [PRD.md](./PRD.md) · [TRD_KOTLIN.md](./TRD_KOTLIN.md) · [TRD_HYBRID.md](./TRD_HYBRID.md) |

---

## 1. Filosofi Desain

Desain **Cabs** mengadopsi pendekatan **Modern-Simple & User-Friendly** dengan prinsip utama:
1. **90% Netral Bersih, 10% Warna Bermakna**: Latar belakang dan kartu menggunakan spektrum netral monokrom (terinspirasi dari Notion & Apple Maps) agar mata tidak cepat lelah saat membaca chat, jadwal, tabel, maupun peta yang penuh detail.
2. **Pemisahan Peran Warna yang Jelas**:
   - **Ocean Teal** digunakan untuk identitas utama, aksi navigasi, tombol CTA utama, pin aktif, garis rute, dan *heading cone* kompas.
   - **Soft Indigo** digunakan secara hemat **khusus untuk elemen AI (Gemini)** — ikon sparkle AI, highlight pesan AI, dan tombol *AI Re-plan* — sehingga pengguna secara intuitif membedakan asisten AI dan kontrol peta.
3. **Hierarki Tanpa Ramai**: Lebih mengutamakan garis tepi halus (`1dp`) dan ruang napas (*whitespace*) lega daripada *drop shadow* tebal atau gradien berlebihan.
4. **Satu Bahasa Visual Antar Layar**: Pola **Vertical Timeline** di Preview diteruskan sebagai **Compact Vertical Timeline** di Bottom Sheet Active Trip dan di halaman Recap, sehingga pengguna tidak perlu mempelajari ulang pola antarmuka.
5. **Edge-to-Edge Native**: Seluruh layar memanfaatkan penuh layar perangkat (status bar & navigation bar transparan dengan penanganan `WindowInsets` termasuk `imePadding()` di layar Chat & Auth).

---

## 2. Sistem Warna (Color Tokens)

### 2.1 Palet Utama Light & Dark Mode

| Token Semantik | Light Mode (HEX) | Dark Mode (HEX) | Peran Penggunaan |
|---|---|---|---|
| `Background` | `#FAFAFA` | `#09090B` | Latar belakang utama layar |
| `Surface` | `#FFFFFF` | `#18181B` | Kartu timeline, kartu album, bubble, tabel, dialog, bottom sheet |
| `SurfaceVariant` | `#F4F4F5` | `#27272A` | Header tabel, input field, chip non-aktif, area sekundernya |
| `Outline / Border` | `#E4E4E7` | `#27272A` | Border kartu `1dp`, garis tabel, divider |
| `OutlineStrong` | `#D4D4D8` | `#3F3F46` | Border fokus input, drag handle bottom sheet |
| `TextPrimary` | `#18181B` | `#FAFAFA` | Judul, nama destinasi, jam utama, isi pesan |
| `TextSecondary` | `#52525B` | `#A1A1AA` | Alamat, metadata, estimasi biaya, subtitle |
| `TextMuted` | `#71717A` | `#71717A` | Placeholder input, timestamp kecil, item *skipped* |
| `Primary` *(Ocean Teal)* | `#0D9488` | `#2DD4BF` | CTA utama (*Mulai*, *Simpan*, *Lanjut*), rute aktif, pin aktif, *heading cone* |
| `OnPrimary` | `#FFFFFF` | `#042F2E` | Teks/ikon di atas tombol Primary |
| `PrimaryContainer` | `#CCFBF1` | `#115E59` | Bubble user, chip aktif, highlight badge perjalanan |
| `OnPrimaryContainer` | `#115E59` | `#CCFBF1` | Teks/ikon di atas `PrimaryContainer` |
| `AiAccent` *(Soft Indigo)* | `#4F46E5` | `#818CF8` | Ikon Gemini, border/badge asisten AI, opsi *Gemini AI Re-plan* |
| `AiContainer` | `#EEF2FF` | `#1E1B4B` | Latar lembut pesan pembuka AI / kartu saran AI |
| `OnAiContainer` | `#3730A3` | `#C7D2FE` | Teks/ikon di atas `AiContainer` |
| `Success` *(Emerald)* | `#10B981` | `#34D399` | Status destinasi `DONE`, badge *Arrived*, koneksi sensor aktif |
| `SuccessContainer` | `#D1FAE5` | `#064E3B` | Latar badge selesai |
| `Warning` *(Amber)* | `#F59E0B` | `#FBBF24` | Status `SKIPPED`, peringatan *Running Late*, status `IN_PROGRESS` |
| `WarningContainer` | `#FEF3C7` | `#451A03` | Latar banner terlambat / badge *Sedang Berjalan* |
| `Error` *(Rose)* | `#EF4444` | `#F87171` | Banner *Off-route*, aksi hapus, validasi error form |
| `ErrorContainer` | `#FEE2E2` | `#450A0A` | Latar error alert |

### 2.2 Warna Rute Multi-Hari di Peta (Mode "Semua Hari")
Saat pengguna memilih tampilan `Semua` pada **Maps Preview** untuk itinerary multi-hari:
- **Hari 1**: Ocean Teal `#0D9488`
- **Hari 2**: Soft Indigo `#4F46E5`
- **Hari 3**: Warm Amber `#D97706`
- **Hari 4**: Coral Rose `#E11D48`
- **Hari 5+**: Emerald `#059669` *(berulang siklik)*

### 2.3 Sinkronisasi Gaya Peta Geoapify dengan Tema
Agar peta menyatu mulus dengan tampilan aplikasi:
- **Light Mode**: Geoapify Vector Style `osm-bright` (`https://maps.geoapify.com/v1/styles/osm-bright/style.json?apiKey=...`)
- **Dark Mode**: Geoapify Vector Style `dark-matter` (`https://maps.geoapify.com/v1/styles/dark-matter/style.json?apiKey=...`)

---

## 3. Tipografi, Spasi, Bentuk & Ikonografi

### 3.1 Skala Tipografi
- **Font Family**: `Plus Jakarta Sans` (untuk *Display/Title/Button*) + `Inter` (untuk *Body/Label/Tabel*, mendukung *tabular numerals* `tnum` agar angka jam & harga rata lurus di Timeline dan Sheets). *(Fallback ke system sans-serif bawaan Android jika font kustom tidak dibundel.)*

| Role Material 3 | Ukuran / Line Height | Weight | Penggunaan |
|---|---|---|---|
| `headlineMedium` | `24sp / 32sp` | SemiBold (600) | Judul layar utama (*Cabs*, *Album Itinerary*, judul Recap) |
| `titleLarge` | `20sp / 28sp` | SemiBold (600) | Judul itinerary di Preview, judul Pop-up *Arrived* |
| `titleMedium` | `16sp / 24sp` | SemiBold (600) | Nama destinasi di Timeline, header section, tab label |
| `titleSmall` | `14sp / 20sp` | Medium (500) | Sub-header hari (*Hari 1 — Senin, 14 Des*), label tombol |
| `bodyLarge` | `15sp / 22sp` | Regular (400) | Isi pesan chat AI & user |
| `bodyMedium` | `14sp / 20sp` | Regular (400) | Isi notes itinerary, deskripsi dialog, isi sel Sheets |
| `labelMedium` | `12sp / 16sp` | Medium (500) | Badge kategori, jam jadwal, ETA, chips, header kolom tabel |
| `labelSmall` | `11sp / 14sp` | Medium (500) | Timestamp chat, label kompas (`N 34°`), caption foto |

### 3.2 Grid Spasi & Bentuk (*Shape*)
- **Unit Dasar**: `4dp` grid (`4, 8, 12, 16, 20, 24, 32dp`).
- **Padding Horizontal Layar**: `16dp` standar (`20dp` untuk halaman Auth & Dialog).
- **Jarak Antar Kartu**: `12dp`.
- **Corner Radius**:
  - Input field & tombol aksi standar: `12dp`
  - Kartu (Timeline, Album, Recap, Notes Box): `16dp`
  - Dialog / Pop-up: `20dp`
  - Bottom Sheet (sudut atas): `24dp`
  - Chips, Badges, Floating Pill, FAB: `Full` (`CircleShape` / `RoundedCornerShape(50)`)
- **Elevation & Border**:
  - Kartu datar di atas background: `elevation = 0dp`, `border = 1.dp solid Outline`.
  - Elemen mengambang di atas peta (Banner navigasi, FAB kamera, Chips peta): `elevation = 4dp` + `border = 1.dp solid Outline` agar kontras di atas warna peta apa pun.
- **Ikonografi**: Material Symbols / `Icons.Rounded.*` (`20dp` di dalam chips/tabel, `24dp` di navigasi & aksi utama).

---

## 4. Spesifikasi Komponen Utama

### 4.1 Bottom Navigation Bar (Main Shell)
Tampil hanya pada 3 layar tingkat atas:
1. **Planner** (`Icons.Rounded.AutoAwesome`) — AI Chat Planner
2. **Album** (`Icons.Rounded.PhotoLibrary`) — Album Itinerary (`Saved` & `Finished`)
3. **Profile** (`Icons.Rounded.PersonOutline`) — Akun, status sensor, tema, Logout

*(Otomatis disembunyikan saat masuk ke Preview Itinerary, Active Trip, Camera Capture, dan Trip Recap agar ruang layar maksimal.)*

### 4.2 Chat Components (`ChatPlannerScreen`)
- **AI Bubble**: Rata kiri, lebar maks `84%`, latar `Surface`, border `1dp Outline`, sudut `16dp` (sudut kiri-atas `4dp`), dilengkapi avatar kecil ikon sparkle berwarna `AiAccent` (`#4F46E5` / `#818CF8`).
- **User Bubble**: Rata kanan, lebar maks `80%`, latar `PrimaryContainer`, teks `OnPrimaryContainer`, sudut `16dp` (sudut kanan-atas `4dp`).
- **Quick-Reply & GPS Chips**: Baris chip horizontal scrollable di atas input bar; menampilkan opsi kontekstual dari AI + chip khusus `📍 Gunakan Lokasi GPS Saya` (ikon GPS berwarna `Primary`).
- **Finalize CTA Banner**: Muncul halus di atas input bar begitu 3 input utama & saran awal selesai — tombol pill solid `Primary`: **"Buat Final Itinerary →"**.

### 4.3 Dual-Mode Timeline & Sheets Table (`PreviewItineraryScreen`)
- **Preview Timeline Card (Tab 1 Atas)**:
  - Kolom kiri (`40dp`): lingkaran nomor urut (`1`, `2`, `3`) + garis penghubung vertikal `2dp` ke item berikutnya.
  - Di tengah garis penghubung: *pill* ringkas menampilkan ikon transport + durasi & jarak nyata Geoapify (contoh: `🛵 14 mnt · 4.2 km`).
  - Kolom kanan: Kartu `Surface` (`16dp` radius, `1dp` border) berisi:
    - Baris 1: Jam (`09:00 – 10:30`, tabular) + Badge Kategori + ikon **Edit (`✏️`)** saat mode Preview/Saved.
    - Baris 2: Nama Destinasi (`titleMedium`) & alamat singkat (`TextSecondary`).
    - Baris 3: Estimasi biaya (jika ada) + kotak pratinjau **Notes** (jika ada; atau teks halus *"Belum ada catatan — tap edit untuk tambah"*).
- **Sheets / Tabel Detail (Tab 1 Bawah — Scroll Lanjutan)**:
  - Terletak langsung di bawah destinasi terakhir timeline (dipisahkan header section **"Detail Sheets / Tabel"**).
  - Tombol pintas kecil *"Lompat ke Tabel ↓"* melayang halus di kanan atas Tab 1.
  - Tabel dibungkus `horizontalScroll` dengan border `1dp Outline`, header berlatar `SurfaceVariant`, baris berselang-seling lembut (`Surface` / `Background`):
    - Kolom: `No` | `Hari` *(jika multi-hari)* | `Waktu` | `Destinasi` | `Kategori` | `Durasi` | `Transport` | `Est. Biaya` | `Catatan`.
    - Tap pada baris mana pun membuka `EditStopBottomSheet` agar pengguna bisa langsung mengedit isi jadwal/notes.

### 4.4 Compact Vertical Timeline (Active Trip Bottom Sheet)
Dirancang khusus agar tetap ringan saat di-scroll di atas peta:
- Tinggi tiap baris ringkas (`~64–72dp`), tanpa padding berlebih.
- **Indikator Status Node**:
  - `DONE`: Lingkaran `Success` (`#10B981`) dengan ikon centang putih + garis penghubung solid `Success`.
  - `ACTIVE`: Lingkaran `Primary` (`#0D9488`) dengan cincin luar berdenyut lembut (*subtle pulse*) + kartu highlight tipis `PrimaryContainer`.
  - `UPCOMING`: Lingkaran kosong border `OutlineStrong` + garis penghubung putus-putus (*dashed*).
  - `SKIPPED`: Lingkaran `WarningContainer` dengan ikon strip/lewati + nama destinasi agak redup (`TextMuted`, strikethrough halus).

### 4.5 MapLibre Overlays & Heading Cone
- **User Location Puck + Heading Cone**:
  - Titik posisi user: lingkaran biru-teal solid (`Primary`) dengan tepi putih `2.5dp`.
  - **Heading Cone (dari Akselerometer + Magnetometer)**: sektor/kerucut transparan gradien (`Primary` alpha `35% → 0%`) selebar `60°` yang berputar mulus mengikuti nilai `azimuthDeg` secara real-time.
- **Destination Pins**:
  - Pin lingkaran bernomor urut (`1`, `2`, `3`, ...) dengan border putih `2dp` dan warna sesuai status (`Primary` = target aktif, `Success` = selesai, `TextSecondary` = akan datang, `Warning` = terlewat).
- **Route Polyline**:
  - Rute aktif (dari GPS user ke target): garis `5dp` warna `Primary` solid dengan casing putih `1.5dp`.
  - Rute segmen berikutnya: garis `3.5dp` warna `Primary` alpha `45%`.

### 4.6 Spesifikasi 4 Pop-up / Dialog di Active Trip

1. **`ArrivalDialog` (Tiba di Destinasi — `≤ 40m` atau *"Sudah Sampai"*)**
   - Header: Badge hijau `Tiba di Destinasi` + Nama Tempat + Waktu Tiba.
   - **Area Notes (STRICTLY READ-ONLY — tidak ada kolom input/edit)**:
     - **Kondisi A — Destinasi Punya Notes**: Kotak berlatar `SurfaceVariant` berikon catatan berisi teks notes itinerary secara *read-only*.
     - **Kondisi B — Destinasi Tidak Punya Notes**: Kartu ringan bertuliskan *"Belum ada catatan untuk tempat ini"* disertai tombol outlined menonjol **`🔍 Search up this place`** (membuka search engine bawaan perangkat).
   - **Baris Kamera**: Tombol berikon kamera (`📷 Ambil Foto untuk Recap`) + badge counter jika sudah ada foto diambil di titik ini (misal `2 foto tersimpan`).
   - **Tombol Bawah**: Tombol utama penuh (`Primary`) → **"Lanjut ke Destinasi Berikutnya"** (atau **"Selesaikan Hari Ini"** / **"Selesaikan Perjalanan"**).

2. **`DelayAdjustmentDialog` (Terlambat > 15 Menit / Manual *"Sesuaikan Jadwal"*)**
   - Header: Badge `Warning` (`Terlambat ~XX menit dari jadwal`).
   - 3 Kartu Opsi Interaktif (tap untuk pilih):
     1. **Geser Jadwal & Re-route** *(ikon jam, border `Outline`)* — geser otomatis jam sisa destinasi hari ini.
     2. **Minta AI Sesuaikan (Gemini Re-plan)** *(ikon sparkle, aksen `AiAccent`)* — AI menyarankan penyesuaian durasi/urutan/alternatif terdekat.
     3. **Lewati Tempat Ini (Skip)** *(ikon skip, aksen `Warning`)* — tandai terlewat & langsung arahkan ke tujuan berikutnya.

3. **`DayCompletedDialog` (Khusus Multi-Hari, Akhir Hari ke-X)**
   - Header: Ilustrasi/ikon centang + **"Hari X Selesai!"** + ringkasan jumlah tempat dikunjungi & foto hari ini.
   - 2 Tombol Aksi:
     - Secondary Outlined: **"Istirahat & Simpan Progress"** *(kembali ke Album → Saved)*.
     - Primary Solid: **"Lanjut Hari X+1 Sekarang"**.

4. **`TripCompletedDialog` (Itinerary Selesai)**
   - Header: Ikon selebrasi `Success` + **"Perjalanan Selesai!"**.
   - Deskripsi: *"Recap perjalanan dan seluruh foto yang kamu ambil sudah tersimpan otomatis di Album Itinerary."*
   - Ringkasan 3 angka sejajar: `Destinasi Selesai` · `Total Jarak` · `Foto Recap`.
   - Tombol Utama: **"Lihat Album Recap →"** *(langsung membuka halaman Recap di Album → Finished)*.

---

## 5. Blueprint Tata Letak per Layar

### 5.1 Layar Autentikasi (`LoginScreen` & `RegisterScreen`)
```text
+----------------------------------------+
|                                        |
|          [ Logo / Wordmark ]           |
|                 Cabs                   |
|     Rencanakan & jelajahi perjalanan   |
|                                        |
|   +--------------------------------+   |
|   | Email                          |   |
|   +--------------------------------+   |
|   +--------------------------------+   |
|   | Password                  (👁) |   |
|   +--------------------------------+   |
|                                        |
|   [========= Masuk (Teal) =========]   |
|                                        |
|     Belum punya akun? Daftar di sini   |
+----------------------------------------+
```

### 5.2 Layar 1 — AI Chat Planner (`ChatPlannerScreen`)
```text
+----------------------------------------+
| Cabs Planner                [Chat Baru]|
+----------------------------------------+
|  (✨) Halo! Mau jalan-jalan ke mana?   |
|       Ceritakan 3 hal dulu ya:         |
|       1. Kapan  2. Di mana  3. Ngapain |
|                                        |
|        Besok seharian di Surabaya,     |
|        pengen kulineran & foto-foto    |
|                                        |
|  (✨) Keren! Ini saran awal rutenya:   |
|       • Pagi: Kota Lama ...            |
|       Biar makin pas, budget-mu        |
|       kisaran berapa & naik apa?       |
+----------------------------------------+
| [📍 Lokasi GPS] [Motor] [Budget Hemat] |
+----------------------------------------+
| [==== ✨ Buat Final Itinerary → ====]  |
+----------------------------------------+
| [ Ketik pesanmu...              ] (➤)  |
+----------------------------------------+
|  (✨ Planner)   (🖼 Album)  (👤 Profile)|
+----------------------------------------+
```

### 5.3 Layar 2 — Preview Itinerary (`PreviewItineraryScreen`)
```text
+----------------------------------------+
| ←  Kuliner & Wisata Surabaya   [Edit]  |
|  [ Detail & Sheets ]  | [ Maps Rute ]  |  <-- Swipeable HorizontalPager
+----------------------------------------+
| (Jika Multi-Hari: [Semua][H1][H2][H3]) |
+----------------------------------------+
|  [Timeline]              [Lompat Tabel↓]|
|   (1) 09:00-10:30  Kota Lama Sby   [✏️]|
|    |  [Notes: Spot foto pagi bagus]    |
|    |  🛵 12 mnt · 3.8 km               |
|   (2) 10:45-12:00  Rawon Setan     [✏️]|
|    |  [Belum ada notes]                |
|    :                                   |
|  --- Detail Sheets / Tabel ----------- |
|  |No|Waktu|Destinasi|Durasi|Biaya|...→|
|  | 1|09:00|Kota Lama|90 mnt|Gratis|... |
|  | 2|10:45|Rawon Stn|75 mnt|50rb  |... |
+----------------------------------------+
|  [  Simpan  ]   [ Mulai Perjalanan → ] |
+----------------------------------------+
```

### 5.4 Layar 3 — Perjalanan Rute Itinerary (`ActiveTripScreen`)
```text
+----------------------------------------+
| +------------------------------------+ |
| | Hari 1 · Menuju: Kota Lama Sby  [⋮]| |  <-- Menu: Akhiri Perjalanan
| | 1.4 km · ETA 6 mnt · 🧭 NE 42°     | |
| +------------------------------------+ |
|                                        |
|            [ MapLibre Map ]            |
|        (Pin 1, 2, 3 + Polyline)        |
|           ▲ Heading Cone               |
|           ● GPS User                   |
|                                 (📷)   |  <-- Floating CameraX FAB
|                                 (🎯)   |  <-- Recenter / Compass Follow
+----------------------------------------+
|  =========== (drag handle) ==========  |  <-- BottomSheetScaffold
|  Kota Lama Sby · Jadwal 09:00          |
|  [✓ Sudah Sampai] [↷ Lewati] [⏱ Telat] |
|  ------------------------------------  |
|  (Scroll ke atas -> Compact Timeline)  |
|   ●  09:00 Kota Lama Sby      [ACTIVE] |
|   ┊  10:45 Rawon Setan      [UPCOMING] |
|   ┊  13:00 Tunjungan Plaza  [UPCOMING] |
+----------------------------------------+
```

### 5.5 Layar 4 — Album Itinerary & Recap (`AlbumScreen` & `TripRecapScreen`)
```text
+----------------------------------------+
| Album Itinerary                        |
|   [   Saved (2)   ] | [ Finished (3) ] |
+----------------------------------------+
|  +----------------------------------+  |
|  | [Sedang Berjalan · Hari 2]   [⋮] |  |
|  | Liburan Jogja 3H2M               |  |
|  | 14-16 Des · 9 Destinasi          |  |
|  | [Preview]      [Lanjutkan →]     |  |
|  +----------------------------------+  |
|  +----------------------------------+  |
|  | Kuliner Surabaya             [⋮] |  |
|  | 10 Des · 5 Destinasi             |  |
|  | [Edit / Preview]    [Mulai →]    |  |
|  +----------------------------------+  |
+----------------------------------------+
|  (✨ Planner)   (🖼 Album)  (👤 Profile)|
+----------------------------------------+
```

---

## 6. State UI, Micro-Interactions & Aksesibilitas

- **Loading States**:
  - AI Chat thinking: 3 titik animasi lembut di dalam AI bubble.
  - Finalisasi Itinerary: overlay transparan dengan progres bertahap (*"Menyusun jadwal dengan AI..." → "Memverifikasi koordinat lokasi..." → "Menghitung rute perjalanan..."*) agar pengguna tahu proses berjalan.
  - Re-route di Active Trip: pill status kecil di bawah banner navigasi tanpa memblokir peta.
- **Empty States**:
  - Album `Saved` kosong: ilustrasi garis minimalis + *"Belum ada itinerary tersimpan"* + tombol *"Buat dengan AI"*.
  - Album `Finished` kosong: *"Selesaikan perjalanan pertamamu untuk melihat recap & album foto di sini"*.
- **Aksesibilitas**:
  - Minimum ukuran area sentuh (*touch target*): `48dp × 48dp` pada seluruh tombol, ikon edit, FAB kamera, dan tab.
  - Kontras warna teks memenuhi standar WCAG AA (`≥ 4.5:1`).
  - Seluruh tombol kombinasi ikon + teks (termasuk kontrol kamera CameraX) menggunakan `Modifier.semantics(mergeDescendants = true)` agar ramah pembaca layar (*TalkBack*).
