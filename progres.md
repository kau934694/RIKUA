# Progres Proyek RIKUA

Dokumen ini merangkum progres pengerjaan aplikasi Android **RIKUA** (layanan KUA Kec. Randudongkal) selama sesi kerja bersama.

Terakhir diperbarui: 1 Desember 2026, 11:46 WIB

---

## 1. Ringkasan Proyek

- **Aplikasi**: RIKUA — layanan digital KUA Kecamatan Randudongkal.
- **Tech stack**: Android native, Java + XML, Gradle (build via `build_with_jdk.bat`).
- **Backend konten**: PHP (`rikua_api/` di repo ini) + database MySQL `rikua`, diakses via API lokal `http://10.47.212.251/rikua_api/...`.
- **Backend autentikasi**: PHP terpisah di `RIKUA_auth_backend` (di luar repo ini), basis URL di `ApiConfig.java`: `http://10.47.212.251/RIKUA_auth_backend/` dengan endpoint `auth/google_login.php` dan `auth/admin_login.php`.
- **Identitas desain**: Forest Green + Gold, font serif sebagai suara institusional, latar cream untuk area editorial.

## 2. Fitur / Halaman yang Sudah Dikerjakan

### Dashboard Admin (perubahan lokal, belum ter-commit)
- **Login admin**: `AdminLoginActivity` kini membuka `AdminDashboardActivity` setelah autentikasi berhasil dan membersihkan task agar tombol Back tidak kembali ke login.
- **Dashboard petugas**: halaman baru `activity_admin_dashboard.xml` dan `AdminDashboardActivity` menampilkan data ringkasan, antrean berkas, kuota 7 hari, aksi cepat, tautan SIMKAH, notifikasi, bottom navigation, dan konfirmasi logout.
- **Manajemen Sarana**: `AdminSaranaActivity`, `AdminSaranaAdapter`, dan `AdminSaranaItem` menambahkan daftar sarana, pencarian nama, filter jenis dan desa, form tambah/edit, loading, empty, error, retry, serta konfirmasi hapus. Aksi "Kelola Sarana" pada dashboard dan item Sarana pada bottom navigation membuka layar ini.
- **Redesign form Manajemen Sarana**: form tambah/edit diubah menjadi bottom sheet bergaya referensi, dengan header berikon, field berlabel, kolom koordinat GPS, area unggah foto, kartu informasi, serta footer Batal dan Simpan yang tetap dapat dijangkau.
- **Endpoint sarana admin**: `admin_get_sarana.php`, `admin_create_sarana.php`, `admin_update_sarana.php`, dan `admin_delete_sarana.php` ditambahkan pada backend autentikasi `RIKUA_auth_backend`. Semua endpoint memakai `authenticated_admin($pdo)`, prepared statement, validasi server, dan tabel `mst_sarana_keagamaan` yang sama dengan halaman Sarana pengguna.
- **Integrasi data**: tambah, ubah, dan hapus di layar admin langsung memengaruhi tabel sarana yang dibaca oleh `rikua_api/get_sarana.php`. Tidak ada tabel baru, duplikasi data, atau perubahan skema.
- **API dashboard**: `ApiConfig.ADMIN_DASHBOARD` mengarah ke `admin_dashboard.php` pada backend autentikasi; permintaan membawa bearer token dan menangani respons, loading, empty, serta error. Uji perangkat terbaru menerima HTTP 200 dari API dengan sesi admin valid.
- **Daftar Pendaftaran Admin**: tab Pendaftaran membuka `AdminPendaftaranActivity`, menampilkan pencarian tiket/nama, filter status yang dibentuk dari respons API, rentang tanggal pengajuan, jumlah hasil, kartu data, dan `AdminPendaftaranDetailActivity`. Layar menangani loading, empty, error, serta coba lagi. Respons 401 mengakhiri sesi, sedangkan 403, error server, dan gangguan jaringan tidak menghapusnya.
- **Sumber data pendaftaran**: endpoint `admin_pendaftaran.php` berada di `D:\laragon\www\RIKUA_auth_backend`, di luar repository. Endpoint memakai `authenticated_admin($pdo)` dan query prepared statement atas `trx_pendaftaran_nikah`, dengan JOIN terpisah ke `trx_calon_pengantin` untuk peran `suami` dan `istri`. Aturan tiket dan tanggal akad mengikuti `get_pengumuman.php`; tidak ada tabel baru atau perubahan skema. Respons memuat `success`, `total`, `statuses`, dan `data` berisi tiket, status, tanggal, lokasi, serta nama pasangan.
- **Arahan visual halaman Pendaftaran**: Design Read untuk daftar operasional petugas KUA, mengikuti identitas RIKUA Forest Green, Gold, dan cream. Dial ENERGY 1 / RHYTHM 2 / MOTION 1. Warna mempertahankan identitas layanan, kartu memisahkan tiap pendaftaran agar mudah dipindai, badge menunjukkan status aktual, dan kontrol tanggal/status menyaring data yang sama.
- **Perbaikan masa berlaku sesi**: parser lama tidak menerima ISO timestamp dengan zona waktu, sehingga format seperti `...Z` atau `...+07:00` dapat salah ditolak. `SessionExpiry` kini menerima epoch detik/milidetik, ISO-8601 UTC/offset, serta datetime tanpa zona yang ditafsirkan sebagai `Asia/Jakarta`; tanggal tidak valid, token kosong, dan masa berlaku kosong/kedaluwarsa ditolak. Login admin hanya menyimpan sesi dengan role `admin`, token/ID, dan `expires_at` valid yang masih akan datang.
- **Routing sesi**: `SplashActivity` mengarahkan role admin ke dashboard admin dan role lain ke beranda pengguna; sesi kedaluwarsa dibersihkan dan kembali ke halaman login sesuai role.
- **Komponen pendukung**: adapter dan model antrean/kuota admin ditambahkan bersama drawable ikon, avatar, menu bottom navigation, manifest activity, dan resource strings/dashboard.
- **Backend autentikasi admin**: source tersedia di `D:\laragon\www\RIKUA_auth_backend` di luar repository. Login menerbitkan token 64 karakter dan menyimpan SHA-256 token di `admin_sessions`. Validator dashboard kini memakai helper bersama, menerima header Authorization dari beberapa jalur PHP, dan mencatat status validasi tanpa token/hash.
- **Perbaikan HTTP 401**: aturan `.htaccess` meneruskan header Authorization ke PHP. Pengujian Android dan log PHP menunjukkan header/Bearer dikenali, sesi ditemukan, tidak dicabut, belum kedaluwarsa, dan admin aktif. Login perangkat berhasil, dashboard terbuka, lalu API membalas HTTP 200. Request tanpa token tetap ditolak dengan HTTP 401.
- **Penanganan respons API**: HTTP 401 tetap membersihkan sesi; HTTP 403 menampilkan pesan akses ditolak tanpa menghapus sesi. Error HTTP 500 dan gangguan jaringan tidak otomatis menghapus sesi.
- **Audit regresi Google Sign-In**: sejak baseline Git `98d4922`, `LoginActivity`, dependensi Credential Manager, Web Client ID Android, serta package `com.example.rikua` tidak berubah. `setFilterByAuthorizedAccounts(false)` sudah digunakan. Web Client ID Android cocok dengan konfigurasi backend. Debug SHA-1 berhasil dihitung, tetapi pendaftarannya di Google Cloud Console tidak dapat diverifikasi dari repository lokal.
- **Credential Manager**: pesan `No credentials available` terjadi sebelum ID Token dikirim ke backend. Tombol Google kini mencoba `GetGoogleIdOption` dengan semua akun; jika menerima `NoCredentialException`, aplikasi mencoba sekali lagi memakai `GetSignInWithGoogleOption`. Pembatalan chooser tidak memicu fallback. Pada uji perangkat setelah perubahan, satu kali tekan dengan akun yang sama berhasil sampai `MainActivity`; backend membalas HTTP 200 dan sesi tercatat. Kegagalan Credential Manager sebelum perubahan bukan akibat perubahan admin yang ditemukan di Git.
- **Perbaikan backend Google**: `auth/google_login.php` memanggil `issue_session()`, tetapi fungsi tersebut tidak tersedia di `auth/common.php`; log PHP mengonfirmasi HTTP 500 karena fungsi tidak ditemukan. Fungsi penerbitan sesi pengguna dipulihkan dengan hash SHA-256 dan masa berlaku 30 hari dalam zona `Asia/Jakarta`.
- **Clock skew Google token**: log juga menunjukkan klaim `iat` beberapa detik lebih maju dari jam backend. Perangkat terukur sekitar 7 detik lebih maju dan layanan sinkronisasi waktu Windows belum berjalan. Sesuai keputusan pengguna, verifikasi JWT diberi toleransi 30 detik; signature, audience, issuer, dan expiry tetap diverifikasi.

