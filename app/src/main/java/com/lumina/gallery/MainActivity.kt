package com.lumina.gallery

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.lumina.gallery.data.ThemeMode
import com.lumina.gallery.ui.LuminaRoot
import com.lumina.gallery.ui.MainViewModel
import com.lumina.gallery.ui.theme.LuminaTheme

class MainActivity : FragmentActivity() {

    private val vm: MainViewModel by viewModels()
    private var hasPermission by mutableStateOf(false)
    private var isLocked by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = checkMediaPermissions()
        if (hasPermission) vm.repo.scheduleReload(0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        hasPermission = checkMediaPermissions()
        isLocked = Graph.settings.settings.value.appLock && canUseBiometrics()
        val isPicker = intent?.action in setOf(Intent.ACTION_PICK, Intent.ACTION_GET_CONTENT)

        setContent {
            val settings by vm.settings.collectAsState()
            val dark = settings.themeMode != ThemeMode.Light

            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
            }

            LaunchedEffect(settings.secureWindow) {
                if (settings.secureWindow) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(isLocked) {
                if (isLocked) promptBiometric()
            }

            LuminaTheme(settings = settings) {
                LuminaRoot(
                    vm = vm,
                    hasPermission = hasPermission,
                    isPickerMode = isPicker,
                    locked = isLocked,
                    onRequestPermissions = ::requestMediaPermissions,
                    onUnlockRequest = ::promptBiometric,
                    onPickResult = { item ->
                        setResult(RESULT_OK, Intent().apply {
                            data = item.uri
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        })
                        finish()
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val nowHas = checkMediaPermissions()
        if (nowHas && !hasPermission) {
            hasPermission = true
            vm.repo.scheduleReload(0)
        }
    }

    private fun checkMediaPermissions(): Boolean {
        val perms = if (Build.VERSION.SDK_INT >= 33) {
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val full = perms.any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
        val partial = Build.VERSION.SDK_INT >= 34 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        return full || partial
    }

    private fun requestMediaPermissions() {
        val list = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 33) {
            list += Manifest.permission.READ_MEDIA_IMAGES
            list += Manifest.permission.READ_MEDIA_VIDEO
            list += Manifest.permission.ACCESS_MEDIA_LOCATION
            list += Manifest.permission.POST_NOTIFICATIONS
        } else {
            list += Manifest.permission.READ_EXTERNAL_STORAGE
            list += Manifest.permission.ACCESS_MEDIA_LOCATION
        }
        permissionLauncher.launch(list.toTypedArray())
    }

    private fun canUseBiometrics(): Boolean {
        val bm = BiometricManager.from(this)
        val auth = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return bm.canAuthenticate(auth) == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptBiometric() {
        if (!canUseBiometrics()) {
            isLocked = false
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isLocked = false
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Lumina")
            .setSubtitle("Verify your identity to access your gallery")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(info)
    }
}
