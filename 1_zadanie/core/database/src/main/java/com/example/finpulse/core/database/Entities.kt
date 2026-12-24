package com.example.finpulse.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.finpulse.core.model.*

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val balance: Long,
    val currency: String,
    val colorHex: String
) {
    fun toDomain() = Account(id, name, balance, Currency.valueOf(currency), colorHex)
}

fun Account.toEntity() = AccountEntity(id, name, balance, currency.name, colorHex)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: String,
    val iconName: String,
    val colorHex: String
) {
    fun toDomain() = Category(id, title, CategoryType.valueOf(type), iconName, colorHex)
}

fun Category.toEntity() = CategoryEntity(id, title, type.name, iconName, colorHex)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val categoryId: String,
    val amount: Long,
    val type: String,
    val timestamp: Long,
    val note: String,
    val syncStatus: String
) {
    fun toDomain() = Transaction(
        id = id,
        accountId = accountId,
        categoryId = categoryId,
        amount = amount,
        type = TransactionType.valueOf(type),
        timestamp = timestamp,
        note = note,
        syncStatus = SyncStatus.valueOf(syncStatus)
    )
}

fun Transaction.toEntity() = TransactionEntity(
    id, accountId, categoryId, amount, type.name, timestamp, note, syncStatus.name
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val limitAmount: Long,
    val periodMonth: String,
    val notifyAtPercent: Int
) {
    fun toDomain() = Budget(id, categoryId, limitAmount, periodMonth, notifyAtPercent)
}

fun Budget.toEntity() = BudgetEntity(id, categoryId, limitAmount, periodMonth, notifyAtPercent)