### Autentikasi & Logout
- **Splash** (`SplashActivity`): animasi fade, lalu routing berdasarkan sesi valid dan role — admin → Dashboard Admin, user → Beranda, sesi tidak valid → halaman login sesuai role.
- **Login pengguna** (`LoginActivity`): Google Sign-In memakai Credential Manager dan Web Client ID di `ApiConfig`; login email/password masih berupa validasi form dan pesan pending, belum mengirim request backend.
- **Registrasi** (`RegisterActivity`) masih berupa form/validasi dengan pesan pending; belum menyimpan akun atau menghubungi backend. **Login Admin** (`AdminLoginActivity`) memakai akun terdaftar, tanpa Google.
- **Sesi** (`SessionManager`): token + identitas disimpan di SharedPreferences `rikua_auth`; `clearSession()` menghapus seluruhnya.
- **Logout dari Navigation Drawer**: menu hamburger dipisah dari bottom nav — file baru `menu/drawer_menu.xml` (6 item: Beranda, Layanan, Konsultasi, Fasilitas, Formulir, **Keluar** dengan ikon `ic_nav_logout`). `NavigationView` kini memakai `@menu/drawer_menu`, `BottomNavigationView` tetap `@menu/bottom_nav_menu` (5 item). Klik Keluar → dialog konfirmasi ("Keluar dari RIKUA?" / Batal / Keluar) → `clearSession()` → `LoginActivity` dengan `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK` + `finish()`, sehingga tombol Back tidak kembali ke dashboard.
- Verifikasi build fitur logout: `:app:assembleDebug --rerun-tasks --no-configuration-cache` → **BUILD SUCCESSFUL** (36/36 task dieksekusi ulang).

### Fitur fungsional (history commit)
- Pendaftaran Nikah 6 langkah, Rekomendasi Nikah, Syarat Nikah (fitur selesai).
- Isbat Nikah, Duplikat Buku Nikah, Jadwal, Pengumuman, Wali Nikah, Taukil, Wakaf (layout + logika diperbarui).
- Facilities / Sarana Keagamaan + Facility Detail (layout, adapter, manifest).
- Blanko N1–N6 (`BlankoActivity`), Cek Status via kode tiket (`CekStatusActivity`).
- Backend PHP `rikua_api` + skema database ditambahkan.
- Animasi transisi antar-activity; network security config (`10.47.212.251`, `10.47.212.251`).

### Redesign UI (workflow Antislop)
Tiga layar utama dirotasi total secara visual sambil mempertahankan **semua ID XML yang di-bind Java**, listener, Intent, panggilan API, dan navigasi:
- **Beranda** (`activity_main.xml`): semua 19 ID Java-bound dipertahankan; ditambah `progress_kuota`, `btn_kuota_retry`, `card_info`; token skala dimens baru; fokus selector `bg_search_input_state.xml`; style `Widget.Rikua.FlatCard`; perbaikan `nav_drawer_header.xml`.
- **Layanan** (`activity_services.xml`, `item_service.xml`): kartu flat hairline, chip filter berwarna custom, header kompak. Catatan: keputusan header putih MaterialToolbar **ditolak user dan sudah di-restore** ke banner hijau RIKUA.
- **Konsultasi** (`activity_consultation.xml`, `item_officer.xml`, `chip_expertise.xml`): pil status `bg_status_pill_available/offline`, tile ikon putih, komposisi internal baru.

Halaman lain yang disentuh setelahnya:
- **Facilities**: strip dekoratif `view_accent_strip` dihapus (beserta pemakaiannya di `FacilityAdapter.java`).
- **Blanko**: penyatuan warna `consult_primary` → `primary_forest`; perbaikan kontras badge Wajib di `BlankoAdapter.java` + `item_blanko.xml`.
- **Facility Detail**: di-refine — hero CollapsingToolbarLayout 320dp, blok identitas editorial, dua tombol aksi sejajar, spec-sheet putih 3 grup, footer strip emas.
- **Rekomendasi Nikah**: hero cream, teks token gelap (kontras lulus AA), watermark dihapus.
- **Isbat Nikah**: arah desain editorial (kertas cream, judul serif, rule emas, timeline hijau solid).
- **Duplikat Buku Nikah**: identitas visual netral sendiri (putih/off-white, aksen champagne).
- **Syarat Nikah**: redesign lewat commit `98d4922` (`activity_syarat_nikah.xml` + drawable `bg_syarat_*`).

