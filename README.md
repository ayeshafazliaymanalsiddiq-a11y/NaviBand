# NaviBand: petunjuk Google Maps di Mi Band 9 Active

Alurnya: **Google Maps → NaviBand (di HP) → Mi Fitness → gelang**

Di gelang muncul teks seperti `→ KANAN 200 m` dan `Jl. Sudirman`. Gambar peta tidak ditampilkan.

Yang dibutuhkan: HP Android 8 ke atas (iPhone tidak bisa), Mi Band 9 Active yang sudah terhubung ke Mi Fitness, dan cara A atau B di bawah untuk membuat APK.

Catatan: kode sudah diperiksa di komputer, tetapi **APK belum pernah dibuat maupun dicoba di HP dan gelang asli**.

## A. Membuat APK lewat GitHub (tanpa instal apa pun)

1. Buat akun gratis di github.com, lalu buat repository baru (boleh Private).
2. Ekstrak `NaviBand.zip` di komputer.
3. Di repository: **Add file → Upload files**, seret **isi** folder `NaviBand` (bukan foldernya), lalu **Commit changes**.
4. Buka tab **Actions**, pilih **Build APK**, tunggu sampai centang hijau.
5. Di bagian **Artifacts**, unduh **NaviBand-apk**, ekstrak, dapat `app-debug.apk`.

Kalau tab Actions kosong, folder `.github` tidak ikut terunggah (folder ini tersembunyi di Mac dan HP). Buat manual: **Add file → Create new file**, beri nama `.github/workflows/build.yml`, tempel isi di bawah, lalu Commit.

```yaml
name: Build APK
on:
  push:
  workflow_dispatch:
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.9'
      - run: gradle assembleDebug --no-daemon
      - uses: actions/upload-artifact@v4
        with:
          name: NaviBand-apk
          path: app/build/outputs/apk/debug/app-debug.apk
```

## B. Membuat APK lewat Android Studio

Buka folder `NaviBand`, tunggu sinkronisasi selesai, sambungkan HP (USB debugging aktif), lalu tekan **Run**.

## Pengaturan di HP

1. Pasang `app-debug.apk` (izinkan instal dari sumber tidak dikenal).
2. Buka NaviBand, tekan **1. Izinkan baca notifikasi**, lalu aktifkan NaviBand.
   Kalau muncul "Setelan terbatas": kembali, tekan **Terblokir? Buka info aplikasi**, pilih menu **⋮ → Izinkan setelan terbatas**, lalu ulangi langkah ini.
3. Tekan **2. Izinkan kirim notifikasi**.
4. Di **Mi Fitness**: pilih Mi Band 9 Active → menu notifikasi aplikasi → aktifkan **NaviBand**. Matikan Google Maps di daftar itu supaya tidak dobel.
5. Untuk NaviBand **dan** Mi Fitness: aktifkan mulai otomatis (autostart) dan set baterai ke "Tidak dibatasi".
6. Tekan **3. Tes ke gelang**. Gelang seharusnya menampilkan `→ KANAN 200 m`.

## Pemakaian pertama: ajari arah panah

Arah belok di Maps sering hanya berupa gambar. Mulai navigasi seperti biasa. **Setelah sampai** (jangan sambil berkendara), buka NaviBand, lalu tekan arah yang sesuai di bawah tiap gambar. Cukup sekali per gambar. Pilih **ABAIKAN** kalau gambarnya bukan panah.

Kalau simbol panah tampil sebagai kotak atau kosong di gelang, font gelang tidak mendukungnya; kata arahnya tetap terbaca.

## Kalau bermasalah

| Gejala | Yang dicoba |
|---|---|
| Tes tidak muncul di gelang | Ulangi langkah 4 dan 5. Kalau Mi Fitness punya opsi "kirim hanya saat layar mati", matikan. |
| Tes muncul, navigasi tidak | Lihat kotak "Terakhir terbaca dari Maps". Kalau kosong: matikan lalu nyalakan lagi akses notifikasi, atau restart HP. Di Android 16, matikan **Live Updates** di Setelan HP → Aplikasi → Maps → Notifikasi. |
| Teksnya salah atau aneh | Salin isi kotak "Terakhir terbaca dari Maps" dan kirim ke saya. |
| Pemasangan diblokir Play Protect | Pakai cara B (lewat kabel USB). |
| Versi baru gagal dipasang | Hapus versi lama dulu (panah yang sudah diajarkan ikut terhapus). |

## Perlu diketahui

- Gelang bergetar saat petunjuk berganti dan saat jarak ke belokan tinggal 400 m, 150 m, dan 40 m. Angkanya bisa diubah di `NavParser.java`, fungsi `stageOf`.
- Kalau Google mengubah format notifikasi Maps, pembacaannya mungkin perlu disesuaikan.
- Saat berkendara, lirik gelang sekilas saja.
