package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private enum class StoreItemStockFilter {
    ALL, IN_STOCK, LOW_STOCK, OUT_OF_STOCK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreItemsScreen(
    state: KhataUiState,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onOpenInventory: () -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(StoreItemStockFilter.ALL) }

    val totalUnits = remember(state.products) { state.products.sumOf { it.stockQty } }

    val filteredProducts = remember(state.products, searchQuery, filter) {
        state.products
            .filter {
                when (filter) {
                    StoreItemStockFilter.ALL -> true
                    StoreItemStockFilter.IN_STOCK -> it.stockQty > it.lowStockThreshold
                    StoreItemStockFilter.LOW_STOCK -> it.stockQty in 1..it.lowStockThreshold
                    StoreItemStockFilter.OUT_OF_STOCK -> it.stockQty <= 0
                }
            }
            .filter {
                searchQuery.isBlank() ||
                    it.name.contains(searchQuery, ignoreCase = true) ||
                    it.sku.contains(searchQuery, ignoreCase = true) ||
                    it.category.contains(searchQuery, ignoreCase = true)
            }
    }

    Scaffold(
        topBar = {
            if (showBackButton) {
                TopAppBar(
                    title = { Text(strings.storeItemsTitle) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("store_items_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Valuation Summary Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(NavyPrimary, Color(0xFF103861), TealSecondary)
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = strings.totalStockCostPrice,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            MoneyText(
                                paise = state.inventoryCostValuePaise,
                                color = Color(0xFF6EE7B7),
                                fontSize = 30.sp,
                                exact = true
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = strings.totalItemsPresent,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = "${state.products.size} (${totalUnits} ${strings.totalUnitsInStock})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = strings.totalRetailValue,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        text = MoneyUtils.formatInrExact(state.inventoryRetailValuePaise),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color(0xFF99F6E4),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search & Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        placeholder = { Text(strings.searchProductHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_items_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = filter == StoreItemStockFilter.ALL,
                            onClick = { filter = StoreItemStockFilter.ALL },
                            label = { Text("${strings.allFilter} (${state.products.size})") }
                        )
                        FilterChip(
                            selected = filter == StoreItemStockFilter.IN_STOCK,
                            onClick = { filter = StoreItemStockFilter.IN_STOCK },
                            label = {
                                Text("In Stock (${state.products.count { it.stockQty > it.lowStockThreshold }})")
                            }
                        )
                        FilterChip(
                            selected = filter == StoreItemStockFilter.LOW_STOCK,
                            onClick = { filter = StoreItemStockFilter.LOW_STOCK },
                            label = {
                                Text("${strings.lowStockFilter} (${state.products.count { it.stockQty in 1..it.lowStockThreshold }})")
                            }
                        )
                        FilterChip(
                            selected = filter == StoreItemStockFilter.OUT_OF_STOCK,
                            onClick = { filter = StoreItemStockFilter.OUT_OF_STOCK },
                            label = {
                                Text("${strings.outOfStockBadge} (${state.products.count { it.stockQty <= 0 }})")
                            }
                        )
                    }
                }
            }

            if (filteredProducts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = "No Items Match",
                        subtitle = "Add or manage store items in the Inventory tab.",
                        ctaLabel = strings.navInventory,
                        onCtaClick = onOpenInventory
                    )
                }
            } else {
                items(filteredProducts, key = { it.id }) { product ->
                    val itemCostStockPaise = product.purchasePricePaise * product.stockQty.toLong()
                    val itemRetailStockPaise = product.sellingPricePaise * product.stockQty.toLong()
                    val outOfStock = product.stockQty <= 0
                    val isLow = product.stockQty in 1..product.lowStockThreshold

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_item_card_${product.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                        outOfStock -> CoralDanger.copy(alpha = 0.14f)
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
                                            outOfStock -> CoralDanger
                                            isLow -> AmberWarning
                                            else -> EmeraldPositive
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${strings.costLabel}: ${MoneyUtils.formatInr(product.purchasePricePaise)} • ${strings.sellLabel}: ${MoneyUtils.formatInr(product.sellingPricePaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Retail Total: ${MoneyUtils.formatInrExact(itemRetailStockPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TealSecondary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = strings.stockValueLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    MoneyText(
                                        paise = itemCostStockPaise,
                                        color = NavyPrimary,
                                        fontSize = 16.sp,
                                        exact = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
