package com.example.finpulse.feature.transactions

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.*
import androidx.paging.compose.collectAsLazyPagingItems
import com.example.finpulse.core.database.*
import com.example.finpulse.core.model.*
import com.example.finpulse.core.network.SyncWorker
import com.example.finpulse.core.ui.*
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

// UseCase создания транзакции (Сценарий 1 из ТЗ)
class CreateTransactionUseCase @Inject constructor(
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    @ApplicationContext private val context: Context
) {
    suspend operator fun invoke(
        accountId: String,
        categoryId: String,
        amountCents: Long,
        type: TransactionType,
        note: String
    ) {
        if (amountCents <= 0L) return
        val tx = Transaction(
            id = UUID.randomUUID().toString(),
            accountId = accountId,
            categoryId = categoryId,
            amount = amountCents,
            type = type,
            timestamp = System.currentTimeMillis(),
            note = note,
            syncStatus = SyncStatus.PENDING
        )
        transactionDao.addTransactionAtomic(tx.toEntity(), accountDao)
        SyncWorker.enqueue(context)
    }
}

class FilterUseCase @Inject constructor() {
    operator fun invoke(
        transactions: PagingData<Transaction>,
        query: String,
        typeFilter: TransactionType?
    ): PagingData<Transaction> {
        return transactions.filter { tx ->
            val matchesType = typeFilter == null || tx.type == typeFilter
            val matchesQuery = query.isBlank() || tx.note.contains(query, ignoreCase = true)
            matchesType && matchesQuery
        }
    }
}

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionDao: TransactionDao,
    accountDao: AccountDao,
    categoryDao: CategoryDao,
    private val createTransactionUseCase: CreateTransactionUseCase,
    private val filterUseCase: FilterUseCase,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val accounts: StateFlow<List<Account>> = accountDao.observeAll()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<Category>> = categoryDao.observeAll()
        .map { list -> list.map { it.toDomain() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedType = MutableStateFlow<TransactionType?>(null)
    val selectedType: StateFlow<TransactionType?> = _selectedType.asStateFlow()

    private val basePagingFlow = Pager(
        config = PagingConfig(pageSize = 30, enablePlaceholders = false),
        pagingSourceFactory = { transactionDao.pagingSource() }
    ).flow.map { paging -> paging.map { it.toDomain() } }.cachedIn(viewModelScope)

    val pagedTransactions: Flow<PagingData<Transaction>> = combine(
        basePagingFlow,
        _searchQuery,
        _selectedType
    ) { paging, query, type ->
        filterUseCase(paging, query, type)
    }

    fun updateSearch(q: String) { _searchQuery.value = q }
    fun selectType(t: TransactionType?) { _selectedType.value = t }

    fun saveTransaction(
        accountId: String,
        categoryId: String,
        amountRublesText: String,
        type: TransactionType,
        note: String,
        onSuccess: () -> Unit
    ) {
        val rubles = amountRublesText.toLongOrNull() ?: 0L
        val cents = rubles * 100L
        if (cents <= 0L) return

        viewModelScope.launch {
            createTransactionUseCase(accountId, categoryId, cents, type, note)
            onSuccess()
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            transactionDao.softDelete(id)
            SyncWorker.enqueue(context)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    onDismiss: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val accounts by viewModel.accounts.collectAsState()
    val categories by viewModel.categories.collectAsState()

    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountText by remember { mutableStateOf("0") }
    var note by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf("") }

    val filteredCategories = remember(categories, selectedType) {
        categories.filter {
            if (selectedType == TransactionType.INCOME) it.type == CategoryType.INCOME
            else it.type == CategoryType.EXPENSE
        }
    }

    LaunchedEffect(accounts) {
        if (selectedAccountId.isEmpty() && accounts.isNotEmpty()) {
            selectedAccountId = accounts.first().id
        }
    }
    LaunchedEffect(filteredCategories) {
        if (filteredCategories.isNotEmpty() && filteredCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = filteredCategories.first().id
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedType == TransactionType.EXPENSE,
                    onClick = { selectedType = TransactionType.EXPENSE },
                    label = { Text("Расход") }
                )
                FilterChip(
                    selected = selectedType == TransactionType.INCOME,
                    onClick = { selectedType = TransactionType.INCOME },
                    label = { Text("Доход") }
                )
            }

            Text(
                text = "$amountText ₽",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )

            Text("Счёт:", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(accounts) { acc ->
                    FilterChip(
                        selected = acc.id == selectedAccountId,
                        onClick = { selectedAccountId = acc.id },
                        label = { Text(acc.name) }
                    )
                }
            }

            Text("Категория:", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredCategories) { cat ->
                    FilterChip(
                        selected = cat.id == selectedCategoryId,
                        onClick = { selectedCategoryId = cat.id },
                        label = { Text(cat.title) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Комментарий (необязательно)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            NumPadView(
                onDigitClick = { digit ->
                    if (amountText.length < 9) {
                        amountText = if (amountText == "0") digit else amountText + digit
                    }
                },
                onBackspaceClick = {
                    amountText = if (amountText.length <= 1) "0" else amountText.dropLast(1)
                },
                onClearClick = { amountText = "0" }
            )

            Button(
                onClick = {
                    viewModel.saveTransaction(
                        accountId = selectedAccountId,
                        categoryId = selectedCategoryId,
                        amountRublesText = amountText,
                        type = selectedType,
                        note = note,
                        onSuccess = onDismiss
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Сохранить операцию")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsListScreen(
    onBack: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val lazyItems = viewModel.pagedTransactions.collectAsLazyPagingItems()
    val categories by viewModel.categories.collectAsState()
    val categoriesMap = remember(categories) { categories.associateBy { it.id } }
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedType by viewModel.selectedType.collectAsState()
    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("История операций") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::updateSearch,
                label = { Text("Поиск по заметке") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedType == null,
                    onClick = { viewModel.selectType(null) },
                    label = { Text("Все") }
                )
                FilterChip(
                    selected = selectedType == TransactionType.EXPENSE,
                    onClick = { viewModel.selectType(TransactionType.EXPENSE) },
                    label = { Text("Расходы") }
                )
                FilterChip(
                    selected = selectedType == TransactionType.INCOME,
                    onClick = { viewModel.selectType(TransactionType.INCOME) },
                    label = { Text("Доходы") }
                )
            }
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(lazyItems.itemCount) { index ->
                    val tx = lazyItems[index] ?: return@items
                    val cat = categoriesMap[tx.categoryId]
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryIcon(
                                title = cat?.title ?: "?",
                                colorHex = cat?.colorHex ?: "#1E88E5"
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cat?.title ?: "Операция", fontWeight = FontWeight.Medium)
                                Text(
                                    text = dateFormat.format(Date(tx.timestamp)),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (tx.note.isNotBlank()) {
                                    Text(
                                        text = tx.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            AmountText(amountCents = tx.amount, type = tx.type)
                            IconButton(onClick = { viewModel.deleteTransaction(tx.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Удалить")
                            }
                        }
                    }
                }
            }
        }
    }
}