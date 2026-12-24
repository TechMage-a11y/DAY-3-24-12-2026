package com.example.finpulse.feature.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finpulse.core.database.CategoryDao
import com.example.finpulse.core.database.TransactionDao
import com.example.finpulse.core.model.Category
import com.example.finpulse.core.ui.formatMoney
import com.example.finpulse.core.ui.parseHexColor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject

enum class AnalyticsPeriod(val title: String, val days: Int) {
    WEEK("7 дней", 7),
    MONTH("30 дней", 30),
    YEAR("Год", 365)
}

data class CategoryStat(
    val category: Category,
    val amountCents: Long,
    val share: Float
)

class CalculateStatsUseCase @Inject constructor(
    private val transactionDao: TransactionDao
) {
    suspend operator fun invoke(
        days: Int,
        categoriesMap: Map<String, Category>
    ): Pair<Long, List<CategoryStat>> = withContext(Dispatchers.Default) {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, -days)
        }
        val tuples = transactionDao.getExpensesByCategory(cal.timeInMillis, now)
        val total = tuples.sumOf { it.totalAmount }
        val stats = tuples.mapNotNull { tuple ->
            val cat = categoriesMap[tuple.categoryId] ?: return@mapNotNull null
            val share = if (total > 0L) tuple.totalAmount.toFloat() / total.toFloat() else 0f
            CategoryStat(cat, tuple.totalAmount, share)
        }.sortedByDescending { it.amountCents }
        total to stats
    }
}

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    categoryDao: CategoryDao,
    transactionDao: TransactionDao,
    private val calculateStatsUseCase: CalculateStatsUseCase
) : ViewModel() {

    private val _period = MutableStateFlow(AnalyticsPeriod.MONTH)
    val period: StateFlow<AnalyticsPeriod> = _period.asStateFlow()

    val statsState: StateFlow<Pair<Long, List<CategoryStat>>> = combine(
        _period,
        categoryDao.observeAll(),
        transactionDao.observeRecent(100)
    ) { selectedPeriod, categories, _ ->
        val map = categories.associate { it.id to it.toDomain() }
        calculateStatsUseCase(selectedPeriod.days, map)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L to emptyList())

    fun selectPeriod(p: AnalyticsPeriod) { _period.value = p }
}

@Composable
fun PieChartCanvas(
    stats: List<CategoryStat>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(200.dp)) {
        val strokeWidth = 36.dp.toPx()
        val diameter = size.minDimension - strokeWidth
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val arcSize = Size(diameter, diameter)

        if (stats.isEmpty()) {
            drawArc(
                color = Color.LightGray.copy(alpha = 0.4f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth)
            )
            return@Canvas
        }

        var startAngle = -90f
        stats.forEach { item ->
            val sweep = item.share * 360f
            drawArc(
                color = parseHexColor(item.category.colorHex),
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
            startAngle += sweep
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val period by viewModel.period.collectAsState()
    val (totalSpent, stats) = viewModel.statsState.collectAsState().value

    Scaffold(
        topBar = { TopAppBar(title = { Text("Аналитика расходов") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnalyticsPeriod.entries.forEach { item ->
                        FilterChip(
                            selected = period == item,
                            onClick = { viewModel.selectPeriod(item) },
                            label = { Text(item.title) }
                        )
                    }
                }
            }

            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    PieChartCanvas(stats = stats)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Расходы", style = MaterialTheme.typography.labelMedium)
                        Text(
                            text = formatMoney(totalSpent),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            items(stats) { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(item.category.colorHex))
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(item.category.title, modifier = Modifier.weight(1f))
                    Text(
                        text = "${(item.share * 100).toInt()}% • ${formatMoney(item.amountCents)}",
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}