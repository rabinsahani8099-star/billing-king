package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        BusinessSettings::class,
        Product::class,
        Customer::class,
        Supplier::class,
        Invoice::class,
        InvoiceItem::class,
        StockTransaction::class,
        Expense::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun businessSettingsDao(): BusinessSettingsDao
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun supplierDao(): SupplierDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun invoiceItemDao(): InvoiceItemDao
    abstract fun stockTransactionDao(): StockTransactionDao
    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "billing_inventory_database"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(DatabaseCallback(scope))
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class DatabaseCallback(
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    populateDatabase(database)
                }
            }
        }

        suspend fun populateDatabase(database: AppDatabase) {
            val settingsDao = database.businessSettingsDao()
            // Check if settings already exist
            val existing = settingsDao.getSettingsDirect()
            if (existing == null) {
                settingsDao.insertSettings(
                    BusinessSettings(
                        id = 1,
                        businessName = "Indian Traders",
                        gstNumber = "27AAAAA1111A1Z1", // Placeholder Indian GSTIN
                        address = "123, MG Road, Mumbai, Maharashtra",
                        phone = "+91 98765 43210",
                        upiId = "merchant@upi", // Default merchant UPI ID
                        requireAdminPin = false
                    )
                )
            }
        }
    }
}
