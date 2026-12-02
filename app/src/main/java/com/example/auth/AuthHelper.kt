package com.example.auth

import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface GoogleAccountSignInResult {
    data class Success(val email: String, val displayName: String?) : GoogleAccountSignInResult
    data class FallbackToAccountPicker(val reason: String) : GoogleAccountSignInResult
}

object AuthHelper {

    /**
     * Attempts Google Sign-In via Jetpack Credential Manager first, and signals fallback
     * to Android's native AccountManager Google picker if Credential Manager is blocked
     * (e.g., OAuth testing mode or unavailable Play Services credentials).
     */
    suspend fun signInWithGoogle(context: Context): GoogleAccountSignInResult {
        val credentialManager = CredentialManager.create(context)
        val serverClientId = runCatching {
            val resId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resId != 0) context.getString(resId) else ""
        }.getOrNull().orEmpty()

        if (serverClientId.isBlank()) {
            return GoogleAccountSignInResult.FallbackToAccountPicker("Missing web client ID")
        }

        // 1. Try SignInWithGoogleOption
        try {
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val req = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val response = credentialManager.getCredential(context = context, request = req)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                if (googleCred.id.isNotBlank()) {
                    return GoogleAccountSignInResult.Success(
                        email = googleCred.id,
                        displayName = googleCred.displayName
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("AuthHelper", "SignInWithGoogleOption fallback: ${e.message}")
        }

        // 2. Try GetGoogleIdOption (auto-select / existing Google credentials)
        try {
            val idOption = GetGoogleIdOption.Builder()
                .setServerClientId(serverClientId)
                .setFilterByAuthorizedAccounts(false)
                .build()
            val req = GetCredentialRequest.Builder().addCredentialOption(idOption).build()
            val response = credentialManager.getCredential(context = context, request = req)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                if (googleCred.id.isNotBlank()) {
                    return GoogleAccountSignInResult.Success(
                        email = googleCred.id,
                        displayName = googleCred.displayName
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("AuthHelper", "GetGoogleIdOption fallback: ${e.message}")
            return GoogleAccountSignInResult.FallbackToAccountPicker(
                e.localizedMessage ?: "Falling back to device Google account picker"
            )
        }

        return GoogleAccountSignInResult.FallbackToAccountPicker("Select a Google account from device")
    }

    /**
     * Zero-permission Android system Google Account picker — works on all devices and never
     * triggers GCP OAuth "app is currently being tested" verification blocks.
     */
    @Suppress("DEPRECATION")
    fun createGoogleAccountPickerIntent(): Intent =
        AccountManager.newChooseAccountIntent(
            null,
            null,
            arrayOf("com.google"),
            null,
            null,
            null,
            null
        )

    fun clearCredentialState(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("AuthHelper", "Failed to clear credential state: ${e.message}")
                } finally {
                    onComplete()
                }
            }
        }
    }
}
