package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.SyncSnapshot
import com.example.data.firebase.UserRole
import com.example.ui.screens.AccountSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdministratorDashboardScreen(
    viewModel: AdministratorViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val metrics = state.metrics

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "SwiftDrop Admin",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Role: ${UserRole.ADMINISTRATOR.label} (verified)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleAuditSheet(true) },
                        modifier = Modifier.testTag("admin_audit_button"),
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = "Audit log")
                    }
                    IconButton(
                        onClick = { viewModel.toggleAccountSheet(true) },
                        modifier = Modifier.testTag("admin_account_button"),
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = "Account and cloud sync")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                AdminTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    val icon = when (tab) {
                        AdminTab.OVERVIEW -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
                        AdminTab.USERS -> if (selected) Icons.Rounded.Group else Icons.Outlined.Group
                        AdminTab.STORES -> if (selected) Icons.Rounded.Storefront else Icons.Outlined.Storefront
                        AdminTab.RIDERS -> if (selected) Icons.Rounded.DeliveryDining else Icons.Outlined.DeliveryDining
                        AdminTab.ORDERS -> if (selected) Icons.Rounded.ReceiptLong else Icons.Outlined.ReceiptLong
                    }
                    val badgeCount = when (tab) {
                        AdminTab.STORES -> metrics.pendingRestaurantApps
                        AdminTab.RIDERS -> metrics.pendingRiderApps
                        AdminTab.ORDERS -> metrics.activeOrders
                        else -> 0
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        icon = {
                            if (badgeCount > 0) {
                                BadgedBox(badge = { Badge { Text("$badgeCount") } }) {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label, maxLines = 1) },
                        modifier = Modifier.testTag("admin_nav_${tab.name.lowercase()}"),
                    )
                }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.isLoading) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    CircularProgressIndicator()
                }
            } else {
                when (state.activeTab) {
                    AdminTab.OVERVIEW -> AdminOverviewTab(
                        state = state,
                        onOpenTab = viewModel::selectTab,
                    )
                    AdminTab.USERS -> AdminUsersTab(
                        state = state,
                        actorUid = viewModel.currentUser.uid,
                        onSearchChange = viewModel::setUserSearch,
                        onRoleFilterChange = viewModel::setUserRoleFilter,
                        onSetUserSuspended = viewModel::setUserSuspended,
                    )
                    AdminTab.STORES -> AdminStoresTab(
                        state = state,
                        onInspectMenu = viewModel::inspectRestaurantMenu,
                        onSetRestaurantSuspended = viewModel::setRestaurantSuspended,
                        onReviewApplication = viewModel::reviewRestaurantApplication,
                    )
                    AdminTab.RIDERS -> AdminRidersTab(
                        state = state,
                        onSetRiderSuspended = viewModel::setUserSuspended,
                        onReviewApplication = viewModel::reviewRiderApplication,
                    )
                    AdminTab.ORDERS -> AdminOrdersTab(
                        state = state,
                        onSearchChange = viewModel::setOrderSearch,
                        onStatusFilterChange = viewModel::setOrderStatusFilter,
                        onRestaurantFilterChange = viewModel::setOrderRestaurantFilter,
                        onRiderFilterChange = viewModel::setOrderRiderFilter,
                        onDateFilterChange = viewModel::setOrderDateFilter,
                        onClearFilters = viewModel::clearOrderFilters,
                        onAssignRider = viewModel::assignRiderToOrder,
                    )
                }
            }
        }
    }

    if (state.showAuditSheet) {
        AlertDialog(
            onDismissRequest = { viewModel.toggleAuditSheet(false) },
            title = { Text("Admin Audit Trail (${state.auditLogs.size})") },
            text = {
                if (state.auditLogs.isEmpty()) {
                    Text("No privileged actions recorded yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    ) {
                        state.auditLogs.take(40).forEach { log ->
                            Column {
                                Text(log.summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${log.action} · ${formatAdminDate(log.createdAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.toggleAuditSheet(false) }) { Text("Close") }
            },
        )
    }

    if (state.showAccountSheet) {
        AccountSheet(
            user = viewModel.currentUser,
            profile = state.currentUserProfile,
            syncSnapshot = SyncSnapshot(isOnline = state.isOnline),
            pendingCount = 0,
            onSyncNow = { viewModel.toggleAccountSheet(false) },
            onSignOut = {
                viewModel.toggleAccountSheet(false)
                onSignOut()
            },
            onDismiss = { viewModel.toggleAccountSheet(false) },
        )
    }
}

@Composable
private fun AdminOverviewTab(
    state: AdminUiState,
    onOpenTab: (AdminTab) -> Unit,
) {
    val metrics = state.metrics
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        state.errorMessage?.let { err ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        item {
            Text("Accounts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminMetricCard("Customers", metrics.totalCustomers, Modifier.weight(1f)) { onOpenTab(AdminTab.USERS) }
                AdminMetricCard("Owners", metrics.totalRestaurantOwners, Modifier.weight(1f)) { onOpenTab(AdminTab.USERS) }
                AdminMetricCard("Riders", metrics.totalDeliveryRiders, Modifier.weight(1f)) { onOpenTab(AdminTab.RIDERS) }
            }
        }

        item {
            Text("Partners & Applications", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminMetricCard("Restaurants", metrics.totalRestaurants, Modifier.weight(1f)) { onOpenTab(AdminTab.STORES) }
                AdminMetricCard("Store apps", metrics.pendingRestaurantApps, Modifier.weight(1f)) { onOpenTab(AdminTab.STORES) }
                AdminMetricCard("Rider apps", metrics.pendingRiderApps, Modifier.weight(1f)) { onOpenTab(AdminTab.RIDERS) }
            }
        }

        item {
            Text("Orders", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminMetricCard("Active", metrics.activeOrders, Modifier.weight(1f)) { onOpenTab(AdminTab.ORDERS) }
                AdminMetricCard("Completed", metrics.completedOrders, Modifier.weight(1f)) { onOpenTab(AdminTab.ORDERS) }
                AdminMetricCard("Cancelled", metrics.cancelledOrders, Modifier.weight(1f)) { onOpenTab(AdminTab.ORDERS) }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (state.isOnline) {
                        "Live Firestore totals · Admin accounts and role grants are protected by Firestore rules. Audit entries: ${state.auditLogs.size}."
                    } else {
                        "Offline mode · Showing cached Firestore records."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun AdminMetricCard(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = count.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
