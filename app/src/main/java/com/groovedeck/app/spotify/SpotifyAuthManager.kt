package com.groovedeck.app.spotify

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.groovedeck.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Manages Spotify OAuth 2.0 PKCE authentication, token persistence, and automatic token refresh.
 * Uses no client secret so the mobile APK can safely authenticate directly with Spotify.
 */
class SpotifyAuthManager(
    context: Context,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    companion object {
        private const val PREFS_NAME = "groovedeck_spotify_auth"
        private const val KEY_CLIENT_ID = "client_id"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT = "expires_at_ms"
        private const val KEY_PENDING_VERIFIER = "pending_verifier"
        private const val KEY_PENDING_STATE = "pending_state"

        private const val AUTH_ENDPOINT = "https://accounts.spotify.com/authorize"
        private const val TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
        const val REDIRECT_URI = BuildConfig.SPOTIFY_REDIRECT_URI

        private val SCOPES = listOf(
            "user-library-read",
            "user-library-modify",
            "user-read-recently-played",
            "playlist-read-private",
            "playlist-read-collaborative",
            "user-read-playback-state",
            "user-modify-playback-state",
            "user-read-currently-playing",
            "user-read-private"
        ).joinToString(" ")
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getClientId(): String {
        val saved = prefs.getString(KEY_CLIENT_ID, null)?.trim().orEmpty()
        return saved.ifBlank { BuildConfig.SPOTIFY_CLIENT_ID.trim() }
    }

    fun saveClientId(clientId: String) {
        prefs.edit().putString(KEY_CLIENT_ID, clientId.trim()).apply()
    }

    fun hasSession(): Boolean {
        return !prefs.getString(KEY_REFRESH_TOKEN, null).isNullOrBlank() ||
            !prefs.getString(KEY_ACCESS_TOKEN, null).isNullOrBlank()
    }

    fun launchLogin(activityContext: Context): Result<Unit> {
        val clientId = getClientId()
        if (clientId.isBlank()) {
            return Result.failure(
                IllegalStateException(
                    "Add your Spotify Client ID in Settings first (free to create at developer.spotify.com)."
                )
            )
        }

        val verifier = PkceHelper.generateCodeVerifier()
        val challenge = PkceHelper.generateCodeChallenge(verifier)
        val state = PkceHelper.generateState()

        prefs.edit()
            .putString(KEY_PENDING_VERIFIER, verifier)
            .putString(KEY_PENDING_STATE, state)
            .apply()

        val authUri = Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", SCOPES)
            .build()

        return try {
            val customTabs = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .build()
            customTabs.launchUrl(activityContext, authUri)
            Result.success(Unit)
        } catch (_: Exception) {
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, authUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                activityContext.startActivity(fallbackIntent)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(IllegalStateException("Could not open browser for Spotify sign-in: ${e.message}"))
            }
        }
    }

    suspend fun handleAuthCallback(callbackUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val error = callbackUri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Spotify sign-in cancelled: $error"))
        }

        val code = callbackUri.getQueryParameter("code")
        val returnedState = callbackUri.getQueryParameter("state")
        val expectedState = prefs.getString(KEY_PENDING_STATE, null)
        val verifier = prefs.getString(KEY_PENDING_VERIFIER, null)
        val clientId = getClientId()

        if (code.isNullOrBlank() || verifier.isNullOrBlank() || clientId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Missing Spotify authorization code or verifier."))
        }
        if (expectedState != null && returnedState != expectedState) {
            return@withContext Result.failure(IllegalStateException("OAuth state mismatch. Please try signing in again."))
        }

        val body = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", REDIRECT_URI)
            .add("client_id", clientId)
            .add("code_verifier", verifier)
            .build()

        exchangeToken(body)
    }

    suspend fun getValidAccessToken(): Result<String> = withContext(Dispatchers.IO) {
        val accessToken = prefs.getString(KEY_ACCESS_TOKEN, null)
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        if (!accessToken.isNullOrBlank() && System.currentTimeMillis() < expiresAt - 60_000L) {
            return@withContext Result.success(accessToken)
        }

        val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
        val clientId = getClientId()
        if (refreshToken.isNullOrBlank() || clientId.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Spotify session expired. Please reconnect."))
        }

        val body = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .add("client_id", clientId)
            .build()

        exchangeToken(body)
    }

    fun disconnect() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .remove(KEY_PENDING_VERIFIER)
            .remove(KEY_PENDING_STATE)
            .apply()
    }

    private fun exchangeToken(formBody: FormBody): Result<String> {
        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .post(formBody)
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = runCatching {
                        JSONObject(raw).optString("error_description").ifBlank {
                            JSONObject(raw).optString("error")
                        }
                    }.getOrDefault("")
                    return Result.failure(
                        IllegalStateException(
                            "Spotify auth failed (${response.code})${if (detail.isNotBlank()) ": $detail" else ""}"
                        )
                    )
                }

                val json = JSONObject(raw)
                val access = json.getString("access_token")
                val expiresInSec = json.optLong("expires_in", 3600L)
                val newRefresh = json.optString("refresh_token").takeIf { it.isNotBlank() }

                prefs.edit().apply {
                    putString(KEY_ACCESS_TOKEN, access)
                    putLong(KEY_EXPIRES_AT, System.currentTimeMillis() + expiresInSec * 1000L)
                    if (newRefresh != null) putString(KEY_REFRESH_TOKEN, newRefresh)
                    remove(KEY_PENDING_VERIFIER)
                    remove(KEY_PENDING_STATE)
                    apply()
                }
                Result.success(access)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Network error contacting Spotify: ${e.message}"))
        }
    }
}
