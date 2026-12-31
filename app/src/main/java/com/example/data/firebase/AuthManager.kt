package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class AuthUser(
    val uid: String,
    val email: String?,
    val displayName: String,
    val photoUrl: String?,
    val emailVerified: Boolean,
)

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val user: AuthUser) : AuthState
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class AuthManager(private val appContext: Context) {

    private val auth: FirebaseAuth = Firebase.auth
    private val credentialManager: CredentialManager = CredentialManager.create(appContext)

    private val _authState = MutableStateFlow<AuthState>(
        auth.currentUser?.toAuthUser()?.let { AuthState.SignedIn(it) } ?: AuthState.SignedOut,
    )
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    val currentUser: AuthUser?
        get() = auth.currentUser?.toAuthUser()

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser?.toAuthUser()
        _authState.value = if (user != null) AuthState.SignedIn(user) else AuthState.SignedOut
    }

    init {
        auth.addAuthStateListener(authListener)
    }

    fun cleanup() {
        auth.removeAuthStateListener(authListener)
    }

    private fun webClientId(): String {
        val id = appContext.getString(R.string.default_web_client_id)
        require(id.isNotBlank()) { "Missing default_web_client_id resource from google-services.json" }
        return id
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<AuthUser> {
        val activity = activityContext.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to locate Activity for Google Sign-In"))
        return try {
            val googleOption = GetSignInWithGoogleOption.Builder(webClientId()).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()
            val response = credentialManager.getCredential(
                request = request,
                context = activity,
            )
            exchangeGoogleCredential(response.credential)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "User cancelled Google Sign-In", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    suspend fun trySilentGoogleSignIn(activityContext: Context): Result<AuthUser?> {
        if (auth.currentUser != null) {
            return Result.success(auth.currentUser?.toAuthUser())
        }
        val activity = activityContext.findActivity() ?: return Result.success(null)
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId())
                .setFilterByAuthorizedAccounts(true)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val response = credentialManager.getCredential(
                request = request,
                context = activity,
            )
            exchangeGoogleCredential(response.credential).map { it }
        } catch (_: NoCredentialException) {
            Result.success(null)
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Silent Google Sign-In dismissed", e)
            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google Sign-In unavailable", e)
            Result.success(null)
        }
    }

    private suspend fun exchangeGoogleCredential(credential: androidx.credentials.Credential): Result<AuthUser> {
        return try {
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(
                    googleIdTokenCredential.idToken,
                    null,
                )
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user?.toAuthUser()
                    ?: return Result.failure(IllegalStateException("Firebase returned null user"))
                _authState.value = AuthState.SignedIn(user)
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unexpected credential type returned by Google Sign-In"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase credential exchange failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state", e)
            }
            auth.signOut()
            _authState.value = AuthState.SignedOut
        }
    }

    private fun FirebaseUser.toAuthUser(): AuthUser = AuthUser(
        uid = uid,
        email = email,
        displayName = displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore('@') ?: "SwiftDrop User",
        photoUrl = photoUrl?.toString(),
        emailVerified = isEmailVerified,
    )

    companion object {
        private const val TAG = "Auth"
    }
}
