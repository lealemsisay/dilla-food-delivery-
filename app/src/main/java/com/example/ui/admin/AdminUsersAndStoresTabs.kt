package com.example.ui.admin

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.CurrencyFormat
import com.example.data.firebase.AdminValidators
import com.example.data.firebase.ApplicationStatus
import com.example.data.firebase.MenuItemDoc
import com.example.data.firebase.RestaurantApplicationDoc
import com.example.data.firebase.RestaurantDoc
import com.example.data.firebase.UserProfileDoc
import com.example.data.firebase.UserRole
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatAdminDate(millis: Long): String {
    if (millis <= 0L) return "Unknown"
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))
}

@Composable
internal fun AdminUsersTab(
    state: AdminUiState,
    actorUid: String,
    onSearchChange: (String) -> Unit,
    onRoleFilterChange: (UserRole?) -> Unit,
    onSetUserSuspended: (UserProfileDoc, Boolean, String) -> Unit,
) {
    var selectedUser by remember { mutableStateOf<UserProfileDoc?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.userSearchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search name, email, phone, or UID") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("admin_user_search"),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp),
        ) {
            item {
                FilterChip(
                    selected = state.userRoleFilter == null,
                    onClick = { onRoleFilterChange(null) },
                    label = { Text("All (${state.users.size})") },
                    modifier = Modifier.testTag("admin_user_filter_all"),
                )
            }
            items(UserRole.entries) { role ->
                val count = state.users.count { it.parsedRole == role }
                FilterChip(
                    selected = state.userRoleFilter == role,
                    onClick = { onRoleFilterChange(role) },
                    label = { Text("${role.label} ($count)") },
                    modifier = Modifier.testTag("admin_user_filter_${role.name.lowercase()}"),
                )
            }
        }

        val users = state.filteredUsers
        if (users.isEmpty()) {
            AdminEmptyNotice("No matching accounts", "Try clearing your search or role filter.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(users, key = { it.uid.ifBlank { it.id } }) { user ->
                    val protected = !AdminValidators.canModifyUserAccount(actorUid, user)
                    Card(
                        onClick = { selectedUser = user },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_user_card_${user.uid}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = user.displayName.ifBlank { "Unnamed User" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (protected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = "Protected account",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = user.email ?: user.uid,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${user.parsedRole.label} · Joined ${formatAdminDate(user.createdAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusPill(
                                label = if (user.suspended) "Suspended" else "Active",
                                isAlert = user.suspended,
                            )
                        }
                    }
                }
            }
        }
    }

    selectedUser?.let { user ->
        val canModify = AdminValidators.canModifyUserAccount(actorUid, user)
        AlertDialog(
            onDismissRequest = { selectedUser = null },
            title = { Text(user.displayName.ifBlank { "Account Details" }) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    Text("UID: ${user.uid}", style = MaterialTheme.typography.bodySmall)
                    Text("Email: ${user.email ?: "Not provided"}", style = MaterialTheme.typography.bodySmall)
                    Text("Phone: ${user.phone ?: "Not provided"}", style = MaterialTheme.typography.bodySmall)
                    Text("Role: ${user.parsedRole.label}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Status: ${if (user.suspended) "Suspended" else "Active"}", style = MaterialTheme.typography.bodySmall)
                    Text("Created: ${formatAdminDate(user.createdAtMillis)}", style = MaterialTheme.typography.bodySmall)
                    if (!canModify) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (user.uid == actorUid) {
                                "Your own administrator account cannot be suspended or altered from the mobile client."
                            } else {
                                "Administrator accounts are protected by Firestore rules. Use a trusted backend/console workflow for privileged changes."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            },
            confirmButton = {
                if (canModify) {
                    Button(
                        onClick = {
                            onSetUserSuspended(user, !user.suspended, "")
                            selectedUser = null
                        },
                        enabled = !state.isSaving,
                        modifier = Modifier.testTag("admin_user_toggle_suspend"),
                    ) {
                        Text(if (user.suspended) "Reactivate" else "Suspend")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedUser = null }) { Text("Close") }
            },
        )
    }
}

@Composable
internal fun AdminStoresTab(
    state: AdminUiState,
    onInspectMenu: (String?) -> Unit,
    onSetRestaurantSuspended: (RestaurantDoc, Boolean, String) -> Unit,
    onReviewApplication: (RestaurantApplicationDoc, Boolean, String) -> Unit,
) {
    var showApps by remember { mutableStateOf(false) }
    var inspectingRest by remember { mutableStateOf<RestaurantDoc?>(null) }
    var reviewingApp by remember { mutableStateOf<RestaurantApplicationDoc?>(null) }
    val pendingCount = state.restaurantApplications.count { it.parsedStatus == ApplicationStatus.PENDING }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            FilterChip(
                selected = !showApps,
                onClick = { showApps = false },
                label = { Text("Restaurants (${state.restaurants.size})") },
                modifier = Modifier.testTag("admin_stores_list_chip"),
            )
            FilterChip(
                selected = showApps,
                onClick = { showApps = true },
                label = { Text("Applications ($pendingCount pending)") },
                modifier = Modifier.testTag("admin_stores_apps_chip"),
            )
        }

        if (!showApps) {
            if (state.restaurants.isEmpty()) {
                AdminEmptyNotice("No restaurants yet", "Approved restaurant applications appear here automatically.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.restaurants, key = { it.id }) { rest ->
                        val owner = state.userById(rest.ownerId)
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(rest.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(
                                        label = when {
                                            rest.suspended -> "Suspended"
                                            rest.open -> "Open"
                                            else -> "Closed"
                                        },
                                        isAlert = rest.suspended,
                                    )
                                }
                                Text(
                                    text = "${rest.category} · Fee ${CurrencyFormat.formatCents(rest.deliveryFeeCents)} · ETA ${rest.etaMinutes} min · Rating ${String.format(Locale.US, "%.1f", rest.rating)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Owner: ${owner?.displayName ?: rest.ownerId}${owner?.email?.let { " ($it)" } ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            inspectingRest = rest
                                            onInspectMenu(rest.id)
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Icon(Icons.Rounded.RestaurantMenu, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Menu")
                                    }
                                    Button(
                                        onClick = { onSetRestaurantSuspended(rest, !rest.suspended, "") },
                                        enabled = !state.isSaving,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                    ) {
                                        Icon(
                                            if (rest.suspended) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text(if (rest.suspended) "Reactivate" else "Suspend")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.restaurantApplications.isEmpty()) {
                AdminEmptyNotice("No restaurant applications", "New onboarding requests submitted to restaurantApplications appear here.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.restaurantApplications, key = { it.id }) { app ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(app.restaurantName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(app.parsedStatus.label, app.parsedStatus == ApplicationStatus.REJECTED)
                                }
                                Text("${app.category} · ${app.tagline}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "Applicant UID: ${app.userId} · Submitted ${formatAdminDate(app.createdAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (app.reviewNote.isNotBlank()) {
                                    Text("Review note: ${app.reviewNote}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (app.parsedStatus == ApplicationStatus.PENDING) {
                                    Button(
                                        onClick = { reviewingApp = app },
                                        enabled = !state.isSaving,
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) {
                                        Text("Review Application")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingRest?.let { rest ->
        AlertDialog(
            onDismissRequest = {
                inspectingRest = null
                onInspectMenu(null)
            },
            title = { Text("${rest.name} Menu") },
            text = {
                val items: List<MenuItemDoc> = state.inspectedMenuItems
                if (items.isEmpty()) {
                    Text("No menu items registered for this restaurant yet.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    ) {
                        items.forEach { item ->
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (item.available) "Available" else "Unavailable",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(CurrencyFormat.formatCents(item.priceCents), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    inspectingRest = null
                    onInspectMenu(null)
                }) { Text("Close") }
            },
        )
    }

    reviewingApp?.let { app ->
        var note by remember(app.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reviewingApp = null },
            title = { Text("Review ${app.restaurantName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Approving creates the restaurant record and promotes ${app.userId} to Restaurant Owner.", style = MaterialTheme.typography.bodySmall)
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
internal fun StatusPill(label: String, isAlert: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isAlert) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isAlert) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun AdminEmptyNotice(title: String, subtitle: String) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