## 3. Database yang Digunakan

- **DBMS**: MySQL 8.0 (XAMPP lokal), database **`rikua`**, charset `utf8mb4`, engine InnoDB.
- **Skrip**: `database/01_struktur.sql` (14 tabel + FK) dan `database/02_data_master.sql` (data konten untuk 8 tabel: `blanko`, `kategori_syarat`, `detail_syarat`, `langkah_pendaftaran`, `layanan_kua`, `mst_desa`, `mst_jenis_dokumen`, `mst_sarana_keagamaan`). Data transaksi, `petugas`, dan `rekomendasi_nikah` tidak disertakan di repo.
- **Tabel per aplikasi** (kolom `users`/sesi dikelola backend `RIKUA_auth_backend`, skemanya tidak ada di repo ini):

| Kelompok | Tabel | Digunakan oleh API (rikua_api) |
|---|---|---|
| Transaksi | `trx_pendaftaran_nikah` | `get_kuota.php`, `api_cek_status.php`, `get_pengumuman.php`, `langkah_6_tinjau.php`, `get_langkah_4_wali.php`, `upload_dokumen.php`, `get_calon_pengantin.php` |
| Transaksi | `trx_calon_pengantin` | `get_calon_pengantin.php`, `api_cek_status.php`, `langkah_6_tinjau.php`, `get_pengumuman.php` |
| Transaksi | `trx_pihak_terkait` | `get_langkah_4_wali.php`, `langkah_6_tinjau.php` |
| Transaksi | `trx_dokumen_pendaftaran` | `upload_dokumen.php`, `get_jenis_dokumen.php`, `api_cek_status.php`, `langkah_6_tinjau.php` |
| Master | `mst_desa` | JOIN di `get_sarana.php` |
| Master | `mst_jenis_dokumen` | `get_jenis_dokumen.php`, `upload_dokumen.php` |
| Master | `mst_sarana_keagamaan` | `get_sarana.php` |
| Konten | `layanan_kua` | `get_layanan.php` |
| Konten | `kategori_syarat` / `detail_syarat` / `langkah_pendaftaran` | `get_syarat_nikah.php` |
| Konten | `blanko` | `get_blanko.php` (file PDF di `rikua_api/uploads/blanko/`) |
| Konten | `rekomendasi_nikah` | `get_rekomendasi_nikah.php` (insert pengajuan) |
| Konten | `petugas` | `get_petugas.php` |

### ERD

Relasi fisik = FOREIGN KEY di `01_struktur.sql`; relasi logis = kolom referensi tanpa FK constraint.

```mermaid
erDiagram
    kategori_syarat ||--o{ detail_syarat : "id -> kategori_id (CASCADE)"
    blanko ||--o{ mst_jenis_dokumen : "id_blanko (SET NULL)"
    mst_desa ||--o{ mst_sarana_keagamaan : "id_desa (CASCADE)"
    trx_pendaftaran_nikah ||--|{ trx_calon_pengantin : "id_pendaftaran (CASCADE, unik per peran)"
    trx_pendaftaran_nikah ||--o{ trx_pihak_terkait : "id_pendaftaran (CASCADE)"
    trx_pendaftaran_nikah ||--o{ trx_dokumen_pendaftaran : "id_pendaftaran (CASCADE)"
    mst_jenis_dokumen ||--o{ trx_dokumen_pendaftaran : "id_jenis_dokumen (RESTRICT)"
    petugas ||--o{ trx_dokumen_pendaftaran : "id_petugas (SET NULL)"
    petugas |o--o{ rekomendasi_nikah : "id_petugas (logis, tanpa FK)"
    petugas |o--o{ mst_sarana_keagamaan : "id_petugas (logis, tanpa FK)"

    trx_pendaftaran_nikah {
        int id_pendaftaran PK
        varchar kode_tiket UK "cek status"
        varchar status "draf -> ..."
        datetime tanggal_akad
    }
    trx_calon_pengantin {
        int id_calon PK
        int id_pendaftaran FK
        enum peran "suami/istri"
        char nik
    }
    trx_dokumen_pendaftaran {
        int id_dokumen PK
        int id_pendaftaran FK
        int id_jenis_dokumen FK
        int id_petugas FK "verifikator"
        enum status "belum_diunggah/terunggah/perlu_perbaikan/diverifikasi"
    }
    trx_pihak_terkait {
        int id_pihak PK
        int id_pendaftaran FK
        varchar peran "wali/saksi_1/saksi_2"
    }
    mst_jenis_dokumen {
        int id_jenis_dokumen PK
        int id_blanko FK
        enum kategori "utama/tambahan/khusus"
    }
    mst_sarana_keagamaan {
        int id_sarana PK
        int id_desa FK
        enum jenis "masjid/musholla/tpq/madrasah/pesantren"
    }
    rekomendasi_nikah {
        int id_rekomendasi PK
        varchar kode_tiket UK
        enum status "Pending/Diproses/Selesai/Ditolak"
        int id_petugas
    }
```

## 4. Perbaikan Aksesibilitas (WCAG)

Rasio kontras dihitung dengan skrip antislop-human; enam pasangan gagal diperbaiki hingga lulus AA:
- `text_tertiary` #707976 (gagal di putih) → `text_muted` #5B6663.
- Inisial putih di avatar abu/emas (1.83/~2.4) → token digelapkan.
- Hijau WhatsApp #1DA851 + teks putih (3.10) → `whatsapp_brand_dark` #0E7A44 (5.40), sekaligus memperbaiki `activity_blanko.xml`.
- Teks status "tersedia" di pill mint (3.32) → forest di `forest_container` (7.84).

## 5. Penanganan State (Loading / Empty / Error)

- Ditambahkan di Beranda, Layanan, Konsultasi: spinner + empty view + teks berbeda antara "tidak ada hasil" vs "gagal memuat" (flag `gagalMemuat`).
- `ConsultationActivity`: kini melempar error bila respons API tidak success — memperbaiki bug spinner berputar permanen.

## 6. Aturan Desain yang Disepakati

