package com.example.data.remote

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

sealed class EmailOtpSendResult {
    data class Sent(
        val maskedEmail: String,
        val expiresInSeconds: Int = 300,
        val cooldownSeconds: Int = 60
    ) : EmailOtpSendResult()

    data class CooldownActive(val retryAfterSeconds: Int, val message: String) : EmailOtpSendResult()
    data class QuotaExhausted(val message: String) : EmailOtpSendResult()
    data class NotConfigured(val message: String) : EmailOtpSendResult()
    data class Failure(val message: String) : EmailOtpSendResult()
}

sealed class EmailOtpVerifyResult {
    data class Verified(val user: FirebaseUser) : EmailOtpVerifyResult()
    data class InvalidCode(val remainingAttempts: Int?, val message: String) : EmailOtpVerifyResult()
    data class NotConfigured(val message: String) : EmailOtpVerifyResult()
    data class Failure(val message: String) : EmailOtpVerifyResult()
}

/**
 * Clean service boundary for PropSetu's 6-digit Email OTP backend (Google Apps Script + Gmail).
 * Verification always runs server-side and returns a Firebase Custom Token so Firebase Auth
 * assigns the existing trusted UID without exposing secrets or client-side code validation.
 */
interface EmailOtpAuthService {
    val isConfigured: Boolean
    suspend fun requestOtp(email: String, deviceFingerprint: String): EmailOtpSendResult
    suspend fun verifyOtpAndSignIn(
        email: String,
        code: String,
        deviceFingerprint: String
    ): EmailOtpVerifyResult
}

/**
 * Default implementation until the Apps Script Web App URL is provided.
 * Never invents placeholder URLs and never simulates client-side OTP checks.
 */
class AppsScriptEmailOtpAuthService(
    private val endpointUrl: String = ""
) : EmailOtpAuthService {

    override val isConfigured: Boolean
        get() = endpointUrl.trim().startsWith("https://script.google.com/")

    override suspend fun requestOtp(email: String, deviceFingerprint: String): EmailOtpSendResult {
        if (!isConfigured) {
            return EmailOtpSendResult.NotConfigured(
                "Email OTP backend URL is not configured yet. Deploy apps-script/PropSetuEmailOtp.gs and provide the Web App URL, or continue with Google Sign-In."
            )
        }
        val cleanEmail = email.trim().lowercase()
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            return EmailOtpSendResult.Failure("Please enter a valid email address.")
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val response = postJson(
                    endpointUrl.trim(),
                    JSONObject().apply {
                        put("action", "requestOtp")
                        put("email", cleanEmail)
                        put("deviceId", deviceFingerprint.take(64))
                    }
                )
                val ok = response.optBoolean("ok", false)
                if (ok) {
                    EmailOtpSendResult.Sent(
                        maskedEmail = cleanEmail,
                        expiresInSeconds = response.optInt("expiresInSec", 300),
                        cooldownSeconds = response.optInt("cooldownSec", 60)
                    )
                } else {
                    val code = response.optString("code", "")
                    val message = response.optString("error", "Unable to send OTP right now.")
                    when (code) {
                        "COOLDOWN_ACTIVE" -> EmailOtpSendResult.CooldownActive(
                            retryAfterSeconds = response.optInt("retryAfterSec", 60),
                            message = message
                        )
                        "QUOTA_EXHAUSTED" -> EmailOtpSendResult.QuotaExhausted(message)
                        else -> EmailOtpSendResult.Failure(message)
                    }
                }
            }.getOrElse { err ->
                EmailOtpSendResult.Failure(err.localizedMessage ?: "Network error requesting OTP.")
            }
        }
    }

    override suspend fun verifyOtpAndSignIn(
        email: String,
        code: String,
        deviceFingerprint: String
    ): EmailOtpVerifyResult {
        if (!isConfigured) {
            return EmailOtpVerifyResult.NotConfigured(
                "Email OTP backend URL is not configured yet. Please sign in with Google."
            )
        }
        val cleanEmail = email.trim().lowercase()
        val cleanCode = code.filter { it.isDigit() }
        if (!EMAIL_REGEX.matches(cleanEmail)) {
            return EmailOtpVerifyResult.Failure("Please enter a valid email address.")
        }
        if (cleanCode.length != 6) {
            return EmailOtpVerifyResult.InvalidCode(null, "Enter all 6 digits of the verification code.")
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val response = postJson(
                    endpointUrl.trim(),
                    JSONObject().apply {
                        put("action", "verifyOtp")
                        put("email", cleanEmail)
                        put("otp", cleanCode)
                        put("deviceId", deviceFingerprint.take(64))
                    }
                )
                if (!response.optBoolean("ok", false)) {
                    val errMsg = response.optString("error", "Verification failed.")
                    val remaining = if (response.has("remainingAttempts")) {
                        response.optInt("remainingAttempts")
                    } else null
                    return@withContext EmailOtpVerifyResult.InvalidCode(remaining, errMsg)
                }
                val customToken = response.optString("customToken", "")
                if (customToken.isBlank()) {
                    return@withContext EmailOtpVerifyResult.Failure("Server did not return a Firebase verification token.")
                }
                val authResult = Firebase.auth.signInWithCustomToken(customToken).await()
                val user = authResult.user
                    ?: return@withContext EmailOtpVerifyResult.Failure("Firebase sign-in returned an empty session.")
                EmailOtpVerifyResult.Verified(user)
            }.getOrElse { err ->
                EmailOtpVerifyResult.Failure(err.localizedMessage ?: "Unable to verify OTP.")
            }
        }
    }

    private fun postJson(urlStr: String, body: JSONObject): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        return try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
            }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (raw.isBlank()) JSONObject().put("ok", false).put("error", "Empty response (${conn.responseCode})")
            else JSONObject(raw)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    }
}
