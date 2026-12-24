package com.example.finpulse.feature.budgets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finpulse.core.database.*
import com.example.finpulse.core.model.*
import com.example.finpulse.core.ui.CategoryIcon
import com.example.finpulse.core.ui.formatMoney
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

data class BudgetProgressItem(
    val budget: Budget,
    val category: Category?,
    val spentCents: Long,
    val percent: Int,
    val isWarning: Boolean
)

class CheckBudgetLimitUseCase @Inject constructor(
    private val transactionDao: TransactionDao
) {
    suspend operator fun invoke(budget: Budget, category: Category?): BudgetProgressItem {
        val (from, to) = monthBounds(budget.periodMonth)
        val spent = transactionDao.getCategorySpent(budget.categoryId, from, to)
        val percent = if (budget.limitAmount > 0L) ((spent * 100) / budget.limitAmount).toInt() else 0
        return BudgetProgressItem(
            budget = budget,
            category = category,
            spentCents = spent,
            percent = percent,
            isWarning = percent >= budget.notifyAtPercent
        )
    }

    private fun monthBounds(periodMonth: String): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        val parts = periodMonth.split("-")
        if (parts.size == 2) {
            cal.set(Calendar.YEAR, parts[0].toIntOrNull() ?: cal.get(Calendar.YEAR))
            cal.set(Calendar.MONTH, (parts[1].toIntOrNull() ?: 1) - 1)
        }
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        return start to (cal.timeInMillis - 1L)
    }
}

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val budgetDao: BudgetDao,
    categoryDao: CategoryDao,
    transactionDao: TransactionDao,
    private val checkBudgetLimitUseCase: CheckBudgetLimitUseCase
) : ViewModel() {

    private val currentMonth = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())

    val expenseCategories: StateFlow<List<Category>> = categoryDao.observeAll()
        .map { list -> list.map { it.toDomain() }.filter { it.type == CategoryType.EXPENSE } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val budgetItems: StateFlow<List<BudgetProgressItem>> = combine(
        budgetDao.observeByMonth(currentMonth),
        categoryDao.observeAll(),
        transactionDao.observeRecent(50)
    ) { budgets, categories, _ ->
        val catMap = categories.associate { it.id to it.toDomain() }
        budgets.map { entity ->
            val domain = entity.toDomain()
            checkBudgetLimitUseCase(domain, catMap[domain.categoryId])
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun createBudget(categoryId: String, limitRubles: Long) {
        if (limitRubles <= 0L || categoryId.isBlank()) return
        viewModelScope.launch {
            val budget = Budget(
                id = "${categoryId}_$currentMonth",
                categoryId = categoryId,
                limitAmount = limitRubles * 100L,
                periodMonth = currentMonth,
                notifyAtPercent = 80
            )
            budgetDao.insert(budget.toEntity())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(
    viewModel: BudgetsViewModel = hiltViewModel()
) {
    val items by viewModel.budgetItems.collectAsState()
    val categories by viewModel.expenseCategories.collectAsState()
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Бюджеты и лимиты") }) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showDialog = true },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (items.isEmpty()) {
                item {
                    Text(
                        text = "Лимиты на текущий месяц не заданы. Нажмите «+», чтобы установить.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(items) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryIcon(
                                title = item.category?.title ?: "?",
                                colorHex = item.category?.colorHex ?: "#E53935"
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.category?.title ?: "Категория", fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${formatMoney(item.spentCents)} из ${formatMoney(item.budget.limitAmount)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (item.isWarning) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFE65100))
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (item.percent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = if (item.isWarning) Color(0xFFE65100) else MaterialTheme.colorScheme.primary
                        )
                        if (item.isWarning) {
                            Text(
                                text = "Внимание: израсходовано ${item.percent}% лимита!",
                                color = Color(0xFFE65100),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        CreateBudgetDialog(
            categories = categories,
            onDismiss = { showDialog = false },
            onSave = { catId, limit ->
                viewModel.createBudget(catId, limit)
                showDialog = false
            }
        )
    }
}

@Composable
fun CreateBudgetDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit
) {
    var selectedCatId by remember { mutableStateOf(categories.firstOrNull()?.id ?: "") }
    var limitInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый лимит на месяц") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = cat.id == selectedCatId,
                            onClick = { selectedCatId = cat.id },
                            label = { Text(cat.title) }
                        )
                    }
                }
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { limitInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Сумма лимита (₽)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedCatId, limitInput.toLongOrNull() ?: 0L) }) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}