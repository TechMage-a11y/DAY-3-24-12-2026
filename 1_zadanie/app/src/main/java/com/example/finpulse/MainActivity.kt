package com.example.finpulse

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.finpulse.core.ui.FinPulseTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("finpulse_app_prefs", Context.MODE_PRIVATE)

        setContent {
            var biometricEnabled by remember {
                mutableStateOf(prefs.getBoolean("biometric_enabled", false))
            }
            var isUnlocked by remember {
                mutableStateOf(!prefs.getBoolean("biometric_enabled", false))
            }

            LaunchedEffect(biometricEnabled) {
                if (biometricEnabled && !isUnlocked) {
                    authenticateUser { isUnlocked = true }
                }
            }

            FinPulseTheme {
                if (isUnlocked) {
                    BottomBarNavHost(
                        biometricEnabled = biometricEnabled,
                        onToggleBiometric = { enabled ->
                            biometricEnabled = enabled
                            prefs.edit().putBoolean("biometric_enabled", enabled).apply()
                        }
                    )
                } else {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("FinPulse заблокирован", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = { authenticateUser { isUnlocked = true } }) {
                                Text("Войти по биометрии / PIN")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun authenticateUser(onSuccess: () -> Unit) {
        val biometricManager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL

        if (biometricManager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onSuccess()
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Вход в FinPulse")
            .setSubtitle("Подтвердите личность для доступа к финансам")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(promptInfo)
    }
}