package pancawati.sdn.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

data class SchoolUser(
    val uid: String = "", val email: String = "", val username: String = "",
    val name: String = "", val role: String = "Siswa", val kelas: String = ""
)

class SchoolRepository {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    val currentUser get() = auth.currentUser

    suspend fun login(emailOrUsername: String, password: String): SchoolUser {
        val email = emailOrUsername
        require(email.contains("@")) { "Masukkan alamat email yang terdaftar." }
        auth.signInWithEmailAndPassword(email, password).await()
        return profile()
    }
    suspend fun profile(): SchoolUser {
        val user = auth.currentUser ?: error("Silakan masuk terlebih dahulu.")
        val snap = db.collection("users").document(user.uid).get().await()
        return SchoolUser(
            uid=user.uid, email=user.email.orEmpty(),
            username=snap.getString("username").orEmpty(),
            name=snap.getString("name") ?: user.displayName.orEmpty(),
            role=snap.getString("role") ?: "Siswa",
            kelas=snap.getString("kelas").orEmpty()
        )
    }
    fun logout() = auth.signOut()

    suspend fun records(collection: String): List<Map<String, Any?>> =
        db.collection(collection).get().await().documents.map { d ->
            d.data.orEmpty() + mapOf("_id" to d.id)
        }

    suspend fun save(collection: String, id: String?, data: Map<String, Any?>) {
        val ref = if (id.isNullOrBlank()) db.collection(collection).document()
                  else db.collection(collection).document(id)
        ref.set(data + mapOf("updatedAt" to System.currentTimeMillis()), SetOptions.merge()).await()
    }
    suspend fun delete(collection: String, id: String) {
        db.collection(collection).document(id).delete().await()
    }
    suspend fun counts(): Map<String, Int> {
        val names = listOf("examPackages","libraryBooks","mading","examResults")
        return names.associateWith { db.collection(it).get().await().size() }
    }
}
