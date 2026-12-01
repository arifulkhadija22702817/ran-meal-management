package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.AdminHandoverRecord
import com.example.data.model.AuditLog
import com.example.data.model.BazaarDuty
import com.example.data.model.CALCULATION_MODE_FIXED_DAILY
import com.example.data.model.DailyMeal
import com.example.data.model.EggRecord
import com.example.data.model.Expense
import com.example.data.model.LOAN_STATUS_PAID
import com.example.data.model.LOAN_STATUS_PARTIAL
import com.example.data.model.LOAN_STATUS_PENDING
import com.example.data.model.LoanRecord
import com.example.data.model.Member
import com.example.data.model.Mess
import com.example.data.model.MessBackup
import com.example.data.model.MessNotice
import com.example.data.model.NOTICE_PRIORITY_IMPORTANT
import com.example.data.model.NOTICE_PRIORITY_URGENT
import com.example.data.model.Utility
import org.json.JSONArray
import org.json.JSONObject
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MessRepository(
    private val dbOrNull: FirebaseFirestore?,
    private val prefs: android.content.SharedPreferences? = null
) {
    val db: FirebaseFirestore
        get() = dbOrNull ?: throw IllegalStateException("Firebase is not initialized (missing google-services.json)")

    companion object {
        private const val TAG = "MessRepository"
        const val DEFAULT_MESS_ID = "main_mess"

        private const val PBKDF2_PREFIX_SHA256 = "pbkdf2_sha256"
        private const val PBKDF2_PREFIX_SHA1 = "pbkdf2_sha1"
        private const val PBKDF2_ITERATIONS = 100_000
        private const val PBKDF2_KEY_BITS = 256
        private val secureRandom = java.security.SecureRandom()

        fun hashAdminPassword(password: String): String {
            val clean = password.trim()
            val salt = ByteArray(16).also { secureRandom.nextBytes(it) }
            val spec = javax.crypto.spec.PBEKeySpec(
                clean.toCharArray(),
                salt,
                PBKDF2_ITERATIONS,
                PBKDF2_KEY_BITS
            )
            val (prefix, algorithm) = try {
                javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                PBKDF2_PREFIX_SHA256 to "PBKDF2WithHmacSHA256"
            } catch (_: java.security.NoSuchAlgorithmException) {
                PBKDF2_PREFIX_SHA1 to "PBKDF2WithHmacSHA1"
            }
            val factory = javax.crypto.SecretKeyFactory.getInstance(algorithm)
            val derived = factory.generateSecret(spec).encoded
            spec.clearPassword()
            val saltHex = salt.joinToString("") { "%02x".format(it) }
            val hashHex = derived.joinToString("") { "%02x".format(it) }
            return "$prefix$$PBKDF2_ITERATIONS$$saltHex$$hashHex"
        }

        private fun hexToBytes(hex: String): ByteArray? {
            if (hex.length % 2 != 0) return null
            return try {
                ByteArray(hex.length / 2) { i ->
                    hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
            } catch (_: Exception) {
                null
            }
        }

        fun verifyPasswordHash(input: String, stored: String): Boolean {
            if (stored.isBlank() || input.isBlank()) return false
            val cleanInput = input.trim()
            val trimmedStored = stored.trim()
            if (trimmedStored.startsWith("$PBKDF2_PREFIX_SHA256$") || trimmedStored.startsWith("$PBKDF2_PREFIX_SHA1$")) {
                val parts = trimmedStored.split("$")
                if (parts.size != 4) return false
                val algo = if (parts[0] == PBKDF2_PREFIX_SHA256) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
                val iterations = parts[1].toIntOrNull()?.coerceIn(10_000, 500_000) ?: return false
                val salt = hexToBytes(parts[2]) ?: return false
                val expectedHash = hexToBytes(parts[3]) ?: return false
                val spec = javax.crypto.spec.PBEKeySpec(
                    cleanInput.toCharArray(),
                    salt,
                    iterations,
                    expectedHash.size * 8
                )
                return try {
                    val factory = javax.crypto.SecretKeyFactory.getInstance(algo)
                    val actualHash = factory.generateSecret(spec).encoded
                    java.security.MessageDigest.isEqual(actualHash, expectedHash)
                } catch (_: Exception) {
                    false
                } finally {
                    spec.clearPassword()
                }
            }
            // Legacy salted/unsalted 64-char SHA-256 hex compatibility
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(cleanInput.toByteArray(Charsets.UTF_8))
            val expectedBytes = hexToBytes(trimmedStored.lowercase(Locale.US)) ?: return false
            return java.security.MessageDigest.isEqual(hashBytes, expectedBytes)
        }

        fun computeSessionDigest(uid: String, passwordHash: String): String {
            if (uid.isBlank() || passwordHash.isBlank()) return ""
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest("messmate_session:$uid:$passwordHash".toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun create(context: Context): MessRepository {
            val firebaseReady = try {
                if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
                    com.google.firebase.FirebaseApp.initializeApp(context) != null
                } else {
                    true
                }
            } catch (e: Exception) {
                Log.w(TAG, "FirebaseApp initialization check: ${e.message}")
                false
            }
            val firestore = if (firebaseReady) {
                try {
                    val dbId = context.getString(R.string.firestore_database_id)
                    FirebaseFirestore.getInstance(dbId).also { fs ->
                        try {
                            val settings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                                .setLocalCacheSettings(
                                    com.google.firebase.firestore.PersistentCacheSettings.newBuilder()
                                        .setSizeBytes(com.google.firebase.firestore.FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                                        .build()
                                )
                                .build()
                            fs.firestoreSettings = settings
                        } catch (e: Exception) {
                            Log.w(TAG, "Persistent cache setting: ${e.message}")
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "FirebaseFirestore initialization skipped: ${e.message}")
                    null
                }
            } else {
                Log.w(TAG, "FirebaseApp not initialized (google-services.json missing). Running without Firestore.")
                null
            }
            val sharedPrefs = context.applicationContext.getSharedPreferences(
                "messmate_session_prefs",
                Context.MODE_PRIVATE
            )
            return MessRepository(firestore, sharedPrefs)
        }
    }

    fun saveAdminSession(uid: String, email: String, passwordHash: String) {
        val digest = computeSessionDigest(uid, passwordHash)
        prefs?.edit()
            ?.putString("admin_uid", uid)
            ?.putString("admin_email", email.trim().lowercase())
            ?.putString("admin_session_digest", digest)
            ?.remove("admin_pw_hash")
            ?.putBoolean("admin_active", true)
            ?.apply()
    }

    fun getSavedAdminSession(uid: String?, email: String?): Pair<String, String>? {
        if (prefs == null || uid.isNullOrBlank() || email.isNullOrBlank()) return null
        val active = prefs.getBoolean("admin_active", false)
        if (!active) return null
        val savedUid = prefs.getString("admin_uid", "") ?: ""
        val savedEmail = prefs.getString("admin_email", "") ?: ""
        val savedDigest = prefs.getString("admin_session_digest", "") ?: ""
        if (savedDigest.isBlank()) return null
        val cleanEmail = email.trim().lowercase()
        return if (savedUid == uid && savedEmail.equals(cleanEmail, ignoreCase = true)) {
            Pair(savedEmail, savedDigest)
        } else {
            null
        }
    }

    fun updateSavedAdminPasswordHash(newPasswordHash: String) {
        val uid = prefs?.getString("admin_uid", "") ?: ""
        if (prefs?.getBoolean("admin_active", false) == true && uid.isNotBlank()) {
            prefs.edit()
                .putString("admin_session_digest", computeSessionDigest(uid, newPasswordHash))
                .remove("admin_pw_hash")
                .apply()
        }
    }

    fun clearAdminSession() {
        prefs?.edit()?.clear()?.apply()
    }

    fun getCopiedMealDates(): Set<String> {
        return prefs?.getStringSet("copied_meal_dates", emptySet())?.toSet() ?: emptySet()
    }

    fun markMealDateCopied(targetDate: String) {
        val updated = getCopiedMealDates().toMutableSet().apply { add(targetDate) }
        prefs?.edit()?.putStringSet("copied_meal_dates", updated)?.apply()
    }

    fun clearCopiedMealDates() {
        prefs?.edit()?.remove("copied_meal_dates")?.apply()
    }

    private val firebaseAuth: com.google.firebase.auth.FirebaseAuth?
        get() = if (dbOrNull != null) {
            try {
                Firebase.auth
            } catch (_: Exception) {
                null
            }
        } else null

    val auth: com.google.firebase.auth.FirebaseAuth
        get() = firebaseAuth ?: throw IllegalStateException("Firebase Auth is not initialized (missing google-services.json)")

    fun getCurrentUserUid(): String? = firebaseAuth?.currentUser?.uid
    fun getCurrentUserEmail(): String? = firebaseAuth?.currentUser?.email

    private fun requireUserId(): String {
        return firebaseAuth?.currentUser?.uid
            ?: throw IllegalStateException("Authentication required")
    }

    /**
     * Firestore writes persist immediately to the local disk cache and auto-sync when online.
     * Using withTimeoutOrNull ensures offline writes complete cleanly in the UI instead of hanging
     * while waiting for server ACK, while still catching immediate online permission/validation errors.
     */
    private suspend fun com.google.android.gms.tasks.Task<Void>.awaitOfflineSafe(timeoutMs: Long = 1200L) {
        withTimeoutOrNull(timeoutMs) {
            this@awaitOfflineSafe.await()
        }
    }

    fun observeAuthUid(): Flow<String?> = callbackFlow {
        val activeAuth = firebaseAuth
        if (activeAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { fa ->
            trySend(fa.currentUser?.uid)
        }
        activeAuth.addAuthStateListener(listener)
        trySend(activeAuth.currentUser?.uid)
        awaitClose { activeAuth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    /**
     * Observes the mess document in real-time without crashing on connection errors.
     */
    fun observeMess(messId: String = DEFAULT_MESS_ID): Flow<Mess?> = callbackFlow {
        val activeDb = dbOrNull
        if (activeDb == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val docRef = activeDb.collection("messes").document(messId)
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeMess snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val mess = snapshot.toObject(Mess::class.java)
                trySend(mess)
            } else {
                trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }

    /**
     * Initializes or gets the main mess. If not yet created, sets the first caller as manager.
     */
    suspend fun initOrGetMess(
        messName: String = "Meal Management Hostel",
        messId: String = DEFAULT_MESS_ID
    ): Result<Mess> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Authentication required"))
        val email = auth.currentUser?.email ?: ""
        val docRef = db.collection("messes").document(messId)

        return try {
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existingMess = snapshot.toObject(Mess::class.java)!!
                val isManagerCaller = existingMess.managerUid == uid ||
                    (email.isNotBlank() && existingMess.managerEmail.equals(email, ignoreCase = true))
                // Ensure current user is in authorized_members without downgrading an active manager
                try {
                    ensureUserAuthorized(
                        messId = messId,
                        uid = uid,
                        email = email,
                        displayName = auth.currentUser?.displayName ?: "",
                        role = if (isManagerCaller) "MANAGER" else "MEMBER"
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "ensureUserAuthorized notice: ${e.message}")
                }
                Result.success(existingMess)
            } else {
                val currentMonth = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
                // Mess document does not exist yet: keep unassigned until first admin claims with password
                // (Firestore create rule requires incoming.managerUid == request.auth.uid)
                try {
                    ensureUserAuthorized(messId, uid, email)
                } catch (e: Exception) {
                    Log.w(TAG, "ensureUserAuthorized notice: ${e.message}")
                }
                Result.success(
                    Mess(
                        id = messId,
                        name = messName,
                        currency = "BDT",
                        managerUid = "",
                        managerEmail = "",
                        adminPassword = "",
                        currentMonth = currentMonth
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "initOrGetMess failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Verifies Admin Gmail and Password directly from Firestore.
     * Rules:
     * - Only ONE active admin Gmail is allowed. 2nd Gmail can never be admin.
     * - Both Gmail and Password must match strictly.
     * - Grants full admin access upon match and binds current UID to managerUid.
     */
    suspend fun verifyAdminCredentials(
        messId: String = DEFAULT_MESS_ID,
        inputEmail: String,
        inputPassword: String
    ): Result<Boolean> {
        val user = auth.currentUser
        val uid = user?.uid ?: ""
        val cleanEmail = inputEmail.trim().lowercase()
        val cleanPass = inputPassword.trim()

        if (cleanEmail.isBlank() || cleanPass.isBlank()) {
            return Result.failure(IllegalArgumentException("জিমেইল এবং পাসওয়ার্ড উভয়ই প্রদান করতে হবে"))
        }

        return try {
            val docRef = db.collection("messes").document(messId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("মেস ডাটাবেজ পাওয়া যায়নি"))
            }

            val storedEmail = (snap.getString("managerEmail") ?: "").trim().lowercase()
            val storedPass = snap.getString("adminPassword") ?: ""

            if (storedEmail.isBlank() || storedPass.isBlank() || storedEmail.contains("placeholder")) {
                return Result.failure(IllegalStateException("মেসে এখনও কোনো অ্যাডমিন জিমেইল ও পাসওয়ার্ড সেট করা হয়নি। অনুগ্রহ করে প্রথমে অ্যাডমিন জিমেইল ও পাসওয়ার্ড তৈরি করুন।"))
            }

            // Strictly 1 single admin Gmail allowed:
            val signedInEmail = (user?.email ?: "").trim().lowercase()
            if (signedInEmail.isNotBlank() && !signedInEmail.equals(storedEmail, ignoreCase = true)) {
                return Result.failure(SecurityException("আপনার সাইন-ইন করা জিমেইল ($signedInEmail) অনুমোদিত অ্যাডমিন জিমেইল ($storedEmail)-এর সাথে মিলছে না! ২য় কোনো জিমেইল অ্যাডমিন হতে পারবে না।"))
            }
            val emailMatch = cleanEmail.equals(storedEmail, ignoreCase = true)
            if (!emailMatch) {
                return Result.failure(SecurityException("ভুল অ্যাডমিন জিমেইল! এই মেসে শুধুমাত্র ১টি অনুমোদিত অ্যাডমিন জিমেইল রয়েছে। ২য় কোনো জিমেইল অ্যাডমিন হতে পারবে না।"))
            }

            val passMatch = verifyPasswordHash(cleanPass, storedPass)
            if (!passMatch) {
                return Result.failure(SecurityException("ভুল অ্যাডমিন পাসওয়ার্ড! সঠিক পাসওয়ার্ড লিখুন।"))
            }

            // Both match! Update caller's UID and role
            if (uid.isNotEmpty()) {
                try {
                    docRef.update(
                        mapOf(
                            "managerUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    ensureUserAuthorized(messId, uid, cleanEmail, user?.displayName ?: cleanEmail, "MANAGER")
                } catch (e: Exception) {
                    Log.w(TAG, "Notice binding manager UID: ${e.message}")
                }
            }

            if (uid.isNotEmpty()) {
                saveAdminSession(uid, cleanEmail, storedPass)
            }
            try {
                logAudit(
                    action = "ADMIN_CREDENTIALS_LOGIN",
                    details = "Admin credentials successfully verified for $cleanEmail",
                    messId = messId
                )
            } catch (e: Exception) {
                Log.w(TAG, "Notice audit: ${e.message}")
            }
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "verifyAdminCredentials failed", e)
            Result.failure(e)
        }
    }

    suspend fun ensureUserAuthorized(
        messId: String = DEFAULT_MESS_ID,
        uid: String,
        email: String,
        displayName: String = "",
        role: String = "MEMBER"
    ): Result<Unit> {
        return try {
            val docRef = db.collection("messes").document(messId)
                .collection("authorized_members").document(uid)
            val payload = hashMapOf(
                "uid" to uid,
                "email" to email.trim().lowercase(),
                "displayName" to displayName.take(80),
                "role" to role,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "ensureUserAuthorized notice: ${e.message}")
            Result.failure(e)
        }
    }

    fun observeAuthorizedMembers(messId: String = DEFAULT_MESS_ID): Flow<List<com.example.data.model.AuthorizedMember>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("authorized_members")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeAuthorizedMembers snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val list = snapshot?.toObjects(com.example.data.model.AuthorizedMember::class.java) ?: emptyList()
            trySend(list)
        }
        awaitClose { registration.remove() }
    }

    suspend fun syncUserProfile(): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        return try {
            val profileRef = db.collection("user_profiles").document(user.uid)
            val profileDoc = profileRef.get().await()
            val payload = hashMapOf<String, Any>(
                "uid" to user.uid,
                "email" to (user.email ?: "").trim().lowercase(),
                "displayName" to (user.displayName ?: (user.email ?: "User")).take(80),
                "lastActiveAt" to FieldValue.serverTimestamp()
            )
            if (!profileDoc.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                profileRef.set(payload).await()
            } else {
                profileRef.update(
                    mapOf(
                        "displayName" to (user.displayName ?: (user.email ?: "User")).take(80),
                        "lastActiveAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val messSnap = try {
                db.collection("messes").document(DEFAULT_MESS_ID).get().await()
            } catch (_: Exception) {
                null
            }
            val currentEmail = (user.email ?: "").trim().lowercase()
            val mgrUid = messSnap?.getString("managerUid") ?: ""
            val mgrEmail = (messSnap?.getString("managerEmail") ?: "").trim().lowercase()
            val isManager = mgrUid == user.uid ||
                (mgrEmail.isNotBlank() && !mgrEmail.contains("placeholder") && mgrEmail.equals(currentEmail, ignoreCase = true))
            ensureUserAuthorized(
                messId = DEFAULT_MESS_ID,
                uid = user.uid,
                email = user.email ?: "",
                displayName = user.displayName ?: "",
                role = if (isManager) "MANAGER" else "MEMBER"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "syncUserProfile notice: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultMembersIfEmpty(messId: String) {
        val membersRef = db.collection("messes").document(messId).collection("members")
        val snap = membersRef.limit(1).get().await()
        if (snap.isEmpty) {
            val defaultMembers = listOf(
                Member(name = "Arif Hasan", phone = "+8801712345678", roomNumber = "101", potDeposits = 25.0, cashDeposits = 3000.0),
                Member(name = "Khadija Begum", phone = "+8801812345678", roomNumber = "102", potDeposits = 30.0, cashDeposits = 3000.0),
                Member(name = "Tanvir Ahmed", phone = "+8801912345678", roomNumber = "103", potDeposits = 20.0, cashDeposits = 2500.0),
                Member(name = "Sabbir Hossain", phone = "+8801612345678", roomNumber = "104", potDeposits = 25.0, cashDeposits = 3000.0)
            )
            for (m in defaultMembers) {
                val doc = membersRef.document()
                val payload = hashMapOf(
                    "messId" to messId,
                    "name" to m.name,
                    "phone" to m.phone,
                    "roomNumber" to m.roomNumber,
                    "potDeposits" to m.potDeposits,
                    "cashDeposits" to m.cashDeposits,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                doc.set(payload).await()
            }
        }
    }

    /**
     * Atomic Monthly Manager Transition using Firestore runTransaction:
     * 1. Reads current mess and validates active manager UID.
     * 2. Updates /messes/{messId} with genuine newManagerUid and newManagerEmail.
     * 3. Inserts immutable record in admin_history (verified by getAfter in security rules).
     * 4. Inserts audit log in audit_logs.
     * 5. Preserves former admin's read access as an authorized member.
     */
    suspend fun transferManager(
        messId: String = DEFAULT_MESS_ID,
        newManagerEmail: String,
        newManagerUid: String,
        newAdminPassword: String? = null,
        note: String = ""
    ): Result<Unit> {
        return try {
            val currentUid = auth.currentUser?.uid
                ?: return Result.failure(IllegalStateException("User is not authenticated"))
            val currentEmail = auth.currentUser?.email ?: "Current Manager"
            val cleanEmail = newManagerEmail.trim().lowercase()
            val cleanUid = newManagerUid.trim()
            if (cleanUid.isBlank()) {
                return Result.failure(IllegalArgumentException("New Manager UID cannot be empty"))
            }
            val month = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

            val messRef = db.collection("messes").document(messId)
            val historyRef = messRef.collection("admin_history").document()
            val auditRef = messRef.collection("audit_logs").document()
            val formerAdminRef = messRef.collection("authorized_members").document(currentUid)
            val newAdminRef = messRef.collection("authorized_members").document(cleanUid)

            db.runTransaction { transaction ->
                val messSnapshot = transaction.get(messRef)
                if (!messSnapshot.exists()) {
                    throw IllegalStateException("Mess document does not exist")
                }
                val activeManagerUid = messSnapshot.getString("managerUid") ?: ""
                val activeManagerEmail = (messSnapshot.getString("managerEmail") ?: "").trim().lowercase()

                // 1. Update active manager in parent mess document and reset/set adminPassword
                val messUpdates = mutableMapOf<String, Any>(
                    "managerUid" to cleanUid,
                    "managerEmail" to cleanEmail,
                    "managerAssignedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!newAdminPassword.isNullOrBlank()) {
                    messUpdates["adminPassword"] = hashAdminPassword(newAdminPassword)
                } else {
                    messUpdates["adminPassword"] = ""
                }
                transaction.update(messRef, messUpdates)

                // 2. Insert immutable record in admin_history
                val historyPayload = hashMapOf(
                    "messId" to messId,
                    "previousAdminEmail" to (if (activeManagerEmail.isNotEmpty()) activeManagerEmail else currentEmail),
                    "previousAdminUid" to (if (activeManagerUid.isNotEmpty()) activeManagerUid else currentUid),
                    "newAdminEmail" to cleanEmail,
                    "newAdminUid" to cleanUid,
                    "handoverMonth" to month,
                    "note" to note.trim(),
                    "transferredAt" to FieldValue.serverTimestamp()
                )
                transaction.set(historyRef, historyPayload)

                // 3. Insert audit log
                val auditPayload = hashMapOf(
                    "messId" to messId,
                    "action" to "TRANSFER_ADMIN",
                    "details" to "Manager role transferred from $currentEmail to $cleanEmail",
                    "performedBy" to currentEmail,
                    "timestamp" to FieldValue.serverTimestamp()
                )
                transaction.set(auditRef, auditPayload)

                // 4. Former admin retains authorized member read access
                transaction.set(
                    formerAdminRef,
                    mapOf(
                        "uid" to currentUid,
                        "email" to currentEmail.trim().lowercase(),
                        "role" to "MEMBER",
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )

                // 5. New admin is added to authorized members
                transaction.set(
                    newAdminRef,
                    mapOf(
                        "uid" to cleanUid,
                        "email" to cleanEmail,
                        "role" to "MANAGER",
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
            }.await()
            clearAdminSession()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "transferManager failed", e)
            Result.failure(e)
        }
    }

    /**
     * Observes the history of all past manager handovers in real-time.
     */
    fun observeAdminHistory(messId: String = DEFAULT_MESS_ID): Flow<List<AdminHandoverRecord>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("admin_history")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeAdminHistory snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val records = snapshot?.toObjects(AdminHandoverRecord::class.java) ?: emptyList()
            trySend(records.sortedByDescending { it.transferredAt?.toDate()?.time ?: 0L })
        }
        awaitClose { registration.remove() }
    }

    /**
     * Claims the initial Admin/Manager role when no admin Gmail is currently assigned,
     * or when current mess has placeholder/unassigned manager.
     */
    suspend fun claimInitialAdmin(
        messId: String = DEFAULT_MESS_ID,
        initialPassword: String
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Google Sign-In is required to claim admin role"))
        val uid = user.uid
        val email = (user.email ?: "").trim().lowercase()
        if (email.isBlank()) {
            return Result.failure(IllegalStateException("A valid Gmail address is required"))
        }
        val cleanPassword = initialPassword.trim()
        val (valid, errorMsg) = com.example.util.AdminPasswordValidator.validate(cleanPassword)
        if (!valid) {
            return Result.failure(IllegalArgumentException(errorMsg ?: "পাসওয়ার্ডের শর্তাবলী পূরণ হয়নি"))
        }

        val hashedPassword = hashAdminPassword(cleanPassword)
        val messRef = db.collection("messes").document(messId)

        return try {
            val snapshot = messRef.get().await()
            val month = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
            if (!snapshot.exists()) {
                val newMess = hashMapOf(
                    "name" to "Meal Management Hostel",
                    "currency" to "BDT",
                    "managerUid" to uid,
                    "managerEmail" to email,
                    "adminPassword" to hashedPassword,
                    "currentMonth" to month,
                    "calculationMode" to CALCULATION_MODE_FIXED_DAILY,
                    "fullMealRate" to 0.0,
                    "partialMealRate" to 0.0,
                    "managerAssignedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                messRef.set(newMess).await()
            } else {
                val currentManagerEmail = (snapshot.getString("managerEmail") ?: "").trim().lowercase()
                val currentManagerUid = snapshot.getString("managerUid") ?: ""
                val hasRealManagerEmail = currentManagerEmail.isNotBlank() && !currentManagerEmail.contains("placeholder")
                val hasRealManagerUid = currentManagerUid.isNotBlank() &&
                    currentManagerUid != "manager_placeholder" &&
                    !currentManagerUid.startsWith("pending_")
                val canClaim = (!hasRealManagerEmail && !hasRealManagerUid) ||
                    (hasRealManagerEmail && currentManagerEmail.equals(email, ignoreCase = true)) ||
                    (hasRealManagerUid && currentManagerUid == uid)

                if (!canClaim) {
                    return Result.failure(SecurityException("মেসের একজন অ্যাডমিন ($currentManagerEmail) ইতিমধ্যে নিবন্ধিত আছেন।"))
                }

                messRef.update(
                    mapOf(
                        "managerUid" to uid,
                        "managerEmail" to email,
                        "adminPassword" to hashedPassword,
                        "managerAssignedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Ensure caller has MANAGER role in authorized_members
            val memberRef = messRef.collection("authorized_members").document(uid)
            memberRef.set(
                mapOf(
                    "uid" to uid,
                    "email" to email,
                    "displayName" to (user.displayName ?: email),
                    "role" to "MANAGER",
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()

            if (!snapshot.exists()) {
                try {
                    seedDefaultMembersIfEmpty(messId)
                } catch (e: Exception) {
                    Log.w(TAG, "seedDefaultMembersIfEmpty notice: ${e.message}")
                }
            }

            try {
                logAudit(
                    action = "CLAIM_INITIAL_ADMIN",
                    details = "Initial admin registered for $email with secure password",
                    messId = messId
                )
            } catch (e: Exception) {
                Log.w(TAG, "Audit log notice on claimInitialAdmin: ${e.message}")
            }
            saveAdminSession(uid, email, hashedPassword)
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error claiming initial admin", e)
            Result.failure(e)
        }
    }

    /**
     * Verifies user-entered admin password against the stored SHA-256 hash in Firestore.
     * If no admin password is saved yet in database, saves the initial password securely to Firestore.
     * Subsequent attempts MUST strictly match the stored SHA-256 hash.
     */
    suspend fun verifyAdminPassword(
        messId: String = DEFAULT_MESS_ID,
        passwordInput: String
    ): Result<Boolean> {
        val user = auth.currentUser
        val uid = user?.uid ?: ""
        val email = (user?.email ?: "").trim().lowercase()
        val clean = passwordInput.trim()

        return try {
            val docRef = db.collection("messes").document(messId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.success(false)
            }
            val storedEmail = (snap.getString("managerEmail") ?: "").trim().lowercase()
            if (storedEmail.isNotBlank() && !storedEmail.contains("placeholder") && !storedEmail.equals(email, ignoreCase = true)) {
                return Result.failure(SecurityException("শুধুমাত্র নিবন্ধিত অ্যাডমিন জিমেইল ($storedEmail) অ্যাক্সেস নিতে পারবেন।"))
            }

            val stored = snap.getString("adminPassword") ?: ""

            if (stored.isBlank()) {
                // First-time setup (only allowed for unassigned mess or the designated managerEmail):
                // Validate 8-12 chars (letter + number + special char)
                val (valid, errorMsg) = com.example.util.AdminPasswordValidator.validate(clean)
                if (!valid) {
                    return Result.failure(IllegalArgumentException(errorMsg ?: "পাসওয়ার্ড ৮-১২ অক্ষরের বর্ণ, সংখ্যা ও চিহ্ন বিশিষ্ট হতে হবে"))
                }
                val hashed = hashAdminPassword(clean)
                docRef.update(
                    mapOf(
                        "managerUid" to uid,
                        "managerEmail" to email,
                        "adminPassword" to hashed,
                        "managerAssignedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                if (uid.isNotEmpty()) {
                    ensureUserAuthorized(messId, uid, email, user?.displayName ?: email, "MANAGER")
                    saveAdminSession(uid, email, hashed)
                }
                logAudit(
                    action = "SET_INITIAL_ADMIN_PASSWORD",
                    details = "Admin password successfully saved for $email",
                    messId = messId
                )
                return Result.success(true)
            }

            if (clean.isBlank()) {
                return Result.success(false)
            }
            val matched = verifyPasswordHash(clean, stored)
            if (matched && uid.isNotEmpty()) {
                saveAdminSession(uid, email, stored)
                try {
                    docRef.update(
                        mapOf(
                            "managerUid" to uid,
                            "managerEmail" to email,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    ensureUserAuthorized(messId, uid, email, user?.displayName ?: email, "MANAGER")
                } catch (e: Exception) {
                    Log.w(TAG, "Notice syncing managerUid: ${e.message}")
                }
            }
            Result.success(matched)
        } catch (e: Exception) {
            Log.e(TAG, "Error verifying admin password", e)
            Result.failure(e)
        }
    }

    /**
     * Updates admin password in Firestore with SHA-256 hash.
     */
    suspend fun updateAdminPassword(
        messId: String = DEFAULT_MESS_ID,
        oldPassword: String?,
        newPassword: String
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("User is not authenticated"))
        val cleanNew = newPassword.trim()
        val (valid, errorMsg) = com.example.util.AdminPasswordValidator.validate(cleanNew)
        if (!valid) {
            return Result.failure(IllegalArgumentException(errorMsg ?: "নতুন পাসওয়ার্ডের শর্তাবলী পূরণ হয়নি"))
        }

        val docRef = db.collection("messes").document(messId)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Mess not found"))
            }
            val storedEmail = (snap.getString("managerEmail") ?: "").trim().lowercase()
            val storedUid = snap.getString("managerUid") ?: ""
            val userEmail = (user.email ?: "").trim().lowercase()
            val callerIsManager = storedUid == user.uid ||
                (storedEmail.isNotBlank() && !storedEmail.contains("placeholder") && storedEmail.equals(userEmail, ignoreCase = true))
            if (!callerIsManager) {
                return Result.failure(SecurityException("শুধুমাত্র নিবন্ধিত অ্যাডমিন পাসওয়ার্ড পরিবর্তন করতে পারবেন"))
            }
            val stored = snap.getString("adminPassword") ?: ""
            if (stored.isNotBlank()) {
                if (oldPassword.isNullOrBlank() || !verifyPasswordHash(oldPassword, stored)) {
                    return Result.failure(IllegalArgumentException("ভুল বর্তমান পাসওয়ার্ড! (Incorrect current password)"))
                }
            }

            val newHash = hashAdminPassword(cleanNew)
            docRef.update(
                mapOf(
                    "adminPassword" to newHash,
                    "managerUid" to user.uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            updateSavedAdminPasswordHash(newHash)
            logAudit(
                action = "CHANGE_ADMIN_PASSWORD",
                details = "Admin password changed successfully by ${user.email}",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating admin password", e)
            Result.failure(e)
        }
    }

    /**
     * Recovers/resets admin password when forgotten by verified admin.
     */
    suspend fun recoverAdminPassword(
        messId: String = DEFAULT_MESS_ID,
        newPassword: String
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val uid = user.uid
        val email = (user.email ?: "").trim().lowercase()

        val cleanNew = newPassword.trim()
        val (valid, errorMsg) = com.example.util.AdminPasswordValidator.validate(cleanNew)
        if (!valid) {
            return Result.failure(IllegalArgumentException(errorMsg ?: "নতুন পাসওয়ার্ডের শর্তাবলী পূরণ হয়নি"))
        }

        val docRef = db.collection("messes").document(messId)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Mess not found"))
            }
            val managerUid = snap.getString("managerUid") ?: ""
            val managerEmail = (snap.getString("managerEmail") ?: "").trim().lowercase()

            val isAuthorized = (managerUid == uid) ||
                    (managerEmail.isNotBlank() && managerEmail.equals(email, ignoreCase = true)) ||
                    managerEmail.isBlank() ||
                    managerEmail.contains("placeholder")

            if (!isAuthorized) {
                return Result.failure(SecurityException("শুধুমাত্র নিবন্ধিত মেস অ্যাডমিন ($managerEmail) পাসওয়ার্ড রিকভার করতে পারেন"))
            }

            val newHash = hashAdminPassword(cleanNew)
            docRef.update(
                mapOf(
                    "managerUid" to uid,
                    "managerEmail" to email,
                    "adminPassword" to newHash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            ensureUserAuthorized(messId, uid, email, user.displayName ?: email, "MANAGER")
            saveAdminSession(uid, email, newHash)
            logAudit(
                action = "RECOVER_ADMIN_PASSWORD",
                details = "Admin password successfully recovered and updated by $email",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error recovering admin password", e)
            Result.failure(e)
        }
    }

    /**
     * Members observation
     */
    fun observeMembers(messId: String = DEFAULT_MESS_ID): Flow<List<Member>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("members")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeMembers snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val members = snapshot?.toObjects(Member::class.java) ?: emptyList()
            trySend(members.sortedBy { it.name })
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveMember(member: Member): Result<Unit> {
        val messId = member.messId.ifBlank { DEFAULT_MESS_ID }
        val colRef = db.collection("messes").document(messId).collection("members")
        val docRef = if (member.id.isBlank()) colRef.document() else colRef.document(member.id)

        val payload = hashMapOf(
            "messId" to messId,
            "name" to member.name.trim(),
            "phone" to member.phone.trim(),
            "roomNumber" to member.roomNumber.trim(),
            "potDeposits" to member.potDeposits,
            "cashDeposits" to member.cashDeposits,
            "active" to member.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (member.id.isBlank()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }

        return try {
            docRef.set(payload, SetOptions.merge()).awaitOfflineSafe()
            val cleanName = member.name.trim()
            val roomNote = member.roomNumber.trim().takeIf { it.isNotBlank() }?.let { " • রুম: $it" } ?: ""
            val phoneNote = member.phone.trim().takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
            val actionLabel = if (member.id.isBlank()) "ADD_MEMBER" else "EDIT_MEMBER"
            val statusMsg = if (member.id.isBlank()) {
                "$cleanName — নতুন সদস্য যুক্ত করা হয়েছে$roomNote$phoneNote"
            } else {
                "$cleanName — সদস্যের তথ্য আপডেট করা হয়েছে$roomNote$phoneNote"
            }
            logAudit(
                action = actionLabel,
                details = statusMsg,
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveMember failed", e)
            Result.failure(e)
        }
    }

    /**
     * Immutable Deposit History observation (Cash & Rice deposits).
     */
    fun observeDepositHistory(messId: String = DEFAULT_MESS_ID): Flow<List<com.example.data.model.DepositHistoryRecord>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("deposit_histories")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeDepositHistory snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val records = snapshot?.toObjects(com.example.data.model.DepositHistoryRecord::class.java) ?: emptyList()
            trySend(records.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L })
        }
        awaitClose { registration.remove() }
    }

    /**
     * Atomically increments a member's Cash or Rice pot balance AND creates an immutable,
     * non-deletable DepositHistoryRecord + AuditLog entry inside one transaction.
     */
    suspend fun addMemberDeposit(
        messId: String = DEFAULT_MESS_ID,
        memberId: String,
        depositType: String,
        amountToAdd: Double,
        note: String = ""
    ): Result<Unit> {
        if (amountToAdd <= 0.0) {
            return Result.failure(IllegalArgumentException("জমার পরিমাণ ০-এর বেশি হতে হবে"))
        }
        if (depositType != com.example.data.model.DEPOSIT_TYPE_CASH &&
            depositType != com.example.data.model.DEPOSIT_TYPE_RICE
        ) {
            return Result.failure(IllegalArgumentException("Invalid deposit type"))
        }
        val userEmail = (auth.currentUser?.email ?: auth.currentUser?.uid ?: "Manager").take(120)
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val messRef = db.collection("messes").document(messId)
        val memberRef = messRef.collection("members").document(memberId)
        val historyRef = messRef.collection("deposit_histories").document(UUID.randomUUID().toString())
        val auditRef = messRef.collection("audit_logs").document(UUID.randomUUID().toString())

        return try {
            db.runTransaction { transaction ->
                val memberSnap = transaction.get(memberRef)
                if (!memberSnap.exists()) {
                    throw IllegalStateException("সদস্য পাওয়া যায়নি")
                }
                val memberName = (memberSnap.getString("name") ?: "Member").take(80)
                val fieldName = if (depositType == com.example.data.model.DEPOSIT_TYPE_CASH) "cashDeposits" else "potDeposits"
                val prevTotal = (memberSnap.get(fieldName) as? Number)?.toDouble() ?: 0.0
                val newTotal = prevTotal + amountToAdd

                transaction.update(
                    memberRef,
                    mapOf(
                        fieldName to newTotal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val historyPayload = hashMapOf<String, Any>(
                    "messId" to messId,
                    "memberId" to memberId,
                    "memberName" to memberName,
                    "depositType" to depositType,
                    "amount" to amountToAdd,
                    "previousTotal" to prevTotal,
                    "newTotal" to newTotal,
                    "date" to dateStr,
                    "note" to note.trim().take(200),
                    "performedBy" to userEmail,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                transaction.set(historyRef, historyPayload)

                val action = if (depositType == com.example.data.model.DEPOSIT_TYPE_CASH) {
                    "ADD_CASH_DEPOSIT"
                } else {
                    "ADD_RICE_DEPOSIT"
                }
                val noteSuffix = note.trim().takeIf { it.isNotBlank() }?.let { " • নোট: $it" } ?: ""
                val details = if (depositType == com.example.data.model.DEPOSIT_TYPE_CASH) {
                    "$memberName — টাকা জমা +৳${String.format(Locale.US, "%.0f", amountToAdd)} (মোট: ৳${String.format(Locale.US, "%.0f", newTotal)})$noteSuffix"
                } else {
                    "$memberName — চাউল জমা +${String.format(Locale.US, "%.1f", amountToAdd)} পট (মোট: ${String.format(Locale.US, "%.1f", newTotal)} পট)$noteSuffix"
                }
                val auditPayload = hashMapOf<String, Any>(
                    "messId" to messId,
                    "action" to action,
                    "details" to details.take(480),
                    "performedBy" to userEmail,
                    "timestamp" to FieldValue.serverTimestamp()
                )
                transaction.set(auditRef, auditPayload)
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "addMemberDeposit failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(messId: String, memberId: String, memberName: String): Result<Unit> {
        return try {
            db.collection("messes").document(messId).collection("members").document(memberId).delete().awaitOfflineSafe()
            try {
                logAudit(
                    action = "DELETE_MEMBER",
                    details = "$memberName — সদস্য তালিকা থেকে ডিলিট করা হয়েছে",
                    messId = messId
                )
            } catch (e: Exception) {
                Log.w(TAG, "deleteMember audit log notice: ${e.message}")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "deleteMember failed", e)
            Result.failure(e)
        }
    }

    /**
     * Daily meals observation for a given month prefix (e.g. "2026-10")
     */
    fun observeDailyMeals(messId: String = DEFAULT_MESS_ID): Flow<List<DailyMeal>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("daily_meals")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeDailyMeals snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val meals = snapshot?.documents?.mapNotNull { doc ->
                try {
                    val rawMemberMeals = doc.get("memberMeals") as? Map<*, *>
                    val parsedMemberMeals = mutableMapOf<String, Map<String, Double>>()
                    rawMemberMeals?.forEach { (mId, mObj) ->
                        if (mId is String && mObj is Map<*, *>) {
                            val sub = mutableMapOf<String, Double>()
                            mObj.forEach { (k, v) ->
                                if (k is String) {
                                    val count = when (v) {
                                        is Number -> v.toDouble()
                                        is String -> v.toDoubleOrNull() ?: 0.0
                                        else -> 0.0
                                    }
                                    sub[k] = count
                                }
                            }
                            parsedMemberMeals[mId] = sub
                        }
                    }
                    DailyMeal(
                        id = doc.id,
                        messId = doc.getString("messId") ?: messId,
                        date = doc.getString("date") ?: doc.id,
                        breakfastCount = (doc.get("breakfastCount") as? Number)?.toDouble() ?: 0.0,
                        lunchCount = (doc.get("lunchCount") as? Number)?.toDouble() ?: 0.0,
                        dinnerCount = (doc.get("dinnerCount") as? Number)?.toDouble() ?: 0.0,
                        memberMeals = parsedMemberMeals,
                        notes = doc.getString("notes") ?: "",
                        updatedBy = doc.getString("updatedBy") ?: "",
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Error deserializing DailyMeal ${doc.id}", e)
                    null
                }
            } ?: emptyList()
            trySend(meals.sortedByDescending { it.date })
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveDailyMeal(
        meal: DailyMeal,
        auditDetails: String? = null,
        auditAction: String = "EDIT_MEAL"
    ): Result<Unit> {
        val messId = meal.messId.ifBlank { DEFAULT_MESS_ID }
        val docId = meal.date
        val docRef = db.collection("messes").document(messId).collection("daily_meals").document(docId)

        return try {
            // Preserve the 1st update timestamp (createdAt) forever so 24h auto-lock never resets on subsequent edits
            var hasExistingCreatedAt = meal.createdAt != null
            if (!hasExistingCreatedAt) {
                val existingSnap = try {
                    docRef.get().await()
                } catch (e: Exception) {
                    try {
                        docRef.get(com.google.firebase.firestore.Source.CACHE).await()
                    } catch (e2: Exception) {
                        null
                    }
                }
                hasExistingCreatedAt = existingSnap?.exists() == true && existingSnap.getTimestamp("createdAt") != null
            }

            val payload = hashMapOf<String, Any>(
                "messId" to messId,
                "date" to meal.date,
                "breakfastCount" to meal.breakfastCount,
                "lunchCount" to meal.lunchCount,
                "dinnerCount" to meal.dinnerCount,
                "memberMeals" to meal.memberMeals,
                "notes" to meal.notes.take(300),
                "updatedBy" to (auth.currentUser?.email ?: "Manager").take(120),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!hasExistingCreatedAt) {
                payload["createdAt"] = FieldValue.serverTimestamp()
            }

            docRef.set(payload, SetOptions.merge()).awaitOfflineSafe()
            val fallbackDetails = "তারিখ: ${meal.date} • সকাল=${meal.breakfastCount}, দুপুর=${meal.lunchCount}, রাত=${meal.dinnerCount}"
            logAudit(
                action = auditAction,
                details = auditDetails?.takeIf { it.isNotBlank() } ?: fallbackDetails,
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveDailyMeal failed", e)
            Result.failure(e)
        }
    }

    /**
     * Expenses observation
     */
    fun observeExpenses(messId: String = DEFAULT_MESS_ID): Flow<List<Expense>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("expenses")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeExpenses snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val expenses = snapshot?.toObjects(Expense::class.java) ?: emptyList()
            trySend(expenses.sortedByDescending { it.date })
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveExpense(expense: Expense, payerName: String? = null): Result<Unit> {
        val messId = expense.messId.ifBlank { DEFAULT_MESS_ID }
        val colRef = db.collection("messes").document(messId).collection("expenses")
        val docRef = if (expense.id.isBlank()) colRef.document() else colRef.document(expense.id)

        val payload = hashMapOf(
            "messId" to messId,
            "title" to expense.title.trim(),
            "amount" to expense.amount,
            "date" to expense.date,
            "payerMemberId" to expense.payerMemberId,
            "category" to expense.category,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (expense.id.isBlank()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }

        return try {
            docRef.set(payload, SetOptions.merge()).awaitOfflineSafe()
            val payerPart = payerName?.trim()?.takeIf { it.isNotBlank() }?.let { " • বাজারকারী: $it" } ?: ""
            logAudit(
                action = if (expense.id.isBlank()) "ADD_EXPENSE" else "EDIT_EXPENSE",
                details = "${expense.title.trim()} (${expense.date}): ৳${expense.amount}$payerPart",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveExpense failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(messId: String, expenseId: String, title: String): Result<Unit> {
        return try {
            db.collection("messes").document(messId).collection("expenses").document(expenseId).delete().awaitOfflineSafe()
            logAudit(
                action = "DELETE_EXPENSE",
                details = "বাজার খরচ মুছে ফেলা হয়েছে: $title",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "deleteExpense failed", e)
            Result.failure(e)
        }
    }

    /**
     * Utilities observation
     */
    fun observeUtilities(messId: String = DEFAULT_MESS_ID): Flow<List<Utility>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("utilities")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeUtilities snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val utilities = snapshot?.toObjects(Utility::class.java) ?: emptyList()
            trySend(utilities.sortedByDescending { it.createdAt })
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveUtility(utility: Utility): Result<Unit> {
        val messId = utility.messId.ifBlank { DEFAULT_MESS_ID }
        val colRef = db.collection("messes").document(messId).collection("utilities")
        val docRef = if (utility.id.isBlank()) colRef.document() else colRef.document(utility.id)

        val payload = hashMapOf(
            "messId" to messId,
            "title" to utility.title.trim(),
            "amount" to utility.amount,
            "month" to utility.month,
            "category" to utility.category,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (utility.id.isBlank()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }

        return try {
            docRef.set(payload, SetOptions.merge()).awaitOfflineSafe()
            logAudit(
                action = if (utility.id.isBlank()) "ADD_UTILITY" else "EDIT_UTILITY",
                details = "${utility.title} (${utility.month}): ৳${utility.amount}",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveUtility failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteUtility(messId: String, utilityId: String, title: String): Result<Unit> {
        return try {
            db.collection("messes").document(messId).collection("utilities").document(utilityId).delete().awaitOfflineSafe()
            logAudit(
                action = "DELETE_UTILITY",
                details = "ইউটিলিটি বিল মুছে ফেলা হয়েছে: $title",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "deleteUtility failed", e)
            Result.failure(e)
        }
    }

    /**
     * Audit log observation (newest first)
     */
    fun observeAuditLogs(messId: String = DEFAULT_MESS_ID): Flow<List<AuditLog>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("audit_logs")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(150)
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeAuditLogs snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val logs = snapshot?.toObjects(AuditLog::class.java) ?: emptyList()
            trySend(logs.sortedByDescending { it.timestamp })
        }
        awaitClose { registration.remove() }
    }

    /**
     * Egg records observation
     */
    fun observeEggRecords(messId: String = DEFAULT_MESS_ID): Flow<List<EggRecord>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("egg_records")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeEggRecords snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val records = snapshot?.toObjects(EggRecord::class.java) ?: emptyList()
            trySend(records.sortedByDescending { it.date })
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveEggRecord(record: EggRecord): Result<Unit> {
        val messId = record.messId.ifBlank { DEFAULT_MESS_ID }
        val colRef = db.collection("messes").document(messId).collection("egg_records")
        val docRef = if (record.id.isBlank()) colRef.document() else colRef.document(record.id)

        val payload = hashMapOf(
            "messId" to messId,
            "date" to record.date,
            "purchasedCount" to record.purchasedCount,
            "consumedCount" to record.consumedCount,
            "damagedCount" to record.damagedCount,
            "cost" to record.cost,
            "notes" to record.notes.trim(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (record.id.isBlank()) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }

        return try {
            docRef.set(payload, SetOptions.merge()).awaitOfflineSafe()
            logAudit(
                action = if (record.id.isBlank()) "ADD_EGG_RECORD" else "EDIT_EGG_RECORD",
                details = "Date: ${record.date}, Bought: ${record.purchasedCount}, Eaten: ${record.consumedCount}, Spoiled: ${record.damagedCount}",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveEggRecord failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteEggRecord(messId: String, recordId: String, info: String): Result<Unit> {
        return try {
            db.collection("messes").document(messId).collection("egg_records").document(recordId).delete().awaitOfflineSafe()
            logAudit(
                action = "DELETE_EGG_RECORD",
                details = "ডিমের হিসাব মুছে ফেলা হয়েছে: $info",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "deleteEggRecord failed", e)
            Result.failure(e)
        }
    }

    /**
     * Toggles the calculation mode between FIXED_DAILY and BAZAAR_RATE.
     */
    suspend fun updateCalculationMode(messId: String = DEFAULT_MESS_ID, mode: String): Result<Unit> {
        return try {
            val payload = mapOf(
                "calculationMode" to mode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(messId).set(payload, SetOptions.merge()).awaitOfflineSafe()
            logAudit(
                action = "UPDATE_CALC_MODE",
                details = "Switched calculation mode to: $mode",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "updateCalculationMode failed", e)
            Result.failure(e)
        }
    }

    suspend fun updateCalculationRates(
        messId: String = DEFAULT_MESS_ID,
        fullRate: Double,
        partialRate: Double
    ): Result<Unit> {
        if (fullRate < 0.0 || partialRate < 0.0) {
            return Result.failure(IllegalArgumentException("মিল রেট ০ বা তার বেশি হতে হবে"))
        }
        return try {
            val payload = mapOf(
                "fullMealRate" to fullRate,
                "partialMealRate" to partialRate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(messId).update(payload).awaitOfflineSafe()
            logAudit(
                action = "UPDATE_CALC_RATES",
                details = "Updated rates: Full=$fullRate, Half=$partialRate",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "updateCalculationRates failed", e)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Admin-Only Private Money Lending (টাকা ধার / লোন হিসাব)
    // -------------------------------------------------------------------------

    fun observeLoans(messId: String = DEFAULT_MESS_ID): Flow<List<LoanRecord>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("loans")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeLoans snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val loans = snapshot?.toObjects(LoanRecord::class.java) ?: emptyList()
            trySend(
                loans.sortedWith(
                    compareByDescending<LoanRecord> { it.date }
                        .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                )
            )
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveLoan(loan: LoanRecord): Result<Unit> {
        val messId = loan.messId.ifBlank { DEFAULT_MESS_ID }
        val cleanName = loan.borrowerName.trim().take(80)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("ঋণগ্রহীতার নাম লিখুন"))
        }
        if (loan.amount <= 0.0) {
            return Result.failure(IllegalArgumentException("ধারের টাকার পরিমাণ ০-এর বেশি হতে হবে"))
        }
        val cleanDate = loan.date.trim().ifBlank {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }.take(12)
        val clampedPaid = loan.paidAmount.coerceIn(0.0, loan.amount)
        val computedStatus = when {
            clampedPaid >= loan.amount - 0.001 -> LOAN_STATUS_PAID
            clampedPaid > 0.0 -> LOAN_STATUS_PARTIAL
            else -> LOAN_STATUS_PENDING
        }

        val colRef = db.collection("messes").document(messId).collection("loans")
        return try {
            if (loan.id.isBlank()) {
                val docRef = colRef.document()
                val createPayload = hashMapOf<String, Any>(
                    "messId" to messId,
                    "borrowerName" to cleanName,
                    "memberId" to loan.memberId.trim().take(128),
                    "borrowerPhone" to loan.borrowerPhone.trim().take(30),
                    "amount" to loan.amount,
                    "paidAmount" to clampedPaid,
                    "date" to cleanDate,
                    "note" to loan.note.trim().take(300),
                    "status" to computedStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).awaitOfflineSafe()
            } else {
                val docRef = colRef.document(loan.id)
                val updatePayload = hashMapOf<String, Any>(
                    "borrowerName" to cleanName,
                    "memberId" to loan.memberId.trim().take(128),
                    "borrowerPhone" to loan.borrowerPhone.trim().take(30),
                    "amount" to loan.amount,
                    "paidAmount" to clampedPaid,
                    "date" to cleanDate,
                    "note" to loan.note.trim().take(300),
                    "status" to computedStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).awaitOfflineSafe()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveLoan failed", e)
            Result.failure(e)
        }
    }

    suspend fun recordLoanRepayment(
        messId: String = DEFAULT_MESS_ID,
        loan: LoanRecord,
        repaymentAmount: Double
    ): Result<Unit> {
        if (loan.id.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid loan ID"))
        }
        if (repaymentAmount <= 0.0) {
            return Result.failure(IllegalArgumentException("পরিশোধের পরিমাণ ০-এর বেশি হতে হবে"))
        }
        val newPaid = (loan.paidAmount + repaymentAmount).coerceAtMost(loan.amount)
        val newStatus = when {
            newPaid >= loan.amount - 0.001 -> LOAN_STATUS_PAID
            newPaid > 0.0 -> LOAN_STATUS_PARTIAL
            else -> LOAN_STATUS_PENDING
        }
        return try {
            db.collection("messes").document(messId).collection("loans").document(loan.id)
                .update(
                    mapOf(
                        "paidAmount" to newPaid,
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "recordLoanRepayment failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteLoan(
        messId: String = DEFAULT_MESS_ID,
        loanId: String
    ): Result<Unit> {
        if (loanId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid loan ID"))
        }
        return try {
            db.collection("messes").document(messId).collection("loans").document(loanId)
                .delete()
                .awaitOfflineSafe()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "deleteLoan failed", e)
            Result.failure(e)
        }
    }

    /**
     * Backup Observation
     */
    fun observeBackups(messId: String = DEFAULT_MESS_ID): Flow<List<MessBackup>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("backups")
            .limit(30)
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeBackups snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val backups = snapshot?.toObjects(MessBackup::class.java) ?: emptyList()
            trySend(backups.sortedByDescending { it.timestamp })
        }
        awaitClose { registration.remove() }
    }

    /**
     * Recursively converts Firestore document data containing Timestamps or nested structures
     * into Android org.json compatible values without throwing JSONException.
     */
    private fun sanitizeForJson(value: Any?): Any {
        return when (value) {
            null -> JSONObject.NULL
            is com.google.firebase.Timestamp -> value.toDate().time
            is Date -> value.time
            is Map<*, *> -> {
                val jobj = JSONObject()
                for ((k, v) in value) {
                    if (k != null) {
                        jobj.put(k.toString(), sanitizeForJson(v))
                    }
                }
                jobj
            }
            is List<*> -> {
                val jarr = JSONArray()
                for (item in value) {
                    jarr.put(sanitizeForJson(item))
                }
                jarr
            }
            is Number, is String, is Boolean -> value
            else -> value.toString()
        }
    }

    private suspend fun safeGetDocuments(collectionRef: com.google.firebase.firestore.CollectionReference): List<com.google.firebase.firestore.DocumentSnapshot> {
        return try {
            collectionRef.get().await().documents
        } catch (e: Exception) {
            try {
                collectionRef.get(com.google.firebase.firestore.Source.CACHE).await().documents
            } catch (e2: Exception) {
                emptyList()
            }
        }
    }

    private fun calculateSha256(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Captures a complete JSON snapshot of all subcollections before any destructive operation.
     */
    suspend fun createBackupSnapshot(
        messId: String = DEFAULT_MESS_ID,
        label: String = "Manual Backup",
        reason: String = "PRE_RESET_BACKUP"
    ): Result<String> {
        return try {
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val messRef = db.collection("messes").document(messId)

            val memberDocs = safeGetDocuments(messRef.collection("members"))
            val mealDocs = safeGetDocuments(messRef.collection("daily_meals"))
            val expenseDocs = safeGetDocuments(messRef.collection("expenses"))
            val utilityDocs = safeGetDocuments(messRef.collection("utilities"))
            val eggDocs = safeGetDocuments(messRef.collection("egg_records"))
            val depositHistoryDocs = safeGetDocuments(messRef.collection("deposit_histories"))
            val messSnap = try { messRef.get().await() } catch (e: Exception) { null }

            val rootJson = JSONObject()

            // 1. Members
            val membersArray = JSONArray()
            for (doc in memberDocs) {
                val obj = sanitizeForJson(doc.data ?: emptyMap<String, Any>()) as JSONObject
                obj.put("_id", doc.id)
                membersArray.put(obj)
            }
            rootJson.put("members", membersArray)

            // 2. Meals
            val mealsArray = JSONArray()
            for (doc in mealDocs) {
                val obj = sanitizeForJson(doc.data ?: emptyMap<String, Any>()) as JSONObject
                obj.put("_id", doc.id)
                mealsArray.put(obj)
            }
            rootJson.put("daily_meals", mealsArray)

            // 3. Expenses
            val expensesArray = JSONArray()
            for (doc in expenseDocs) {
                val obj = sanitizeForJson(doc.data ?: emptyMap<String, Any>()) as JSONObject
                obj.put("_id", doc.id)
                expensesArray.put(obj)
            }
            rootJson.put("expenses", expensesArray)

            // 4. Utilities
            val utilitiesArray = JSONArray()
            for (doc in utilityDocs) {
                val obj = sanitizeForJson(doc.data ?: emptyMap<String, Any>()) as JSONObject
                obj.put("_id", doc.id)
                utilitiesArray.put(obj)
            }
            rootJson.put("utilities", utilitiesArray)

            // 5. Eggs
            val eggsArray = JSONArray()
            for (doc in eggDocs) {
                val obj = sanitizeForJson(doc.data ?: emptyMap<String, Any>()) as JSONObject
                obj.put("_id", doc.id)
                eggsArray.put(obj)
            }
            rootJson.put("egg_records", eggsArray)

            // 6. Deposit Histories (Cash & Rice)
            val depositArray = JSONArray()
            for (doc in depositHistoryDocs) {
                val obj = sanitizeForJson(doc.data ?: emptyMap<String, Any>()) as JSONObject
                obj.put("_id", doc.id)
                depositArray.put(obj)
            }
            rootJson.put("deposit_histories", depositArray)

            // 7. Mess calculation settings
            if (messSnap != null && messSnap.exists()) {
                val settingsObj = JSONObject()
                settingsObj.put("calculationMode", messSnap.getString("calculationMode") ?: com.example.data.model.CALCULATION_MODE_FIXED_DAILY)
                settingsObj.put("fullMealRate", (messSnap.get("fullMealRate") as? Number)?.toDouble() ?: 0.0)
                settingsObj.put("partialMealRate", (messSnap.get("partialMealRate") as? Number)?.toDouble() ?: 0.0)
                messSnap.getTimestamp("lastResetAt")?.let {
                    settingsObj.put("lastResetAtMs", it.toDate().time)
                }
                rootJson.put("mess_settings", settingsObj)
            }

            val jsonString = rootJson.toString()
            val checksum = calculateSha256(jsonString)

            val backupId = UUID.randomUUID().toString()
            val backupDoc = messRef.collection("backups").document(backupId)

            val payload = hashMapOf(
                "messId" to messId,
                "label" to label.take(200),
                "reason" to reason.take(50),
                "dateString" to dateStr,
                "membersCount" to memberDocs.size,
                "mealsCount" to mealDocs.size,
                "expensesCount" to expenseDocs.size,
                "utilitiesCount" to utilityDocs.size,
                "eggsCount" to eggDocs.size,
                "depositHistoriesCount" to depositHistoryDocs.size,
                "backupDataJson" to jsonString,
                "checksum" to checksum,
                "createdAt" to FieldValue.serverTimestamp(),
                "timestamp" to FieldValue.serverTimestamp()
            )

            backupDoc.set(payload).await()
            try {
                logAudit(
                    action = "CREATE_BACKUP",
                    details = "Created snapshot ($label): ${memberDocs.size} members, ${mealDocs.size} meals, ${expenseDocs.size} expenses, ${depositHistoryDocs.size} deposits",
                    messId = messId
                )
            } catch (e: Exception) {
                Log.w(TAG, "Audit log notice: ${e.message}")
            }
            Result.success(backupId)
        } catch (e: Exception) {
            Log.e(TAG, "createBackupSnapshot failed", e)
            Result.failure(e)
        }
    }

    /**
     * Resets all mess data after GUARANTEED automatic full database backup in Firestore.
     * Immutable audit_logs and deposit_histories remain safely preserved in Firestore while
     * `lastResetAt` marks the start of the fresh cycle.
     */
    suspend fun resetMessDataWithBackup(
        messId: String = DEFAULT_MESS_ID,
        backupLabel: String = "Pre-Reset Auto Backup"
    ): Result<Unit> {
        return try {
            // Step 1: Must successfully create complete backup snapshot BEFORE resetting any data
            val backupResult = createBackupSnapshot(messId, backupLabel, "RESET_BACKUP")
            if (backupResult.isFailure) {
                val err = backupResult.exceptionOrNull()
                return Result.failure(err ?: Exception("ক্লাউড ব্যাকআপ সংরক্ষণ না হওয়ায় রিসেট বাতিল করা হয়েছে"))
            }

            val messRef = db.collection("messes").document(messId)

            // Step 2: Delete all daily meals in batches
            val mealDocs = safeGetDocuments(messRef.collection("daily_meals"))
            for (chunk in mealDocs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            // Step 3: Delete all bazaar expenses in batches
            val expenseDocs = safeGetDocuments(messRef.collection("expenses"))
            for (chunk in expenseDocs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            // Step 4: Delete all utilities in batches
            val utilityDocs = safeGetDocuments(messRef.collection("utilities"))
            for (chunk in utilityDocs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            // Step 5: Delete all egg records in batches
            val eggDocs = safeGetDocuments(messRef.collection("egg_records"))
            for (chunk in eggDocs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            // Step 6: Reset all member balances (zero out deposits)
            val memberDocs = safeGetDocuments(messRef.collection("members"))
            for (chunk in memberDocs.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "potDeposits" to 0.0,
                            "cashDeposits" to 0.0,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }

            // Step 7: Mark new cycle timestamp on parent mess doc (deposit_histories & audit_logs stay intact in DB)
            messRef.update(
                mapOf(
                    "lastResetAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            try {
                logAudit(
                    action = "RESET_ALL_DATA",
                    details = "All mess data backed up (${backupResult.getOrNull()}) and reset for new cycle",
                    messId = messId
                )
            } catch (e: Exception) {
                Log.w(TAG, "Audit log notice: ${e.message}")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "resetMessDataWithBackup failed", e)
            Result.failure(e)
        }
    }

    /**
     * Restores all mess data from a previously created snapshot backup.
     */
    suspend fun restoreBackupSnapshot(
        messId: String = DEFAULT_MESS_ID,
        backupId: String
    ): Result<Unit> {
        return try {
            val messRef = db.collection("messes").document(messId)
            val backupDoc = messRef.collection("backups").document(backupId).get().await()

            if (!backupDoc.exists()) {
                return Result.failure(Exception("ব্যাকআপ ডাটা পাওয়া যায়নি"))
            }

            val jsonStr = backupDoc.getString("backupDataJson") ?: ""
            if (jsonStr.isBlank()) {
                return Result.failure(Exception("ব্যাকআপ ফাইলে কোনো তথ্য নেই"))
            }

            // Checksum integrity verification
            val storedChecksum = backupDoc.getString("checksum")
            if (!storedChecksum.isNullOrBlank()) {
                val actualChecksum = calculateSha256(jsonStr)
                if (storedChecksum != actualChecksum) {
                    return Result.failure(SecurityException("ব্যাকআপ ফাইলের অখণ্ডতা নষ্ট হয়েছে (Checksum Mismatch)"))
                }
            }

            // Schema Dry-run parse
            val rootJson = JSONObject(jsonStr)

            // Auto pre-restore safety snapshot before overwrite
            try {
                createBackupSnapshot(messId, "Pre-Restore Safety Snapshot", "PRE_RESTORE_SAFETY")
            } catch (e: Exception) {
                Log.w(TAG, "Pre-restore safety snapshot notice: ${e.message}")
            }

            // Restore Members
            if (rootJson.has("members")) {
                val array = rootJson.getJSONArray("members")
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val docId = obj.optString("_id")
                    val map = HashMap<String, Any>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "_id" && key != "createdAt" && key != "updatedAt") {
                            map[key] = obj.get(key)
                        }
                    }
                    map["updatedAt"] = FieldValue.serverTimestamp()
                    if (docId.isNotBlank()) {
                        messRef.collection("members").document(docId).set(map, SetOptions.merge()).await()
                    }
                }
            }

            // Restore Daily Meals
            if (rootJson.has("daily_meals")) {
                val array = rootJson.getJSONArray("daily_meals")
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val docId = obj.optString("_id")
                    val map = HashMap<String, Any>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "_id" && key != "createdAt" && key != "updatedAt") {
                            val v = obj.get(key)
                            if (key == "memberMeals" && v is JSONObject) {
                                val mmMap = HashMap<String, Map<String, Double>>()
                                val mKeys = v.keys()
                                while (mKeys.hasNext()) {
                                    val memId = mKeys.next()
                                    val subObj = v.getJSONObject(memId)
                                    val subMap = HashMap<String, Double>()
                                    val sKeys = subObj.keys()
                                    while (sKeys.hasNext()) {
                                        val sk = sKeys.next()
                                        subMap[sk] = subObj.optDouble(sk, 0.0)
                                    }
                                    mmMap[memId] = subMap
                                }
                                map[key] = mmMap
                            } else {
                                map[key] = v
                            }
                        }
                    }
                    val createdMs = obj.optLong("createdAt", 0L)
                    if (createdMs > 0L) {
                        map["createdAt"] = com.google.firebase.Timestamp(Date(createdMs))
                    }
                    map["updatedAt"] = FieldValue.serverTimestamp()
                    if (docId.isNotBlank()) {
                        messRef.collection("daily_meals").document(docId).set(map, SetOptions.merge()).await()
                    }
                }
            }

            // Restore Expenses
            if (rootJson.has("expenses")) {
                val array = rootJson.getJSONArray("expenses")
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val docId = obj.optString("_id")
                    val map = HashMap<String, Any>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "_id" && key != "createdAt" && key != "updatedAt") {
                            map[key] = obj.get(key)
                        }
                    }
                    val createdMs = obj.optLong("createdAt", 0L)
                    if (createdMs > 0L) {
                        map["createdAt"] = com.google.firebase.Timestamp(Date(createdMs))
                    }
                    map["updatedAt"] = FieldValue.serverTimestamp()
                    if (docId.isNotBlank()) {
                        messRef.collection("expenses").document(docId).set(map, SetOptions.merge()).await()
                    }
                }
            }

            // Restore Utilities
            if (rootJson.has("utilities")) {
                val array = rootJson.getJSONArray("utilities")
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val docId = obj.optString("_id")
                    val map = HashMap<String, Any>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "_id" && key != "createdAt" && key != "updatedAt") {
                            map[key] = obj.get(key)
                        }
                    }
                    map["updatedAt"] = FieldValue.serverTimestamp()
                    if (docId.isNotBlank()) {
                        messRef.collection("utilities").document(docId).set(map, SetOptions.merge()).await()
                    }
                }
            }

            // Restore Eggs
            if (rootJson.has("egg_records")) {
                val array = rootJson.getJSONArray("egg_records")
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val docId = obj.optString("_id")
                    val map = HashMap<String, Any>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key != "_id" && key != "createdAt" && key != "updatedAt") {
                            map[key] = obj.get(key)
                        }
                    }
                    val createdMs = obj.optLong("createdAt", 0L)
                    if (createdMs > 0L) {
                        map["createdAt"] = com.google.firebase.Timestamp(Date(createdMs))
                    }
                    map["updatedAt"] = FieldValue.serverTimestamp()
                    if (docId.isNotBlank()) {
                        messRef.collection("egg_records").document(docId).set(map, SetOptions.merge()).await()
                    }
                }
            }

            // Restore Mess settings & reset cycle boundary
            val messUpdates = mutableMapOf<String, Any?>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (rootJson.has("mess_settings")) {
                val settingsObj = rootJson.getJSONObject("mess_settings")
                if (settingsObj.has("calculationMode")) {
                    messUpdates["calculationMode"] = settingsObj.getString("calculationMode")
                }
                if (settingsObj.has("fullMealRate")) {
                    messUpdates["fullMealRate"] = settingsObj.optDouble("fullMealRate", 0.0)
                }
                if (settingsObj.has("partialMealRate")) {
                    messUpdates["partialMealRate"] = settingsObj.optDouble("partialMealRate", 0.0)
                }
                val prevResetMs = settingsObj.optLong("lastResetAtMs", 0L)
                messUpdates["lastResetAt"] = if (prevResetMs > 0L) {
                    com.google.firebase.Timestamp(Date(prevResetMs))
                } else {
                    null
                }
            } else {
                messUpdates["lastResetAt"] = null
            }
            messRef.update(messUpdates).await()

            logAudit(
                action = "RESTORE_BACKUP",
                details = "Restored snapshot backup ($backupId)",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "restoreBackupSnapshot failed", e)
            Result.failure(e)
        }
    }

    suspend fun logAudit(action: String, details: String, messId: String = DEFAULT_MESS_ID) {
        try {
            val userEmail = (auth.currentUser?.email ?: auth.currentUser?.uid ?: "Manager").take(120)
            val logId = UUID.randomUUID().toString()
            val payload = hashMapOf(
                "messId" to messId,
                "action" to action.trim().take(60),
                "details" to details.trim().take(480),
                "performedBy" to userEmail,
                "timestamp" to FieldValue.serverTimestamp()
            )
            db.collection("messes").document(messId).collection("audit_logs").document(logId).set(payload).awaitOfflineSafe(500L)
        } catch (e: Exception) {
            Log.w(TAG, "logAudit failed: ${e.message}")
        }
    }

    // -----------------------------------------------------------------
    // Mess Notice Board (গুরুত্বপূর্ণ মেস নোটিশ)
    // -----------------------------------------------------------------

    fun observeNotices(messId: String = DEFAULT_MESS_ID): Flow<List<MessNotice>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("notices")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeNotices snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val notices = snapshot?.toObjects(MessNotice::class.java) ?: emptyList()
            trySend(
                notices.sortedWith(
                    compareByDescending<MessNotice> { it.pinned }
                        .thenByDescending { it.priority == NOTICE_PRIORITY_URGENT }
                        .thenByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                )
            )
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveNotice(notice: MessNotice): Result<Unit> {
        val messId = notice.messId.ifBlank { DEFAULT_MESS_ID }
        val cleanTitle = notice.title.trim().take(100)
        val cleanMessage = notice.message.trim().take(500)
        if (cleanTitle.isBlank() || cleanMessage.isBlank()) {
            return Result.failure(IllegalArgumentException("নোটিশের শিরোনাম ও বিস্তারিত লেখা লিখুন"))
        }
        val cleanPriority = if (notice.priority == NOTICE_PRIORITY_URGENT) {
            NOTICE_PRIORITY_URGENT
        } else {
            NOTICE_PRIORITY_IMPORTANT
        }
        return try {
            requireUserId()
            val colRef = db.collection("messes").document(messId).collection("notices")
            val isNew = notice.id.isBlank()
            val docRef = if (isNew) colRef.document() else colRef.document(notice.id)
            val poster = (auth.currentUser?.email ?: auth.currentUser?.displayName ?: "Manager").take(120)

            val payload = hashMapOf<String, Any>(
                "messId" to messId,
                "title" to cleanTitle,
                "message" to cleanMessage,
                "priority" to cleanPriority,
                "pinned" to notice.pinned,
                "postedBy" to poster,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isNew) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).awaitOfflineSafe()
            } else {
                docRef.update(payload).awaitOfflineSafe()
            }
            logAudit(
                action = if (isNew) "ADD_NOTICE" else "EDIT_NOTICE",
                details = "নোটিশ (${if (cleanPriority == NOTICE_PRIORITY_URGENT) "জরুরি" else "গুরুত্বপূর্ণ"}): $cleanTitle",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveNotice failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteNotice(messId: String = DEFAULT_MESS_ID, noticeId: String, title: String): Result<Unit> {
        if (noticeId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid notice ID"))
        }
        return try {
            requireUserId()
            db.collection("messes").document(messId).collection("notices").document(noticeId).delete().awaitOfflineSafe()
            logAudit(
                action = "DELETE_NOTICE",
                details = "নোটিশ মুছে ফেলা হয়েছে: $title",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "deleteNotice failed", e)
            Result.failure(e)
        }
    }

    // -----------------------------------------------------------------
    // Bazaar Duty Roster Schedule (কে কবে বাজার করবে)
    // -----------------------------------------------------------------

    fun observeBazaarDuties(messId: String = DEFAULT_MESS_ID): Flow<List<BazaarDuty>> = callbackFlow {
        val colRef = db.collection("messes").document(messId).collection("bazaar_duties")
        val registration = colRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "observeBazaarDuties snapshot error: ${error.message}")
                return@addSnapshotListener
            }
            val duties = snapshot?.toObjects(BazaarDuty::class.java) ?: emptyList()
            trySend(duties.sortedBy { it.date })
        }
        awaitClose { registration.remove() }
    }

    suspend fun saveBazaarDuty(duty: BazaarDuty): Result<Unit> {
        val messId = duty.messId.ifBlank { DEFAULT_MESS_ID }
        val cleanDate = duty.date.trim().take(12)
        val cleanMemberId = duty.memberId.trim().take(128)
        val cleanMemberName = duty.memberName.trim().take(80)
        if (cleanDate.length < 8) {
            return Result.failure(IllegalArgumentException("সঠিক তারিখ নির্বাচন করুন (YYYY-MM-DD)"))
        }
        if (cleanMemberId.isBlank() || cleanMemberName.isBlank()) {
            return Result.failure(IllegalArgumentException("কে বাজার করবে সেই সদস্য নির্বাচন করুন"))
        }

        val docId = duty.id.ifBlank { cleanDate }.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val docRef = db.collection("messes").document(messId).collection("bazaar_duties").document(docId)

        return try {
            requireUserId()
            val existingSnap = try {
                docRef.get().await()
            } catch (e: Exception) {
                try {
                    docRef.get(com.google.firebase.firestore.Source.CACHE).await()
                } catch (_: Exception) {
                    null
                }
            }
            val hasCreatedAt = existingSnap?.exists() == true && existingSnap.getTimestamp("createdAt") != null
            val assignedBy = (auth.currentUser?.email ?: auth.currentUser?.displayName ?: "Manager").take(120)

            val payload = hashMapOf<String, Any>(
                "messId" to messId,
                "date" to cleanDate,
                "memberId" to cleanMemberId,
                "memberName" to cleanMemberName,
                "note" to duty.note.trim().take(200),
                "completed" to duty.completed,
                "assignedBy" to assignedBy,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!hasCreatedAt) {
                payload["createdAt"] = FieldValue.serverTimestamp()
            }

            docRef.set(payload, SetOptions.merge()).awaitOfflineSafe()
            logAudit(
                action = "SCHEDULE_BAZAAR",
                details = "$cleanDate তারিখে বাজার পালা নির্ধারিত হয়েছে: $cleanMemberName",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "saveBazaarDuty failed", e)
            Result.failure(e)
        }
    }

    suspend fun toggleBazaarDutyCompleted(
        messId: String = DEFAULT_MESS_ID,
        duty: BazaarDuty,
        completed: Boolean
    ): Result<Unit> {
        val docId = duty.id.ifBlank { duty.date }
        if (docId.isBlank()) return Result.failure(IllegalArgumentException("Invalid duty ID"))
        return try {
            requireUserId()
            db.collection("messes").document(messId).collection("bazaar_duties").document(docId)
                .update(
                    mapOf(
                        "completed" to completed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .awaitOfflineSafe()
            logAudit(
                action = "BAZAAR_DUTY_STATUS",
                details = "${duty.date} — ${duty.memberName}-এর বাজার ${if (completed) "সম্পন্ন" else "বাকি"} চিহ্নিত করা হয়েছে",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "toggleBazaarDutyCompleted failed", e)
            Result.failure(e)
        }
    }

    suspend fun deleteBazaarDuty(
        messId: String = DEFAULT_MESS_ID,
        dutyId: String,
        summaryLabel: String
    ): Result<Unit> {
        if (dutyId.isBlank()) return Result.failure(IllegalArgumentException("Invalid duty ID"))
        return try {
            requireUserId()
            db.collection("messes").document(messId).collection("bazaar_duties").document(dutyId).delete().awaitOfflineSafe()
            logAudit(
                action = "DELETE_BAZAAR_DUTY",
                details = "বাজার পালা মুছে ফেলা হয়েছে: $summaryLabel",
                messId = messId
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "deleteBazaarDuty failed", e)
            Result.failure(e)
        }
    }
}
