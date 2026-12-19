# SDN PANCAWATI — GitHub Android Project

Repository ini adalah fondasi aplikasi Android native (Kotlin + Jetpack Compose) dengan package `pancawati.sdn`, Firebase Authentication/Firestore/Storage, dan GitHub Actions untuk membangun APK debug.

**Sumber HTML terbaru yang menjadi acuan migrasi:** `migration-reference/SDNPANCAWATI-v4(2).html`

## 1. Upload ke GitHub
1. Buat repository baru di GitHub.
2. Ekstrak ZIP ini.
3. Upload **isi folder `SDNPANCAWATI-Android`** ke root repository (jangan upload folder induk `SDNPANCAWATI-GitHub-v4`).
4. Pastikan `.github/workflows/android-apk.yml` berada tepat di root repository pada jalur `.github/workflows/android-apk.yml`.
5. Buka tab **Actions**. Workflow akan berjalan saat push ke `main`/`master`, pull request, atau dijalankan manual lewat **Run workflow**.

## 2. Firebase secrets
Di GitHub: **Settings → Secrets and variables → Actions → New repository secret**. Tambahkan:
- `FIREBASE_API_KEY`
- `FIREBASE_APP_ID`
- `FIREBASE_PROJECT_ID`
- `FIREBASE_STORAGE_BUCKET`
- `GOOGLE_WEB_CLIENT_ID` (opsional bila fitur Google sign-in akan diimplementasikan)

Workflow membuat `secrets.properties` saat build. File itu tidak disimpan di repository dan `.gitignore` mengabaikannya.

Firebase API key dan OAuth Client ID adalah nilai konfigurasi client, bukan password rahasia. Batasi API key di Google Cloud berdasarkan aplikasi Android. Jangan pernah menyimpan password admin, service-account JSON, private key, atau token server di source code, APK, atau GitHub variable biasa. Untuk kredensial admin gunakan GitHub Actions Secrets hanya untuk job server yang benar-benar memerlukannya, atau lebih baik jalankan bootstrap dari mesin admin yang tepercaya.

## 3. Membuat admin utama
Jalankan script `functions/bootstrap-admin.js` dari lingkungan tepercaya yang memiliki Firebase Admin SDK dan service-account melalui Application Default Credentials. Contoh:

```bash
cd functions
npm install
export GOOGLE_APPLICATION_CREDENTIALS="/path/aman/service-account.json"
export PRIMARY_ADMIN_EMAIL="email-admin-anda"
export PRIMARY_ADMIN_USERNAME="admin"
export PRIMARY_ADMIN_PASSWORD="gunakan-password-baru-yang-kuat"
npm run bootstrap-admin
```

Jangan commit file service-account atau password. Ganti password awal yang pernah dibagikan melalui percakapan sebelum penggunaan nyata.

## 4. Mengambil APK
Setelah workflow hijau:
1. Buka **Actions**.
2. Pilih run terbaru.
3. Di bagian **Artifacts**, unduh `SDNPANCAWATI-debug-apk`.
4. Ekstrak ZIP artifact untuk memperoleh `app-debug.apk`.

## 5. Struktur penting
```text
SDNPANCAWATI-Android/
├── .github/
│   └── workflows/
│       └── android-apk.yml
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/pancawati/sdn/
│       │   ├── MainActivity.kt
│       │   ├── data/SchoolRepository.kt
│       │   └── ui/PancawatiApp.kt
│       └── res/
├── assets/icon.png
├── firebase/firestore.rules
├── firebase/storage.rules
├── functions/bootstrap-admin.js
├── migration-reference/SDNPANCAWATI-v4(2).html
├── secrets.properties.example
├── settings.gradle.kts
├── build.gradle.kts
└── gradle.properties
```

## 6. Status migrasi
Penting: project ini **belum merupakan port 1:1 dari seluruh fungsi HTML**. Source HTML v4(2) disertakan sebagai acuan migrasi. Kerangka native, navigasi dasar, login Firebase, pola daftar/tambah/hapus data generik, rules dasar, dan workflow build disediakan. Setiap fitur khusus pada HTML (seluruh panel admin, absensi, ujian/timer/penilaian, perpustakaan, unggah media, sinkronisasi Apps Script/offline, peran pengguna, dan skema data) tetap harus dipindahkan dan diuji sebelum aplikasi dipakai operasional.

## 7. Pengujian lokal
Buka repository di Android Studio dengan JDK 17. Isi `secrets.properties` dari `secrets.properties.example`, lalu jalankan Gradle Sync dan `:app:assembleDebug`. Untuk GitHub Actions, konfigurasi secrets di atas diperlukan agar aplikasi dapat terhubung ke Firebase.
