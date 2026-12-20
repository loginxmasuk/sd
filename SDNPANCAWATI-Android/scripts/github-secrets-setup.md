# Rahasia GitHub Actions

Jangan masukkan password admin, Firebase service-account JSON, token OAuth privat, atau URL rahasia ke source code.

Di GitHub: Repository → Settings → Secrets and variables → Actions → New repository secret.
Tambahkan bila workflow deployment memerlukannya:
- FIREBASE_SERVICE_ACCOUNT (JSON service account, hanya untuk deploy server/rules)
- FIREBASE_PROJECT_ID
- PRIMARY_ADMIN_EMAIL
- PRIMARY_ADMIN_PASSWORD
- PRIMARY_ADMIN_USERNAME

Google OAuth Client ID bukan secret. Simpan konfigurasi publiknya di secrets.properties lokal/build variables bila ingin menghindari hard-code, namun client ID tetap dapat diekstrak dari aplikasi.
