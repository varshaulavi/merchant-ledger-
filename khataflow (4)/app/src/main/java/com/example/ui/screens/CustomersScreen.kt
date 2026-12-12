package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CustomerEntity
import com.example.ui.KhataUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MoneyText
import com.example.ui.components.QuickAddCustomerDialog
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary
import com.example.util.LocalAppStrings
import com.example.util.MoneyUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomersScreen(
    state: KhataUiState,
    dueOnly: Boolean,
    onDueFilterChange: (Boolean) -> Unit,
    showBackButton: Boolean = false,
    onBack: () -> Unit,
    onOpenCustomerDetail: (String) -> Unit,
    onQuickAddCustomer: (name: String, phone: String, onDone: () -> Unit) -> Unit,
    onSaveCustomer: (
        existingId: String?,
        fullName: String,
        mobile: String,
        address: String,
        openingBalancePaise: Long,
        notes: String,
        onDone: () -> Unit
    ) -> Unit,
    onArchiveCustomer: (String, Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showQuickAddDialog by remember { mutableStateOf(false) }

    val archivedCount = remember(state.allCustomers) { state.allCustomers.count { it.archived } }

    val filtered = remember(state.allCustomers, searchQuery, dueOnly, showArchived) {
        state.allCustomers
            .filter { it.archived == showArchived }
            .filter { !dueOnly || showArchived || it.outstandingBalancePaise > 0L }
            .filter {
                searchQuery.isBlank() ||
                    it.fullName.contains(searchQuery, ignoreCase = true) ||
                    it.mobile.contains(searchQuery, ignoreCase = true)
            }
            .sortedWith(
                compareByDescending<CustomerEntity> { it.outstandingBalancePaise }
                    .thenBy { it.fullName.lowercase() }
            )
    }

    Scaffold(
        topBar = {
            if (showBackButton) {
                TopAppBar(
                    title = { Text("${strings.customersTitle} (${state.activeCustomers.size})") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .testTag("customers_screen")
        ) {
            Spacer(Modifier.height(10.dp))

            // Prominent "+ Add New Customer" button at the top
            Button(
                onClick = { showQuickAddDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = TealSecondary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("customers_add_button")
            ) {
                Icon(Icons.Rounded.PersonAdd, null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = strings.addNewCustomer,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                placeholder = { Text(strings.searchCustomerHint) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_search_input")
            )

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = !dueOnly && !showArchived,
                    onClick = {
                        showArchived = false
                        onDueFilterChange(false)
                    },
                    label = { Text("${strings.filterAllCustomers} (${state.activeCustomers.size})") },
                    modifier = Modifier.testTag("filter_all_customers_chip")
                )
                FilterChip(
                    selected = dueOnly && !showArchived,
                    onClick = {
                        showArchived = false
                        onDueFilterChange(true)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CoralDanger.copy(alpha = 0.16f),
                        selectedLabelColor = CoralDanger
                    ),
                    label = { Text("${strings.filterDuePending} (${state.dueCustomersCount})") },
                    modifier = Modifier.testTag("filter_due_customers_chip")
                )
                if (archivedCount > 0) {
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("${strings.filterArchived} ($archivedCount)") }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.Group,
                    title = if (dueOnly) strings.noDueCustomersFound else strings.noCustomersFound,
                    subtitle = if (searchQuery.isNotBlank()) {
                        "Try another name or phone number."
                    } else if (dueOnly) {
                        strings.noPendingDuesSubtitle
                    } else {
                        "Tap '+ Add New Customer' above to add your first customer and create a bill."
                    },
                    ctaLabel = if (!dueOnly && !showArchived) strings.addNewCustomer else null,
                    onCtaClick = if (!dueOnly && !showArchived) {
                        { showQuickAddDialog = true }
                    } else null
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filtered, key = { it.id }) { customer ->
                        val hasDue = customer.outstandingBalancePaise > 0L
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenCustomerDetail(customer.id) }
                                .testTag("customer_card_${customer.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (hasDue) CoralDanger.copy(alpha = 0.14f)
                                                    else EmeraldPositive.copy(alpha = 0.14f)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = customer.fullName.take(1).uppercase(),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasDue) CoralDanger else EmeraldPositive
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = customer.fullName,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Phone,
                                                    null,
                                                    Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = customer.mobile,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        color = if (hasDue) CoralDanger.copy(alpha = 0.12f) else EmeraldPositive.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            MoneyText(
                                                paise = customer.outstandingBalancePaise,
                                                color = if (hasDue) CoralDanger else EmeraldPositive,
                                                fontSize = 16.sp
                                            )
                                            Text(
                                                text = if (hasDue) strings.dueBalanceLabel else strings.settledLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasDue) CoralDanger else EmeraldPositive
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = strings.tapToBillOrView,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TealSecondary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForward,
                                            null,
                                            tint = TealSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { editingCustomer = customer },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, "Edit customer", Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { onArchiveCustomer(customer.id, !customer.archived) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                if (customer.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                                if (customer.archived) "Restore customer" else "Archive customer",
                                                Modifier.size(18.dp)
                                            )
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

    if (showQuickAddDialog) {
        QuickAddCustomerDialog(
            onDismiss = { showQuickAddDialog = false },
            onSave = { name, phone ->
                onQuickAddCustomer(name, phone) {
                    showQuickAddDialog = false
                }
            }
        )
    }

    editingCustomer?.let { target ->
        CustomerEditorDialog(
            initial = target,
            onDismiss = { editingCustomer = null },
            onSave = { fullName, mobile, address, openingPaise, notes ->
                onSaveCustomer(target.id, fullName, mobile, address, openingPaise, notes) {
                    editingCustomer = null
                }
            }
        )
    }
}

@Composable
fun CustomerEditorDialog(
    initial: CustomerEntity?,
    onDismiss: () -> Unit,
    onSave: (fullName: String, mobile: String, address: String, openingPaise: Long, notes: String) -> Unit
) {
    var fullName by remember(initial) { mutableStateOf(initial?.fullName ?: "") }
    var mobile by remember(initial) { mutableStateOf(initial?.mobile ?: "") }
    var address by remember(initial) { mutableStateOf(initial?.address ?: "") }
    var openingText by remember(initial) {
        mutableStateOf(
            if (initial != null && initial.openingBalancePaise > 0) {
                MoneyUtils.paiseToInputString(initial.openingBalancePaise)
            } else ""
        )
    }
    var notes by remember(initial) { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Customer" else "Edit Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_mobile_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address / Shop Landmark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it },
                    label = { Text("Opening Balance (₹)") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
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
                    val openingPaise = if (openingText.isBlank()) 0L else MoneyUtils.parseRupeesToPaise(openingText)
                    when {
                        fullName.isBlank() -> error = "Enter customer name"
                        mobile.isBlank() -> error = "Enter mobile number"
                        openingPaise == null -> error = "Enter valid opening balance"
                        else -> onSave(fullName, mobile, address, openingPaise, notes)
                    }
                },
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
