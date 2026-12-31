package com.example.ui.rider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.CurrencyFormat
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.RiderProfileDoc
import com.example.data.firebase.RiderStage
import com.example.data.firebase.RiderTransition
import com.example.data.firebase.RiderValidators
import com.example.data.firebase.SyncSnapshot
import com.example.data.firebase.UserRole
import com.example.ui.screens.AccountSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiderDashboardScreen(
    viewModel: RiderViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var etaEditingOrder by remember { mutableStateOf<OrderDoc?>(null) }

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
                            text = state.userProfile?.displayName?.ifBlank { null }
                                ?: viewModel.currentUser.displayName.ifBlank { "Rider Dashboard" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Role: ${UserRole.DELIVERY_RIDER.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleAccountSheet(true) },
                        modifier = Modifier.testTag("rider_account_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Account and cloud sync",
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                RiderTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    val icon = when (tab) {
                        RiderTab.OVERVIEW -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
                        RiderTab.ACTIVE -> if (selected) Icons.Rounded.DeliveryDining else Icons.Outlined.DeliveryDining
                        RiderTab.HISTORY -> if (selected) Icons.Rounded.History else Icons.Outlined.History
                        RiderTab.PROFILE -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        icon = {
                            if (tab == RiderTab.ACTIVE && state.activeDeliveries.isNotEmpty()) {
                                BadgedBox(badge = { Badge { Text("${state.activeDeliveries.size}") } }) {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("rider_nav_${tab.name.lowercase()}"),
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
                    RiderTab.OVERVIEW -> RiderOverviewContent(
                        state = state,
                        onToggleAvailable = viewModel::setAvailability,
                        onOpenTab = viewModel::selectTab,
                        onAdvance = viewModel::advanceOrder,
                        onEditEta = { etaEditingOrder = it },
                    )
                    RiderTab.ACTIVE -> RiderOrdersListContent(
                        orders = state.activeDeliveries,
                        emptyTitle = "No active deliveries",
                        emptySubtitle = "Orders assigned to your account by an administrator will appear here.",
                        errorMessage = state.errorMessage,
                        isHistory = false,
                        isSaving = state.isSaving,
                        onAdvance = viewModel::advanceOrder,
                        onEditEta = { etaEditingOrder = it },
                    )
                    RiderTab.HISTORY -> RiderOrdersListContent(
                        orders = state.historyDeliveries,
                        emptyTitle = "No completed deliveries yet",
                        emptySubtitle = "Finished and cancelled deliveries assigned to you will be logged here.",
                        errorMessage = state.errorMessage,
                        isHistory = true,
                        isSaving = state.isSaving,
                        onAdvance = viewModel::advanceOrder,
                        onEditEta = { etaEditingOrder = it },
                    )
                    RiderTab.PROFILE -> RiderProfileContent(
                        uid = viewModel.currentUser.uid,
                        email = viewModel.currentUser.email,
                        riderProfile = state.riderProfile,
                        isSaving = state.isSaving,
                        onSave = { available, vehicle, phone ->
                            viewModel.saveProfile(available = available, vehicleLabel = vehicle, phone = phone)
                        },
                        onOpenAccount = { viewModel.toggleAccountSheet(true) },
                    )
                }
            }
        }
    }

    etaEditingOrder?.let { order ->
        RiderEtaDialog(
            order = order,
            isSaving = state.isSaving,
            onDismiss = { etaEditingOrder = null },
            onSave = { raw ->
                viewModel.updateEta(order, raw)
                etaEditingOrder = null
            },
        )
    }

    if (state.showAccountSheet) {
        AccountSheet(
            user = viewModel.currentUser,
            profile = state.userProfile,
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
private fun RiderOverviewContent(
    state: RiderUiState,
    onToggleAvailable: (Boolean) -> Unit,
    onOpenTab: (RiderTab) -> Unit,
    onAdvance: (OrderDoc, RiderTransition) -> Unit,
    onEditEta: (OrderDoc) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (state.isAvailable) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isAvailable) "Online · Ready for assignments" else "Offline",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val vehicleText = state.riderProfile?.vehicleLabel?.takeIf { it.isNotBlank() }
                            ?: "No vehicle set yet"
                        Text(
                            text = if (state.isOnline) vehicleText else "No internet · changes sync when online",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.isAvailable,
                        enabled = !state.isSaving,
                        onCheckedChange = onToggleAvailable,
                        modifier = Modifier.testTag("rider_availability_switch"),
                    )
                }
            }
        }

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
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                RiderKpiCard("Active", state.activeDeliveries.size.toString(), Modifier.weight(1f)) {
                    onOpenTab(RiderTab.ACTIVE)
                }
                RiderKpiCard("New assigned", state.availableAssignedDeliveries.size.toString(), Modifier.weight(1f)) {
                    onOpenTab(RiderTab.ACTIVE)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                RiderKpiCard("Completed", state.completedDeliveries.size.toString(), Modifier.weight(1f)) {
                    onOpenTab(RiderTab.HISTORY)
                }
                RiderKpiCard(
                    "Fees + tips",
                    CurrencyFormat.formatCents(state.totalEarningsCents),
                    Modifier.weight(1f),
                ) {
                    onOpenTab(RiderTab.HISTORY)
                }
            }
        }

        if (state.availableAssignedDeliveries.isNotEmpty()) {
            item {
                Text(
                    text = "Awaiting acceptance",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(state.availableAssignedDeliveries, key = { "new_${it.id}" }) { order ->
                RiderOrderCard(
                    order = order,
                    isHistory = false,
                    isSaving = state.isSaving,
                    onAdvance = onAdvance,
                    onEditEta = onEditEta,
                )
            }
        } else if (state.inProgressDeliveries.isNotEmpty()) {
            item {
                Text(
                    text = "Current delivery",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            item(key = "curr_${state.inProgressDeliveries.first().id}") {
                RiderOrderCard(
                    order = state.inProgressDeliveries.first(),
                    isHistory = false,
                    isSaving = state.isSaving,
                    onAdvance = onAdvance,
                    onEditEta = onEditEta,
                )
            }
        } else {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(20.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeliveryDining,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "No deliveries assigned",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Stay online so dispatch can assign orders to your rider UID. Availability does not self-assign orders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RiderKpiCard(
    label: String,
    value: String,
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
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RiderOrdersListContent(
    orders: List<OrderDoc>,
    emptyTitle: String,
    emptySubtitle: String,
    errorMessage: String?,
    isHistory: Boolean,
    isSaving: Boolean,
    onAdvance: (OrderDoc, RiderTransition) -> Unit,
    onEditEta: (OrderDoc) -> Unit,
) {
    if (orders.isEmpty()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
        ) {
            Icon(
                imageVector = if (isHistory) Icons.Rounded.History else Icons.Rounded.DeliveryDining,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(emptyTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                text = errorMessage ?: emptySubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(orders, key = { it.id }) { order ->
            RiderOrderCard(
                order = order,
                isHistory = isHistory,
                isSaving = isSaving,
                onAdvance = onAdvance,
                onEditEta = onEditEta,
            )
        }
    }
}

@Composable
private fun RiderOrderCard(
    order: OrderDoc,
    isHistory: Boolean,
    isSaving: Boolean,
    onAdvance: (OrderDoc, RiderTransition) -> Unit,
    onEditEta: (OrderDoc) -> Unit,
) {
    val stage = RiderValidators.resolveCurrentStage(order)
    val nextTransition = RiderValidators.nextTransitionFor(order)
    val progress = ((stage.stepIndex + 1).toFloat() / RiderStage.entries.size.toFloat()).coerceIn(0f, 1f)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.orderNumber.ifBlank { order.id },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${order.orderType} · Order status: ${order.status}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (stage == RiderStage.DELIVERED) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ) {
                    Text(
                        text = stage.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            if (!isHistory && order.status != "CANCELLED") {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Storefront,
                    contentDescription = "Pickup",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Column {
                    Text(
                        text = "Pickup: ${order.pickupLabel.ifBlank { order.title }}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (order.pickupInstructions.isNotBlank()) {
                        Text(
                            text = "Note: ${order.pickupInstructions}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = "Drop-off",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Column {
                    Text(
                        text = "Drop-off: ${order.dropoffAddress}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (order.dropoffInstructions.isNotBlank()) {
                        Text(
                            text = "Note: ${order.dropoffInstructions}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (order.itemsSummary.isNotBlank()) {
                Text(
                    text = "Items: ${order.itemsSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Delivery fee: ${CurrencyFormat.formatCents(order.deliveryFeeCents)}" +
                        if (order.tipCents > 0) " · Tip: ${CurrencyFormat.formatCents(order.tipCents)}" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!isHistory && order.status != "CANCELLED") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "ETA",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${order.etaMinutes} min",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!isHistory && nextTransition != null) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onEditEta(order) },
                        enabled = !isSaving,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("rider_eta_${order.id}"),
                    ) {
                        Text("Update ETA")
                    }
                    Button(
                        onClick = { onAdvance(order, nextTransition) },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rider_advance_${order.id}"),
                    ) {
                        Text(nextTransition.actionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else if (stage == RiderStage.DELIVERED) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Delivery completed",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun RiderProfileContent(
    uid: String,
    email: String?,
    riderProfile: RiderProfileDoc?,
    isSaving: Boolean,
    onSave: (Boolean, String, String) -> Unit,
    onOpenAccount: () -> Unit,
) {
    var available by remember(riderProfile?.available) { mutableStateOf(riderProfile?.available ?: false) }
    var vehicleLabel by remember(riderProfile?.vehicleLabel) { mutableStateOf(riderProfile?.vehicleLabel.orEmpty()) }
    var phone by remember(riderProfile?.phone) { mutableStateOf(riderProfile?.phone.orEmpty()) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Rider Profile & Availability", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Role: ${UserRole.DELIVERY_RIDER.label} (read-only)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!email.isNullOrBlank()) {
                    Text(text = email, style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    text = "UID: $uid",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Available for new deliveries", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = available,
                onCheckedChange = { available = it },
                modifier = Modifier.testTag("rider_profile_availability_switch"),
            )
        }

        OutlinedTextField(
            value = vehicleLabel,
            onValueChange = { vehicleLabel = it },
            label = { Text("Vehicle (e.g., Motorbike · AA-12345)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rider_vehicle_input"),
        )

        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Contact phone (optional)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rider_phone_input"),
        )

        Button(
            onClick = { onSave(available, vehicleLabel, phone) },
            enabled = !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("rider_save_profile_button"),
        ) {
            Text(if (isSaving) "Saving..." else "Save Rider Profile")
        }

        OutlinedButton(
            onClick = onOpenAccount,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("rider_open_account_sheet_button"),
        ) {
            Spacer(Modifier.width(4.dp))
            Text("Account & Cloud Sync")
        }

        Text(
            text = "Only authorized administrators can assign orders or change account roles. Live GPS tracking is not simulated.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RiderEtaDialog(
    order: OrderDoc,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var etaInput by remember(order.id, order.etaMinutes) {
        mutableStateOf(order.etaMinutes.coerceIn(RiderValidators.MIN_ETA_MINUTES, RiderValidators.MAX_ETA_MINUTES).toString())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ETA") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Order ${order.orderNumber} · Enter estimated minutes remaining (${RiderValidators.MIN_ETA_MINUTES}–${RiderValidators.MAX_ETA_MINUTES}).",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = etaInput,
                    onValueChange = { etaInput = it.filter(Char::isDigit) },
                    label = { Text("ETA (minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rider_eta_dialog_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(etaInput) },
                enabled = !isSaving && RiderValidators.parseEtaMinutes(etaInput) != null,
                modifier = Modifier.testTag("rider_eta_dialog_confirm"),
            ) {
                Text("Save ETA")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
