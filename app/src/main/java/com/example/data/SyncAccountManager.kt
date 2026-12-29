package com.example.data

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "SyncAccountManager"
private const val SYNC_APP_NAME = "NewsReelDataSync"

data class SyncAccountState(
    val loginEmail: String = "",
    val loginUid: String = "",
    val syncEmail: String = "",
    val syncUid: String = "",
    val isSeparateAccount: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncLabel: String = ""
) {
    val activeSyncEmail: String
        get() = if (isSeparateAccount && syncEmail.isNotBlank()) syncEmail else loginEmail
}

/**
 * Allows users to keep their App Login Google account and Data Sync Google account
 * either identical (default) or separate using a secondary named FirebaseApp instance.
 * Both sessions obey the exact same per-user Firestore ownership security rules.
 */
class SyncAccountManager(private val appContext: Context) {
    private val primaryAuth: FirebaseAuth = Firebase.auth

    private val syncApp: FirebaseApp by lazy {
        FirebaseApp.getApps(appContext).firstOrNull { it.name == SYNC_APP_NAME }
            ?: FirebaseApp.initializeApp(appContext, FirebaseApp.getInstance().options, SYNC_APP_NAME)
    }

    val syncAuth: FirebaseAuth by lazy { FirebaseAuth.getInstance(syncApp) }
    val syncFirestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(syncApp, appContext.getString(R.string.firestore_database_id))
    }

    private val _state = MutableStateFlow(SyncAccountState())
    val state: StateFlow<SyncAccountState> = _state.asStateFlow()

    init {
        refreshState()
    }

    fun refreshState() {
        _state.value = buildCurrentState(_state.value.lastSyncLabel, _state.value.isSyncing)
    }

    private fun existingSeparateAuth(): FirebaseAuth? {
        return runCatching {
            val app = FirebaseApp.getApps(appContext).firstOrNull { it.name == SYNC_APP_NAME }
                ?: return null
            FirebaseAuth.getInstance(app)
        }.getOrNull()
    }

    private fun buildCurrentState(
        lastLabel: String = "",
        isSyncing: Boolean = false
    ): SyncAccountState {
        val loginUser = runCatching { primaryAuth.currentUser }.getOrNull()
        val separateUser = runCatching { existingSeparateAuth()?.currentUser }.getOrNull()
        val isSeparate = separateUser != null && separateUser.uid != loginUser?.uid
        return SyncAccountState(
            loginEmail = loginUser?.email.orEmpty(),
            loginUid = loginUser?.uid.orEmpty(),
            syncEmail = if (isSeparate) separateUser?.email.orEmpty() else loginUser?.email.orEmpty(),
            syncUid = if (isSeparate) separateUser?.uid.orEmpty() else loginUser?.uid.orEmpty(),
            isSeparateAccount = isSeparate,
            isSyncing = isSyncing,
            lastSyncLabel = lastLabel
        )
    }

    suspend fun connectSeparateSyncAccount(
        activityContext: Context,
        credentialManager: CredentialManager
    ): Result<String> {
        val activity = activityContext.findActivity()
            ?: return Result.failure(IllegalStateException("Open from an active screen to choose a Google account."))
        val clientId = try {
            activityContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return Result.failure(IllegalStateException("Google Sign-In configuration is missing."))
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = syncAuth.signInWithCredential(
                    GoogleAuthProvider.getCredential(idToken, null)
                ).await()
                val email = authResult.user?.email.orEmpty().ifBlank { "Google Account" }
                _state.value = buildCurrentState("Connected")
                Result.success(email)
            } else {
                Result.failure(IllegalStateException("Unexpected credential type received."))
            }
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Account selection cancelled."))
        } catch (_: NoCredentialException) {
            Result.failure(IllegalStateException("No Google account found on this device."))
        } catch (e: GetCredentialException) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to pick sync account."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Separate sync sign-in failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Could not connect sync account."))
        }
    }

    suspend fun useSameAsLoginAccount() {
        withContext(NonCancellable) {
            runCatching { syncAuth.signOut() }
        }
        _state.value = buildCurrentState("Matched Login Account")
    }

    suspend fun syncShortsToTarget(shorts: List<ShortProject>): Result<Int> {
        val current = buildCurrentState(_state.value.lastSyncLabel)
        if (!current.isSeparateAccount) {
            _state.value = current.copy(lastSyncLabel = "Live synced (${shorts.size} projects)")
            return Result.success(shorts.size)
        }
        val targetUid = existingSeparateAuth()?.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Connect a Google sync account first."))

        _state.value = current.copy(isSyncing = true)
        return try {
            val targetRepo = StudioRepository(db = syncFirestore, context = appContext, auth = syncAuth)
            var count = 0
            for (short in shorts) {
                val res = targetRepo.createShort(short.copy(userId = targetUid))
                if (res.isSuccess) count++
            }
            val label = "Synced $count/${shorts.size} project(s)"
            _state.value = buildCurrentState(label, isSyncing = false)
            Result.success(count)
        } catch (e: CancellationException) {
            _state.value = _state.value.copy(isSyncing = false)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Sync failed", e)
            _state.value = _state.value.copy(isSyncing = false)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Cloud sync failed."))
        }
    }
}
