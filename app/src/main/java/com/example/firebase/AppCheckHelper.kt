package com.example.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProvider
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val APP_CHECK_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val APP_CHECK_TOKEN_KEY = "com.google.firebase.appcheck.APP_CHECK_TOKEN"
private const val APP_CHECK_TOKEN_TYPE_KEY = "com.google.firebase.appcheck.TOKEN_TYPE"
private const val HAS_INJECTED_DEBUG_TOKEN_KEY = "ai_studio_injected_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

// DefaultFirebaseAppCheck returns this base64 JSON `{"error":"UNKNOWN_ERROR"}` when a provider fails
internal const val APP_CHECK_ERROR_SENTINEL_TOKEN = "eyJlcnJvciI6IlVOS05PV05fRVJST1IifQ=="

private enum class ActiveProviderMode {
    NONE,
    DEBUG_INJECTED,
    DEBUG_FALLBACK,
    RECAPTCHA
}

@Volatile
private var activeProviderMode: ActiveProviderMode = ActiveProviderMode.NONE

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }

        val firebaseApp = FirebaseApp.getInstance()
        val persistenceKey = firebaseApp.persistenceKey
        val appCheck = FirebaseAppCheck.getInstance()
        val siteKey = resolveRecaptchaSiteKey(appContext)

        if (BuildConfig.DEBUG) {
            val debugPrefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()

            if (!intentDebugToken.isNullOrEmpty()) {
                val previousSecret = debugPrefs.getString(DEBUG_SECRET_KEY, null)
                val switchingOrNewToken =
                    activeProviderMode != ActiveProviderMode.DEBUG_INJECTED || previousSecret != intentDebugToken

                // Synchronous commit() ensures the debug secret is persisted before provider initialization
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, intentDebugToken)
                    .putBoolean(HAS_INJECTED_DEBUG_TOKEN_KEY, true)
                    .commit()

                if (switchingOrNewToken) {
                    resetAppCheckCaches(appContext, persistenceKey, appCheck)
                    syncDebugProviderSecretIfCached(firebaseApp, intentDebugToken)
                }

                appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                activeProviderMode = ActiveProviderMode.DEBUG_INJECTED
                Log.d(TAG, "DebugAppCheckProviderFactory installed with Intent debug secret.")
            } else {
                val hasInjectedToken = debugPrefs.getBoolean(HAS_INJECTED_DEBUG_TOKEN_KEY, false)
                val savedSecret = debugPrefs.getString(DEBUG_SECRET_KEY, null)

                if (hasInjectedToken && !savedSecret.isNullOrEmpty()) {
                    if (activeProviderMode != ActiveProviderMode.DEBUG_INJECTED) {
                        if (activeProviderMode != ActiveProviderMode.NONE) {
                            resetAppCheckCaches(appContext, persistenceKey, appCheck)
                        }
                        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                        activeProviderMode = ActiveProviderMode.DEBUG_INJECTED
                        Log.d(TAG, "DebugAppCheckProviderFactory installed with saved Intent debug secret.")
                    }
                } else {
                    // Clear any stale auto-generated unregistered UUID from prior runs and use reCAPTCHA Enterprise
                    // so sideloaded debug APKs on real devices obtain a genuine valid App Check token.
                    if (!savedSecret.isNullOrEmpty()) {
                        debugPrefs.edit().remove(DEBUG_SECRET_KEY).commit()
                    }
                    if (!siteKey.isNullOrBlank()) {
                        if (activeProviderMode != ActiveProviderMode.RECAPTCHA) {
                            if (activeProviderMode != ActiveProviderMode.NONE) {
                                resetAppCheckCaches(appContext, persistenceKey, appCheck)
                            }
                            appCheck.installAppCheckProviderFactory(
                                ResilientRecaptchaAppCheckProviderFactory(siteKey)
                            )
                            activeProviderMode = ActiveProviderMode.RECAPTCHA
                            Log.d(TAG, "ResilientRecaptchaAppCheckProviderFactory installed (no Intent debug token).")
                        }
                    } else {
                        Log.w(TAG, "No debug token or recaptcha_site_key; falling back to DebugAppCheckProviderFactory.")
                        appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
                        activeProviderMode = ActiveProviderMode.DEBUG_FALLBACK
                    }
                }
            }
        } else {
            if (!siteKey.isNullOrBlank()) {
                if (activeProviderMode != ActiveProviderMode.RECAPTCHA) {
                    appCheck.installAppCheckProviderFactory(
                        ResilientRecaptchaAppCheckProviderFactory(siteKey)
                    )
                    activeProviderMode = ActiveProviderMode.RECAPTCHA
                    Log.d(TAG, "ResilientRecaptchaAppCheckProviderFactory installed.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found or blank in package.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

/**
 * Acquires and validates a genuine Firebase App Check token before Firebase AI calls,
 * surfacing the authentic provider exception rather than allowing Firebase AI's header
 * provider to silently send `APP_CHECK_ERROR_SENTINEL_TOKEN` (`eyJlcnJvciI6...`).
 */
suspend fun verifyAppCheckToken(context: Context? = null): Result<String> {
    if (context != null && activeProviderMode == ActiveProviderMode.NONE) {
        configureAppCheck(context, null)
    }
    val appCheck = runCatching { FirebaseAppCheck.getInstance() }.getOrElse { err ->
        return Result.failure(IllegalStateException("FirebaseAppCheck unavailable: ${err.localizedMessage}", err))
    }

    val firstAttempt = try {
        val tokenObj = withTimeout(15_000L) {
            appCheck.getAppCheckToken(false).await()
        }
        val tokenStr = tokenObj.token
        if (isValidNonSentinelToken(tokenStr)) {
            return Result.success(tokenStr)
        }
        IllegalStateException("App Check returned an invalid placeholder token (${describeProviderMode()}).")
    } catch (e: CancellationException) {
        if (e is TimeoutCancellationException) {
            IllegalStateException("App Check token request timed out (${describeProviderMode()}).", e)
        } else {
            throw e
        }
    } catch (e: Exception) {
        e
    }

    Log.w(TAG, "Initial App Check token fetch failed (${describeProviderMode()}): ${firstAttempt.localizedMessage}", firstAttempt)

    return try {
        val refreshed = withTimeout(15_000L) {
            appCheck.getAppCheckToken(true).await()
        }
        val refreshedToken = refreshed.token
        if (isValidNonSentinelToken(refreshedToken)) {
            Result.success(refreshedToken)
        } else {
            Result.failure(
                IllegalStateException(
                    "App Check attestation returned invalid token (${describeProviderMode()}).",
                    firstAttempt
                )
            )
        }
    } catch (e: CancellationException) {
        if (e is TimeoutCancellationException) {
            Result.failure(
                IllegalStateException(
                    "App Check timed out while refreshing token (${describeProviderMode()}).",
                    e
                )
            )
        } else {
            throw e
        }
    } catch (e: Exception) {
        Log.e(TAG, "Forced App Check token refresh failed (${describeProviderMode()}): ${e.localizedMessage}", e)
        Result.failure(
            IllegalStateException(
                buildString {
                    append(e.localizedMessage ?: e.javaClass.simpleName)
                    append(" [")
                    append(describeProviderMode())
                    append("]")
                },
                e
            )
        )
    }
}

internal fun isValidNonSentinelToken(token: String?): Boolean =
    !token.isNullOrBlank() && token != APP_CHECK_ERROR_SENTINEL_TOKEN

private fun describeProviderMode(): String = when (activeProviderMode) {
    ActiveProviderMode.DEBUG_INJECTED -> "Debug Token"
    ActiveProviderMode.DEBUG_FALLBACK -> "Debug Fallback"
    ActiveProviderMode.RECAPTCHA -> "reCAPTCHA Enterprise"
    ActiveProviderMode.NONE -> "Uninitialized"
}

private fun resetAppCheckCaches(
    appContext: Context,
    persistenceKey: String,
    appCheck: FirebaseAppCheck
) {
    runCatching {
        appContext.getSharedPreferences("$APP_CHECK_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
            .edit()
            .remove(APP_CHECK_TOKEN_KEY)
            .remove(APP_CHECK_TOKEN_TYPE_KEY)
            .commit()
    }
    runCatching {
        val resetMethod = appCheck.javaClass.getMethod("resetAppCheckState")
        resetMethod.invoke(appCheck)
    }
}

private fun syncDebugProviderSecretIfCached(firebaseApp: FirebaseApp, newSecret: String) {
    runCatching {
        val providerClass = Class.forName("com.google.firebase.appcheck.debug.internal.DebugAppCheckProvider")
        val existingProvider = firebaseApp.get(providerClass) ?: return
        val field = providerClass.getDeclaredField("debugSecretTask")
        field.isAccessible = true
        field.set(existingProvider, com.google.android.gms.tasks.Tasks.forResult(newSecret))
    }
}

/**
 * Wraps [RecaptchaAppCheckProviderFactory] so that:
 * 1. `Recaptcha.fetchTaskClient` is initialized lazily on first token request rather than racing cold-start
 *    network/Play Services state during `MainActivity.onCreate()`.
 * 2. If `Recaptcha.fetchTaskClient` previously failed (e.g. device was briefly offline), the failed
 *    `recaptchaTasksClientTask` inside `RecaptchaAppCheckProvider` is cleared and re-initialized before
 *    fetching the token instead of staying permanently poisoned for the process lifetime.
 */
private class ResilientRecaptchaAppCheckProviderFactory(
    private val siteKey: String
) : AppCheckProviderFactory {

    override fun create(firebaseApp: FirebaseApp): AppCheckProvider {
        return LazyRetryRecaptchaProvider(firebaseApp, siteKey)
    }
}

private class LazyRetryRecaptchaProvider(
    private val firebaseApp: FirebaseApp,
    private val siteKey: String
) : AppCheckProvider {

    private val lock = Any()

    @Volatile
    private var delegate: AppCheckProvider? = null

    private fun getOrResetDelegateIfPreviouslyFailed(): AppCheckProvider {
        synchronized(lock) {
            val current = delegate ?: RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                .create(firebaseApp)
                .also { delegate = it }

            resetFailedRecaptchaClientIfNeeded(current)
            return current
        }
    }

    override fun getToken(): Task<AppCheckToken> {
        val provider = getOrResetDelegateIfPreviouslyFailed()
        return provider.getToken().continueWithTask { task ->
            if (!task.isSuccessful && resetFailedRecaptchaClientIfNeeded(provider)) {
                Log.w(TAG, "Recovering from failed RecaptchaTasksClient initialization; retrying once.")
                provider.getToken()
            } else {
                task
            }
        }
    }

    override fun getLimitedUseToken(): Task<AppCheckToken> {
        val provider = getOrResetDelegateIfPreviouslyFailed()
        return provider.getLimitedUseToken().continueWithTask { task ->
            if (!task.isSuccessful && resetFailedRecaptchaClientIfNeeded(provider)) {
                Log.w(TAG, "Recovering from failed RecaptchaTasksClient initialization; retrying once.")
                provider.getLimitedUseToken()
            } else {
                task
            }
        }
    }

    private fun resetFailedRecaptchaClientIfNeeded(provider: AppCheckProvider): Boolean {
        return runCatching {
            val field = provider.javaClass.getDeclaredField("recaptchaTasksClientTask")
            field.isAccessible = true
            val existingTask = field.get(provider) as? Task<*>
            if (existingTask != null && existingTask.isComplete && !existingTask.isSuccessful) {
                field.set(provider, null)
                val initMethod = provider.javaClass.getMethod("initializeRecaptchaClient")
                initMethod.invoke(provider)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
    if (resId == 0) return null
    return context.getString(resId).takeIf { it.isNotBlank() }
}
