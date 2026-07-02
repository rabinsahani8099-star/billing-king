package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.*
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.CartItem
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val activeCart by viewModel.activeCart.collectAsState()
    val customers by viewModel.customers.collectAsState()
    val products by viewModel.products.collectAsState()
    val selectedCustomer by viewModel.selectedCustomer.collectAsState()
    val cartTotals by viewModel.cartTotals.collectAsState()
    val paymentMethod by viewModel.paymentMethod.collectAsState()
    val billingDiscount by viewModel.billingDiscount.collectAsState()
    val businessSettings by viewModel.settings.collectAsState()

    // UI state variables
    var searchQuery by remember { mutableStateOf("") }
    var isScanningMode by remember { mutableStateOf(false) }
    var showCustomerDropdown by remember { mutableStateOf(false) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var createdInvoice by remember { mutableStateOf<Invoice?>(null) }
    var generatedPdfFile by remember { mutableStateOf<File?>(null) }
    
    // UPI QR state
    var showUpiQrDialog by remember { mutableStateOf(false) }
    var upiQrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Filter products based on search
    val filteredProducts = remember(searchQuery, products) {
        if (searchQuery.isEmpty()) emptyList()
        else products.filter {
            it.name.contains(searchQuery, ignoreCase = true) || 
            it.barcode.contains(searchQuery)
        }
    }

    if (isScanningMode) {
        BarcodeScannerView(
            onDismiss = { isScanningMode = false },
            onBarcodeScanned = { barcode ->
                scope.launch {
                    val added = viewModel.addScannedProductToCart(barcode)
                    if (added) {
                        Toast.makeText(context, "Product Scanned!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "No product found with barcode: $barcode", Toast.LENGTH_LONG).show()
                    }
                    isScanningMode = false
                }
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("GST Tax Invoice POS", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { isScanningMode = true },
                        modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Item", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Search Bar with autocomplete listing
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search product name or barcode") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("product_search_input")
                )

                if (filteredProducts.isNotEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 64.dp)
                            .heightIn(max = 200.dp),
                        elevation = CardDefaults.cardElevation(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        LazyColumn {
                            items(filteredProducts) { product ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(product.name, fontWeight = FontWeight.Bold)
                                            Text("₹${product.salePrice} (Stock: ${product.stock})")
                                        }
                                    },
                                    onClick = {
                                        viewModel.addProductToCart(product, 1.0)
                                        searchQuery = ""
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Active Customer Selection Box
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = selectedCustomer?.name ?: "Cash / Counter Customer",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Box {
                        TextButton(onClick = { showCustomerDropdown = true }) {
                            Text("Select Customer")
                        }
                        DropdownMenu(
                            expanded = showCustomerDropdown,
                            onDismissRequest = { showCustomerDropdown = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Cash / Counter Customer") },
                                onClick = {
                                    viewModel.selectCustomer(null)
                                    showCustomerDropdown = false
                                }
                            )
                            customers.forEach { customer ->
                                DropdownMenuItem(
                                    text = { Text("${customer.name} (${customer.phone})") },
                                    onClick = {
                                        viewModel.selectCustomer(customer)
                                        showCustomerDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Cart Items List
            Text(
                text = "Cart Items (${activeCart.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (activeCart.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Cart is Empty", color = Color.Gray)
                        Text("Search or scan barcodes to add items", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeCart) { cartItem ->
                        CartItemRow(
                            cartItem = cartItem,
                            onQtyChange = { qty -> viewModel.updateCartQuantity(cartItem.product.id, qty) },
                            onDiscountChange = { disc -> viewModel.updateCartDiscount(cartItem.product.id, disc) }
                        )
                    }
                }
            }

            // 4. Totals and Payment Bar
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Split GST tax details
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal (Excl. Tax)", style = MaterialTheme.typography.bodySmall)
                        Text(String.format(Locale.getDefault(), "₹%.2f", cartTotals.subTotalBeforeTax), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("CGST (Central Tax)", style = MaterialTheme.typography.bodySmall)
                        Text(String.format(Locale.getDefault(), "₹%.2f", cartTotals.cgst), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("SGST (State Tax)", style = MaterialTheme.typography.bodySmall)
                        Text(String.format(Locale.getDefault(), "₹%.2f", cartTotals.sgst), style = MaterialTheme.typography.bodySmall)
                    }

                    // Bill discount
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bill Discount (₹)", style = MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { viewModel.setBillingDiscount((billingDiscount - 10).coerceAtLeast(0.0)) }) {
                                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Text(billingDiscount.toString(), fontWeight = FontWeight.Bold)
                            IconButton(onClick = { viewModel.setBillingDiscount(billingDiscount + 10) }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Divider()

                    // Grand total
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Grand Total", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = String.format(Locale.getDefault(), "₹%.2f", cartTotals.finalBillAmount),
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Payment modes buttons row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Cash", "UPI", "Card").forEach { method ->
                            val isSelected = paymentMethod == method
                            Button(
                                onClick = { viewModel.setPaymentMethod(method) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                            ) {
                                Text(method, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    // Checkout CTA Button
                    Button(
                        onClick = {
                            if (activeCart.isEmpty()) {
                                Toast.makeText(context, "Please add items to cart", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            if (paymentMethod == "UPI") {
                                // Generate UPI QR code dialog
                                val merchantUpi = businessSettings?.upiId ?: "merchant@upi"
                                val businessName = businessSettings?.businessName ?: "GST Merchant"
                                val billAmount = cartTotals.finalBillAmount
                                val upiString = "upi://pay?pa=$merchantUpi&pn=${Uri.encode(businessName)}&am=$billAmount&cu=INR"
                                upiQrBitmap = QrCodeGenerator.generateQrCode(upiString)
                                showUpiQrDialog = true
                            } else {
                                scope.launch {
                                    val invoice = viewModel.checkoutActiveCart()
                                    if (invoice != null) {
                                        val items = viewModel.repository.getInvoiceItems(invoice.id)
                                        val generatedPdf = PdfInvoiceGenerator.generateInvoicePdf(
                                            context,
                                            businessSettings ?: BusinessSettings(),
                                            invoice,
                                            items
                                        )
                                        createdInvoice = invoice
                                        generatedPdfFile = generatedPdf
                                        showSuccessDialog = true
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("checkout_invoice_button"),
                        enabled = activeCart.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Create Tax Invoice")
                    }
                }
            }
        }
    }

    // Dynamic UPI QR Payment Dialog
    if (showUpiQrDialog) {
        Dialog(onDismissRequest = { showUpiQrDialog = false }) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Pay via UPI QR Code", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text("Scan using BHIM, PhonePe, Paytm, Google Pay", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)

                    upiQrBitmap?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "UPI Dynamic QR Code",
                            modifier = Modifier.size(220.dp).border(1.dp, Color.LightGray)
                        )
                    }

                    Text(
                        text = String.format(Locale.getDefault(), "Amount: ₹%.2f", cartTotals.finalBillAmount),
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showUpiQrDialog = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                showUpiQrDialog = false
                                scope.launch {
                                    val invoice = viewModel.checkoutActiveCart()
                                    if (invoice != null) {
                                        val items = viewModel.repository.getInvoiceItems(invoice.id)
                                        val generatedPdf = PdfInvoiceGenerator.generateInvoicePdf(
                                            context,
                                            businessSettings ?: BusinessSettings(),
                                            invoice,
                                            items
                                        )
                                        createdInvoice = invoice
                                        generatedPdfFile = generatedPdf
                                        showSuccessDialog = true
                                    }
                                }
                            },
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Text("Confirm Paid")
                        }
                    }
                }
            }
        }
    }

    // Success invoice created + Share & Print dialog
    if (showSuccessDialog && createdInvoice != null) {
        Dialog(onDismissRequest = { showSuccessDialog = false }) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(64.dp)
                    )
                    Text("Invoice Created!", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text("Invoice No: ${createdInvoice!!.invoiceNumber}", style = MaterialTheme.typography.bodyMedium)
                    Text("Amount: ₹${createdInvoice!!.totalAmount}", fontWeight = FontWeight.Bold)

                    Divider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                generatedPdfFile?.let { file ->
                                    PdfInvoiceGenerator.printInvoicePdf(context, file)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Print", fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                generatedPdfFile?.let { file ->
                                    PdfInvoiceGenerator.shareInvoicePdf(context, file)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)), // WhatsApp Green
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share", fontSize = 12.sp)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            showSuccessDialog = false
                            createdInvoice = null
                            generatedPdfFile = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

@Composable
fun CartItemRow(
    cartItem: CartItem,
    onQtyChange: (Double) -> Unit,
    onDiscountChange: (Double) -> Unit
) {
    var showDiscountEditor by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.5f)) {
                    Text(cartItem.product.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("MRP: ₹${cartItem.product.salePrice} (GST ${cartItem.product.gstRate}%)", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }

                // Increment/Decrement Qty Actions
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onQtyChange(cartItem.quantity - 1) }) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        text = cartItem.quantity.toInt().toString(),
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    IconButton(onClick = { onQtyChange(cartItem.quantity + 1) }) {
                        Icon(Icons.Default.Add, contentDescription = "Increase", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.clickable { showDiscountEditor = !showDiscountEditor },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Discount, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Discount: ${cartItem.discountPercent}%",
                        color = Color(0xFFC62828),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = String.format(Locale.getDefault(), "Total: ₹%.2f", cartItem.itemTotal),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = showDiscountEditor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Set Item Discount (%):", style = MaterialTheme.typography.bodySmall)
                    listOf(0.0, 5.0, 10.0, 15.0).forEach { disc ->
                        Button(
                            onClick = {
                                onDiscountChange(disc)
                                showDiscountEditor = false
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (cartItem.discountPercent == disc) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (cartItem.discountPercent == disc) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("${disc.toInt()}%", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}
