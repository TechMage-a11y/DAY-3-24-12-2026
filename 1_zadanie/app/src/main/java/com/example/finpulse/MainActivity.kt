package com.example.finpulse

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
import androidx.lifecycle.lifecycleScope
import com.example.finpulse.core.database.SettingsDataStore
import com.example.finpulse.core.ui.FinPulseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val biometricEnabledState by settingsDataStore.biometricEnabledFlow.collectAsState(initial = null)
            var isUnlocked by remember { mutableStateOf(false) }

            val biometricEnabled = biometricEnabledState
            if (biometricEnabled == null) return@setContent

            LaunchedEffect(biometricEnabled) {
                if (!biometricEnabled) {
                    isUnlocked = true
                } else if (!isUnlocked) {
                    authenticateUser { isUnlocked = true }
                }
            }

            FinPulseTheme {
                if (isUnlocked) {
                    BottomBarNavHost(
                        biometricEnabled = biometricEnabled,
                        onToggleBiometric = { enabled ->
                            lifecycleScope.launch {
                                settingsDataStore.setBiometricEnabled(enabled)
                            }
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