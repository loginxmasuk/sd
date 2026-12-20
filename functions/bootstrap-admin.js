/**
 * Jalankan dari komputer admin setelah mengatur GOOGLE_APPLICATION_CREDENTIALS.
 * Password/email dibaca dari environment, tidak pernah disimpan dalam source.
 */
const admin = require("firebase-admin");
admin.initializeApp({ credential: admin.credential.applicationDefault() });

async function main() {
  const email = process.env.PRIMARY_ADMIN_EMAIL;
  const password = process.env.PRIMARY_ADMIN_PASSWORD;
  const username = process.env.PRIMARY_ADMIN_USERNAME || "admin";
  if (!email || !password) throw new Error("PRIMARY_ADMIN_EMAIL dan PRIMARY_ADMIN_PASSWORD wajib diatur.");
  let user;
  try { user = await admin.auth().getUserByEmail(email); }
  catch (_) { user = await admin.auth().createUser({ email, password, displayName: "Admin Utama", emailVerified: true }); }
  await admin.auth().updateUser(user.uid, { password, emailVerified: true });
  await admin.auth().setCustomUserClaims(user.uid, { admin: true, role: "Admin Utama" });
  await admin.firestore().collection("users").doc(user.uid).set({
    uid: user.uid, email, username, name: "Admin Utama", role: "Admin Utama",
    kelas: "", active: true, createdAt: Date.now()
  }, { merge: true });
  await admin.firestore().collection("userDirectory").doc(username.toLowerCase()).set({ email, uid: user.uid });
  console.log("Admin utama berhasil disiapkan:", email);
}
main().then(()=>process.exit(0)).catch(e=>{console.error(e);process.exit(1);});
