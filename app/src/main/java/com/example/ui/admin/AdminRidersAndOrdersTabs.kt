package com.example.ui.admin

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyFormat
import com.example.data.firebase.AdminValidators
import com.example.data.firebase.ApplicationStatus
import com.example.data.firebase.OrderDateFilter
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.RiderApplicationDoc
import com.example.data.firebase.UserProfileDoc

private val ORDER_STATUSES = listOf("CONFIRMED", "PREPARING", "PICKED_UP", "DELIVERED", "CANCELLED")

@Composable
internal fun AdminRidersTab(
    state: AdminUiState,
    onSetRiderSuspended: (UserProfileDoc, Boolean, String) -> Unit,
    onReviewApplication: (RiderApplicationDoc, Boolean, String) -> Unit,
) {
    var showApps by remember { mutableStateOf(false) }
    var inspectingRider by remember { mutableStateOf<UserProfileDoc?>(null) }
    var reviewingApp by remember { mutableStateOf<RiderApplicationDoc?>(null) }
    val pendingCount = state.riderApplications.count { it.parsedStatus == ApplicationStatus.PENDING }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            FilterChip(
                selected = !showApps,
                onClick = { showApps = false },
                label = { Text("Riders (${state.registeredRiders.size})") },
                modifier = Modifier.testTag("admin_riders_list_chip"),
            )
            FilterChip(
                selected = showApps,
                onClick = { showApps = true },
                label = { Text("Applications ($pendingCount pending)") },
                modifier = Modifier.testTag("admin_riders_apps_chip"),
            )
        }

        if (!showApps) {
            if (state.registeredRiders.isEmpty()) {
                AdminEmptyNotice("No delivery riders registered", "Approve rider applications or promote accounts via Firebase Console.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.registeredRiders, key = { it.uid }) { rider ->
                        val profile = state.riderProfiles[rider.uid]
                        val assigned = state.ordersForRider(rider.uid)
                        val activeCount = assigned.count { it.status != "DELIVERED" && it.status != "CANCELLED" }
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(rider.displayName.ifBlank { rider.uid }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            label = if (profile?.available == true) "Online" else "Offline",
                                            isAlert = false,
                                        )
                                        if (rider.suspended) {
                                            StatusPill("Suspended", true)
                                        }
                                    }
                                }
                                Text(
                                    text = "Vehicle: ${profile?.vehicleLabel?.ifBlank { null } ?: "Not set"} · Phone: ${profile?.phone?.ifBlank { null } ?: rider.phone ?: "Not set"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Assigned deliveries: ${assigned.size} total · $activeCount active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { inspectingRider = rider },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeliveryDining, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Deliveries")
                                    }
                                    Button(
                                        onClick = { onSetRiderSuspended(rider, !rider.suspended, "") },
                                        enabled = !state.isSaving,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Icon(
                                            if (rider.suspended) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text(if (rider.suspended) "Reactivate" else "Suspend")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.riderApplications.isEmpty()) {
                AdminEmptyNotice("No rider applications", "Incoming requests submitted to riderApplications appear here.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.riderApplications, key = { it.id }) { app ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(app.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(app.parsedStatus.label, app.parsedStatus == ApplicationStatus.REJECTED)
                                }
                                Text("Vehicle: ${app.vehicleLabel}${app.city.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodySmall)
                                Text("UID: ${app.userId} · Submitted ${formatAdminDate(app.createdAtMillis)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (app.licenseNote.isNotBlank()) {
                                    Text("Notes: ${app.licenseNote}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (app.reviewNote.isNotBlank()) {
                                    Text("Review note: ${app.reviewNote}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (app.parsedStatus == ApplicationStatus.PENDING) {
                                    Button(
                                        onClick = { reviewingApp = app },
                                        enabled = !state.isSaving,
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) { Text("Review Application") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingRider?.let { rider ->
        val deliveries = state.ordersForRider(rider.uid)
        AlertDialog(
            onDismissRequest = { inspectingRider = null },
            title = { Text("${rider.displayName.ifBlank { rider.uid }} Deliveries") },
            text = {
                if (deliveries.isEmpty()) {
                    Text("No orders assigned to this rider yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                        deliveries.forEach { order ->
                            Column {
                                Text("${order.orderNumber} · ${order.status} (${order.riderStage ?: "ASSIGNED"})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("${order.dropoffAddress} · Fee ${CurrencyFormat.formatCents(order.deliveryFeeCents)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingRider = null }) { Text("Close") }
            },
        )
    }

    reviewingApp?.let { app ->
        var note by remember(app.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewingApp = null },
            title = { Text("Review ${app.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Approving promotes ${app.userId} to Delivery Rider. Administrators cannot impersonate riders.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Review note (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReviewApplication(app, true, note)
                        reviewingApp = null
                    },
                    enabled = !state.isSaving,
                ) { Text("Approve") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        onReviewApplication(app, false, note)
                        reviewingApp = null
                    }) { Text("Reject", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { reviewingApp = null }) { Text("Cancel") }
                }
            },
        )
    }
}

@Composable
internal fun AdminOrdersTab(
    state: AdminUiState,
    onSearchChange: (String) -> Unit,
    onStatusFilterChange: (String?) -> Unit,
    onRestaurantFilterChange: (String?) -> Unit,
    onRiderFilterChange: (String?) -> Unit,
    onDateFilterChange: (OrderDateFilter) -> Unit,
    onClearFilters: () -> Unit,
    onAssignRider: (OrderDoc, UserProfileDoc) -> Unit,
) {
    var assigningOrder by remember { mutableStateOf<OrderDoc?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.orderSearchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search order #, item, address, or UID") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("admin_order_search"),
        )

        // Status filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = state.orderStatusFilter == null,
                    onClick = { onStatusFilterChange(null) },
                    label = { Text("All statuses") },
                )
            }
            items(ORDER_STATUSES) { status ->
                FilterChip(
                    selected = state.orderStatusFilter == status,
                    onClick = { onStatusFilterChange(if (state.orderStatusFilter == status) null else status) },
                    label = { Text(status) },
                )
            }
        }

        // Date + rider assignment + restaurant quick filters
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(OrderDateFilter.entries) { df ->
                FilterChip(
                    selected = state.orderDateFilter == df,
                    onClick = { onDateFilterChange(df) },
                    label = { Text(df.label) },
                )
            }
            item {
                FilterChip(
                    selected = state.orderRiderFilterId == AdminValidators.UNASSIGNED_RIDER_FILTER,
                    onClick = {
                        onRiderFilterChange(
                            if (state.orderRiderFilterId == AdminValidators.UNASSIGNED_RIDER_FILTER) null
                            else AdminValidators.UNASSIGNED_RIDER_FILTER,
                        )
                    },
                    label = { Text("Unassigned rider") },
                )
            }
            items(state.restaurants, key = { "rf_${it.id}" }) { rest ->
                FilterChip(
                    selected = state.orderRestaurantFilterId == rest.id,
                    onClick = {
                        onRestaurantFilterChange(if (state.orderRestaurantFilterId == rest.id) null else rest.id)
                    },
                    label = { Text(rest.name) },
                )
            }
            if (state.orderStatusFilter != null ||
                state.orderRestaurantFilterId != null ||
                state.orderRiderFilterId != null ||
                state.orderDateFilter != OrderDateFilter.ALL ||
                state.orderSearchQuery.isNotBlank()
            ) {
                item {
                    TextButton(onClick = onClearFilters) { Text("Clear") }
                }
            }
        }

        val orders = state.filteredOrders
        if (orders.isEmpty()) {
            AdminEmptyNotice("No orders match filters", "Adjust status, date, restaurant, or rider filters to see orders.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(orders, key = { it.id }) { order ->
                    val rider = state.userById(order.riderId)
                    val isTerminal = order.status == "DELIVERED" || order.status == "CANCELLED"
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(order.orderNumber.ifBlank { order.id }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                StatusPill(order.status, order.status == "CANCELLED")
                            }
                            Text("${order.title} · ${order.orderType}", style = MaterialTheme.typography.bodySmall)
                            Text(order.itemsSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "Total: ${CurrencyFormat.formatCents(order.totalCents)} · Fee: ${CurrencyFormat.formatCents(order.deliveryFeeCents)} · ${formatAdminDate(order.createdAtMillis)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Drop-off: ${order.dropoffAddress}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Rider: ${rider?.displayName ?: order.riderId?.takeIf { it.isNotBlank() } ?: "Unassigned"}${order.riderStage?.let { " · $it" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!isTerminal) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                OutlinedButton(
                                    onClick = { assigningOrder = order },
                                    enabled = !state.isSaving,
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) {
                                    Text(if (order.riderId.isNullOrBlank()) "Assign Rider" else "Reassign Rider")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    assigningOrder?.let { order ->
        val candidates = state.activeAssignableRiders
        AlertDialog(
            onDismissRequest = { assigningOrder = null },
            title = { Text("Assign rider to ${order.orderNumber}") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No active Delivery Riders available to assign.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                        candidates.forEach { rider ->
                            val rp = state.riderProfiles[rider.uid]
                            OutlinedButton(
                                onClick = {
                                    onAssignRider(order, rider)
                                    assigningOrder = null
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Text(
                                    "${rider.displayName.ifBlank { rider.uid }} · ${if (rp?.available == true) "Online" else "Offline"}",
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { assigningOrder = null }) { Text("Cancel") }
            },
        )
    }
}
