# Jobdesk Revisi Cabs — 9 Desember 2026

**Tenggat: malam ini, 23.59.** Semua yang berlabel **Wajib** harus masuk `main` sebelum itu.
Label **Kalau sempat** dikerjakan hanya setelah semua item Wajib milik sendiri selesai.

| Orang | Fokus |
|---|---|
| **Khosy** | Fondasi bersama, Active Trip, Chat AI |
| **Rafi** | Rencana (Itinerary), Album, Bagikan, Onboarding |

## Keputusan yang sudah disepakati

- Catatan revisi di Figma **dilewati**.
- **Voice** = input suara untuk chat AI (bicara sebagai ganti mengetik), bukan suara navigasi.
- **Logo baru** sudah selesai dan dipasang sebagai ikon aplikasi. File HD ada di `branding/`.
  Untuk dipakai di dalam aplikasi: `R.drawable.ic_cabs_logo`.
- Masukan pengguna uji: tampilan terlalu polos, terlalu banyak teks, perlu gambar untuk tiap
  tempat, dan palet warna yang lebih ceria.
- Supaya aman untuk tenggat malam ini:
  - **Petunjuk belokan** dihitung dari garis rute yang sudah ada ("Belok kanan dalam 120 m",
    tanpa nama jalan). Proxy **tidak** diubah.
  - **Gambar tempat** memakai ilustrasi per kategori (field `category` sudah ada di setiap
    destinasi). Foto asli tempat ditunda.
  - **"Ubah dengan AI"** membuka chat dengan itinerary sebagai bahan dan hasilnya disimpan sebagai
    rencana **baru**, tidak menimpa itinerary lama.

## Jadwal dan titik temu

| Jam | Target |
|---|---|
| **17.30** | Khosy push **Fondasi** (palet warna + komponen geser). Rafi pull sebelum menyentuh tombol mulai/geser. |
| **20.30** | Semua item **Wajib** masing-masing sudah di-push. |
| **22.30** | Item **Kalau sempat** berhenti. Mulai uji bersama di HP. |
| **23.30** | Push final. Setelah ini hanya perbaikan bug kecil. |

---

## Khosy

### 0. Fondasi bersama — Wajib, push paling lambat 17.30
Dipakai oleh kedua orang, jadi dikerjakan dan di-push duluan.

- [ ] **Palet warna ceria** di `ui/theme/Color.kt`:
  - warna per hari (kembangkan `MultiDayRouteHex`), dipakai di badge hari, garis timeline, dan rute di peta;
  - warna per kategori tempat (kuliner, alam, museum, belanja, dll.) beserta ikonnya;
  - Ocean Teal tetap warna utama, dan kontras dicek di tema terang dan gelap.
- [ ] **Komponen "geser untuk konfirmasi"** (`ui/components/SwipeToConfirm.kt`):
  - getaran (haptic) saat digeser, animasi kembali kalau dilepas di tengah jalan;
  - tetap bisa diaktifkan dengan TalkBack (aksi aksesibilitas, tanpa harus menggeser).
- [ ] **Ilustrasi kategori** (`ui/components/CategoryIcon.kt`): ikon berlatar warna kategori, dipakai Rencana, Active Trip, dan Album.

#### Cara pakai Fondasi (untuk Rafi)

```kotlin
// Geser untuk konfirmasi. TalkBack bisa mengaktifkannya dengan ketuk dua kali.
SwipeToConfirm(
    text = "Geser untuk mulai perjalanan",
    onConfirm = { /* aksi */ },
    resetKey = errorCount            // ubah nilainya untuk mengembalikan jempol (mis. kalau aksi gagal)
)

// Ilustrasi kategori untuk satu destinasi (ikon berlatar warna kategori).
CategoryIcon(stop = stop, size = 40.dp)
CategoryChip(category = rememberPlaceCategory(stop), placeName = stop.name)   // pil "Kuliner"

// Warna per hari (badge, garis timeline). Sudah menyesuaikan tema terang/gelap.
val hue = dayHue(stop.dayNumber)   // hue.accent untuk teks/ikon, hue.container untuk latar
```

