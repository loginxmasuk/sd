
package pancawati.sdn.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

data class SchoolUser(
    val uid: String = "",
    val email: String = "",
    val username: String = "",
    val name: String = "",
    val role: String = "Siswa",
    val kelas: String = ""
)

class SchoolRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private val functions = FirebaseFunctions.getInstance("us-central1")

    val currentUser
        get() = auth.currentUser

    // LOGIN EMAIL ATAU USERNAME
    suspend fun login(
        identifier: String,
        password: String
    ): SchoolUser {

        require(identifier.isNotBlank()) {
            "Masukkan email atau username."
        }

        require(password.isNotBlank()) {
            "Kata sandi wajib diisi."
        }

        if (identifier.contains("@")) {

            auth.signInWithEmailAndPassword(
                identifier.trim(),
                password
            ).await()

        } else {

            val username = normalizeUsername(identifier)

            val result = functions
                .getHttpsCallable("usernameLogin")
                .call(
                    mapOf(
                        "username" to username,
                        "password" to password
                    )
                ).await()

            val responseData =
                result.getData() as? Map<*, *>

            val customToken =
                responseData?.get("customToken") as? String
                    ?: error(
                        "Server login username tidak mengembalikan token yang valid."
                    )

            auth.signInWithCustomToken(customToken).await()
        }

        return profileOrCreateBasic()
    }

    // LOGIN GOOGLE
    suspend fun loginWithGoogle(
        idToken: String
    ): SchoolUser {

        require(idToken.isNotBlank()) {
            "Token Google kosong. Coba masuk kembali."
        }

        val credential =
            GoogleAuthProvider.getCredential(idToken, null)

        auth.signInWithCredential(credential).await()

        return profileOrCreateBasic()
    }

    // PENDAFTARAN SISWA
    suspend fun registerStudent(
        name: String,
        usernameInput: String,
        email: String,
        password: String,
        kelas: String
    ): SchoolUser {

        require(name.isNotBlank()) {
            "Nama lengkap wajib diisi."
        }

        require(email.contains("@")) {
            "Masukkan alamat email yang valid."
        }

        val username = normalizeUsername(usernameInput)

        require(
            username.matches(Regex("^[a-z0-9_]{4,20}$"))
        ) {
            "Username 4-20 karakter: huruf kecil, angka, atau garis bawah."
        }

        require(password.length >= 6) {
            "Kata sandi minimal 6 karakter."
        }

        val result = auth.createUserWithEmailAndPassword(
            email.trim(),
            password
        ).await()

        val user = result.user
            ?: error("Akun berhasil dibuat tetapi sesi tidak ditemukan.")

        try {

            functions
                .getHttpsCallable("claimUsername")
                .call(
                    mapOf("username" to username)
                ).await()

        } catch (e: Exception) {

            try {
                user.delete().await()
            } catch (_: Exception) {
                // Penghapusan akun mungkin memerlukan autentikasi ulang.
            }

            auth.signOut()

            throw IllegalStateException(
                e.localizedMessage
                    ?: "Username tidak tersedia atau gagal didaftarkan.",
                e
            )
        }

        val data = mapOf(
            "uid" to user.uid,
            "email" to email.trim(),
            "username" to username,
            "name" to name.trim(),
            "role" to "Siswa",
            "kelas" to kelas.trim(),
            "createdAt" to System.currentTimeMillis()
        )

        try {

            db.collection("users")
                .document(user.uid)
                .set(data)
                .await()

        } catch (e: Exception) {

            throw IllegalStateException(
                "Akun autentikasi telah dibuat, tetapi profil siswa gagal disimpan. Periksa Firestore Rules. Detail: ${e.localizedMessage}",
                e
            )
        }

        return SchoolUser(
            uid = user.uid,
            email = email.trim(),
            username = username,
            name = name.trim(),
            role = "Siswa",
            kelas = kelas.trim()
        )
    }

    // MEMBACA ATAU MEMBUAT PROFIL PENGGUNA
    private suspend fun profileOrCreateBasic(): SchoolUser {

        val user = auth.currentUser
            ?: error("Silakan masuk terlebih dahulu.")

        val ref = db.collection("users")
            .document(user.uid)

        val snap = try {

            ref.get().await()

        } catch (e: Exception) {

            throw IllegalStateException(
                "Login Firebase berhasil, tetapi profil Firestore tidak dapat dibaca. Periksa Firestore Rules. Detail: ${e.localizedMessage}",
                e
            )
        }

        if (!snap.exists()) {

            val basic = mapOf(
                "uid" to user.uid,
                "email" to user.email.orEmpty(),
                "username" to user.email.orEmpty().lowercase(),
                "name" to (
                    user.displayName
                        ?: user.email.orEmpty()
                    ),
                "role" to "Siswa",
                "kelas" to "",
                "createdAt" to System.currentTimeMillis()
            )

            try {

                ref.set(basic).await()

            } catch (e: Exception) {

                throw IllegalStateException(
                    "Akun berhasil masuk, tetapi profil belum dapat dibuat. Periksa Firestore Rules. Detail: ${e.localizedMessage}",
                    e
                )
            }

            return SchoolUser(
                uid = user.uid,
                email = user.email.orEmpty(),
                username = user.email.orEmpty().lowercase(),
                name = user.displayName.orEmpty(),
                role = "Siswa",
                kelas = ""
            )
        }

        return SchoolUser(
            uid = user.uid,
            email = user.email.orEmpty(),
            username = snap.getString("username").orEmpty(),
            name = snap.getString("name")
                ?: user.displayName.orEmpty(),
            role = snap.getString("role") ?: "Siswa",
            kelas = snap.getString("kelas").orEmpty()
        )
    }

    // NORMALISASI USERNAME
    private fun normalizeUsername(value: String): String {
        return value.trim().lowercase()
    }

    // LOGOUT
    fun logout() {
        auth.signOut()
    }

    // MEMBACA DATA FIRESTORE
    suspend fun records(
        collection: String
    ): List<Map<String, Any?>> {

        return db.collection(collection)
            .get()
            .await()
            .documents
            .map { document ->
                document.data.orEmpty() +
                    mapOf("_id" to document.id)
            }
    }

    // MENYIMPAN DATA FIRESTORE
    suspend fun save(
        collection: String,
        id: String?,
        data: Map<String, Any?>
    ) {

        val ref = if (id.isNullOrBlank()) {
            db.collection(collection).document()
        } else {
            db.collection(collection).document(id)
        }

        ref.set(
            data + mapOf(
                "updatedAt" to System.currentTimeMillis()
            ),
            SetOptions.merge()
        ).await()
    }

    // MENGHAPUS DATA FIRESTORE
    suspend fun delete(
        collection: String,
        id: String
    ) {

        db.collection(collection)
            .document(id)
            .delete()
            .await()
    }

    // MENGHITUNG DATA
    suspend fun counts(): Map<String, Int> {

        val names = listOf(
            "examPackages",
            "libraryBooks",
            "mading",
            "examResults"
        )

        return names.associateWith { collection ->
            db.collection(collection)
                .get()
                .await()
                .size()
        }
    }
}
