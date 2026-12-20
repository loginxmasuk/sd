package pancawati.sdn.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import pancawati.sdn.BuildConfig
import pancawati.sdn.R
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pancawati.sdn.data.SchoolRepository
import kotlinx.coroutines.launch

private data class Module(val key:String,val title:String,val icon:String,val description:String)
private val modules = listOf(
    Module("attendance","Absensi","✅","Rekap dan input kehadiran harian"),
    Module("account","Akun Saya","👤","Profil, keamanan, dan sesi akun"),
    Module("learning","Belajar Daring","📚","Materi dan aktivitas pembelajaran"),
    Module("extracurricular","Eskul","🏅","Ekstrakurikuler dan catatan kegiatan"),
    Module("forum","Forum","💬","Diskusi warga sekolah"),
    Module("assistance","KIP, MBG & Bansos","🎁","Data bantuan peserta didik"),
    Module("mading","Mading","🖼️","Majalah dinding sekolah"),
    Module("admin","Panel Admin","⚙️","Pengaturan dan administrasi"),
    Module("announcements","Pengumuman","📢","Informasi resmi sekolah"),
    Module("library","Perpustakaan","📖","Koleksi dan peminjaman buku"),
    Module("exams","Ulangan & Ujian","📝","Bank soal, ujian, dan hasil"),
    Module("community","Warga & Piket","👥","Data warga sekolah dan jadwal piket")
)
private val collections = mapOf(
    "attendance" to "attendance", "extracurricular" to "extracurricular",
    "forum" to "forum", "assistance" to "assistance", "mading" to "mading",
    "announcements" to "announcements", "library" to "libraryBooks",
    "exams" to "examPackages", "community" to "schoolCommunity",
    "learning" to "learningMaterials"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PancawatiApp(activity: Activity) {
    if (BuildConfig.FIREBASE_API_KEY.isBlank() || BuildConfig.FIREBASE_PROJECT_ID.isBlank() || BuildConfig.FIREBASE_APP_ID.isBlank()) {
        ConfigurationRequiredScreen()
        return
    }
    val repo = remember { SchoolRepository() }
    var user by remember { mutableStateOf<pancawati.sdn.data.SchoolUser?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf("home") }
    val scope = rememberCoroutineScope()
    val googleClient = remember(activity) {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestIdToken(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .build()
        GoogleSignIn.getClient(activity, options)
    }
    val googleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
                val token = account.idToken.orEmpty()
                loading = true; error = ""
                scope.launch {
                    try { user = repo.loginWithGoogle(token); selected = "home" }
                    catch (e: Exception) { error = e.localizedMessage ?: "Login Google gagal." }
                    finally { loading = false }
                }
            } catch (e: Exception) { error = e.localizedMessage ?: "Pemilihan akun Google dibatalkan atau gagal." }
        }
    }

    if (user == null) {
        LoginScreen(
            loading = loading,
            error = error,
            onLogin = { login, pass ->
                loading = true; error = ""
                scope.launch {
                    try { user = repo.login(login, pass); selected = "home" }
                    catch (e: Exception) { error = e.localizedMessage ?: "Gagal masuk." }
                    finally { loading = false }
                }
            },
            onGoogle = { error = ""; googleLauncher.launch(googleClient.signInIntent) },
            onRegister = { name, username, email, password, kelas ->
                loading = true; error = ""
                scope.launch {
                    try { user = repo.registerStudent(name, username, email, password, kelas); selected = "home" }
                    catch (e: Exception) { error = e.localizedMessage ?: "Pendaftaran gagal." }
                    finally { loading = false }
                }
            }
        )
    } else {
        val active = user!!
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if(selected=="home") "SDN PANCAWATI" else modules.find{it.key==selected}?.title ?: "Akun Saya") },
                    navigationIcon = { IconButton(onClick={selected="home"}) { Icon(Icons.Default.Home,"Beranda") } },
                    actions = { IconButton(onClick={repo.logout();user=null}) { Icon(Icons.Default.Logout,"Keluar") } }
                )
            }
        ) { pad ->
            Row(Modifier.fillMaxSize().padding(pad)) {
                NavigationRail {
                    NavigationRailItem(selected=="home",{selected="home"},icon={Icon(Icons.Default.Dashboard,"Beranda")},label={Text("Home")})
                    modules.forEach { m ->
                        if(m.key!="admin" || active.role.contains("Admin",true) || active.role.contains("Operator",true)) {
                            NavigationRailItem(selected==m.key,{selected=m.key},icon={Text(m.icon)},label={Text(m.title.take(9))})
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    when(selected) {
                        "home" -> HomeScreen(active)
                        "account" -> AccountScreen(active)
                        "admin" -> if(active.role.contains("Admin",true) || active.role.contains("Operator",true))
                            AdminScreen(repo) else Text("Akses khusus admin.",Modifier.padding(24.dp))
                        else -> {
                            val module=modules.find{it.key==selected}
                            val collection=collections[selected]
                            if(module!=null && collection!=null) DataModuleScreen(module,collection,repo)
                            else Text(module?.description ?: "Modul",Modifier.padding(24.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginScreen(
    loading: Boolean,
    error: String,
    onLogin: (String, String) -> Unit,
    onGoogle: () -> Unit,
    onRegister: (String, String, String, String, String) -> Unit
) {
    var login by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var showRegister by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var kelas by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(R.mipmap.ic_launcher), contentDescription = "Logo SDN PANCAWATI", modifier = Modifier.size(104.dp))
        Text("SDN PANCAWATI", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(if (showRegister) "Pendaftaran akun siswa" else "Masuk ke akun sekolah", Modifier.padding(bottom = 20.dp))
        if (showRegister) {
            OutlinedTextField(name, { name = it }, label = { Text("Nama lengkap siswa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(username, { username = it.trim().lowercase() }, label = { Text("Username (4-20 karakter)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(email, { email = it }, label = { Text("Email aktif") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(newPass, { newPass = it }, label = { Text("Buat kata sandi (min. 6 karakter)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(kelas, { kelas = it }, label = { Text("Kelas (contoh: 4A)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onRegister(name.trim(), username.trim(), email.trim(), newPass, kelas.trim()) }, enabled = !loading && name.isNotBlank() && username.matches(Regex("^[a-zA-Z0-9_]{4,20}$")) && email.contains("@") && newPass.length >= 6, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp)) else Text("Daftar sebagai Siswa")
            }
            TextButton(onClick = { showRegister = false }) { Text("Kembali ke Login") }
        } else {
            OutlinedTextField(login, { login = it }, label = { Text("Email atau username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pass, { pass = it }, label = { Text("Kata sandi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = { onLogin(login.trim(), pass) }, enabled = !loading && login.isNotBlank() && pass.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                if (loading) CircularProgressIndicator(Modifier.size(18.dp)) else Text("Masuk ke Sistem")
            }
            OutlinedButton(onClick = onGoogle, enabled = !loading && BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Text("Masuk dengan Google")
            }
            TextButton(onClick = { showRegister = true }) { Text("Daftar sebagai Siswa") }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp))
        Text("Pendaftaran siswa memerlukan verifikasi dan persetujuan sekolah sesuai kebijakan administrator.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun HomeScreen(user:pancawati.sdn.data.SchoolUser) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("SDN PANCAWATI",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        Text("Selamat datang, ${user.name.ifBlank{user.username}}",Modifier.padding(vertical=8.dp))
        Text("${user.role} • ${user.kelas}",style=MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(18.dp))
        modules.forEach { m ->
            ElevatedCard(onClick={}, modifier=Modifier.fillMaxWidth().padding(bottom=8.dp)) {
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(m.icon,style=MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.width(12.dp))
                    Column { Text(m.title,fontWeight=FontWeight.Bold);Text(m.description,style=MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}

@Composable
private fun AccountScreen(user:pancawati.sdn.data.SchoolUser) {
    Column(Modifier.padding(20.dp)) {
        Text("Akun Saya",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        listOf("Nama" to user.name,"Username" to user.username,"Email" to user.email,"Peran" to user.role,"Kelas" to user.kelas).forEach {
            ListItem(headlineContent={Text(it.first)}, supportingContent={Text(it.second.ifBlank{"—"})})
        }
    }
}

@Composable
private fun AdminScreen(repo:SchoolRepository) {
    var status by remember { mutableStateOf("Konfigurasi backend dikelola melalui Firebase Console dan GitHub Secrets.") }
    Column(Modifier.padding(20.dp)) {
        Text("Panel Admin",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        Text(status,Modifier.padding(vertical=12.dp))
        Text("Admin utama ditetapkan melalui Firebase Custom Claims. Jangan menyimpan password, service-account, atau token privat di aplikasi Android/GitHub.")
        Button(onClick={status="Firebase Auth dan Firestore aktif bila konfigurasi project sudah diisi."},Modifier.padding(top=12.dp)) { Text("Periksa konfigurasi") }
    }
}

@Composable
private fun DataModuleScreen(module:Module,collection:String,repo:SchoolRepository) {
    var rows by remember { mutableStateOf<List<Map<String,Any?>>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Memuat data…") }
    var showAdd by remember { mutableStateOf(false) }
    val scope= rememberCoroutineScope()
    fun refresh() { scope.launch { try { rows=repo.records(collection); status="${rows.size} data" } catch(e:Exception){status=e.message ?: "Gagal memuat data"} } }
    LaunchedEffect(collection) { refresh() }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(module.title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(status,style=MaterialTheme.typography.bodySmall) }
            Button(onClick={showAdd=true}) { Icon(Icons.Default.Add,null);Text("Tambah") }
        }
        LazyColumn(Modifier.fillMaxSize().padding(top=12.dp)) {
            items(rows) { row ->
                ElevatedCard(Modifier.fillMaxWidth().padding(bottom=8.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(row["title"]?.toString() ?: row["name"]?.toString() ?: row["judul"]?.toString() ?: "Data ${row["_id"]}",fontWeight=FontWeight.Bold)
                        Text(row["description"]?.toString() ?: row["isi"]?.toString() ?: row["detail"]?.toString() ?: row.toString(),style=MaterialTheme.typography.bodySmall,maxLines=4)
                        TextButton(onClick={ scope.launch { repo.delete(collection,row["_id"].toString());refresh() } }) { Text("Hapus") }
                    }
                }
            }
        }
    }
    if(showAdd) AlertDialog(
        onDismissRequest={showAdd=false},
        title={Text("Tambah ${module.title}")},
        text={Column { OutlinedTextField(title,{title=it},label={Text("Judul / Nama")});OutlinedTextField(detail,{detail=it},label={Text("Keterangan")}) }},
        confirmButton={TextButton(onClick={
            scope.launch { try { repo.save(collection,null,mapOf("title" to title,"description" to detail,"createdBy" to repo.currentUser?.uid));refresh();showAdd=false;title="";detail="" } catch(e:Exception){status=e.message ?: "Gagal menyimpan"} }
        }) { Text("Simpan") }},
        dismissButton={TextButton(onClick={showAdd=false}) { Text("Batal") }}
    )
}

@Composable
private fun ConfigurationRequiredScreen() {
    Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
        Image(painterResource(R.mipmap.ic_launcher),contentDescription="Logo SDN PANCAWATI",modifier=Modifier.size(104.dp))
        Text("Konfigurasi Firebase belum lengkap",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        Text("Isi secrets.properties berdasarkan Firebase Console, lalu build ulang aplikasi.",Modifier.padding(top=10.dp))
    }
}
