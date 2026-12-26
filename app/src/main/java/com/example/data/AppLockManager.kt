package com.example.data

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Device-local App Lock manager storing a salted SHA-256 PIN hash and biometric preference.
 */
class AppLockManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, false) && hasPin())
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _biometricEnabled = MutableStateFlow(prefs.getBoolean(KEY_BIOMETRIC, true))
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _isLocked = MutableStateFlow(_enabled.value)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    fun hasPin(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    fun enableWithPin(pin: String, useBiometric: Boolean = true): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val hash = hashPin(pin, salt)
        prefs.edit {
            putString(KEY_PIN_SALT, salt)
            putString(KEY_PIN_HASH, hash)
            putBoolean(KEY_ENABLED, true)
            putBoolean(KEY_BIOMETRIC, useBiometric)
        }
        _enabled.value = true
        _biometricEnabled.value = useBiometric
        _isLocked.value = false
        return true
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_BIOMETRIC, enabled) }
        _biometricEnabled.value = enabled
    }

    fun disable() {
        prefs.edit {
            putBoolean(KEY_ENABLED, false)
            remove(KEY_PIN_HASH)
            remove(KEY_PIN_SALT)
        }
        _enabled.value = false
        _isLocked.value = false
    }

    fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val savedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val match = hashPin(pin, salt) == savedHash
        if (match) _isLocked.value = false
        return match
    }

    fun lockNow() {
        if (_enabled.value && hasPin()) {
            _isLocked.value = true
        }
    }

    fun unlockAfterBiometric() {
        _isLocked.value = false
    }

    private fun hashPin(pin: String, salt: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val PREFS_NAME = "majlis_app_lock_prefs"
        private const val KEY_ENABLED = "lock_enabled"
        private const val KEY_PIN_SALT = "lock_pin_salt"
        private const val KEY_PIN_HASH = "lock_pin_hash"
        private const val KEY_BIOMETRIC = "lock_biometric"

        fun canUseBiometric(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val bm = context.getSystemService(BiometricManager::class.java) ?: return false
                bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            } else {
                false
            }
        }

        fun promptBiometric(
            context: Context,
            onSuccess: () -> Unit,
            onError: (String) -> Unit
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                onError("البصمة غير مدعومة على هذا الإصدار")
                return
            }
            try {
                val prompt = BiometricPrompt.Builder(context)
                    .setTitle("قفل تطبيق مجلس")
                    .setSubtitle("تحقق بالبصمة لفتح محادثاتك")
                    .setNegativeButton(
                        "استخدام رمز PIN",
                        ContextCompat.getMainExecutor(context)
                    ) { _, _ -> }
                    .build()

                prompt.authenticate(
                    CancellationSignal(),
                    ContextCompat.getMainExecutor(context),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            onSuccess()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                            if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                                errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                            ) {
                                onError(errString?.toString() ?: "تعذر التحقق بالبصمة")
                            }
                        }
                    }
                )
            } catch (e: Exception) {
                onError("تعذر تشغيل مستشعر البصمة")
            }
        }
    }
}
