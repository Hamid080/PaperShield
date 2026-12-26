package com.papershield.eyecare.overlay

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveWindowDetectorTest {

    @Test
    fun detectsGooglePromptsAndAuthWindows() {
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.google.android.gms",
                "com.google.android.gms.auth.uiflows.minutemaid.MinuteMaidActivity"
            )
        )
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.google.android.gms",
                "com.google.android.gms.auth.authzen.transaction.secondscreen.SecondScreenPromptActivity"
            )
        )
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.google.android.gms",
                "com.google.android.gms.fido.fido2.ui.Fido2UiActivity"
            )
        )
    }

    @Test
    fun detectsPermissionControllersInstallersAndMiuiSecurityDialogs() {
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.google.android.permissioncontroller",
                "com.android.permissioncontroller.permission.ui.GrantPermissionsActivity"
            )
        )
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.miui.packageinstaller",
                "com.android.packageinstaller.PackageInstallerActivity"
            )
        )
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.miui.securitycenter",
                "com.miui.permcenter.install.AdbInstallActivity"
            )
        )
    }

    @Test
    fun detectsSamsungAndGitHubAuthWindows() {
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.samsung.android.biometrics.app.setting",
                "com.samsung.android.biometrics.app.setting.BiometricPromptActivity"
            )
        )
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.samsung.android.samsungpass",
                "com.samsung.android.samsungpass.MainActivity"
            )
        )
        assertTrue(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.github.android",
                "com.github.android.auth.TwoFactorAuthActivity"
            )
        )
        assertFalse(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.github.android",
                "com.github.android.ui.main.MainActivity"
            )
        )
    }

    @Test
    fun doesNotHideOnRegularAppsOrNotificationShade() {
        assertFalse(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.android.chrome",
                "com.google.android.apps.chrome.Main"
            )
        )
        assertFalse(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.android.systemui",
                "android.widget.FrameLayout"
            )
        )
        assertFalse(
            SensitiveWindowDetector.isSensitiveWindow(
                "com.papershield.eyecare",
                "com.papershield.eyecare.ui.MainActivity"
            )
        )
    }

    @Test
    fun identifiesTransientNonActivityEvents() {
        assertTrue(SensitiveWindowDetector.isTransientNonActivityEvent("android.widget.Toast"))
        assertTrue(SensitiveWindowDetector.isTransientNonActivityEvent("android.inputmethodservice.SoftInputWindow"))
        assertFalse(SensitiveWindowDetector.isTransientNonActivityEvent("com.google.android.apps.chrome.Main"))
    }
}
