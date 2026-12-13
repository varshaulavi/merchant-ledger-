package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLog
import com.example.data.model.ShopProfile
import com.example.data.model.TxType
import com.example.data.util.MoneyFormatter
import com.example.ui.components.EmptyStatePanel
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.viewmodel.KhataDashboardData
import kotlinx.coroutines.launch

private enum class AuditFilter {
    ALL,
    CUSTOMER,
    BILL,
    PRODUCT,
    TRANSACTION;

    fun label(strings: AppStrings): String = when (this) {
        ALL -> strings.filterAll
        CUSTOMER -> strings.navKhata
        BILL -> strings.navBill
        PRODUCT -> strings.navStock
        TRANSACTION -> strings.dueLabel
    }

    fun matches(entityType: String): Boolean = when (this) {
        ALL -> true
        else -> entityType.equals(name, ignoreCase = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsAndSettingsScreen(
    data: KhataDashboardData,
    userEmail: String?,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    isSaving: Boolean,
    onSaveShopProfile: (
        shopName: String,
        ownerName: String,
        mobile: String,
        address: String,
        threshold: Long,
        exists: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showEditShopDialog by remember { mutableStateOf(false) }
    var selectedAuditFilter by remember { mutableStateOf(AuditFilter.ALL) }
    var showAllAuditLogs by remember { mutableStateOf(false) }

    val filteredAuditLogs = remember(data.auditLogs, selectedAuditFilter) {
        data.auditLogs.filter { selectedAuditFilter.matches(it.entityType) }
    }
    val visibleAuditLogs = remember(filteredAuditLogs, showAllAuditLogs) {
        if (showAllAuditLogs) filteredAuditLogs else filteredAuditLogs.take(30)
    }

    val totalCreditAllTime = remember(data.transactions) {
        data.transactions
            .filter { it.txTypeEnum == TxType.CREDIT_SALE || it.txTypeEnum == TxType.CREDIT_ADJUSTMENT }
            .sumOf { it.amountPaise }
    }
    val totalCollectedAllTime = remember(data.transactions) {
        data.transactions
            .filter { it.txTypeEnum == TxType.PAYMENT_RECEIVED }
            .sumOf { it.amountPaise }
    }
    val totalCashSalesAllTime = remember(data.transactions) {
        data.transactions
            .filter { it.txTypeEnum == TxType.CASH_SALE }
            .sumOf { it.amountPaise }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.reportsShopSettingsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    AssistChip(
                        onClick = {
                            scope.launch { listState.animateScrollToItem(6) }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("${data.auditLogs.size}") },
                        modifier = Modifier.testTag("jump_to_audit_log_button")
                    )
                }
            }

            // Regional Language Selector Card (English, Kannada, Hindi)
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("language_selector_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = strings.languageSectionTitle,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = strings.languageSectionSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                val selected = currentLanguage == lang
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectLanguage(lang) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = {
                                        Text(
                                            text = if (lang == AppLanguage.ENGLISH) {
                                                lang.nativeLabel
                                            } else {
                                                "${lang.nativeLabel} (${lang.englishName})"
                                            }
                                        )
                                    },
                                    modifier = Modifier.testTag("lang_${lang.code}")
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Summary & PDF Report Section (From - To Month)
            item {
                MonthlyReportSection(
                    data = data,
                    onNotify = onNotify
                )
            }

            // Shop Profile Card
            item {
                val profile = data.shopProfile
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = profile?.shopName ?: strings.setupShopProfile,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            IconButton(
                                onClick = { showEditShopDialog = true },
                                modifier = Modifier.testTag("edit_shop_profile_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Shop Profile")
                            }
                        }
                        if (profile != null) {
                            Text(
                                text = "Owner: ${profile.ownerName} • ${profile.mobile}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (profile.address.isNotBlank()) {
                                Text(
                                    text = profile.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Default Low Stock Alert: ${profile.lowStockThreshold} units",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        } else {
                            Text(
                                text = "Add your store name, phone, and address to personalize shared receipts and reminders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = { showEditShopDialog = true }) {
                                Text(strings.configureShopDetails)
                            }
                        }
                    }
                }
            }

            // Financial Summary Grid
            item {
                Text(
                    text = strings.businessLedgerSummary,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryStatCard(strings.pendingReceivable, data.totalReceivablePaise, Modifier.weight(1f))
                        SummaryStatCard(strings.cashAndUpiSales, totalCashSalesAllTime, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryStatCard(strings.totalUdharGiven, totalCreditAllTime, Modifier.weight(1f))
                        SummaryStatCard(strings.totalCollected, totalCollectedAllTime, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryStatCard(strings.stockRetailValue, data.inventoryRetailValuePaise, Modifier.weight(1f))
                        SummaryStatCard(strings.stockCostValue, data.inventoryCostValuePaise, Modifier.weight(1f))
                    }
                }
            }

            // Account & Sign out
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.googleCloudSyncAccount, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = userEmail ?: strings.signedIn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onSignOut,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.signOut)
                        }
                    }
                }
            }

            // Immutable Activity Audit Log Section
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audit_log_section")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${strings.auditLogTitle} (${filteredAuditLogs.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.immutableBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AuditFilter.entries) { filter ->
                                FilterChip(
                                    selected = selectedAuditFilter == filter,
                                    onClick = {
                                        selectedAuditFilter = filter
                                        showAllAuditLogs = false
                                    },
                                    label = { Text(filter.label(strings)) }
                                )
                            }
                        }

                        HorizontalDivider()

                        if (visibleAuditLogs.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Default.History,
                                title = strings.noAuditEventsYet,
                                subtitle = strings.auditEmptySubtitle
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                visibleAuditLogs.forEach { log ->
                                    AuditLogRow(log)
                                }
                                if (!showAllAuditLogs && filteredAuditLogs.size > 30) {
                                    TextButton(
                                        onClick = { showAllAuditLogs = true },
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text("${strings.showAllLogs} (${filteredAuditLogs.size})")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showEditShopDialog) {
        ShopProfileDialog(
            existing = data.shopProfile,
            isSaving = isSaving,
            onDismiss = { showEditShopDialog = false },
            onSave = { shop, owner, mobile, address, threshold ->
                onSaveShopProfile(shop, owner, mobile, address, threshold, data.shopProfile != null) {
                    showEditShopDialog = false
                }
            }
        )
    }
}

@Composable
private fun SummaryStatCard(title: String, paise: Long, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = MoneyFormatter.formatInr(paise),
                style = MoneyMediumStyle,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AuditLogRow(log: AuditLog) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = log.action.replace("_", " "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = MoneyFormatter.formatDateTime(log.createdAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = log.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ShopProfileDialog(
    existing: ShopProfile?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (shopName: String, ownerName: String, mobile: String, address: String, threshold: Long) -> Unit
) {
    var shopName by remember(existing) { mutableStateOf(existing?.shopName ?: "") }
    var ownerName by remember(existing) { mutableStateOf(existing?.ownerName ?: "") }
    var mobile by remember(existing) { mutableStateOf(existing?.mobile ?: "") }
    var address by remember(existing) { mutableStateOf(existing?.address ?: "") }
    var thresholdText by remember(existing) { mutableStateOf((existing?.lowStockThreshold ?: 5L).toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shop Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it.take(80); error = null },
                    label = { Text("Shop Name *") },
                    singleLine = true,
                    modifier = Modifier.testTag("shop_name_input")
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it.take(60); error = null },
                    label = { Text("Owner Name *") },
                    singleLine = true,
                    modifier = Modifier.testTag("shop_owner_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it.take(20) },
                    label = { Text("Mobile") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it.take(200) },
                    label = { Text("Address") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { thresholdText = it },
                    label = { Text("Default Low Stock Alert Qty") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val threshold = thresholdText.trim().toLongOrNull() ?: 5L
                    if (shopName.isBlank() || ownerName.isBlank()) {
                        error = "Shop name and owner name are required."
                        return@Button
                    }
                    onSave(shopName.trim(), ownerName.trim(), mobile.trim(), address.trim(), threshold.coerceIn(0L, 10000L))
                },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
