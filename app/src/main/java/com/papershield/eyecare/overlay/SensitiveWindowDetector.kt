package com.papershield.eyecare.overlay

/**
 * Identifies system/Google security prompts, permission dialogs, package installers,
 * and authentication windows that reject touches when obscured by a screen overlay
 * (Android tapjacking protection: FLAG_WINDOW_IS_OBSCURED / filterTouchesWhenObscured).
 *
 * Uses only window package/class names from TYPE_WINDOW_STATE_CHANGED events —
 * never reads screen content (canRetrieveWindowContent remains false).
 */
object SensitiveWindowDetector {

    private val alwaysSensitivePackages = setOf(
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.google.android.gsf",
        "com.android.vpndialogs",
        "com.android.credentialmanager"
    )

    private val gmsKeywords = listOf(
        "auth",
        "prompt",
        "consent",
        "signin",
        "sign_in",
        "fido",
        "verif",
        "challenge",
        "credential",
        "password",
        "passkey",
        "account",
        "login",
        "lockscreen",
        "grant",
        "confirm",
        "permission",
        "minutemaid",
        "authzen",
        "udc",
        "identity",
        "recovery",
        "tapandpay",
        "wallet",
        "security",
        "biometric",
        "dialog"
    )

    private val systemUiKeywords = listOf(
        "biometric",
        "keyguard",
        "bouncer",
        "mediaprojection",
        "usb",
        "permission",
        "grant",
        "confirm"
    )

    private val miuiSecurityKeywords = listOf(
        "perm",
        "install",
        "adb",
        "usb",
        "security",
        "warning",
        "risk",
        "intercept",
        "accessibility",
        "restricted",
        "dialog"
    )

    /**
     * Returns true if the window event should be ignored when deciding whether to
     * unhide an already-hidden overlay (e.g., transient toasts, soft keyboards, volume bar).
     */
    fun isTransientNonActivityEvent(className: String?): Boolean {
        if (className.isNullOrBlank()) return true
        val lower = className.lowercase()
        return lower.contains("toast") ||
            lower.contains("inputmethod") ||
            lower.contains("softinput") ||
            lower.contains("volumedialog") ||
            lower.contains("popupwindow") ||
            lower.contains("tooltip")
    }

    /**
     * Returns true if the foreground window is a sensitive prompt/dialog where
     * PaperShield should temporarily detach its overlay so touches are never blocked.
     */
    fun isSensitiveWindow(packageName: String?, className: String?): Boolean {
        val pkg = packageName?.lowercase()?.trim().orEmpty()
        if (pkg.isEmpty()) return false
        if (pkg in alwaysSensitivePackages) return true

        val cls = className?.lowercase().orEmpty()

        return when (pkg) {
            "com.google.android.gms", "com.google.android.gms.ui" ->
                cls.isNotEmpty() && gmsKeywords.any { cls.contains(it) }

            "com.android.systemui" ->
                cls.isNotEmpty() && systemUiKeywords.any { cls.contains(it) }

            "com.miui.securitycenter" ->
                cls.isNotEmpty() && miuiSecurityKeywords.any { cls.contains(it) }

            "com.android.settings" ->
                cls.contains("biometric") ||
                    cls.contains("confirm") ||
                    cls.contains("credential") ||
                    cls.contains("restricted")

            else -> false
        }
    }

    /**
     * Package-only fallback check for UsageStatsManager (when Accessibility is not enabled).
     */
    fun isSensitivePackage(packageName: String?): Boolean {
        val pkg = packageName?.lowercase()?.trim().orEmpty()
        return pkg in alwaysSensitivePackages
    }
}