- **Halaman top-level WAJIB mempertahankan banner hijau RIKUA** di atas (`bg_hero_curved` + `bg_islamic_pattern` + logo + "RIKUA" + "KUA Kec. Randudongkal" + tombol drawer); dilarang diganti MaterialToolbar putih; status bar `primary_forest`, light status bars false.
- **Drawable shared** (`bg_hero_curved`, `bg_islamic_pattern`, `bg_search_field`, dll.) tidak boleh diedit — dibuat varian lokal per layar.
- Copy UI tanpa hardcoded counts (data kini API-driven), tanpa em-dash/buzzword; indikator status harus disertai teks, bukan warna saja.
- Redesign = komposisi struktural baru, bukan ganti warna tipis; hasil harus terlihat modern dan profesional.
- Header drawer, ikon navigasi, dan ID view Java-bound dipertahankan saat menambah menu (kasus `drawer_menu.xml`).

## 7. Verifikasi & Build

- Build: `cmd /c build_with_jdk.bat :app:assembleDebug` → BUILD SUCCESSFUL (terakhir diverifikasi penuh untuk fitur logout, 54s, 36 task).
- Uji unit sesi: `:app:testDebugUnitTest --rerun-tasks --no-configuration-cache` → **BUILD SUCCESSFUL**, 4 tes baru lulus; mencakup epoch detik/milidetik, ISO UTC/offset, datetime Jakarta, serta tanggal kosong/tidak valid dan token kedaluwarsa.
- Build perubahan 23 November 2026: `:app:assembleDebug --rerun-tasks --no-configuration-cache` → **BUILD SUCCESSFUL** (36 task).
- Pemanggilan awal gagal karena Gradle memilih runtime Java VS Code tanpa `jlink.exe`; konfigurasi build diarahkan ke JDK 17 lokal lengkap `C:\Users\sabit\.jdks\jbr-17.0.14` yang memiliki `java.exe` dan `jlink.exe`.
- Lint: `lintDebug` setelah setiap batch edit; temuan pada file yang diubah dibersihkan; `tools:ignore` hanya dengan alasan nyata.
- Baseline lint pre-existing yang **bukan regresi**: 13 error (12 GestureBackNavigation, 1 NewApi `windowLightNavigationBar` di `themes.xml:23`).
- Perubahan resource kecil butuh `--rerun-tasks --no-configuration-cache` agar terbukti benar-benar diproses ulang (plain assembleDebug bisa UP-TO-DATE palsu).
- Artefak log build di root repo sudah dihapus dan di-gitignore (commit `5dfbc93`).
- Verifikasi terbaru 23 November 2026: `cmd /c build_with_jdk.bat :app:testDebugUnitTest :app:assembleDebug --rerun-tasks --no-configuration-cache` → **BUILD SUCCESSFUL** (41 task); PHP lint untuk `auth/common.php`, `auth/google_login.php`, dan `admin_dashboard.php` lulus.
- Verifikasi Manajemen Sarana 24 November 2026: `:app:assembleDebug :app:testDebugUnitTest --rerun-tasks --no-configuration-cache` → **BUILD SUCCESSFUL** (41 task). Keempat endpoint baru lolos `php -l`.
- Verifikasi HTTP awal: `admin_get_sarana.php` tanpa bearer token merespons HTTP 401. `rikua_api/get_sarana.php` tetap merespons HTTP 200 dan mengembalikan data dari `mst_sarana_keagamaan`.
- Pengujian CRUD dan 403 role user memerlukan sesi admin atau akun user aktif yang belum tersedia sebagai token pada sesi terminal ini.
- Verifikasi halaman Pendaftaran 23 November 2026: build ulang dengan `:app:testDebugUnitTest :app:assembleDebug --rerun-tasks --no-configuration-cache` → **BUILD SUCCESSFUL** (41 task); 7 unit test lulus. `php -l` untuk endpoint baru lulus, dan GET tanpa bearer token ditolak dengan HTTP 401. Query pada database lokal diperiksa untuk status aktual `draf` dan `dikirim`; jumlah hasil JOIN cocok dengan jumlah pendaftaran unik. APK terbaru berhasil dipasang pada perangkat, tetapi layar tetap terkunci saat percobaan validasi; belum ada respons HTTP 200 dari endpoint baru maupun uji klik/render.
- Uji perangkat 23 November 2026: login admin HTTP 200, token/role/expiry valid, sesi tersimpan dan valid, `AdminDashboardActivity` terbuka, lalu dashboard API merespons HTTP 200. Log PHP aman mengonfirmasi sesi admin aktif dan berlaku; token dan hash tidak dicatat.
- Request dashboard tanpa Authorization tetap merespons HTTP 401. Tampilan data/empty state tidak direkam secara visual.
- Audit dan uji Google Sign-In 23 November 2026: sebelum perbaikan, PHP access/error log menunjukkan HTTP 500 dari `issue_session()` yang hilang dan penolakan `iat` akibat selisih jam. Setelah helper, toleransi 30 detik, dan fallback Credential Manager diterapkan, uji satu-tekan dengan akun yang sama mencapai beranda; access log menunjukkan HTTP 200 dan tabel sesi memiliki sesi pengguna baru. Uji sebelum fallback sempat menghasilkan `No credentials available` tanpa request backend.
- `:app:signingReport` berhasil dijalankan untuk memeriksa sertifikat debug. Fingerprint belum dapat dicocokkan dengan OAuth Android Client di Google Cloud Console karena konfigurasi cloud tidak tersedia.

## 8. Status Saat Ini

Cabang `main` berisi commit autentikasi, redesign, dan logout terdahulu. Saat ini working tree **memiliki perubahan yang belum dikomit**, termasuk dashboard admin, pembaruan sesi autentikasi, routing login admin, dan beberapa penyesuaian API/IP serta sumber UI.

Fitur Daftar Pendaftaran Admin juga sudah ditambahkan pada working tree. Endpoint PHP-nya berada di folder backend Laragon di luar repository, sehingga tidak muncul dalam `git diff` repository ini.

Fitur Manajemen Sarana juga sudah ditambahkan pada working tree. Endpoint CRUD PHP-nya berada di `D:\laragon\www\RIKUA_auth_backend`, sedangkan halaman pengguna tetap membaca `mst_sarana_keagamaan` melalui `rikua_api/get_sarana.php`.

