package com.example.finpulse.feature.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finpulse.core.database.TransactionDao
import com.example.finpulse.core.network.SecureTokenStorage
import com.example.finpulse.core.network.SyncWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

class ExportCsvUseCase @Inject constructor(
    private val transactionDao: TransactionDao,
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(): File = withContext(Dispatchers.IO) {
        val list = transactionDao.observeRecent(10000).first()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val sb = StringBuilder("id;accountId;categoryId;type;amount_rub;date;note\n")
        list.forEach { tx ->
            val rub = tx.amount / 100.0
            sb.append("${tx.id};${tx.accountId};${tx.categoryId};${tx.type};$rub;${sdf.format(Date(tx.timestamp))};${tx.note}\n")
        }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "finpulse_export.csv")
        file.writeText(sb.toString(), Charsets.UTF_8)
        file
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val exportCsvUseCase: ExportCsvUseCase,
    private val tokenStorage: SecureTokenStorage,
    @ApplicationContext private val context: Context
) : ViewModel() {

    fun syncNow() {
        SyncWorker.enqueue(context)
    }

    fun saveAccountToken(email: String) {
        if (email.isNotBlank()) {
            tokenStorage.saveToken("jwt_for_$email")
        }
    }

    fun exportCsv(onFileReady: (File) -> Unit) {
        viewModelScope.launch {
            val file = exportCsvUseCase()
            onFileReady(file)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    biometricEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    var showAuthDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Настройки и профиль") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Вход по биометрии / PIN", fontWeight = FontWeight.Medium)
                    Text(
                        text = "Защита приложения при запуске",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = biometricEnabled, onCheckedChange = onToggleBiometric)
            }

            Button(
                onClick = {
                    viewModel.syncNow()
                    statusMessage = "Фоновая синхронизация запущена (WorkManager)"
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Синхронизировать с облаком")
            }

            OutlinedButton(
                onClick = { showAuthDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Облачный аккаунт (Keystore JWT)")
            }

            OutlinedButton(
                onClick = {
                    viewModel.exportCsv { file ->
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Экспорт CSV"))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Экспортировать историю в CSV")
            }

            if (statusMessage.isNotEmpty()) {
                Text(statusMessage, color = MaterialTheme.colorScheme.primary)
            }
        }
    }

    if (showAuthDialog) {
        AuthScreen(
            onDismiss = { showAuthDialog = false },
            onLogin = { email ->
                viewModel.saveAccountToken(email)
                statusMessage = "Токен для $email зашифрован в Android Keystore"
                showAuthDialog = false
            }
        )
    }
}

@Composable
fun AuthScreen(
    onDismiss: () -> Unit,
    onLogin: (String) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Облачная синхронизация") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Пароль") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { onLogin(email) }) { Text("Войти") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}