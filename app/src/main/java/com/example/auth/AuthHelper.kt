package com.example.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface GoogleAccountSignInResult {
    data class Success(
        val uid: String,
        val email: String,
        val displayName: String?
    ) : GoogleAccountSignInResult

    data object Cancelled : GoogleAccountSignInResult
    data class Error(val message: String) : GoogleAccountSignInResult
}

object AuthHelper {

    fun currentFirebaseUser(): FirebaseUser? = FirebaseAuth.getInstance().currentUser

    /**
     * Signs into Firebase Auth using Jetpack Credential Manager with Google Sign-In.
     * Uses only standard Google ID Sign-In (no sensitive Google Drive OAuth scopes),
     * so all users can sign in cleanly without GCP OAuth testing-mode restrictions.
     */
    suspend fun signInWithGoogle(context: Context): GoogleAccountSignInResult {
        val credentialManager = CredentialManager.create(context)
        val serverClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull().orEmpty()
        if (serverClientId.isBlank()) {
            return GoogleAccountSignInResult.Error("Google Sign-In client ID is missing in build configuration.")
        }

        // Primary interactive Sign-In with Google option (one option per request)
        val primaryOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(primaryOption)
            .build()

        val idTokenResult = try {
            val response = credentialManager.getCredential(context = context, request = primaryRequest)
            extractGoogleIdToken(response.credential)
        } catch (e: GetCredentialCancellationException) {
            return GoogleAccountSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            // Fallback to GetGoogleIdOption with filterByAuthorizedAccounts = false
            return signInWithGoogleIdOption(context, credentialManager, serverClientId, filterAuthorized = false)
        } catch (e: GetCredentialException) {
            Log.w("AuthHelper", "GetSignInWithGoogleOption error (${e.type}): ${e.message}")
            return signInWithGoogleIdOption(context, credentialManager, serverClientId, filterAuthorized = false)
        } catch (e: Exception) {
            Log.e("AuthHelper", "Unexpected credential error", e)
            return GoogleAccountSignInResult.Error(e.localizedMessage ?: "Google Sign-In failed.")
        }

        return completeFirebaseSignIn(idTokenResult)
    }

    /**
     * Silent sign-in check on startup for authorized accounts when user was not signed in yet.
     */
    suspend fun trySilentGoogleSignIn(context: Context): GoogleAccountSignInResult? {
        val current = FirebaseAuth.getInstance().currentUser
        if (current != null && !current.isAnonymous) {
            return GoogleAccountSignInResult.Success(
                uid = current.uid,
                email = current.email.orEmpty(),
                displayName = current.displayName
            )
        }
        val serverClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull().orEmpty()
        if (serverClientId.isBlank()) return null
        val credentialManager = CredentialManager.create(context)
        return try {
            val idOption = GetGoogleIdOption.Builder()
                .setServerClientId(serverClientId)
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()
            val req = GetCredentialRequest.Builder().addCredentialOption(idOption).build()
            val response = credentialManager.getCredential(context = context, request = req)
            val token = extractGoogleIdToken(response.credential)
            if (token != null) completeFirebaseSignIn(token) else null
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun signInWithGoogleIdOption(
        context: Context,
        credentialManager: CredentialManager,
        serverClientId: String,
        filterAuthorized: Boolean
    ): GoogleAccountSignInResult {
        return try {
            val idOption = GetGoogleIdOption.Builder()
                .setServerClientId(serverClientId)
                .setFilterByAuthorizedAccounts(filterAuthorized)
                .setAutoSelectEnabled(false)
                .build()
            val req = GetCredentialRequest.Builder().addCredentialOption(idOption).build()
            val response = credentialManager.getCredential(context = context, request = req)
            val token = extractGoogleIdToken(response.credential)
                ?: return GoogleAccountSignInResult.Error("Invalid Google credential received.")
            completeFirebaseSignIn(token)
        } catch (e: GetCredentialCancellationException) {
            GoogleAccountSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            GoogleAccountSignInResult.Error("No Google account found on this device. Please add a Google account in Android Settings.")
        } catch (e: GetCredentialException) {
            GoogleAccountSignInResult.Error(e.localizedMessage ?: "Google Sign-In unavailable.")
        } catch (e: Exception) {
            GoogleAccountSignInResult.Error(e.localizedMessage ?: "Google Sign-In failed.")
        }
    }

    private fun extractGoogleIdToken(credential: androidx.credentials.Credential): GoogleIdTokenCredential? {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return GoogleIdTokenCredential.createFrom(credential.data)
        }
        return null
    }

    private suspend fun completeFirebaseSignIn(googleCred: GoogleIdTokenCredential?): GoogleAccountSignInResult {
        if (googleCred == null || googleCred.idToken.isBlank()) {
            return GoogleAccountSignInResult.Error("Could not obtain Google ID token.")
        }
        return try {
            val authCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = FirebaseAuth.getInstance().signInWithCredential(authCred).await()
            val user = authResult.user
                ?: return GoogleAccountSignInResult.Error("Firebase sign-in returned no user.")
            GoogleAccountSignInResult.Success(
                uid = user.uid,
                email = user.email ?: googleCred.id,
                displayName = user.displayName ?: googleCred.displayName
            )
        } catch (e: Exception) {
            Log.e("AuthHelper", "Firebase signInWithCredential failed", e)
            GoogleAccountSignInResult.Error(e.localizedMessage ?: "Cloud sign-in failed.")
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                FirebaseAuth.getInstance().signOut()
            } catch (e: Exception) {
                Log.w("AuthHelper", "Firebase signOut warning: ${e.message}")
            }
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("AuthHelper", "CredentialManager clearCredentialState warning: ${e.message}")
            }
        }
    }
}
