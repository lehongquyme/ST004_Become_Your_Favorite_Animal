package com.tqascend.becomeanimal.app.data

import android.app.Activity
import android.content.Context
import androidx.annotation.StringRes
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.util.TownPrefs

/** Lỗi đăng nhập kèm câu thông báo thân thiện cho bé/phụ huynh. */
class AccountError(@StringRes val msg: Int, cause: Throwable? = null) : Exception(cause)

/** Tài khoản: email + mật khẩu hoặc Google (Firebase Auth). */
object Account {
    fun email(ctx: Context): String? = FirebaseHub.auth(ctx)?.currentUser?.email
    fun isLoggedIn(ctx: Context): Boolean = FirebaseHub.auth(ctx)?.currentUser?.let { !it.isAnonymous } == true

    private fun map(e: Throwable): AccountError = when (e) {
        is AccountError -> e
        is FirebaseNetworkException -> AccountError(R.string.acc_err_network, e)
        is FirebaseAuthException -> AccountError(
            when (e.errorCode) {
                "ERROR_INVALID_EMAIL" -> R.string.acc_err_email
                "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" -> R.string.acc_err_wrong
                "ERROR_EMAIL_ALREADY_IN_USE" -> R.string.acc_err_exists
                "ERROR_WEAK_PASSWORD" -> R.string.acc_err_weak
                "ERROR_TOO_MANY_REQUESTS" -> R.string.acc_err_many
                "ERROR_REQUIRES_RECENT_LOGIN" -> R.string.acc_err_recent
                "ERROR_OPERATION_NOT_ALLOWED" -> R.string.acc_err_disabled
                "ERROR_USER_DISABLED" -> R.string.acc_err_user_disabled
                else -> R.string.acc_err_generic
            }, e
        )
        // Đăng nhập Google (Credential Manager)
        is GetCredentialCancellationException -> AccountError(R.string.acc_err_cancel, e)
        is GetCredentialInterruptedException -> AccountError(R.string.acc_err_generic, e)
        // máy chưa có tài khoản Google nào
        is NoCredentialException -> AccountError(R.string.acc_err_no_google, e)
        // còn lại thường là chưa thêm SHA-1 của bản cài (vd. khoá ký của CH Play) vào Firebase → "Developer console is not set up correctly"
        is GetCredentialException -> AccountError(R.string.acc_err_google_setup, e)
        else -> AccountError(R.string.acc_err_generic, e)
    }

    private suspend fun <T> guard(block: suspend () -> T): T = try { block() } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException && e !is GetCredentialException) throw e
        val err = map(e)
        // ghi lý do thật vào logcat + Analytics để biết lỗi khi đã lên CH Play
        android.util.Log.w("Account", "auth error: ${e.javaClass.simpleName} ${(e as? FirebaseAuthException)?.errorCode.orEmpty()} ${(e as? GetCredentialException)?.type.orEmpty()}", e)
        if (err.msg != R.string.acc_err_cancel) com.tqascend.becomeanimal.app.util.Analytics.log(
            "account_error", ((e as? FirebaseAuthException)?.errorCode ?: e.javaClass.simpleName).take(90)
        )
        throw err
    }

    private fun auth(ctx: Context) = FirebaseHub.auth(ctx) ?: throw AccountError(R.string.acc_err_generic)

    suspend fun register(ctx: Context, email: String, pass: String, nick: String) = guard {
        auth(ctx).createUserWithEmailAndPassword(email.trim(), pass).await()
        TownPrefs.setNick(ctx, nick)
        Cloud.pull(ctx)
    }

    suspend fun login(ctx: Context, email: String, pass: String) = guard {
        auth(ctx).signInWithEmailAndPassword(email.trim(), pass).await()
        Cloud.pull(ctx)
    }

    suspend fun resetPassword(ctx: Context, email: String) = guard {
        auth(ctx).sendPasswordResetEmail(email.trim()).await()
    }

    /** Đăng nhập Google. Cần SHA-1 đã thêm trên Firebase và google-services.json có OAuth client (default_web_client_id). */
    suspend fun google(activity: Activity) = guard {
        val idRes = activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
        if (idRes == 0 || FirebaseHub.emulator) throw AccountError(R.string.acc_err_google_setup)
        val option = GetSignInWithGoogleOption.Builder(activity.getString(idRes)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val result = CredentialManager.create(activity).getCredential(activity, request)
        val cred = result.credential
        if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) throw AccountError(R.string.acc_err_generic)
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        auth(activity).signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        Cloud.pull(activity)
    }

    suspend fun logout(ctx: Context) {
        Cloud.stopAutoSync(ctx)
        FirebaseHub.auth(ctx)?.signOut()
        runCatching { CredentialManager.create(ctx).clearCredentialState(ClearCredentialStateRequest()) }
        TownPrefs.clear(ctx)
        com.tqascend.becomeanimal.app.util.NoAds.clear(ctx)
    }

    /** Xoá tài khoản và mọi dữ liệu trên mây (yêu cầu của Google Play). */
    suspend fun delete(ctx: Context) = guard {
        val user = auth(ctx).currentUser ?: throw AccountError(R.string.acc_err_generic)
        Cloud.deleteAll(ctx)
        user.delete().await()
        TownPrefs.clear(ctx)
        com.tqascend.becomeanimal.app.util.NoAds.clear(ctx)
    }
}
