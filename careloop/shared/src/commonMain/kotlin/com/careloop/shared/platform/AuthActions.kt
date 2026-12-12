package com.careloop.shared.platform

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.GoogleAuthProvider
import dev.gitlive.firebase.auth.OAuthProvider
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Giriş sonucu: başarı, kullanıcı iptali ya da hata iletisi. */
sealed interface SignInOutcome {
    data object Success : SignInOutcome
    data object Cancelled : SignInOutcome
    data class Failed(val message: String) : SignInOutcome
}

/** Google ve Apple ile giriş: kimlik jetonları Swift köprüsünden alınır, Firebase Auth ile oturum açılır. */
object AuthActions {
    private val _signInName = MutableStateFlow("")
    /** Apple/Google'ın verdiği ad soyad; kayıt formunu otomatik doldurmak için. */
    val signInName: StateFlow<String> = _signInName
    suspend fun signInWithGoogle(): SignInOutcome {
        val bridge = Host.bridge ?: return SignInOutcome.Failed("unavailable")
        val (idToken, accessToken, error) = suspendCancellableCoroutine<Triple<String?, String?, String?>> { c ->
            bridge.googleSignIn { id, access, err -> c.resume(Triple(id, access, err)) }
        }
        if (idToken == null) return if (error == null || error == "cancelled") SignInOutcome.Cancelled else SignInOutcome.Failed(error)
        return runCatching {
            val r = Firebase.auth.signInWithCredential(GoogleAuthProvider.credential(idToken, accessToken))
            r.user?.displayName?.takeIf { it.isNotBlank() }?.let { _signInName.value = it }
            SignInOutcome.Success
        }.getOrElse { SignInOutcome.Failed(it.message ?: "auth_failed") }
    }

    suspend fun signInWithApple(): SignInOutcome {
        val bridge = Host.bridge ?: return SignInOutcome.Failed("unavailable")
        val result = suspendCancellableCoroutine<List<String?>> { c ->
            bridge.appleSignIn { id, nonce, name, err -> c.resume(listOf(id, nonce, name, err)) }
        }
        val (idToken, rawNonce, fullName, error) = result
        if (!fullName.isNullOrBlank()) _signInName.value = fullName
        if (idToken == null || rawNonce == null) return if (error == null || error == "cancelled") SignInOutcome.Cancelled else SignInOutcome.Failed(error)
        return runCatching {
            val auth = Firebase.auth
            auth.signInWithCredential(OAuthProvider.credential(providerId = "apple.com", idToken = idToken, rawNonce = rawNonce))
            // Apple adı yalnız ilk girişte verir; boşsa profil adı ayarlanır
            val user = auth.currentUser
            if (user != null && user.displayName.isNullOrBlank() && !fullName.isNullOrBlank()) {
                runCatching { user.updateProfile(displayName = fullName) }
            }
            SignInOutcome.Success
        }.getOrElse { SignInOutcome.Failed(it.message ?: "auth_failed") }
    }

    suspend fun signOut() {
        runCatching { Host.bridge?.googleSignOut() }
        runCatching { Firebase.auth.signOut() }
    }
}
