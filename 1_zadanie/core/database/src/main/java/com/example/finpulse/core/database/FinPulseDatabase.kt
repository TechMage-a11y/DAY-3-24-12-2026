package com.example.finpulse.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Provider
import javax.inject.Singleton

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FinPulseDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        dbProvider: Provider<FinPulseDatabase>
    ): FinPulseDatabase {
        return Room.databaseBuilder(
            context,
            FinPulseDatabase::class.java,
            "finpulse.db"
        ).addCallback(object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                CoroutineScope(Dispatchers.IO).launch {
                    val database = dbProvider.get()
                    database.accountDao().insertAll(
                        listOf(
                            AccountEntity("acc_card", "Основная карта", 4500000L, "RUB", "#1E88E5"),
                            AccountEntity("acc_cash", "Наличные", 850000L, "RUB", "#43A047"),
                            AccountEntity("acc_save", "Накопительный", 12000000L, "RUB", "#8E24AA")
                        )
                    )
                    database.categoryDao().insertAll(
                        listOf(
                            CategoryEntity("cat_food", "Продукты", "EXPENSE", "shopping_cart", "#E53935"),
                            CategoryEntity("cat_trans", "Транспорт", "EXPENSE", "directions_car", "#FB8C00"),
                            CategoryEntity("cat_cafe", "Кафе и рестораны", "EXPENSE", "restaurant", "#8E24AA"),
                            CategoryEntity("cat_home", "Дом и ЖКХ", "EXPENSE", "home", "#3949AB"),
                            CategoryEntity("cat_sal", "Зарплата", "INCOME", "payments", "#43A047"),
                            CategoryEntity("cat_gift", "Подарки и бонусы", "INCOME", "card_giftcard", "#00ACC1")
                        )
                    )
                }
            }
        }).build()
    }

    @Provides
    fun provideAccountDao(db: FinPulseDatabase): AccountDao = db.accountDao()

    @Provides
    fun provideCategoryDao(db: FinPulseDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideTransactionDao(db: FinPulseDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideBudgetDao(db: FinPulseDatabase): BudgetDao = db.budgetDao()
}