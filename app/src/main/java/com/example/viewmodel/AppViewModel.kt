package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class CartItem(
    val product: Product,
    val quantity: Double,
    val discountPercent: Double = 0.0
) {
    // Standard retail calculation: SalePrice is inclusive of GST.
    // Base Price = SalePrice / (1 + (GstRate / 100))
    val basePricePerUnit: Double
        get() = product.salePrice / (1 + (product.gstRate / 100.0))

    val discountedBasePricePerUnit: Double
        get() = basePricePerUnit * (1 - (discountPercent / 100.0))

    val gstPerUnit: Double
        get() = discountedBasePricePerUnit * (product.gstRate / 100.0)

    val itemGstTotal: Double
        get() = gstPerUnit * quantity

    val itemBaseTotal: Double
        get() = discountedBasePricePerUnit * quantity

    val itemTotal: Double
        get() = (product.salePrice * (1 - (discountPercent / 100.0))) * quantity
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "AppViewModel"
    private val database = AppDatabase.getDatabase(application, viewModelScope)
    val repository = AppRepository(
        settingsDao = database.businessSettingsDao(),
        productDao = database.productDao(),
        customerDao = database.customerDao(),
        supplierDao = database.supplierDao(),
        invoiceDao = database.invoiceDao(),
        invoiceItemDao = database.invoiceItemDao(),
        stockTransactionDao = database.stockTransactionDao(),
        expenseDao = database.expenseDao()
    )

    // --- Core Database Flows ---
    val settings: StateFlow<BusinessSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val products: StateFlow<List<Product>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockProducts: StateFlow<List<Product>> = repository.lowStockProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<Customer>> = repository.allCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val suppliers: StateFlow<List<Supplier>> = repository.allSuppliers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<Invoice>> = repository.allInvoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<StockTransaction>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<Expense>> = repository.allExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Active Billing State ---
    private val _activeCart = MutableStateFlow<List<CartItem>>(emptyList())
    val activeCart: StateFlow<List<CartItem>> = _activeCart.asStateFlow()

    private val _selectedCustomer = MutableStateFlow<Customer?>(null)
    val selectedCustomer: StateFlow<Customer?> = _selectedCustomer.asStateFlow()

    private val _billingDiscount = MutableStateFlow(0.0) // Flat discount (₹)
    val billingDiscount: StateFlow<Double> = _billingDiscount.asStateFlow()

    private val _paymentMethod = MutableStateFlow("Cash") // Cash, UPI, Card, Mixed
    val paymentMethod: StateFlow<String> = _paymentMethod.asStateFlow()

    // --- Auth & Access Roles ---
    private val _currentPinUser = MutableStateFlow<String?>("Employee") // Default roles logged in
    val currentPinUser: StateFlow<String?> = _currentPinUser.asStateFlow()

    fun loginWithPin(pin: String): Boolean {
        val currentSettings = settings.value ?: return false
        return if (pin == currentSettings.pin) {
            _currentPinUser.value = "Admin"
            true
        } else if (pin == currentSettings.employeePin) {
            _currentPinUser.value = "Employee"
            true
        } else {
            false
        }
    }

    fun logout() {
        _currentPinUser.value = null
    }

    // --- Wireless Camera Server Flows ---
    val wirelessServerStatus = WirelessScannerManager.serverStatus
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Stopped")

    init {
        // Automatically listen to barcodes from the local Wireless Scan Server
        viewModelScope.launch {
            WirelessScannerManager.scannedBarcodes.collect { barcode ->
                Log.d(TAG, "Received wireless barcode: $barcode")
                addScannedProductToCart(barcode)
            }
        }
    }

    fun startWirelessServer() {
        WirelessScannerManager.startServer(viewModelScope)
    }

    fun stopWirelessServer() {
        WirelessScannerManager.stopServer()
    }

    // --- Cart Actions ---
    fun addProductToCart(product: Product, quantity: Double = 1.0) {
        val currentCart = _activeCart.value.toMutableList()
        val index = currentCart.indexOfFirst { it.product.id == product.id }
        if (index != -1) {
            val existing = currentCart[index]
            currentCart[index] = existing.copy(quantity = existing.quantity + quantity)
        } else {
            currentCart.add(CartItem(product, quantity))
        }
        _activeCart.value = currentCart
    }

    suspend fun addScannedProductToCart(barcode: String): Boolean {
        val product = repository.getProductByBarcode(barcode)
        return if (product != null) {
            addProductToCart(product, 1.0)
            true
        } else {
            false
        }
    }

    fun updateCartQuantity(productId: Int, newQty: Double) {
        if (newQty <= 0) {
            _activeCart.value = _activeCart.value.filter { it.product.id != productId }
        } else {
            _activeCart.value = _activeCart.value.map {
                if (it.product.id == productId) it.copy(quantity = newQty) else it
            }
        }
    }

    fun updateCartDiscount(productId: Int, discountPercent: Double) {
        _activeCart.value = _activeCart.value.map {
            if (it.product.id == productId) it.copy(discountPercent = discountPercent.coerceIn(0.0, 100.0)) else it
        }
    }

    fun selectCustomer(customer: Customer?) {
        _selectedCustomer.value = customer
    }

    fun setBillingDiscount(discount: Double) {
        _billingDiscount.value = discount.coerceAtLeast(0.0)
    }

    fun setPaymentMethod(method: String) {
        _paymentMethod.value = method
    }

    fun clearCart() {
        _activeCart.value = emptyList()
        _selectedCustomer.value = null
        _billingDiscount.value = 0.0
        _paymentMethod.value = "Cash"
    }

    // --- Indian GST Calculation totals ---
    val cartTotals: StateFlow<CartTotals> = _activeCart.combine(_billingDiscount) { cart, discount ->
        var subTotalBeforeTax = 0.0
        var totalGst = 0.0
        var totalInclusiveAmount = 0.0

        for (item in cart) {
            subTotalBeforeTax += item.itemBaseTotal
            totalGst += item.itemGstTotal
            totalInclusiveAmount += item.itemTotal
        }

        val finalAmount = (totalInclusiveAmount - discount).coerceAtLeast(0.0)
        
        // India GST consists of CGST (Central GST) and SGST (State GST)
        // Usually split 50/50 for intra-state. Let's do 50/50 CGST and SGST for local billing.
        val cgst = totalGst / 2.0
        val sgst = totalGst / 2.0

        CartTotals(
            subTotalBeforeTax = subTotalBeforeTax,
            cgst = cgst,
            sgst = sgst,
            totalTax = totalGst,
            totalInclusive = totalInclusiveAmount,
            finalBillAmount = finalAmount
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CartTotals())

    // --- Checkout Flow ---
    suspend fun checkoutActiveCart(): Invoice? {
        val cart = _activeCart.value
        if (cart.isEmpty()) return null

        val totals = cartTotals.value
        val invoiceNum = "INV-${System.currentTimeMillis() % 1000000000}"
        val customerObj = _selectedCustomer.value

        val invoice = Invoice(
            invoiceNumber = invoiceNum,
            customerId = customerObj?.id,
            customerName = customerObj?.name ?: "Cash Customer",
            customerPhone = customerObj?.phone ?: "",
            totalAmount = totals.finalBillAmount,
            totalTax = totals.totalTax,
            discount = _billingDiscount.value,
            paymentMethod = _paymentMethod.value,
            paidAmount = totals.finalBillAmount,
            status = "Paid"
        )

        val invoiceItems = cart.map {
            InvoiceItem(
                invoiceId = 0, // Assigned by Room
                productId = it.product.id,
                productName = it.product.name,
                quantity = it.quantity,
                price = it.product.salePrice,
                gstRate = it.product.gstRate,
                total = it.itemTotal
            )
        }

        repository.createInvoice(invoice, invoiceItems)
        clearCart()
        return invoice
    }

    // --- Product & Inventory CRUDS ---
    fun createOrUpdateProduct(product: Product) {
        viewModelScope.launch {
            if (product.id == 0) {
                repository.insertProduct(product)
            } else {
                repository.updateProduct(product)
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            repository.deleteProduct(product)
        }
    }

    fun adjustProductStock(productId: Int, productName: String, qty: Double, type: String, ref: String = "") {
        viewModelScope.launch {
            repository.adjustStock(productId, productName, qty, type, ref)
        }
    }

    // --- Expense Management ---
    fun addExpense(expense: Expense) {
        viewModelScope.launch {
            repository.insertExpense(expense)
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
        }
    }

    // --- Contact CRUDS ---
    fun addCustomer(customer: Customer) {
        viewModelScope.launch {
            repository.insertCustomer(customer)
        }
    }

    fun deleteCustomer(customer: Customer) {
        viewModelScope.launch {
            repository.deleteCustomer(customer)
        }
    }

    fun addSupplier(supplier: Supplier) {
        viewModelScope.launch {
            repository.insertSupplier(supplier)
        }
    }

    fun deleteSupplier(supplier: Supplier) {
        viewModelScope.launch {
            repository.deleteSupplier(supplier)
        }
    }

    // --- Settings CRUDS ---
    fun saveSettings(settings: BusinessSettings) {
        viewModelScope.launch {
            repository.updateSettings(settings)
        }
    }
}

data class CartTotals(
    val subTotalBeforeTax: Double = 0.0,
    val cgst: Double = 0.0,
    val sgst: Double = 0.0,
    val totalTax: Double = 0.0,
    val totalInclusive: Double = 0.0,
    val finalBillAmount: Double = 0.0
)
