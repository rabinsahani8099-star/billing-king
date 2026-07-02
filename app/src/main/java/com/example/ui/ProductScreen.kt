package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.Product
import com.example.data.StockTransaction
import com.example.viewmodel.AppViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductScreen(
    viewModel: AppViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val products by viewModel.products.collectAsState()
    val transactions by viewModel.transactions.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0: Products list, 1: Stock Registry
    var searchQuery by remember { mutableStateOf("") }
    
    // Dialog Triggers
    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showAdjustStockDialog by remember { mutableStateOf(false) }
    var selectedAdjustProduct by remember { mutableStateOf<Product?>(null) }

    val filteredProducts = remember(searchQuery, products) {
        if (searchQuery.isEmpty()) products
        else products.filter {
            it.name.contains(searchQuery, ignoreCase = true) || 
            it.barcode.contains(searchQuery) ||
            it.category.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Inventory & Product Hub", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            )
        },
        floatingActionButton = {
            if (activeTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductDialog = true
                    },
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Product")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Tabs Bar
            TabRow(selectedTabIndex = activeTab) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("All Products", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Stock Log & Adjust", fontWeight = FontWeight.Bold) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (activeTab == 0) {
                // Products Listing Screen
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search Products...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (filteredProducts.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No Products Found", color = Color.Gray)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 80.dp)
                        ) {
                            items(filteredProducts) { product ->
                                ProductRowItem(
                                    product = product,
                                    onEdit = {
                                        editingProduct = product
                                        showProductDialog = true
                                    },
                                    onAdjustStock = {
                                        selectedAdjustProduct = product
                                        showAdjustStockDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Stock Transactions History Listing
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Recent Stock Adjustments & Activity Log",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (transactions.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text("No stock activities logged yet", color = Color.Gray)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(transactions) { txn ->
                                TransactionRowItem(txn)
                            }
                        }
                    }
                }
            }
        }
    }

    // dialog for add/edit product
    if (showProductDialog) {
        AddEditProductDialog(
            product = editingProduct,
            onDismiss = { showProductDialog = false },
            onSave = { name, barcode, pPrice, sPrice, gst, stock, min, cat ->
                val updated = Product(
                    id = editingProduct?.id ?: 0,
                    name = name,
                    barcode = barcode,
                    purchasePrice = pPrice,
                    salePrice = sPrice,
                    gstRate = gst,
                    stock = stock,
                    minStock = min,
                    category = cat
                )
                viewModel.createOrUpdateProduct(updated)
                showProductDialog = false
                Toast.makeText(context, "Product Saved!", Toast.LENGTH_SHORT).show()
            },
            onDelete = editingProduct?.let { prod ->
                {
                    viewModel.deleteProduct(prod)
                    showProductDialog = false
                    Toast.makeText(context, "Product Deleted!", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // dialog for stock In / Stock Out manual adjustment
    if (showAdjustStockDialog && selectedAdjustProduct != null) {
        AdjustStockDialog(
            product = selectedAdjustProduct!!,
            onDismiss = { showAdjustStockDialog = false },
            onConfirm = { qty, type, reason ->
                viewModel.adjustProductStock(
                    selectedAdjustProduct!!.id,
                    selectedAdjustProduct!!.name,
                    qty,
                    type,
                    reason
                )
                showAdjustStockDialog = false
                Toast.makeText(context, "Stock Adjusted!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun ProductRowItem(
    product: Product,
    onEdit: () -> Unit,
    onAdjustStock: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.5f)) {
                    Text(product.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    if (product.barcode.isNotEmpty()) {
                        Text("Barcode: ${product.barcode}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }

                // Edit Button
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Product", tint = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Sale Price (₹)", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Text("₹${product.salePrice}", fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("Purchase Price (₹)", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Text("₹${product.purchasePrice}", fontWeight = FontWeight.Bold, color = Color.DarkGray)
                }
                Column {
                    Text("GST Rate (%)", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Text("${product.gstRate}%", fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Current Stock", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    val isLow = product.stock <= product.minStock
                    Text(
                        text = product.stock.toString(),
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isLow) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Adjust Stock Action Tile Click
            Button(
                onClick = onAdjustStock,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
            ) {
                Icon(Icons.Default.ImportExport, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Manual Stock Adjustment")
            }
        }
    }
}

@Composable
fun TransactionRowItem(txn: StockTransaction) {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    val formattedDate = sdf.format(Date(txn.date))

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when (txn.type) {
                "Stock In", "Purchase" -> Color(0xFFE8F5E9) // Light green
                "Stock Out", "Sale" -> Color(0xFFFFEBEE) // Light red
                else -> MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.5f)) {
                Text(txn.productName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${txn.type} ${if (txn.referenceId.isNotEmpty()) "- Ref: ${txn.referenceId}" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.DarkGray
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                val sign = if (txn.type == "Stock In" || txn.type == "Purchase") "+" else "-"
                val textColor = if (txn.type == "Stock In" || txn.type == "Purchase") Color(0xFF2E7D32) else Color(0xFFC62828)
                
                Text(
                    text = "$sign${txn.quantity}",
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(formattedDate, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }
    }
}

@Composable
fun AddEditProductDialog(
    product: Product?,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Double, Double, Double, Double, String) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(product?.name ?: "") }
    var barcode by remember { mutableStateOf(product?.barcode ?: "") }
    var purchasePrice by remember { mutableStateOf(product?.purchasePrice?.toString() ?: "") }
    var salePrice by remember { mutableStateOf(product?.salePrice?.toString() ?: "") }
    var gstRate by remember { mutableStateOf(product?.gstRate ?: 18.0) }
    var stock by remember { mutableStateOf(product?.stock?.toString() ?: "") }
    var minStock by remember { mutableStateOf(product?.minStock?.toString() ?: "5") }
    var category by remember { mutableStateOf(product?.category ?: "General") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = if (product == null) "New Product Details" else "Edit Product Details",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Product Name *") },
                        modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                    )
                }

                item {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("Barcode / SKU") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = purchasePrice,
                            onValueChange = { purchasePrice = it },
                            label = { Text("Purchase Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = salePrice,
                            onValueChange = { salePrice = it },
                            label = { Text("Sale Price (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("product_sale_price_input")
                        )
                    }
                }

                item {
                    Column {
                        Text("GST Slab Rate (%)", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(0.0, 5.0, 12.0, 18.0, 28.0).forEach { rate ->
                                val isSelected = gstRate == rate
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { gstRate = rate },
                                    label = { Text("${rate.toInt()}%") }
                                )
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stock,
                            onValueChange = { stock = it },
                            label = { Text("Stock Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minStock,
                            onValueChange = { minStock = it },
                            label = { Text("Min Low Limit") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text("Cancel")
                        }
                        if (onDelete != null) {
                            Button(
                                onClick = onDelete,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Delete")
                            }
                        }
                        Button(
                            onClick = {
                                if (name.trim().isEmpty() || salePrice.trim().isEmpty()) return@Button
                                onSave(
                                    name,
                                    barcode,
                                    purchasePrice.toDoubleOrNull() ?: 0.0,
                                    salePrice.toDoubleOrNull() ?: 0.0,
                                    gstRate,
                                    stock.toDoubleOrNull() ?: 0.0,
                                    minStock.toDoubleOrNull() ?: 5.0,
                                    category
                                )
                            },
                            modifier = Modifier.weight(1.5f).testTag("save_product_button")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdjustStockDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, String) -> Unit
) {
    var qtyString by remember { mutableStateOf("") }
    var adjustType by remember { mutableStateOf("Stock In") } // "Stock In" or "Stock Out"
    var reason by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Stock Adjustment", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Text("Product: ${product.name}", style = MaterialTheme.typography.bodyMedium)

                // Adjustment Type Selector Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { adjustType = "Stock In" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (adjustType == "Stock In") Color(0xFF2E7D32) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (adjustType == "Stock In") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Stock In (+)")
                    }
                    Button(
                        onClick = { adjustType = "Stock Out" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (adjustType == "Stock Out") Color(0xFFC62828) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (adjustType == "Stock Out") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Stock Out (-)")
                    }
                }

                OutlinedTextField(
                    value = qtyString,
                    onValueChange = { qtyString = it },
                    label = { Text("Adjustment Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Notes (e.g. Purchase, Damage)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val qty = qtyString.toDoubleOrNull() ?: 0.0
                            if (qty <= 0) return@Button
                            onConfirm(qty, adjustType, reason)
                        },
                        modifier = Modifier.weight(1.5f),
                        enabled = qtyString.isNotEmpty()
                    ) {
                        Text("Confirm")
                    }
                }
            }
        }
    }
}