Pratinjau semuanya: `adb shell am start -n com.example.fp_cabs/.debug.DesignPreviewActivity --es screen foundation`.
Kategori dikelompokkan oleh `domain/PlaceCategory.java`; prompt Gemini kini meminta salah satu
dari 9 kategori tetap, dan itinerary lama tetap dikenali lewat kata kunci.

### 1. Active Trip — Wajib
File: `ui/trip/*`, `ui/components/MapLibreMapView.kt`, `viewmodel/ActiveTripViewModel.java`,
`domain/TripNavigationEngine.java`, `model/Itinerary.java`, `firestore.rules`.

- [ ] **Tombol zoom +/−** di peta. Trip dibuka dengan menampilkan seluruh rute hari ini, dan tombol GPS hanya memusatkan tanpa zoom in otomatis.
- [ ] **Tata letak ala Google Maps / Apple Maps:**
  - banner petunjuk arah di atas;
  - dua kotak di bawah petunjuk arah: kiri jarak dan perkiraan waktu, kanan **"1/5 tempat"**.
- [ ] **Petunjuk belokan** dari garis rute ("Belok kiri dalam 80 m", "Lurus 300 m"). Logika di Java, dengan unit test. Kalau rute kosong, kembali memakai panah ke tujuan.
- [ ] **Konfirmasi sebelum "Lewati"** (pakai `CabsDialog`).
- [ ] **Daftar jadwal bisa diketuk:** menampilkan detail (jam, catatan, biaya), peta bergeser ke titiknya, ada aksi "Lewati".
- [ ] **Tombol di destinasi terakhir** menjadi "Selesaikan perjalanan", bukan "Sudah sampai".
- [ ] **Jarak tempuh asli** dari GPS (abaikan titik yang kurang akurat dan lompatan posisi). Ditampilkan di dialog selesai hari, selesai trip, dan Recap.
  - ⚠️ Field baru di `Itinerary.java` **wajib** ditambahkan juga di `firestore.rules`, kalau tidak, semua penyimpanan itinerary ditolak.
- [ ] **Lanjut ke hari berikutnya** dengan geser (komponen dari bagian 0).
- [ ] Bug #1 di CLAUDE.md: beri jeda (cooldown) pada routing ulang saat rute kosong.

### 2. Chat AI
File: `ui/chat/*`, `viewmodel/ChatPlannerViewModel.java`, `data/remote/GeminiApiClient.java`, `model/Chat*.java`, `model/AiChatResponse.java`.

- [ ] **Wajib — Input suara:** tombol mikrofon di kolom chat, memakai pengenal suara bawaan Android (bahasa Indonesia). Kalau HP tidak mendukung, tombolnya disembunyikan.
- [ ] **Kalau sempat — Ask-user-question:** AI bisa mengirim pertanyaan dengan pilihan jawaban berbentuk kartu (bisa pilih lebih dari satu, ada "Lainnya" untuk isian bebas). Tetap kompatibel dengan `quickReplies` yang sudah ada; parser diberi unit test.
- [ ] **Kalau sempat — "Ubah dengan AI":** dari layar Rencana, buka chat dengan itinerary sebagai bahan; hasilnya disimpan sebagai rencana baru.
  - Tombolnya ada di layar Rencana (file Rafi). Rafi menyiapkan tombol dan callback `onEditWithAi`; Khosy mengisi alurnya di chat dan `AppNavGraph.kt`.

---

## Rafi

### 1. Rencana (Itinerary) — Wajib
File: `ui/preview/*`, `ui/components/StartTripConfirmDialog.kt`.

- [ ] **Kartu timeline lebih ringkas:** cukup nama tempat, jam, dan ilustrasi kategori. Deskripsi, catatan, dan biaya dipindah ke detail saat kartu diketuk.
- [ ] **Palet ceria** dipakai di timeline (warna per hari, warna kategori) setelah Fondasi di-push.
- [ ] **Kotak ringkasan bisa diketuk:** jarak total, kendaraan, dan perkiraan biaya masing-masing membuka popup rincian (jarak per hari dan antar-tempat, biaya per tempat).
- [ ] **Mulai perjalanan baru:**
  - dialog diganti bottom sheet ringkas, teksnya cukup satu baris;
  - tombol diganti **geser untuk mulai** (komponen Fondasi);
  - animasi ala Strava setelah digeser: hitung mundur 3-2-1, lalu masuk ke Active Trip.
