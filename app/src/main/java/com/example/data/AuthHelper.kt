package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object PendingRegistration {
    @Volatile var displayName: String? = null
    @Volatile var usernameTag: String? = null
}

private const val USERNAME_AUTH_DOMAIN = "majlis.app"

/**
 * Converts a raw username (e.g. "ahmed_99") to a Firebase Auth email,
 * or keeps a valid email address as-is.
 */
fun normalizeAuthEmail(input: String): Result<Pair<String, String>> {
    val trimmed = input.trim().lowercase()
    if (trimmed.isEmpty()) {
        return Result.failure(IllegalArgumentException("يرجى إدخال اسم المستخدم أو البريد الإلكتروني"))
    }
    return if (trimmed.contains("@")) {
        if (!Regex("^[a-z0-9._%+\\-]+@[a-z0-9.\\-]+\\.[a-z]{2,}$").matches(trimmed)) {
            Result.failure(IllegalArgumentException("صيغة البريد الإلكتروني غير صحيحة"))
        } else {
            val tag = trimmed.substringBefore("@").replace(Regex("[^a-z0-9_]"), "").take(24).ifBlank { "member" }
            Result.success(trimmed to tag)
        }
    } else {
        if (!Regex("^[a-z0-9_.-]{3,24}$").matches(trimmed)) {
            Result.failure(IllegalArgumentException("اسم المستخدم يجب أن يكون 3 إلى 24 حرفاً إنجليزياً أو أرقاماً بدون مسافات"))
        } else {
            val cleanTag = trimmed.replace(Regex("[^a-z0-9_]"), "_").take(24)
            Result.success("$trimmed@$USERNAME_AUTH_DOMAIN" to cleanTag)
        }
    }
}

private fun mapArabicAuthError(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode
    return when (code) {
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "تسجيل الدخول بكلمة المرور غير مفعّل بعد في Firebase Console (Authentication ← Sign-in method ← Email/Password)."
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
            "اسم المستخدم أو كلمة المرور غير صحيحة"
        "ERROR_EMAIL_ALREADY_IN_USE" ->
            "اسم المستخدم أو البريد مسجّل مسبقاً، جرّب تسجيل الدخول"
        "ERROR_WEAK_PASSWORD" ->
            "كلمة المرور ضعيفة، يجب أن تكون 6 أحرف على الأقل"
        "ERROR_INVALID_EMAIL" ->
            "صيغة اسم المستخدم أو البريد غير صحيحة"
        "ERROR_TOO_MANY_REQUESTS" ->
            "محاولات كثيرة متتالية، يرجى المحاولة بعد قليل"
        "ERROR_NETWORK_REQUEST_FAILED" ->
            "تحقق من اتصال الإنترنت ثم أعد المحاولة"
        else -> e.localizedMessage ?: "تعذّر إتمام العملية"
    }
}

fun signInWithUsernameOrEmail(
    usernameOrEmail: String,
    password: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val normalized = normalizeAuthEmail(usernameOrEmail).getOrElse {
        onError(it.message ?: "اسم المستخدم غير صالح")
        return
    }
    if (password.length < 6) {
        onError("كلمة المرور يجب أن تكون 6 أحرف على الأقل")
        return
    }
    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(normalized.first, password).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Email/password sign-in failed: ${e.message}")
            onError(mapArabicAuthError(e))
        }
    }
}

fun registerWithUsernameAndPassword(
    displayName: String,
    usernameOrEmail: String,
    password: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanDisplay = displayName.trim().take(50)
    if (cleanDisplay.length < 2) {
        onError("يرجى إدخال الاسم الظاهر (حرفين على الأقل)")
        return
    }
    val normalized = normalizeAuthEmail(usernameOrEmail).getOrElse {
        onError(it.message ?: "اسم المستخدم غير صالح")
        return
    }
    if (password.length < 6) {
        onError("كلمة المرور يجب أن تكون 6 أحرف على الأقل")
        return
    }
    scope.launch {
        try {
            PendingRegistration.displayName = cleanDisplay
            PendingRegistration.usernameTag = normalized.second
            val result = Firebase.auth.createUserWithEmailAndPassword(normalized.first, password).await()
            result.user?.updateProfile(
                UserProfileChangeRequest.Builder()
                    .setDisplayName(cleanDisplay)
                    .build()
            )?.await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PendingRegistration.displayName = null
            PendingRegistration.usernameTag = null
            Log.w("Auth", "Email/password registration failed: ${e.message}")
            onError(mapArabicAuthError(e))
        }
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        onAuthError("تعذر فتح تسجيل الدخول بدون نافذة نشطة")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("إعدادات تسجيل الدخول بحساب Google غير مكتملة")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("نوع بيانات الاعتماد غير مدعوم")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "فشل تسجيل الدخول بحساب Google")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeSignOut: () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
