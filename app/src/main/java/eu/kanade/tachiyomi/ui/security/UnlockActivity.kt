package eu.kanade.tachiyomi.ui.security

import android.os.Bundle
import androidx.activity.addCallback
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import eu.kanade.presentation.security.LockedScreen
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.startAuthentication
import eu.kanade.tachiyomi.util.view.setComposeContent
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR

/**
 * Blank activity with a BiometricPrompt.
 */
class UnlockActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MIKO --> R4.2 (C3-23): a locked screen behind the prompt. Cancelling the prompt leaves
        // the reader on it (with "Unlock" to ask again) instead of closing and re-asking at once.
        setComposeContent {
            LockedScreen(onUnlock = ::authenticate, onClose = ::finishAffinity)
        }
        onBackPressedDispatcher.addCallback(this) { finishAffinity() }
        authenticate()
    }

    private fun authenticate() {
        // MIKO <--
        startAuthentication(
            stringResource(MR.strings.unlock_app_title, stringResource(MR.strings.app_name)),
            confirmationRequired = false,
            callback = object : AuthenticatorUtil.AuthenticationCallback() {
                override fun onAuthenticationError(
                    activity: FragmentActivity?,
                    errorCode: Int,
                    errString: CharSequence,
                ) {
                    super.onAuthenticationError(activity, errorCode, errString)
                    logcat(LogPriority.ERROR) { errString.toString() }
                    // MIKO --> a cancelled prompt stays on the locked screen
                    if (errorCode in CANCEL_CODES) return
                    // MIKO <--
                    finishAffinity()
                }

                override fun onAuthenticationSucceeded(
                    activity: FragmentActivity?,
                    result: BiometricPrompt.AuthenticationResult,
                ) {
                    super.onAuthenticationSucceeded(activity, result)
                    SecureActivityDelegate.unlock()
                    finish()
                }
            },
        )
    }

    // MIKO -->
    private companion object {
        /** The reader closed the prompt (Back, tap outside, "Cancel"): nothing failed. */
        val CANCEL_CODES = setOf(
            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
            BiometricPrompt.ERROR_CANCELED,
        )
    }
    // MIKO <--
}
