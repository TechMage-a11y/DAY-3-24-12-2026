package com.example.finpulse.core.database

import androidx.paging.PagingSource
import androidx.room.*
import kotlinx.coroutines.flow.Flow

data class CategoryExpenseTuple(
    val categoryId: String,
    val totalAmount: Long
)

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Query("UPDATE accounts SET balance = balance + :delta WHERE id = :accountId")
    suspend fun updateBalance(accountId: String, delta: Long)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE syncStatus != 'DELETED' ORDER BY timestamp DESC")
    fun pagingSource(): PagingSource<Int, TransactionEntity>

    @Query("SELECT * FROM transactions WHERE syncStatus != 'DELETED' ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int = 5): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE syncStatus != 'DELETED' AND timestamp BETWEEN :from AND :to ORDER BY timestamp DESC")
    fun observeByPeriod(from: Long, to: Long): Flow<List<TransactionEntity>>

    @Query("SELECT categoryId, SUM(amount) as totalAmount FROM transactions WHERE type = 'EXPENSE' AND syncStatus != 'DELETED' AND timestamp BETWEEN :from AND :to GROUP BY categoryId")
    suspend fun getExpensesByCategory(from: Long, to: Long): List<CategoryExpenseTuple>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE type = 'EXPENSE' AND categoryId = :categoryId AND syncStatus != 'DELETED' AND timestamp BETWEEN :from AND :to")
    suspend fun getCategorySpent(categoryId: String, from: Long, to: Long): Long

    @Query("SELECT * FROM transactions WHERE syncStatus IN ('PENDING', 'DELETED')")
    suspend fun getUnsynced(): List<TransactionEntity>

    @Query("UPDATE transactions SET syncStatus = 'SYNCED' WHERE id IN (:ids)")
    suspend fun markAsSynced(ids: List<String>)

    @Query("UPDATE transactions SET syncStatus = 'DELETED' WHERE id = :id")
    suspend fun softDelete(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @androidx.room.Transaction
    suspend fun addTransactionAtomic(transaction: TransactionEntity, accountDao: AccountDao) {
        insert(transaction)
        val delta = when (transaction.type) {
            "INCOME" -> transaction.amount
            "EXPENSE" -> -transaction.amount
            else -> 0L
        }
        accountDao.updateBalance(transaction.accountId, delta)
    }
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE periodMonth = :periodMonth")
    fun observeByMonth(periodMonth: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId AND periodMonth = :periodMonth LIMIT 1")
    suspend fun getByCategoryAndMonth(categoryId: String, periodMonth: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity)
}