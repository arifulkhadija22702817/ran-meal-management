package com.example.data.service

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.BuildConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/**
 * 2FA / Password Recovery Email OTP Service for MessMate Admin Portal.
 * Generates a 6-digit cryptographic code and dispatches it directly to the
 * authorized Admin Gmail inbox via the configured Google Apps Script / Email Webhook.
 */
object AdminOtpService {
    private const val TAG = "AdminOtpService"
    private const val OTP_EXPIRY_MS = 3 * 60 * 1000L // 3 minutes expiry
    private const val MAX_ATTEMPTS = 5
    private const val WEBHOOK_PLACEHOLDER = "YOUR_APPS_SCRIPT_WEBHOOK_URL"

    private val secureRandom = SecureRandom()
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private var activeOtp: String? = null
    private var targetEmail: String? = null
    private var generatedAtMs: Long = 0L
    private var expiresAtMs: Long = 0L
    private var attemptsRemaining: Int = MAX_ATTEMPTS
    private var isVerified: Boolean = false

    /**
     * Generates a 6-digit cryptographic security code bound strictly to [email].
     */
    fun generateOtp(email: String): String {
        val code = (100000 + secureRandom.nextInt(900000)).toString()
        activeOtp = code
        targetEmail = email.trim().lowercase()
        generatedAtMs = System.currentTimeMillis()
        expiresAtMs = generatedAtMs + OTP_EXPIRY_MS
        attemptsRemaining = MAX_ATTEMPTS
        isVerified = false

        Log.i(TAG, "New 2FA OTP generated for $email (expires in 3 min)")
        return code
    }

