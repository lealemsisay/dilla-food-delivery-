package com.example.ui.owner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.CurrencyFormat
import com.example.data.firebase.MenuItemDoc
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.OwnerValidators
import com.example.data.firebase.RestaurantDoc
import com.example.data.firebase.SyncSnapshot
import com.example.data.firebase.UserRole
import com.example.ui.screens.AccountSheet
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerDashboardScreen(
    viewModel: OwnerViewModel,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingItem by remember { mutableStateOf<MenuItemDoc?>(null) }
    var showMenuDialog by remember { mutableStateOf(false) }
    var deletingItem by remember { mutableStateOf<MenuItemDoc?>(null) }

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
                            text = state.activeRestaurant?.name ?: "Restaurant Dashboard",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Role: ${UserRole.RESTAURANT_OWNER.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.toggleAccountSheet(true) },
                        modifier = Modifier.testTag("owner_account_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Account and cloud sync",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (state.activeTab == OwnerTab.MENU && state.activeRestaurant != null) {
                FloatingActionButton(
                    onClick = {
                        editingItem = null
                        showMenuDialog = true
                    },
                    modifier = Modifier.testTag("add_menu_item_fab"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add menu item")
                }
            }
        },
        bottomBar = {
            NavigationBar {
                OwnerTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    val icon = when (tab) {
                        OwnerTab.OVERVIEW -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
                        OwnerTab.MENU -> if (selected) Icons.Rounded.RestaurantMenu else Icons.Outlined.RestaurantMenu
                        OwnerTab.ORDERS -> if (selected) Icons.Rounded.ReceiptLong else Icons.Outlined.ReceiptLong
                        OwnerTab.PROFILE -> if (selected) Icons.Rounded.Storefront else Icons.Outlined.Storefront
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        icon = {
                            if (tab == OwnerTab.ORDERS && state.incomingOrders.isNotEmpty()) {
                                BadgedBox(badge = { Badge { Text("${state.incomingOrders.size}") } }) {
                                    Icon(icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("owner_nav_${tab.name.lowercase()}"),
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
            when {
                state.isLoading -> {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        CircularProgressIndicator()
                    }
                }

                state.activeRestaurant == null -> {
                    OwnerEmptyState(
                        errorMessage = state.errorMessage,
                        onOpenAccount = { viewModel.toggleAccountSheet(true) },
                    )
                }

                else -> {
                    val restaurant = state.activeRestaurant!!
                    when (state.activeTab) {
                        OwnerTab.OVERVIEW -> OwnerOverviewContent(
                            restaurant = restaurant,
                            state = state,
                            onToggleOpen = viewModel::toggleRestaurantOpen,
                            onOpenTab = viewModel::selectTab,
                        )
                        OwnerTab.MENU -> OwnerMenuContent(
                            items = state.menuItems,
                            mediaBytes = state.menuMediaBytes,
                            onEdit = { item ->
                                editingItem = item
                                showMenuDialog = true
                            },
                            onToggleAvailable = viewModel::toggleMenuItemAvailability,
                            onDelete = { deletingItem = it },
                        )
                        OwnerTab.ORDERS -> OwnerOrdersContent(
                            incoming = state.incomingOrders,
                            history = state.historyOrders,
                            showHistory = state.ordersShowHistory,
                            isSaving = state.isSaving,
                            onToggleHistory = viewModel::setOrdersShowHistory,
                            onTransition = viewModel::transitionOrder,
                        )
                        OwnerTab.PROFILE -> OwnerProfileContent(
                            restaurant = restaurant,
                            isSaving = state.isSaving,
                            onSave = viewModel::saveRestaurantProfile,
                        )
                    }
                }
            }
        }
    }

    if (showMenuDialog) {
        MenuItemEditorDialog(
            initialItem = editingItem,
            isSaving = state.isSaving,
            onDismiss = { showMenuDialog = false },
            onSave = { name, desc, priceRaw, available, imageUrl, pickedUri ->
                viewModel.saveMenuItem(
                    editingItem = editingItem,
                    name = name,
                    description = desc,
                    priceRaw = priceRaw,
                    available = available,
                    imageUrl = imageUrl,
                    pickedImageUri = pickedUri,
                )
                showMenuDialog = false
            },
        )
    }

    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            title = { Text("Delete menu item?") },
            text = { Text("Remove \"${item.name}\" and its uploaded image from your menu?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteMenuItem(item)
                        deletingItem = null
                    },
                    modifier = Modifier.testTag("confirm_delete_menu_item"),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) { Text("Cancel") }
            },
        )
    }

    if (state.showAccountSheet) {
        AccountSheet(
            user = viewModel.currentUser,
            profile = state.userProfile,
            syncSnapshot = SyncSnapshot(isOnline = true),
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
private fun OwnerEmptyState(
    errorMessage: String?,
    onOpenAccount: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Storefront,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "No restaurant linked yet",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = errorMessage
                ?: "Ask an Administrator to create a document in the restaurants collection with ownerId set to your account UID.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onOpenAccount, modifier = Modifier.height(48.dp)) {
            Text("View Account Info")
        }
    }
}

@Composable
private fun OwnerOverviewContent(
    restaurant: RestaurantDoc,
    state: OwnerUiState,
    onToggleOpen: (Boolean) -> Unit,
    onOpenTab: (OwnerTab) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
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
                            text = if (restaurant.open) "Accepting orders" else "Store closed",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${restaurant.category} · ETA ${restaurant.etaMinutes} min · Fee ${CurrencyFormat.formatCents(restaurant.deliveryFeeCents)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = restaurant.open,
                        onCheckedChange = onToggleOpen,
                        modifier = Modifier.testTag("owner_open_switch"),
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Active orders", state.incomingOrders.size.toString(), Modifier.weight(1f)) {
                    onOpenTab(OwnerTab.ORDERS)
                }
                KpiCard("Completed", state.historyOrders.size.toString(), Modifier.weight(1f)) {
                    onOpenTab(OwnerTab.ORDERS)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                KpiCard("Menu items", state.menuItems.size.toString(), Modifier.weight(1f)) {
                    onOpenTab(OwnerTab.MENU)
                }
                KpiCard("Available", state.availableMenuCount.toString(), Modifier.weight(1f)) {
                    onOpenTab(OwnerTab.MENU)
                }
            }
        }

        if (state.incomingOrders.isNotEmpty()) {
            item {
                Text(
                    text = "Latest incoming order",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            val latest = state.incomingOrders.first()
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    onClick = { onOpenTab(OwnerTab.ORDERS) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${latest.orderNumber} · ${latest.status}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(text = latest.itemsSummary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "Drop-off: ${latest.dropoffAddress}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OwnerMenuContent(
    items: List<MenuItemDoc>,
    mediaBytes: Map<String, ByteArray>,
    onEdit: (MenuItemDoc) -> Unit,
    onToggleAvailable: (MenuItemDoc, Boolean) -> Unit,
    onDelete: (MenuItemDoc) -> Unit,
) {
    if (items.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Fastfood, contentDescription = null, modifier = Modifier.size(44.dp))
                Text("No menu items yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Tap + to add your first dish.", style = MaterialTheme.typography.bodySmall)
            }
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.id }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val photoModel: Any? = mediaBytes[item.id] ?: item.imageUrl
                    if (photoModel != null) {
                        AsyncImage(
                            model = photoModel,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Icon(Icons.Rounded.Fastfood, contentDescription = null)
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = CurrencyFormat.formatCents(item.priceCents),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Switch(
                            checked = item.available,
                            onCheckedChange = { onToggleAvailable(item, it) },
                            modifier = Modifier.testTag("toggle_menu_${item.id}"),
                        )
                        Row {
                            IconButton(onClick = { onEdit(item) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit ${item.name}")
                            }
                            IconButton(onClick = { onDelete(item) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${item.name}",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerOrdersContent(
    incoming: List<OrderDoc>,
    history: List<OrderDoc>,
    showHistory: Boolean,
    isSaving: Boolean,
    onToggleHistory: (Boolean) -> Unit,
    onTransition: (OrderDoc, com.example.data.firebase.OwnerOrderTransition) -> Unit,
) {
    val displayed = if (showHistory) history else incoming
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            FilterChip(
                selected = !showHistory,
                onClick = { onToggleHistory(false) },
                label = { Text("Active (${incoming.size})") },
                modifier = Modifier.testTag("owner_orders_active_chip"),
            )
            FilterChip(
                selected = showHistory,
                onClick = { onToggleHistory(true) },
                label = { Text("History (${history.size})") },
                modifier = Modifier.testTag("owner_orders_history_chip"),
            )
        }

        if (displayed.isEmpty()) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Text(
                    text = if (showHistory) "No completed restaurant orders yet." else "No active incoming orders.",
                    style = MaterialTheme.typography.bodyMedium,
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
            items(displayed, key = { it.id }) { order ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(order.orderNumber, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = order.status,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Total: ${CurrencyFormat.formatCents(order.totalCents)} · ETA: ${order.etaMinutes} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Drop-off: ${order.dropoffAddress}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val transitions = OwnerValidators.allowedNextTransitions(order.status, order.etaMinutes)
                        if (transitions.isNotEmpty() && !showHistory) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                transitions.forEach { tr ->
                                    if (tr.status == "CANCELLED") {
                                        OutlinedButton(
                                            onClick = { onTransition(order, tr) },
                                            enabled = !isSaving,
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Text(tr.label, color = MaterialTheme.colorScheme.error)
                                        }
                                    } else {
                                        Button(
                                            onClick = { onTransition(order, tr) },
                                            enabled = !isSaving,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp),
                                        ) {
                                            Text(tr.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
}

@Composable
private fun OwnerProfileContent(
    restaurant: RestaurantDoc,
    isSaving: Boolean,
    onSave: (String, String, String, String, String, Boolean, String?) -> Unit,
) {
    var name by remember(restaurant.id, restaurant.name) { mutableStateOf(restaurant.name) }
    var category by remember(restaurant.id, restaurant.category) { mutableStateOf(restaurant.category) }
    var tagline by remember(restaurant.id, restaurant.tagline) { mutableStateOf(restaurant.tagline) }
    var eta by remember(restaurant.id, restaurant.etaMinutes) { mutableStateOf(restaurant.etaMinutes.toString()) }
    var fee by remember(restaurant.id, restaurant.deliveryFeeCents) {
        mutableStateOf(String.format(Locale.US, "%.2f", restaurant.deliveryFeeCents / 100.0))
    }
    var open by remember(restaurant.id, restaurant.open) { mutableStateOf(restaurant.open) }
    var imageUrl by remember(restaurant.id, restaurant.imageUrl) { mutableStateOf(restaurant.imageUrl.orEmpty()) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Restaurant Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Restaurant name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text("Category") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = tagline,
            onValueChange = { tagline = it },
            label = { Text("Tagline") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = eta,
                onValueChange = { eta = it },
                label = { Text("ETA (min)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = fee,
                onValueChange = { fee = it },
                label = { Text("Delivery fee (ETB)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = imageUrl,
            onValueChange = { imageUrl = it },
            label = { Text("Cover image URL (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Store open for orders", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = open, onCheckedChange = { open = it })
        }
        Button(
            onClick = { onSave(name, category, tagline, eta, fee, open, imageUrl.ifBlank { null }) },
            enabled = !isSaving,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_restaurant_profile_button"),
        ) {
            Text(if (isSaving) "Saving..." else "Save Profile")
        }
        Text(
            text = "Rating (${String.format(Locale.US, "%.1f", restaurant.rating)}) and ownership are protected by Firestore rules.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MenuItemEditorDialog(
    initialItem: MenuItemDoc?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean, String?, Uri?) -> Unit,
) {
    var name by remember(initialItem) { mutableStateOf(initialItem?.name.orEmpty()) }
    var description by remember(initialItem) { mutableStateOf(initialItem?.description.orEmpty()) }
    var price by remember(initialItem) {
        mutableStateOf(
            initialItem?.let { String.format(Locale.US, "%.2f", it.priceCents / 100.0) }.orEmpty(),
        )
    }
    var available by remember(initialItem) { mutableStateOf(initialItem?.available ?: true) }
    var imageUrl by remember(initialItem) { mutableStateOf(initialItem?.imageUrl.orEmpty()) }
    var pickedUri by remember(initialItem) { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) pickedUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialItem == null) "Add Menu Item" else "Edit Menu Item") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Dish name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    label = { Text("Price (ETB)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it },
                    label = { Text("Image URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (pickedUri != null) "Photo selected (free Firestore sync)" else "Pick dish photo")
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Available")
                    Switch(checked = available, onCheckedChange = { available = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, description, price, available, imageUrl.ifBlank { null }, pickedUri) },
                enabled = !isSaving && name.isNotBlank(),
                modifier = Modifier.testTag("save_menu_item_button"),
            ) {
                Text(if (initialItem == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