Komponen yang sudah ter-push:
- Autentikasi pengguna, Google Sign-In, registrasi, dan logout drawer.
- Redesign beranda, layanan, konsultasi, serta halaman fungsional sebelumnya.
- Commit terakhir yang ter-push: `5dfbc93 chore: hapus file log build dari repo dan abaikan lewat .gitignore`.

### Belum selesai / perlu perhatian
- [ ] Uji logout admin dan pastikan sesi/token dicabut sesuai perilaku backend.
- [ ] Jalankan CRUD Manajemen Sarana memakai bearer token admin valid: tambah, edit, hapus, ID tidak ditemukan, data tidak valid, dan filter pencarian.
- [ ] Uji role user pada endpoint admin sarana; respons harus HTTP 403 tanpa menghapus sesi.
- [ ] Uji integrasi perangkat: tambah lalu lihat pada halaman user, edit lalu lihat pembaruan, hapus lalu pastikan tidak tampil.
- [ ] Verifikasi loading, empty, error, retry, pencarian, filter jenis, filter desa, dan form pada `AdminSaranaActivity` melalui emulator atau perangkat.
- [ ] Uji token admin yang benar-benar kedaluwarsa atau dicabut; request tanpa token sudah dipastikan ditolak HTTP 401.
- [ ] Verifikasi visual dashboard pada device/emulator untuk data, empty state, loading, error, kuota, antrean, logout, dan bottom navigation.
- [ ] Uji endpoint `admin_pendaftaran.php` dengan sesi admin valid untuk memastikan HTTP 200 dan payload aktual, lalu uji pencarian, filter tanggal/status, detail, loading/error/empty, serta navigasi di perangkat.
- [ ] Uji Google Sign-In dengan akun yang belum pernah diotorisasi dan pembatalan chooser; akun sebelumnya sudah berhasil sampai beranda dengan satu kali tekan setelah fallback ditambahkan.
- [ ] Implementasi serta uji login email/password dan registrasi pengguna; keduanya masih placeholder tanpa request backend.
- [ ] Cocokkan fingerprint SHA-1 debug dan konfigurasi OAuth Android Client di Google Cloud Console; konfigurasi tersebut tidak tersedia lokal.
- [ ] Sinkronkan jam Windows dan perangkat Android; toleransi JWT 30 detik saat ini menangani selisih kecil, tetapi layanan waktu Windows tidak berjalan saat audit.
- [ ] Uji ulang login admin dan dashboard setelah perubahan backend Google; alur admin sebelumnya sudah berhasil HTTP 200, dan kode admin tidak diubah pada perbaikan Google ini.
- [ ] Verifikasi dashboard admin hasil redesign di perangkat: data, state jadwal, interaksi, dan navigasi belum diuji melalui klik.
- [ ] Verifikasi device/emulator: rendering, font-scale clipping, dan alur logout nyata (dialog → sesi terhapus → Back mati).
- [ ] API base URL masih IP LAN `10.47.212.251` (hardcoded di belasan file Java + `network_security_config.xml`) — data tidak bisa load di luar jaringan tersebut; pertimbangkan satu `ApiConfig` untuk semua endpoint.
- [ ] `FacilityDetailActivity` memanggil `get_sarana_detail.php` yang **tidak ada** di folder `rikua_api/` (endpoint yatim).
- [ ] Bug typo di `BlankoActivity.java` baris 51: `BASE_FILE_URL = "http:// 10.47.212.251/..."` ada spasi setelah `http://` → unduh/buka file blanko akan gagal.
- [ ] Backend `RIKUA_auth_backend` (termasuk tabel user/admin, `google_login.php`, `admin_login.php`, dan perubahan autentikasi dashboard) berada di luar repo ini dan belum ikut ter-version.

## 9. Redesign Form Manajemen Sarana Admin (25 November 2026)

- Design Read: formulir operasional petugas KUA dengan ENERGY 1 / RHYTHM 1 / MOTION 1; susunan satu kolom mengikuti urutan input lapangan, putih menjaga keterbacaan, dan Forest Green menandai aksi simpan utama sesuai identitas RIKUA.
- Form tambah dan edit memakai satu layout `dialog_admin_sarana.xml`: header ringkas, input satu kolom, label wajib berbintang merah, spinner dari endpoint, upload foto, informasi penyimpanan RIKUA, dan action bar bawah.
- Tambahan styling lokal: `bg_admin_sarana_input.xml`, `bg_admin_sarana_spinner.xml`, `bg_admin_sarana_upload.xml`, `bg_admin_sarana_info.xml`, serta layout item spinner terpilih dan dropdown.
- `AdminSaranaActivity` tetap memakai endpoint CRUD dan bearer token yang sama. Validasi klien mencakup field wajib, nomor telepon, jumlah positif bila diisi, koordinat dalam rentang, tipe gambar JPG/PNG, dan ukuran foto maksimum 5 MB. Tombol simpan menampilkan status proses dan dinonaktifkan selama request.
- Mode edit memuat semua nilai, nama desa dipetakan kembali ke `id_desa`, dan foto lama ditampilkan dari direktori upload yang dipakai halaman Sarana publik. Batal/close meminta konfirmasi jika ada perubahan.
- Audit `database/01_struktur.sql`: seluruh field form tersedia di `mst_sarana_keagamaan`; `jenis` adalah enum masjid/musholla/tpq/madrasah/pesantren, `id_desa` mengacu `mst_desa`, `alamat` text, `nama_pengurus` varchar(100), `kontak` varchar(20), `jumlah_anggota` int default 0, `foto` varchar(255), serta latitude/longitude decimal(10,7). Tidak ada perubahan skema.
- Audit endpoint di `D:\laragon\www\RIKUA_auth_backend`: GET mengirim pilihan enum dan daftar desa (`id_desa`, `nama_desa`); create/update memetakan field tersebut ke tabel yang sama. Payload foto JSON Base64 sesuai dengan `request_data()` backend. Konfigurasi PHP lokal yang diperiksa: `post_max_size=2G`, `memory_limit=512M`.
- Perbaikan backend lokal pada `admin_create_sarana.php` dan `admin_update_sarana.php`: file baru dibersihkan bila operasi database gagal, foto lama baru dihapus setelah update database sukses. File backend tersebut berada di luar repository Git dan perlu dikelola/di-version-kan terpisah.
- Copy informasi pada form hanya menyebut penyimpanan dan tampilan data pada sistem RIKUA. Tidak ditemukan integrasi SIMBI/SIWAK pada endpoint CRUD yang diaudit.
- Verifikasi: `:app:assembleDebug` sukses, `:app:testDebugUnitTest` sukses, dan `php -l` keempat endpoint sarana sukses. `:app:lintDebug` tetap gagal karena 13 error existing pada layar/tema lain (12 `GestureBackNavigation`, 1 `NewApi` di `themes.xml`); tidak ada lint error pada file form yang diubah. Lint melaporkan 546 warning total.
- Belum diverifikasi melalui klik di emulator/perangkat: alur tambah/edit nyata, pemilihan dropdown dari server, upload/preview foto jaringan, request simpan ke database, konfirmasi batal, serta hasil tampil pada halaman Sarana publik. Pengujian ini memerlukan sesi admin uji dan akses database/API yang valid.

