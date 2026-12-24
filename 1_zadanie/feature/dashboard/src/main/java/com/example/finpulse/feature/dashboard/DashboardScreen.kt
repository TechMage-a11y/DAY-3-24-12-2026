package com.example.finpulse.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finpulse.core.database.AccountDao
import com.example.finpulse.core.database.CategoryDao
import com.example.finpulse.core.database.TransactionDao
import com.example.finpulse.core.model.*
import com.example.finpulse.core.network.NetworkMonitor
import com.example.finpulse.core.ui.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import javax.inject.Inject

class GetBalanceSummaryUseCase @Inject constructor(
    private val accountDao: AccountDao
) {
    operator fun invoke(): Flow<Pair<Long, List<Account>>> =
        accountDao.observeAll().map { entities ->
            val accounts = entities.map { it.toDomain() }
            val total = accounts.sumOf { it.balance }
            total to accounts
        }
}

data class DashboardUiState(
    val totalBalanceCents: Long = 0L,
    val accounts: List<Account> = emptyList(),
    val recentTransactions: List<Transaction> = emptyList(),
    val categoriesMap: Map<String, Category> = emptyMap(),
    val isOnline: Boolean = true
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    getBalanceSummary: GetBalanceSummaryUseCase,
    transactionDao: TransactionDao,
    categoryDao: CategoryDao,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        getBalanceSummary(),
        transactionDao.observeRecent(5),
        categoryDao.observeAll(),
        networkMonitor.isOnline
    ) { (total, accounts), recent, categories, online ->
        DashboardUiState(
            totalBalanceCents = total,
            accounts = accounts,
            recentTransactions = recent.map { it.toDomain() },
            categoriesMap = categories.associate { it.id to it.toDomain() },
            isOnline = online
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onOpenAddTransaction: () -> Unit,
    onOpenAllTransactions: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Главная") })
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenAddTransaction,
                shape = RoundedCornerShape(4.dp),
                containerColor = Color(0xFF1976D2),
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, Color(0xFFD0D7DE)),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = "Общий баланс",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.Gray
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatMoney(state.totalBalanceCents),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F2328)
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Счета",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            items(state.accounts) { account ->
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(account.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = formatMoney(account.balance, account.currency),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Последние операции",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = onOpenAllTransactions) {
                        Text("Все операции")
                    }
                }
            }

            if (state.recentTransactions.isEmpty()) {
                item {
                    Text(
                        text = "Список операций пуст",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }
            } else {
                items(state.recentTransactions) { tx ->
                    val cat = state.categoriesMap[tx.categoryId]
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = cat?.title ?: "Операция",
                                    fontWeight = FontWeight.Medium
                                )
                                if (tx.note.isNotBlank()) {
                                    Text(
                                        text = tx.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.Gray
                                    )
                                }
                            }
                            AmountText(amountCents = tx.amount, type = tx.type)
                        }
                        HorizontalDivider(color = Color(0xFFEEEEEE))
                    }
                }
            }
        }
    }
}