package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Customer
import com.example.data.util.MoneyFormatter
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.StatusToneColors
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.MoneyMediumStyle

private enum class CustomerFilter {
    ALL,
    DUE,
    SETTLED,
    ARCHIVED;

    fun label(strings: AppStrings): String = when (this) {
        ALL -> strings.filterAll
        DUE -> strings.filterDueOnly
        SETTLED -> strings.filterSettled
        ARCHIVED -> strings.filterArchived
    }
}

@Composable
fun CustomersScreen(
    customers: List<Customer>,
    onCustomerClick: (Customer) -> Unit,
    onAddCustomerClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(CustomerFilter.ALL) }

    val filteredCustomers = remember(customers, searchQuery, selectedFilter) {
        customers.filter { cust ->
            val matchesFilter = when (selectedFilter) {
                CustomerFilter.ALL -> !cust.archived
                CustomerFilter.DUE -> !cust.archived && cust.outstandingBalancePaise > 0L
                CustomerFilter.SETTLED -> !cust.archived && cust.outstandingBalancePaise == 0L
                CustomerFilter.ARCHIVED -> cust.archived
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                cust.fullName.lowercase().contains(q) ||
                cust.mobile.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val totalDue = remember(customers) {
        customers.filter { !it.archived }.sumOf { it.outstandingBalancePaise }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddCustomerClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Customer")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.customerKhataTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${strings.totalDuePrefix} ${MoneyFormatter.formatInr(totalDue)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchCustomerHint) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = strings.clear)
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_search_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(CustomerFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label(strings)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (filteredCustomers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 24.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        EmptyStatePanel(
                            icon = Icons.Default.PersonAdd,
                            title = if (customers.isEmpty()) strings.noCustomersYet else strings.noMatchingCustomers,
                            subtitle = if (customers.isEmpty()) {
                                "Tap + to add your first Khata customer and track udhar & payments."
                            } else {
                                "Try clearing your search or switching the filter chip."
                            },
                            actionLabel = if (customers.isEmpty()) strings.addCustomer else null,
                            onActionClick = if (customers.isEmpty()) onAddCustomerClick else null
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredCustomers, key = { it.id }) { customer ->
                            CustomerListCard(
                                customer = customer,
                                onClick = { onCustomerClick(customer) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerListCard(
    customer: Customer,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isDue = customer.outstandingBalancePaise > 0L
    val (badgeBg, badgeFg) = StatusToneColors(isDue = isDue)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("customer_card_${customer.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            InitialsAvatar(name = customer.fullName, isDue = isDue)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customer.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(customer.mobile)
                        if (customer.address.isNotBlank()) {
                            append(" • ")
                            append(customer.address)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                color = badgeBg,
                shape = MaterialTheme.shapes.small
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = MoneyFormatter.formatInr(customer.outstandingBalancePaise),
                        style = MoneyMediumStyle,
                        color = badgeFg
                    )
                    Text(
                        text = if (isDue) strings.dueLabel else strings.settledLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCustomerSheet(
    existingCustomer: Customer?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (fullName: String, mobile: String, address: String, openingBalancePaise: Long, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fullName by remember(existingCustomer) { mutableStateOf(existingCustomer?.fullName ?: "") }
    var mobile by remember(existingCustomer) { mutableStateOf(existingCustomer?.mobile ?: "") }
    var address by remember(existingCustomer) { mutableStateOf(existingCustomer?.address ?: "") }
    var openingRupees by remember(existingCustomer) {
        mutableStateOf(
            if (existingCustomer != null && existingCustomer.openingBalancePaise > 0L) {
                MoneyFormatter.formatEditableRupees(existingCustomer.openingBalancePaise)
            } else ""
        )
    }
    var notes by remember(existingCustomer) { mutableStateOf(existingCustomer?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingCustomer == null) "Add Khata Customer" else "Edit Customer",
                style = MaterialTheme.typography.headlineSmall
            )
            OutlinedTextField(
                value = fullName,
                onValueChange = {
                    fullName = it.take(80)
                    validationError = null
                },
                label = { Text("Customer Full Name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_name_input")
            )
            OutlinedTextField(
                value = mobile,
                onValueChange = {
                    mobile = it.take(20)
                    validationError = null
                },
                label = { Text("Mobile Number *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_mobile_input")
            )
            OutlinedTextField(
                value = openingRupees,
                onValueChange = {
                    openingRupees = it
                    validationError = null
                },
                label = { Text("Opening Balance (₹)") },
                placeholder = { Text("0") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_opening_input")
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it.take(200) },
                label = { Text("Address / Area (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(300) },
                label = { Text("Notes (Optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    val cleanName = fullName.trim()
                    val cleanMobile = mobile.trim()
                    if (cleanName.isEmpty()) {
                        validationError = "Please enter customer name."
                        return@Button
                    }
                    if (cleanMobile.isEmpty()) {
                        validationError = "Please enter mobile number."
                        return@Button
                    }
                    val openingPaise = if (openingRupees.isBlank()) {
                        0L
                    } else {
                        MoneyFormatter.parseRupeesToPaise(openingRupees) ?: run {
                            validationError = "Enter a valid rupee amount (up to 2 decimals)."
                            return@Button
                        }
                    }
                    onSave(cleanName, cleanMobile, address.trim(), openingPaise, notes.trim())
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_customer_button")
            ) {
                Text(
                    text = if (isSaving) "Saving..." else if (existingCustomer == null) "Save Customer" else "Update Customer",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