## 10. Redesign Dashboard Admin (29 November 2026)

- Design Read: dashboard operasional petugas KUA dengan ENERGY 2 / RHYTHM 2 / MOTION 1. Kartu jadwal akad menjadi fokus utama; komposisi mengikuti prioritas kerja, sementara Forest Green, aksen emas, dan krem mempertahankan identitas RIKUA.
- Mengganti layout dashboard dengan app bar ringkas, sapaan sesuai waktu, identitas petugas dari sesi, ringkasan kerja, jadwal akad terdekat, antrean pemeriksaan, kuota tujuh hari, serta navigasi bawah lima tujuan yang sudah ada.
- Angka ringkasan tetap berasal dari `admin_dashboard.php`. Label disesuaikan dengan arti API: pendaftaran baru dalam tujuh hari, dokumen menunggu pemeriksaan, akad bulan ini, dan jumlah petugas aktif, bukan konsultasi aktif.
- Jadwal mendatang dimuat dari `admin_pendaftaran.php` dengan bearer token sesi. Maksimal tiga jadwal valid mulai hari ini ditampilkan berurutan berdasarkan tanggal; tombol detail membuka `AdminPendaftaranDetailActivity` dengan data pendaftaran yang diterima API.
- Menu atas membuka tujuan admin yang tersedia; navigasi Akun menampilkan nama/email sesi dan tombol keluar tetap menggunakan konfirmasi logout. Ringkasan, jadwal, pemeriksaan berkas, dan SIMKAH diarahkan ke fungsi yang tersedia.
- Jadwal memiliki keadaan memuat, kosong, gagal, dan coba lagi. Status server baru ditampilkan setelah dashboard berhasil dimuat; riwayat aktivitas dan aksi yang tidak didukung data/API tidak ditambahkan.
- Verifikasi build: `build_with_jdk.bat :app:assembleDebug --rerun-tasks --no-configuration-cache` menghasilkan **BUILD SUCCESSFUL** (36 task). `git diff --check` bersih.
- `:app:lintDebug` gagal karena 13 error yang sudah ada di file lain, yaitu 12 `GestureBackNavigation` pada layar lain dan satu `NewApi` pada `themes.xml`; laporan tidak mencatat error lint pada file dashboard baru.
- Perangkat Android terdeteksi, tetapi APK tidak dipasang dan uji klik/render belum dilakukan karena izin pemasangan dari formulir tidak tercatat.

## 11. Redesign Daftar Pendaftaran Nikah Admin

- Design Read: daftar kerja petugas KUA dengan ENERGY 2 / RHYTHM 2 / MOTION 1. Header ringkas dan kartu tanggal mengikuti referensi, Forest Green menjaga identitas RIKUA, sedangkan ikon hanya menandai data tiket, jadwal, lokasi, dan aksi detail.
- Merombak header, pencarian, kartu filter tanggal, chip status, ringkasan hasil, pengurutan, dan kartu pendaftaran untuk tampilan mobile. Pencarian tetap lokal pada data yang sudah dimuat; chip menampilkan jumlah sesuai pencarian dan rentang tanggal.
- Menambahkan pengurutan tanggal pengajuan terbaru atau terlama. Pemilihan tanggal mulai/akhir, hapus rentang, tombol hapus pencarian, dan menu filter memiliki aksi nyata.
- Menjaga autentikasi admin, request bearer token, pencarian, filter status/tanggal, keadaan loading/empty/error/retry, data kartu, intent detail, serta lima ID navigasi bawah. Semua tujuan navigasi yang tersedia kini diarahkan ke Dasbor, Sarana, Blanko, atau informasi Akun.
- Audit `D:\laragon\www\RIKUA_auth_backend\admin_pendaftaran.php`: endpoint mengirim `total`, `statuses`, dan semua baris di `data`, tanpa pagination. Query dan model juga tidak menyediakan catatan verifikator, sehingga UI tidak menampilkan catatan atau tombol muat tambahan yang belum didukung.
- Verifikasi: `:app:testDebugUnitTest :app:assembleDebug --rerun-tasks --no-configuration-cache` menghasilkan **BUILD SUCCESSFUL** (41 task); `git diff --check` bersih.
- `:app:lintDebug` tetap gagal karena 13 error existing pada file lain, 12 `GestureBackNavigation` dan satu `NewApi` di `themes.xml`. Tidak ada error lint pada berkas Pendaftaran yang diubah; lint melaporkan 579 warning proyek, termasuk beberapa saran layout dan label pencarian pada halaman ini.
- Belum dilakukan uji klik/render pada emulator atau perangkat. Request endpoint dengan sesi admin valid, tampilan data nyata, dan interaksi filter/detail tetap perlu diverifikasi langsung.

## 12. Detail Pendaftaran Nikah Admin

