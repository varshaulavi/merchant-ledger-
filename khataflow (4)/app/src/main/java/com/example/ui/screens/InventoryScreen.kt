package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExposurePlus1
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ProductEntity
import com.example.ui.KhataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

@Composable
fun InventoryScreen(
    state: KhataUiState,
    onSaveProduct: (
        existingId: String?,
        name: String,
        sku: String,
        category: String,
        unit: String,
        purchasePricePaise: Long,
        sellingPricePaise: Long,
        stockQty: Int,
        lowStockThreshold: Int,
        onDone: () -> Unit
    ) -> Unit,
    onAdjustStock: (productId: String, delta: Int, reason: String) -> Unit,
    onArchiveProduct: (productId: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var lowStockOnly by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var stockAdjustProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val categories = remember(state.products) {
        state.products.map { it.category }.distinct().sorted()
    }

    val filtered = remember(state.products, search, selectedCategory, lowStockOnly) {
        state.products
            .filter { selectedCategory == null || it.category == selectedCategory }
            .filter { !lowStockOnly || it.stockQty <= it.lowStockThreshold }
            .filter {
                search.isBlank() ||
                    it.name.contains(search, ignoreCase = true) ||
                    it.sku.contains(search, ignoreCase = true) ||
                    it.category.contains(search, ignoreCase = true)
            }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showEditor = true
                },
                containerColor = NavyPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, "Add Product")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .testTag("inventory_screen")
        ) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                placeholder = { Text("Search product name, SKU, or category...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = lowStockOnly,
                    onClick = { lowStockOnly = !lowStockOnly },
                    leadingIcon = {
                        if (state.lowStockProducts.isNotEmpty()) {
                            Icon(Icons.Rounded.WarningAmber, null, Modifier.size(16.dp), tint = AmberWarning)
                        }
                    },
                    label = { Text("${strings.lowStockFilter} (${state.lowStockProducts.size})") }
                )
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("${strings.allFilter} (${state.products.size})") }
                )
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Inventory2,
                    title = "No Inventory Items Found",
                    subtitle = "Add products with SKU, purchase/selling price, and stock level.",
                    ctaLabel = strings.addProduct,
                    onCtaClick = {
                        editingProduct = null
                        showEditor = true
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { product ->
                        val isLow = product.stockQty <= product.lowStockThreshold
                        val marginPct = if (product.purchasePricePaise > 0L) {
                            (((product.sellingPricePaise - product.purchasePricePaise).toDouble() / product.purchasePricePaise) * 100).toInt()
                        } else 0
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = product.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "SKU: ${product.sku} • ${product.category}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = when {
                                            product.stockQty == 0 -> CoralDanger.copy(alpha = 0.14f)
                                            isLow -> AmberWarning.copy(alpha = 0.14f)
                                            else -> EmeraldPositive.copy(alpha = 0.14f)
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "${product.stockQty} ${product.unit}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                product.stockQty == 0 -> CoralDanger
                                                isLow -> AmberWarning
                                                else -> EmeraldPositive
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("Sell: ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            MoneyText(paise = product.sellingPricePaise, fontSize = 14.sp, color = NavyPrimary)
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = "Cost: ${MoneyUtils.formatInr(product.purchasePricePaise)} (${marginPct}%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TealSecondary
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IconButton(
                                            onClick = { stockAdjustProduct = product },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Rounded.ExposurePlus1, "Adjust stock", Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                editingProduct = product
                                                showEditor = true
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, "Edit product", Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onArchiveProduct(product.id) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, "Remove product", Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ProductEditorDialog(
            initial = editingProduct,
            defaultThreshold = state.shopProfile?.lowStockThreshold ?: 5,
            onDismiss = { showEditor = false },
            onSave = { name, sku, cat, unit, cost, sell, qty, threshold ->
                onSaveProduct(editingProduct?.id, name, sku, cat, unit, cost, sell, qty, threshold) {
                    showEditor = false
                }
            }
        )
    }

    stockAdjustProduct?.let { prod ->
        StockAdjustDialog(
            product = prod,
            onDismiss = { stockAdjustProduct = null },
            onApply = { delta, reason ->
                onAdjustStock(prod.id, delta, reason)
                stockAdjustProduct = null
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    initial: ProductEntity?,
    defaultThreshold: Int,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Long, Int, Int) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var sku by remember(initial) { mutableStateOf(initial?.sku ?: "") }
    var category by remember(initial) { mutableStateOf(initial?.category ?: "Groceries") }
    var unit by remember(initial) { mutableStateOf(initial?.unit ?: "pcs") }
    var purchaseText by remember(initial) {
        mutableStateOf(initial?.let { MoneyUtils.paiseToInputString(it.purchasePricePaise) } ?: "")
    }
    var sellingText by remember(initial) {
        mutableStateOf(initial?.let { MoneyUtils.paiseToInputString(it.sellingPricePaise) } ?: "")
    }
    var stockText by remember(initial) { mutableStateOf(initial?.stockQty?.toString() ?: "") }
    var thresholdText by remember(initial) {
        mutableStateOf((initial?.lowStockThreshold ?: defaultThreshold).toString())
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Product" else "Edit Product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("SKU *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchaseText,
                        onValueChange = { purchaseText = it },
                        label = { Text("Cost (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellingText,
                        onValueChange = { sellingText = it },
                        label = { Text("Sell (₹) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it },
                        label = { Text("Stock Qty *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = thresholdText,
                        onValueChange = { thresholdText = it },
                        label = { Text("Low Alert") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (error != null) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = error ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cost = MoneyUtils.parseRupeesToPaise(purchaseText)
                    val sell = MoneyUtils.parseRupeesToPaise(sellingText)
                    val qty = stockText.trim().toIntOrNull()
                    val threshold = thresholdText.trim().toIntOrNull() ?: defaultThreshold
                    when {
                        name.isBlank() -> error = "Enter product name"
                        sku.isBlank() -> error = "Enter SKU"
                        cost == null -> error = "Enter valid purchase price"
                        sell == null -> error = "Enter valid selling price"
                        qty == null || qty < 0 -> error = "Enter valid stock quantity"
                        else -> onSave(name, sku, category, unit, cost, sell, qty, threshold)
                    }
                },
                modifier = Modifier.testTag("save_product_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun StockAdjustDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onApply: (delta: Int, reason: String) -> Unit
) {
    var deltaText by remember { mutableStateOf("10") }
    var reason by remember { mutableStateOf("New wholesale stock") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock: ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Current Stock: ${product.stockQty} ${product.unit}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { deltaText = "10" }) { Text("+10") }
                    OutlinedButton(onClick = { deltaText = "25" }) { Text("+25") }
                    OutlinedButton(onClick = { deltaText = "-1" }) { Text("-1") }
                }
                OutlinedTextField(
                    value = deltaText,
                    onValueChange = { deltaText = it; error = null },
                    label = { Text("Change (+ add / - deduct)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason for Audit Log") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error ?: "", color = CoralDanger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val delta = deltaText.trim().toIntOrNull()
                    when {
                        delta == null || delta == 0 -> error = "Enter non-zero adjustment"
                        product.stockQty + delta < 0 -> error = "Stock cannot go below 0"
                        else -> onApply(delta, reason)
                    }
                }
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
