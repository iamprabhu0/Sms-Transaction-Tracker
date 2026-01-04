package com.example.smstransactiontracker

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

enum class TransactionType { DEBIT, CREDIT }

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sender: String,
    val amount: Double,
    val type: TransactionType,
    val body: String,
    val timestamp: Long,
    val merchant: String,
    val category: String
)

@Entity(tableName = "regex_rules")
data class RegexRule(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val label: String, // The friendly name (e.g., "HDFC Debit")
    val pattern: String, // The actual regex
    val type: TransactionType
)

@Entity(tableName = "category_rules")
data class CategoryRule(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val regex: String
)

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(txn: Transaction)

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    @Query("DELETE FROM transactions")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: RegexRule)

    @Delete
    suspend fun deleteRule(rule: RegexRule)

    @Query("SELECT * FROM regex_rules")
    fun getAllRules(): Flow<List<RegexRule>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(cat: CategoryRule)

    @Delete
    suspend fun deleteCategory(cat: CategoryRule)

    @Query("SELECT * FROM category_rules")
    fun getAllCategories(): Flow<List<CategoryRule>>
}

// Change version from 3 to 4 (or whatever your next number is)
@Database(entities = [Transaction::class, RegexRule::class, CategoryRule::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java, "sms_tracker_db"
                )
                    .fallbackToDestructiveMigration() // <--- CRITICAL LINE
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}