- Halaman detail admin kini memuat data pendaftaran dari backend: pasangan, jadwal akad, wali/saksi, dokumen aktif, kelengkapan dokumen wajib, dan riwayat pemeriksaan. Ditambahkan state memuat/error, retry, preview dokumen privat, serta aksi mulai pemeriksaan, verifikasi, minta perbaikan, sahkan, dan tolak.
- Endpoint di `D:\laragon\www\RIKUA_auth_backend`: `admin_pendaftaran_detail.php`, `admin_pendaftaran_aksi.php`, dan `admin_pendaftaran_file.php`. Semuanya memerlukan sesi admin; preview dokumen menggunakan bearer token dan validasi file di server.
- Aturan status mengikuti keputusan pengguna: hanya pendaftaran `dikirim` yang dapat dimulai pemeriksaannya; permintaan perbaikan dan penolakan memerlukan catatan; pengesahan memerlukan semua dokumen wajib terverifikasi. Pemeriksaan tidak mengubah status `dijadwalkan`. Identitas admin disimpan sebagai pelaku audit tanpa menebak relasi dengan profil petugas.
- Migrasi aditif `database/03_riwayat_pendaftaran.sql` diterapkan pada database lokal. Tabel riwayat dan foreign key terverifikasi; jumlah baris riwayat tetap 0 dan jumlah pendaftaran tetap 67 setelah migrasi.
- Unggah dokumen dan pengiriman pendaftaran baru mencatat aktivitas ke tabel riwayat. `D:\laragon\www\rikua_api\api_cek_status.php` kini membaca catatan koreksi/penolakan dari riwayat saat status masih `perlu_perbaikan` atau `ditolak`, memakai kolom petugas yang sesuai skema, dan menyediakan fallback catatan dokumen lama.
- Verifikasi: `:app:testDebugUnitTest :app:assembleDebug --rerun-tasks --no-configuration-cache` **BUILD SUCCESSFUL** (41 task). `php -l` lulus untuk seluruh endpoint admin, helper autentikasi, endpoint unggah/tinjau, dan endpoint cek status.
- Endpoint detail GET, file GET, dan aksi POST tanpa token masing-masing menolak dengan HTTP 401. Query catatan pemeriksaan berhasil dijalankan pada skema lokal. `git diff --check` bersih.
- `:app:lintDebug` tetap gagal karena 13 error baseline pada berkas lain (12 `GestureBackNavigation`, 1 `NewApi` di `themes.xml`). Tidak ada temuan lint pada layar detail yang diubah; total proyek 584 warning setelah memperbaiki satu peringatan overdraw pada layout detail.
- Belum diuji dengan sesi admin valid untuk GET detail, aksi perubahan, dan preview file; uji klik/render di perangkat juga belum dilakukan. Migrasi telah diterapkan hanya pada database lokal, sehingga perlu dijalankan pada lingkungan target sebelum fitur dipakai di sana.

## 13. Unduh Semua Berkas Pendaftaran sebagai PDF

- Pilihan persyaratan dihitung dari aturan Langkah 5 dan data tersimpan: `usia_di_bawah_21`, `usia_di_bawah_19`, `akad_luar_kecamatan`, status perkawinan calon, serta `mst_jenis_dokumen.wajib`. Aplikasi tidak menyimpan pilihan manual per jenis dokumen; baris `trx_dokumen_pendaftaran` hanya menandai unggahan. Tidak ada tabel atau kolom baru.
- Aturan dipusatkan di `auth/registration_document_rules.php` dan dipakai oleh detail admin serta endpoint PDF. Endpoint `admin_pendaftaran_pdf.php` hanya membaca unggahan yang terkait dengan `id_pendaftaran` itu, memeriksa direktori privat dan MIME aktual, mengurutkan menurut urutan master, serta menolak request tanpa sesi admin.
- Sampul PDF memuat identitas RIKUA, tiket, nama calon, tanggal daftar, dan semua persyaratan terpilih dengan status tersedia, belum diunggah, atau belum tersedia. File PDF diberi halaman pemisah; JPG, JPEG, dan PNG ditempatkan pada halaman tersendiri. Jika tidak ada file valid, endpoint mengembalikan pesan bahwa belum ada berkas yang dapat diunduh.
- `AdminPendaftaranDetailActivity` menambahkan tombol unduh, indikator proses dan error, Bearer Token dari `SessionManager`, unduhan di executor, serta simpan ke `Download/RIKUA`. Android 10 ke atas memakai MediaStore; Android 9 ke bawah memakai izin penyimpanan dan FileProvider. Setelah tersimpan, petugas dapat membuka atau membagikan PDF.
- Dependensi backend: `setasign/fpdi` 2.6.10 dan `tecnickcom/tcpdf` 6.11.4. Source backend berada di `D:\laragon\www\RIKUA_auth_backend`, di luar repository Android.
- Tidak ada perubahan database. Database lokal yang diperiksa memiliki 50 path dokumen berakhiran JPG dan tidak memiliki PDF untuk uji integrasi nyata. Skenario A sampai D diuji memakai fixture sementara, tanpa mengubah data pendaftaran warga.
- Verifikasi: PHP lint dan tes fixture A sampai D lulus; `composer audit` tidak menemukan advisori; request PDF tanpa token mendapat HTTP 401. `:app:testDebugUnitTest :app:assembleDebug --rerun-tasks --no-configuration-cache` menghasilkan **BUILD SUCCESSFUL** (41 task); `git diff --check` tidak menemukan kesalahan whitespace.
- Belum ada uji klik/render pada perangkat dengan sesi admin dan tiket uji. FPDI open-source menolak PDF terenkripsi dan PDF dengan compressed cross-reference/object streams (struktur yang diperkenalkan pada PDF 1.5); endpoint mengembalikan HTTP 422 dan tidak menghasilkan gabungan parsial untuk berkas seperti itu. Dukungan jenis PDF tersebut memerlukan parser berlisensi atau runtime server tambahan.

## 14. Pemilihan Lokasi Google Maps pada CRUD Manajemen Sarana

- Form tambah/edit Sarana kini membuka `PilihLokasiMapsActivity`. Admin dapat mengetuk peta untuk memindahkan marker; latitude dan longitude baru diterapkan ke formulir setelah tombol konfirmasi ditekan. Membatalkan halaman peta tidak mengubah koordinat form. Mode edit mengirim koordinat tersimpan sebagai titik awal.
- Tombol lokasi perangkat meminta izin saat digunakan. Penentuan titik dengan mengetuk peta tidak memerlukan izin GPS. Penanganan izin ditolak, layanan lokasi mati, lokasi tidak ditemukan, koneksi terputus, kegagalan pemuatan peta, dan API key yang belum disetel sudah ditambahkan. Places Autocomplete tidak ditambahkan karena API/dependensinya belum dikonfigurasi.
- Google Maps SDK for Android `20.1.0` ditambahkan. Gradle membaca `MAPS_API_KEY` dari `local.properties` dan tidak menyimpan key di source. Key belum tersedia pada lingkungan lokal; peta baru dapat diuji setelah key Android yang dibatasi package name dan SHA-1 ditambahkan.
- Halaman detail Sarana pengguna menampilkan marker dari koordinat API dan tombol untuk membuka titik yang sama di Google Maps. Koordinat kosong atau di luar rentang menampilkan informasi lokasi belum tersedia. `rikua_api/get_sarana.php` sudah mengembalikan latitude dan longitude, sehingga endpoint itu tidak perlu diubah.
- Endpoint `admin_create_sarana.php` dan `admin_update_sarana.php` di `D:\laragon\www\RIKUA_auth_backend` menolak koordinat parsial dan nilai di luar rentang. Tidak ada perubahan skema database atau endpoint penyimpanan lokasi baru.
- Verifikasi Android: `:app:testDebugUnitTest :app:assembleDebug --rerun-tasks --no-configuration-cache` menghasilkan **BUILD SUCCESSFUL**; 9 unit test lulus, termasuk pengujian validasi koordinat. `php -l` lulus untuk kedua endpoint sarana, dan `git diff --check` bersih.
- `:app:lintDebug` belum lulus karena 13 error proyek yang sudah ada: 12 `GestureBackNavigation` pada Activity lain dan satu `NewApi` pada `themes.xml`. Tidak ada error lint pada berkas fitur Maps yang diubah. Lint melaporkan 595 warning di seluruh proyek.
- Perangkat Android terdeteksi, tetapi uji klik/render dan alur tambah/edit belum dilakukan. Tanpa `MAPS_API_KEY`, Google Maps tidak dapat dimuat; uji perangkat perlu diulang setelah key disetel.

