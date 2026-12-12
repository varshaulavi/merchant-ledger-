package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.KhataUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldPositive
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.TealSecondary

@Composable
fun MoreHubScreen(
    state: KhataUiState,
    onOpenCustomers: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenAudit: () -> Unit,
    onOpenSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("more_hub_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Store Management & Analytics",
                style = MaterialTheme.typography.titleLarge
            )
        }
        item {
            MoreMenuCard(
                icon = Icons.Rounded.Group,
                title = "Customers",
                subtitle = "${state.activeCustomers.size} active accounts • Manage credit & reminders",
                accent = TealSecondary,
                tag = "nav_more_customers",
                onClick = onOpenCustomers
            )
        }
        item {
            MoreMenuCard(
                icon = Icons.Rounded.ReceiptLong,
                title = "Transactions & Bills",
                subtitle = "${state.transactions.size} ledger entries • ${state.bills.size} bills",
                accent = NavyPrimary,
                tag = "nav_more_transactions",
                onClick = onOpenTransactions
            )
        }
        item {
            MoreMenuCard(
                icon = Icons.Rounded.Assessment,
                title = "Financial Reports",
                subtitle = "Daily sales, monthly cashflow & stock valuation",
                accent = EmeraldPositive,
                tag = "nav_more_reports",
                onClick = onOpenReports
            )
        }
        item {
            MoreMenuCard(
                icon = Icons.Rounded.History,
                title = "Activity & Audit History",
                subtitle = "${state.auditLogs.size} immutable audit entries",
                accent = AmberWarning,
                tag = "nav_more_audit",
                onClick = onOpenAudit
            )
        }
        item {
            MoreMenuCard(
                icon = Icons.Rounded.Settings,
                title = "Shop Profile & Cloud Sync",
                subtitle = if (state.pendingSyncCount > 0) "${state.pendingSyncCount} items waiting to sync" else "All local SQLite changes synced",
                accent = NavyPrimary,
                tag = "nav_more_settings",
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun MoreMenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
