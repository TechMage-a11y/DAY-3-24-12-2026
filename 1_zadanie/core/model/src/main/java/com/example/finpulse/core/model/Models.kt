package com.example.finpulse.core.model

enum class Currency(val symbol: String) {
    RUB("₽"),
    USD("$"),
    EUR("€")
}

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER
}

enum class CategoryType {
    INCOME,
    EXPENSE
}

enum class SyncStatus {
    SYNCED,
    PENDING,
    DELETED
}

data class Account(
    val id: String,
    val name: String,
    val balance: Long,
    val currency: Currency,
    val colorHex: String
)

data class Category(
    val id: String,
    val title: String,
    val type: CategoryType,
    val iconName: String,
    val colorHex: String
)

data class Transaction(
    val id: String,
    val accountId: String,
    val categoryId: String,
    val amount: Long,
    val type: TransactionType,
    val timestamp: Long,
    val note: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING
)

data class Budget(
    val id: String,
    val categoryId: String,
    val limitAmount: Long,
    val periodMonth: String,
    val notifyAtPercent: Int = 80
)