## 15. Akun Admin

- Halaman Akun Admin memuat profil dari API menggunakan Bearer Token sesi, mengubah nama, username, dan email, memilih foto melalui pemilih gambar Android, menampilkan pratinjau sebelum unggah, serta mengganti kata sandi.
- API profil mengikuti autentikasi admin yang dipakai aplikasi, yaitu tabel `admins` dan `admin_sessions`. Migration aditif menambahkan `email`, `profile_photo`, serta indeks unik email pada `admins`. Migration sudah diterapkan pada database lokal `rikua`; tidak ada tabel baru.
- Endpoint yang ditambahkan: `admin_get_profile.php`, `admin_update_profile.php`, `admin_upload_profile_photo.php`, `admin_change_password.php`, dan `auth/admin_logout.php`. Logout dari layar akun dan dashboard mencabut sesi di server sebelum menghapus sesi lokal.
- Preferensi notifikasi disimpan lokal dan UI menyatakan bahwa aplikasi belum mengirimkan notifikasi otomatis. Informasi aplikasi mengambil nama dan versi dari konfigurasi build.
- Arah visual: kartu hijau menempatkan identitas admin sebagai fokus; aksen emas menandai tindakan foto yang perlu dikonfirmasi; latar krem dan sans-serif sistem menjaga keterbacaan; daftar pengaturan seragam karena tiap fungsi memiliki prioritas yang sama. Tidak ada animasi dekoratif.
- Verifikasi: `:app:testDebugUnitTest :app:assembleDebug` berhasil; PHP lint lulus untuk lima endpoint baru serta `auth/admin_login.php`; migration dan indeks unik email terverifikasi; GET profil tanpa token mendapat HTTP 401; `git diff --check` bersih.
- `:app:lintDebug` tetap gagal karena 13 error proyek pada berkas lain dan melaporkan 596 warning. Tidak ada temuan lint pada berkas layar akun dan dialog yang ditambahkan.
- Belum dilakukan uji klik pada perangkat. `adb devices -l` tidak menemukan perangkat atau emulator yang tersambung; pengujian alur profil, unggah foto, perubahan kata sandi, dan logout masih perlu dilakukan dengan sesi admin uji.

## 16. Migrasi Peta Sarana ke MapLibre

- Implementasi Google Maps SDK diganti dengan MapLibre Native Android `org.maplibre.gl:android-sdk:13.8.0` dan style OpenFreeMap Liberty melalui HTTPS (`https://tiles.openfreemap.org/styles/liberty`). Peta memakai data OpenStreetMap; tidak memerlukan Google Maps API key atau Google Cloud Billing. Bagian 14 di atas adalah catatan implementasi sebelumnya dan sudah digantikan oleh migrasi ini.
- `PilihLokasiMapsActivity` mempertahankan alur Activity Result yang dipakai form Sarana. Admin dapat mengetuk peta untuk memindahkan satu marker, melihat lintang/bujur, dan baru menerapkan koordinat ke form dengan tombol Gunakan Lokasi Ini. Membatalkan tidak mengubah form; mode edit membuka koordinat lama. Tombol lokasi perangkat meminta izin hanya saat ditekan, dan pemilihan manual tetap tersedia tanpa izin.
- Peta Admin menampilkan status memuat/gagal, coba lagi, timeout, penanganan koneksi, serta atribusi `© OpenStreetMap contributors`. Lifecycle MapView MapLibre ditangani pada Activity. Koordinat tetap memakai alur CRUD `latitude`/`longitude`; tidak ada endpoint atau tabel baru.
- Halaman detail Sarana User juga memakai MapLibre untuk peta tertanam agar Google Maps SDK dapat dihapus. Aksi untuk membuka titik pada aplikasi Google Maps tetap memakai Intent/URL dan tidak bergantung pada Google Maps SDK. Tidak ada perubahan pada endpoint CRUD atau autentikasi admin.
- Dependency Google Maps SDK dan metadata `com.google.android.geo.API_KEY` di manifest dihapus. `local.properties` tetap dipakai untuk konfigurasi Android SDK, tetapi `MAPS_API_KEY` tidak lagi diperlukan. Metadata Google Play Services yang dibutuhkan integrasi lain tetap dipertahankan. `ApiConfig` tidak dipakai untuk konfigurasi peta.
- Verifikasi terakhir: `:app:testDebugUnitTest` dan `:app:assembleDebug` berhasil; APK debug berhasil dibuat. Dependency runtime tidak lagi memuat `play-services-maps`. `git diff --check` bersih.
- `:app:lintDebug` belum lulus: 13 error lint yang sudah ada pada bagian proyek lain dan 662 warning. Laporan lint terakhir menunjuk `GestureBackNavigation` pada `DaftarNikahActivity`; lint bukan pemeriksaan yang lulus.
- APK sudah dipasang pada perangkat Android dan halaman pemilih menampilkan UI MapLibre serta atribusi. Belum terverifikasi tuntas bahwa tile berhasil dirender, tap-konfirmasi mengisi form, CRUD menyimpan koordinat, atau alur User membuka Google Maps pada perangkat. Pengujian interaksi dihentikan ketika sesi perangkat kembali ke launcher/Admin; tidak ada data CRUD yang disimpan.
