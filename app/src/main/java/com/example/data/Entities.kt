package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "business_settings")
data class BusinessSettings(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "My Business",
    val gstNumber: String = "",
    val address: String = "",
    val phone: String = "",
    val upiId: String = "",
    val invoiceLogoUri: String = "",
    val pin: String = "1234",
    val employeePin: String = "5678",
    val requireAdminPin: Boolean = false,
    val printerIp: String = "",
    val printerPort: Int = 9100,
    val bluetoothAddress: String = "",
    val paperSize: String = "3inch" // "2inch" or "3inch"
) : Serializable

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val barcode: String = "",
    val purchasePrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val gstRate: Double = 18.0, // e.g. 18.0%
    val stock: Double = 0.0,
    val minStock: Double = 5.0,
    val category: String = "General"
) : Serializable

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val gstNumber: String = "",
    val address: String = ""
) : Serializable

@Entity(tableName = "suppliers")
data class Supplier(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val gstNumber: String = "",
    val address: String = ""
) : Serializable

@Entity(tableName = "invoices")
data class Invoice(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val invoiceNumber: String,
    val date: Long = System.currentTimeMillis(),
    val customerId: Int? = null,
    val customerName: String = "Cash Customer",
    val customerPhone: String = "",
    val totalAmount: Double = 0.0,
    val totalTax: Double = 0.0,
    val discount: Double = 0.0,
    val paymentMethod: String = "Cash", // "Cash", "UPI", "Card", "Mixed"
    val paidAmount: Double = 0.0,
    val status: String = "Paid" // "Paid", "Pending", "Refunded"
) : Serializable

@Entity(tableName = "invoice_items")
data class InvoiceItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val invoiceId: Int,
    val productId: Int,
    val productName: String,
    val quantity: Double,
    val price: Double,
    val gstRate: Double,
    val total: Double
) : Serializable

@Entity(tableName = "stock_transactions")
data class StockTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val productId: Int,
    val productName: String,
    val quantity: Double,
    val type: String, // "Stock In", "Stock Out", "Sale", "Purchase", "Sale Return", "Purchase Return"
    val referenceId: String = "", // e.g. Invoice Number
    val date: Long = System.currentTimeMillis()
) : Serializable

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val amount: Double,
    val category: String,
    val date: Long = System.currentTimeMillis(),
    val description: String = ""
) : Serializable
