package com.example.data

import kotlinx.coroutines.flow.Flow

class AppRepository(
    private val settingsDao: BusinessSettingsDao,
    private val productDao: ProductDao,
    private val customerDao: CustomerDao,
    private val supplierDao: SupplierDao,
    private val invoiceDao: InvoiceDao,
    private val invoiceItemDao: InvoiceItemDao,
    private val stockTransactionDao: StockTransactionDao,
    private val expenseDao: ExpenseDao
) {
    val settings: Flow<BusinessSettings?> = settingsDao.getSettings()
    suspend fun getSettingsDirect(): BusinessSettings? = settingsDao.getSettingsDirect()
    suspend fun updateSettings(settings: BusinessSettings) = settingsDao.insertSettings(settings)

    val allProducts: Flow<List<Product>> = productDao.getAllProducts()
    val lowStockProducts: Flow<List<Product>> = productDao.getLowStockProducts()
    suspend fun getProductById(id: Int): Product? = productDao.getProductById(id)
    suspend fun getProductByBarcode(barcode: String): Product? = productDao.getProductByBarcode(barcode)
    suspend fun insertProduct(product: Product): Long = productDao.insertProduct(product)
    suspend fun updateProduct(product: Product) = productDao.updateProduct(product)
    suspend fun deleteProduct(product: Product) = productDao.deleteProduct(product)

    val allCustomers: Flow<List<Customer>> = customerDao.getAllCustomers()
    suspend fun insertCustomer(customer: Customer): Long = customerDao.insertCustomer(customer)
    suspend fun deleteCustomer(customer: Customer) = customerDao.deleteCustomer(customer)

    val allSuppliers: Flow<List<Supplier>> = supplierDao.getAllSuppliers()
    suspend fun insertSupplier(supplier: Supplier): Long = supplierDao.insertSupplier(supplier)
    suspend fun deleteSupplier(supplier: Supplier) = supplierDao.deleteSupplier(supplier)

    val allInvoices: Flow<List<Invoice>> = invoiceDao.getAllInvoices()
    suspend fun getInvoiceById(id: Int): Invoice? = invoiceDao.getInvoiceById(id)
    suspend fun getInvoiceItems(invoiceId: Int): List<InvoiceItem> = invoiceItemDao.getItemsForInvoiceDirect(invoiceId)
    fun getInvoiceItemsFlow(invoiceId: Int): Flow<List<InvoiceItem>> = invoiceItemDao.getItemsForInvoice(invoiceId)
    suspend fun updateInvoiceStatus(invoiceId: Int, status: String) = invoiceDao.updateInvoiceStatus(invoiceId, status)
    suspend fun deleteInvoice(invoice: Invoice) = invoiceDao.deleteInvoice(invoice)

    val allTransactions: Flow<List<StockTransaction>> = stockTransactionDao.getAllTransactions()
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
    suspend fun insertExpense(expense: Expense): Long = expenseDao.insertExpense(expense)
    suspend fun deleteExpense(expense: Expense) = expenseDao.deleteExpense(expense)

    suspend fun createInvoice(invoice: Invoice, items: List<InvoiceItem>) {
        val invoiceId = invoiceDao.insertInvoice(invoice).toInt()
        val itemsWithId = items.map { it.copy(invoiceId = invoiceId) }
        invoiceItemDao.insertInvoiceItems(itemsWithId)
        
        for (item in itemsWithId) {
            productDao.updateStock(item.productId, -item.quantity)
            stockTransactionDao.insertTransaction(
                StockTransaction(
                    productId = item.productId,
                    productName = item.productName,
                    quantity = item.quantity,
                    type = "Sale",
                    referenceId = invoice.invoiceNumber
                )
            )
        }
    }

    suspend fun returnInvoice(invoice: Invoice, items: List<InvoiceItem>) {
        // Refund/Return
        invoiceDao.updateInvoiceStatus(invoice.id, "Refunded")
        for (item in items) {
            productDao.updateStock(item.productId, item.quantity)
            stockTransactionDao.insertTransaction(
                StockTransaction(
                    productId = item.productId,
                    productName = item.productName,
                    quantity = item.quantity,
                    type = "Sale Return",
                    referenceId = invoice.invoiceNumber
                )
            )
        }
    }

    suspend fun adjustStock(productId: Int, productName: String, quantity: Double, type: String, reference: String = "") {
        val multiplier = if (type == "Stock In" || type == "Purchase" || type == "Purchase Return") 1.0 else -1.0
        productDao.updateStock(productId, multiplier * quantity)
        stockTransactionDao.insertTransaction(
            StockTransaction(
                productId = productId,
                productName = productName,
                quantity = quantity,
                type = type,
                referenceId = reference
            )
        )
    }
}
