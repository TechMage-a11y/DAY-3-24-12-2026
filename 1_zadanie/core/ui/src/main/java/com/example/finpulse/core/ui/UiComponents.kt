package com.example.finpulse.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.finpulse.core.model.Currency
import com.example.finpulse.core.model.TransactionType
import java.text.NumberFormat
import java.util.Locale

fun formatMoney(amountCents: Long, currency: Currency = Currency.RUB): String {
    val isNegative = amountCents < 0
    val absCents = kotlin.math.abs(amountCents)
    val whole = absCents / 100
    val fraction = absCents % 100
    val formatter = NumberFormat.getInstance(Locale("ru", "RU"))
    val wholeFormatted = formatter.format(whole)
    val sign = if (isNegative) "-" else ""
    return if (fraction == 0L) {
        "$sign$wholeFormatted ${currency.symbol}"
    } else {
        "$sign$wholeFormatted,${fraction.toString().padStart(2, '0')} ${currency.symbol}"
    }
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF1E88E5)): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        fallback
    }
}

@Composable
fun FinPulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = Color(0xFF4FC3F7),
            secondary = Color(0xFF81C784),
            secondaryContainer = Color(0xFF1E3A5F),
            background = Color(0xFF121212),
            surface = Color(0xFF1E1E1E)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF1976D2),
            secondary = Color(0xFF2E7D32),
            secondaryContainer = Color(0xFFE3F2FD),
            surfaceContainer = Color.White,
            background = Color(0xFFFAFAFA),
            surface = Color.White
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun CategoryIcon(
    title: String,
    colorHex: String,
    modifier: Modifier = Modifier
) {
    val bgColor = parseHexColor(colorHex)
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(bgColor.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title.take(1).uppercase(),
            color = bgColor,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
    }
}

@Composable
fun AmountText(
    amountCents: Long,
    type: TransactionType,
    currency: Currency = Currency.RUB,
    modifier: Modifier = Modifier
) {
    val (prefix, color) = when (type) {
        TransactionType.INCOME -> "+" to Color(0xFF2E7D32)
        TransactionType.EXPENSE -> "-" to Color(0xFFC62828)
        TransactionType.TRANSFER -> "" to MaterialTheme.colorScheme.onSurface
    }
    Text(
        text = "$prefix${formatMoney(amountCents, currency)}",
        color = color,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
    )
}

@Composable
fun NumPadView(
    onDigitClick: (String) -> Unit,
    onBackspaceClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("C", "0", "⌫")
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                when (key) {
                                    "C" -> onClearClick()
                                    "⌫" -> onBackspaceClick()
                                    else -> onDigitClick(key)
                                }
                            },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