    /**
     * Sends a 6-digit OTP code strictly to the authorized Admin Gmail inbox.
     * Never fakes success: fails with a clear message if the webhook secret is missing or delivery fails.
     */
    fun sendOtpEmail(email: String, onComplete: (Boolean, String) -> Unit) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            postResult(onComplete, false, "সঠিক অ্যাডমিন জিমেইল পাওয়া যায়নি।")
            return
        }

        val webhookUrl = BuildConfig.OTP_EMAIL_WEBHOOK_URL.trim()
        if (webhookUrl.isBlank() || webhookUrl == WEBHOOK_PLACEHOLDER || !webhookUrl.startsWith("https://")) {
            postResult(
                onComplete,
                false,
                "ইমেইল সার্ভিস (OTP_EMAIL_WEBHOOK_URL) এখনো সেট করা হয়নি। সিক্রেট প্যানেলে Apps Script লিংক সেট করুন।"
            )
            return
        }

        val otp = if (activeOtp == null || isExpired() || targetEmail != cleanEmail) {
            generateOtp(cleanEmail)
        } else {
            activeOtp!!
        }

        Thread {
            try {
                val payload = JSONObject().apply {
                    put("to", cleanEmail)
                    put("code", otp)
                    put("appName", "MessMate")
                    put("subject", "MessMate Admin Password Recovery Code: $otp")
                    put("expiresMinutes", 3)
                }

                val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                val request = Request.Builder()
                    .url(webhookUrl)
                    .post(body)
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val respText = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        Log.e(TAG, "OTP webhook HTTP ${response.code}: $respText")
                        postResult(onComplete, false, "ইমেইল পাঠানো ব্যর্থ হয়েছে (কোড ${response.code})। ইন্টারনেট ও সেটআপ যাচাই করুন।")
                        return@use
                    }

                    val contentType = response.header("Content-Type").orEmpty()
                    if (contentType.contains("text/html", ignoreCase = true) && !respText.trimStart().startsWith("{")) {
                        Log.e(TAG, "OTP webhook returned HTML instead of JSON; check Apps Script 'Who has access: Anyone'")
                        postResult(
                            onComplete,
                            false,
                            "Apps Script অনুমতি পাওয়া যায়নি। Deploy করার সময় Access = 'Anyone' সিলেক্ট করুন।"
                        )
                        return@use
                    }

                    if (respText.trimStart().startsWith("{")) {
                        val json = JSONObject(respText)
                        if (json.has("ok") && !json.optBoolean("ok", true)) {
                            val err = json.optString("error", "ইমেইল পাঠানো যায়নি।")
                            postResult(onComplete, false, err)
                            return@use
                        }
                    }

                    Log.i(TAG, "OTP successfully dispatched to $cleanEmail")
                    postResult(
                        onComplete,
                        true,
                        "৬-সংখ্যার কোডটি আপনার অনুমোদিত অ্যাডমিন জিমেইল ($cleanEmail)-এর ইনবক্সে পাঠানো হয়েছে।"
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sending OTP email", e)
                postResult(
                    onComplete,
                    false,
                    "ইনবক্সে কোড পাঠানো যায়নি: ${e.localizedMessage ?: "নেটওয়ার্ক সমস্যা"}"
                )
            }
        }.start()
    }

    private fun postResult(onComplete: (Boolean, String) -> Unit, success: Boolean, message: String) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            onComplete(success, message)
        } else {
            mainHandler.post { onComplete(success, message) }
        }
    }

    /**
     * Verifies user entered OTP strictly against the authorized admin Gmail.
     */
    fun verifyOtp(enteredCode: String, userEmail: String): Pair<Boolean, String> {
        val currentOtp = activeOtp
        if (currentOtp == null) {
            return Pair(false, "কোনো সক্রিয় ওটিপি পাওয়া যায়নি। নতুন কোডের অনুরোধ করুন।")
        }

        if (isExpired()) {
            return Pair(false, "কোডের মেয়াদ (৩ মিনিট) শেষ হয়ে গেছে! অনুগ্রহ করে নতুন কোড পাঠান।")
        }

        if (targetEmail != null && !targetEmail.equals(userEmail.trim(), ignoreCase = true)) {
            return Pair(false, "ইমেইল মেলেনি! এই কোডটি অন্য ইমেইলের জন্য তৈরি।")
        }

        if (attemptsRemaining <= 0) {
            return Pair(false, "সর্বোচ্চ ৫ বার ভুল কোড দেওয়া হয়েছে। অনুগ্রহ করে নতুন কোড তৈরি করুন।")
        }

        val cleanEntered = enteredCode.trim()
        val matched = java.security.MessageDigest.isEqual(
            cleanEntered.toByteArray(Charsets.UTF_8),
            currentOtp.toByteArray(Charsets.UTF_8)
        )
        return if (matched) {
            isVerified = true
            activeOtp = null // Single-use consumption
            Pair(true, "অ্যাডমিন যাচাইকরণ কোড সফলভাবে যাচাইকৃত হয়েছে!")
        } else {
            attemptsRemaining--
            val remainingMsg = if (attemptsRemaining > 0) {
                "ভুল কোড! আর $attemptsRemaining বার চেষ্টা করতে পারবেন।"
            } else {
                activeOtp = null // Permanently invalidate exhausted OTP
                "ভুল কোড! চেষ্টার সীমা শেষ। নতুন কোড পাঠান।"
            }
            Pair(false, remainingMsg)
        }
    }

    fun isExpired(): Boolean {
        return System.currentTimeMillis() > expiresAtMs
    }

    fun getRemainingSeconds(): Int {
        val remaining = (expiresAtMs - System.currentTimeMillis()) / 1000L
        return if (remaining > 0) remaining.toInt() else 0
    }

    fun getActiveOtpForTesting(): String? {
        return if (BuildConfig.DEBUG && !isExpired()) activeOtp else null
    }

    fun isCurrentlyVerified(): Boolean = isVerified

    fun reset() {
        activeOtp = null
        targetEmail = null
        generatedAtMs = 0L
        expiresAtMs = 0L
        attemptsRemaining = MAX_ATTEMPTS
        isVerified = false
    }
}