- [ ] **Tombol "Ubah dengan AI"** di sebelah titik tiga (hanya tombol + callback `onEditWithAi`; alurnya dikerjakan Khosy).

### 2. Bagikan sebagai teks — Wajib
- [ ] Itinerary dan rangkuman Recap disusun jadi teks rapi (judul, tanggal, tempat per hari dengan jam, total biaya), lalu langsung disalin ke clipboard dengan notifikasi "Disalin". Ada juga opsi share sheet Android.
  - Penyusun teks ditulis di Java (`util/`), dengan unit test.

### 3. Album — Kalau sempat (urutan prioritas)
File: `ui/album/*`, `viewmodel/AlbumViewModel.java`, `ui/navigation/AppNavGraph.kt`.

- [ ] **Filter** Semua / Rencana / Berjalan / Selesai.
- [ ] **Popup** saat mengetuk rencana atau trip yang sedang berjalan: ringkasan, tombol "Lihat detail", dan **geser untuk masuk ke Active Trip**.
- [ ] **Carousel kenangan:** halaman pertama peta rute, digeser untuk melihat foto, dengan titik indikator.
- [ ] Bug #4 di CLAUDE.md: tombol Back dari Recap jangan kembali ke Active Trip yang sudah selesai.

### 4. Onboarding gaya Plasma — Kalau sempat
Referensi: <https://60fps.design/shots/plasma-feature-onboarding-value-props-swipe-interaction>
File: `ui/onboarding/*`.

- [ ] Carousel 3–4 halaman: rencanakan dengan AI, dipandu langsung, simpan kenangan.
- [ ] Titik indikator ikut bergerak saat digeser; tombol "Lanjut" menjadi "Mulai" di halaman terakhir.
- [ ] Animasi bertahap di tiap halaman (chip destinasi bergulir masuk, rute tergambar, kartu foto menyebar), dengan efek pegas. Pakai logo `ic_cabs_logo`.

---

## Pembagian file (supaya tidak bentrok)

| File / folder | Pemilik | Catatan |
|---|---|---|
| `ui/theme/Color.kt`, `ui/components/SwipeToConfirm.kt`, `ui/components/CategoryIcon.kt` | Khosy | Rafi hanya memakai, tidak mengubah, setelah 17.30 |
| `ui/trip/*`, `MapLibreMapView.kt`, `ActiveTripViewModel.java`, `TripNavigationEngine.java` | Khosy | |
| `model/Itinerary.java`, `firestore.rules` | Khosy | Kabari Rafi sebelum push |
| `ui/chat/*`, `ChatPlannerViewModel.java`, `GeminiApiClient.java` | Khosy | |
| `ui/preview/*`, `StartTripConfirmDialog.kt` | Rafi | |
| `ui/album/*`, `AlbumViewModel.java`, `ui/onboarding/*`, `util/` (penyusun teks) | Rafi | |
| `ui/navigation/AppNavGraph.kt` | Bersama | Rawan bentrok: ubah sedikit-sedikit, pull dulu, langsung push |

## Aturan kerja malam ini

- **Selalu `git pull --rebase` sebelum mulai dan sebelum push.** Push sesering mungkin, jangan menumpuk.
- Pesan commit dalam bahasa Inggris: `feat:`, `fix:`, dst.
- Jangan commit `local.properties`, `google-services.json`, atau `.idea/`. Cek `git status` sebelum commit.
- Warna hanya dari token tema, teks hanya dari `MaterialTheme.typography.*` (lihat CLAUDE.md).
- Item dianggap selesai kalau: build berhasil, sudah dicoba di HP, dan tampil benar di tema terang **dan** gelap.

## Uji bersama (22.30)

- [ ] Alur lengkap: onboarding → login → chat (ketik dan suara) → rencana → geser untuk mulai → Active Trip sampai destinasi terakhir → selesai trip → Recap → Album.
- [ ] Zoom, geser peta, tombol GPS, dan petunjuk belokan di Active Trip.
- [ ] Lanjut ke hari berikutnya di trip lebih dari satu hari.
- [ ] Bagikan: teks tersalin ke clipboard dan bisa ditempel.
- [ ] Tema gelap di semua layar yang berubah.
- [ ] `gradlew test` lulus.
