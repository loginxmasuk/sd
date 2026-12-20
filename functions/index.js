const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

initializeApp();
const db = getFirestore();
const firebaseWebApiKey = defineSecret("FIREBASE_WEB_API_KEY");
const normalize = (value) => String(value || "").trim().toLowerCase();
const validUsername = (value) => /^[a-z0-9_]{4,20}$/.test(value);

exports.usernameLogin = onCall({ secrets: [firebaseWebApiKey], maxInstances: 20 }, async (request) => {
  const username = normalize(request.data?.username);
  const password = String(request.data?.password || "");
  if (!validUsername(username) || !password) {
    throw new HttpsError("invalid-argument", "Username atau kata sandi tidak valid.");
  }
  const mapping = await db.collection("userDirectory").doc(username).get();
  if (!mapping.exists) throw new HttpsError("unauthenticated", "Username atau kata sandi salah.");
  const { email, uid } = mapping.data();
  if (!email || !uid) throw new HttpsError("internal", "Data username tidak lengkap.");

  // Verify the password with Firebase Authentication without disclosing the email address.
  const response = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${firebaseWebApiKey.value()}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password, returnSecureToken: true }),
  });
  const authResult = await response.json();
  if (!response.ok || authResult.localId !== uid) {
    throw new HttpsError("unauthenticated", "Username atau kata sandi salah.");
  }
  const customToken = await getAuth().createCustomToken(uid);
  return { customToken };
});

exports.claimUsername = onCall({ maxInstances: 20 }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Silakan masuk terlebih dahulu.");
  const username = normalize(request.data?.username);
  if (!validUsername(username)) {
    throw new HttpsError("invalid-argument", "Username harus 4-20 karakter dan hanya berisi huruf kecil, angka, atau garis bawah.");
  }
  const user = await getAuth().getUser(request.auth.uid);
  if (!user.email) throw new HttpsError("failed-precondition", "Akun harus memiliki email terverifikasi atau email aktif.");
  const ref = db.collection("userDirectory").doc(username);
  await db.runTransaction(async (tx) => {
    const existing = await tx.get(ref);
    if (existing.exists) throw new HttpsError("already-exists", "Username sudah digunakan. Silakan pilih username lain.");
    tx.create(ref, {
      uid: user.uid,
      email: user.email,
      createdAt: FieldValue.serverTimestamp(),
    });
  });
  return { success: true, username };
});
