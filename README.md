# Pengingat Suap

Aplikasi Android sederhana untuk mengingatkan anak makan sambil menonton video.
Setiap beberapa menit muncul popup di atas aplikasi lain (misalnya YouTube) yang
menutupi layar dan menjeda video. Popup baru hilang setelah tombol **SUDAH DISUAP**
ditekan, lalu video lanjut lagi.

## Tampilan

<table>
  <tr>
    <td align="center"><img src="docs/pengaturan.png" width="240" alt="Layar pengaturan"></td>
    <td align="center"><img src="docs/popup.png" width="240" alt="Popup pengingat di atas video"></td>
    <td align="center"><img src="docs/pin.png" width="240" alt="Dialog PIN untuk berhenti"></td>
  </tr>
  <tr>
    <td align="center">Pengaturan</td>
    <td align="center">Popup pengingat</td>
    <td align="center">PIN untuk berhenti</td>
  </tr>
</table>

<sub>Gambar di atas adalah ilustrasi tampilan aplikasi, bukan tangkapan layar langsung dari HP.
Popup ditampilkan tanpa animasi, sesuai isi repositori ini.</sub>

## Fitur

- Interval pengingat 15 detik sampai 10 menit (naik/turun per 15 detik).
- Popup layar penuh yang tidak bisa ditutup dengan tombol Back.
- Jeda dan lanjutkan video otomatis.
- Bunyi dan getar saat popup muncul (bisa dimatikan).
- Animasi acak di popup: Lottie (`.json`), GIF, atau WebP animasi.
- Penghitung suapan hari ini.
- Menghentikan pengingat butuh PIN orang tua (bawaan: `1234`).

Butuh Android 9 atau lebih baru.

## Animasi

Repositori ini **tidak menyertakan animasi**, karena hak ciptanya milik pembuat
masing-masing. Tanpa animasi, popup menampilkan ikon sendok.

Untuk menambahkan animasi, taruh file ke:

```
app/src/main/assets/animasi/
```

Format yang didukung: Lottie (`.json`), `.gif`, dan `.webp` animasi. Satu file
dipilih acak setiap popup muncul. Semua animasi ditampilkan di kotak berukuran
sama dan tetap proporsional.

GIF berukuran besar sebaiknya diubah ke WebP animasi supaya APK tetap kecil,
misalnya dengan ffmpeg:

```
ffmpeg -i input.gif -vf "fps=15,scale='min(400,iw)':-2" -c:v libwebp_anim -quality 70 -loop 0 output.webp
```

Sumber animasi yang bisa dicoba: [LottieFiles](https://lottiefiles.com),
[Noto Animated Emoji](https://googlefonts.github.io/noto-emoji-animation/),
dan [GIPHY](https://giphy.com). Perhatikan lisensi masing-masing.

## Build

Butuh JDK 17 atau lebih baru dan Android SDK (compileSdk 36).

1. Buat file `local.properties` berisi lokasi Android SDK, misalnya:
   ```
   sdk.dir=C\:\\Android\\Sdk
   ```
2. Build APK:
   ```
   gradlew assembleRelease
   ```
3. Hasilnya ada di `app/build/outputs/apk/release/app-release.apk`.

APK release ditandatangani dengan kunci debug supaya bisa langsung dipasang.
Untuk diunggah ke Play Store, ganti dengan kunci rilis sendiri.

## Pemakaian

1. Buka aplikasi, atur interval, lalu tekan **Mulai makan**.
2. Saat pertama kali, izinkan **Tampilkan di atas aplikasi lain**.
3. Buka YouTube. Popup akan muncul sesuai interval.
4. Untuk berhenti, tekan **Selesai makan** (atau **Berhenti** di notifikasi),
   lalu masukkan PIN.

PIN bisa diubah di `MainActivity.java` (konstanta `STOP_PIN`).

Di beberapa merek HP, aplikasi background bisa dimatikan sistem untuk menghemat
baterai. Kalau popup berhenti muncul, atur baterai aplikasi ini ke
"Tanpa batasan".
