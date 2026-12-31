package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.SyncStatus
import com.example.ui.components.AddressBookSheet
import com.example.ui.screens.AccountSheet
import com.example.ui.screens.CartScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.OrderDetailScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ParcelScreen
import com.example.ui.screens.VendorDetailScreen

private data class SwiftNavItem(
    val tab: SwiftTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val swiftNavItems = listOf(
    SwiftNavItem(SwiftTab.DISCOVER, "Discover", Icons.Rounded.Explore, Icons.Outlined.Explore),
    SwiftNavItem(SwiftTab.PARCEL, "Parcel", Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    SwiftNavItem(SwiftTab.ORDERS, "Orders", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    SwiftNavItem(SwiftTab.CART, "Cart", Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag),
)

@Composable
fun SwiftDropRoot(
    viewModel: SwiftDropViewModel,
    onSignOut: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val showingDetail = state.selectedVendor != null || state.selectedOrder != null
    val showOfflineOrSyncBanner = !state.syncSnapshot.isOnline ||
        state.syncSnapshot.status == SyncStatus.OFFLINE ||
        state.syncSnapshot.status == SyncStatus.SYNCING

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail && !showingDetail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        swiftNavItems.forEach { item ->
                            val selected = state.activeTab == item.tab
                            val showBadge = item.tab == SwiftTab.CART && state.cartItemCount > 0
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (showBadge) {
                                                Badge { Text("${state.cartItemCount}") }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label,
                                        )
                                    }
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag("nav_${item.tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showOfflineOrSyncBanner) {
                    val isOffline = !state.syncSnapshot.isOnline || state.syncSnapshot.status == SyncStatus.OFFLINE
                    Surface(
                        color = if (isOffline) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_status_banner"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = if (isOffline) Icons.Rounded.CloudOff else Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = if (isOffline) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (isOffline) {
                                    "Offline — changes saved locally (${state.pendingSyncCount} pending)"
                                } else {
                                    "Syncing with Cloud Firestore..."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isOffline) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets(0.dp)),
                        ) {
                            swiftNavItems.forEach { item ->
                                val selected = state.activeTab == item.tab
                                val showBadge = item.tab == SwiftTab.CART && state.cartItemCount > 0
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(item.tab) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (showBadge) {
                                                    Badge { Text("${state.cartItemCount}") }
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label,
                                            )
                                        }
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag("rail_${item.tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        val contentModifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 720.dp)

                        val selectedVendor = state.selectedVendor
                        val selectedOrder = state.selectedOrder

                        when {
                            selectedVendor != null -> VendorDetailScreen(
                                vendor = selectedVendor,
                                cartItems = state.cartItems,
                                isFavorite = state.favoriteVendorIds.contains(selectedVendor.id),
                                onBack = viewModel::closeVendor,
                                onToggleFavorite = { viewModel.toggleFavorite(selectedVendor.id) },
                                onAddToCart = { item, note -> viewModel.addToCart(selectedVendor, item, note) },
                                onChangeQty = viewModel::changeCartQuantity,
                                onViewCart = { viewModel.selectTab(SwiftTab.CART) },
                                modifier = contentModifier,
                            )

                            selectedOrder != null -> OrderDetailScreen(
                                order = selectedOrder,
                                onBack = viewModel::closeOrder,
                                onAdvance = { viewModel.advanceOrder(selectedOrder.id) },
                                onCancel = { viewModel.cancelOrder(selectedOrder.id) },
                                onRate = { viewModel.rateOrder(selectedOrder.id, it) },
                                onReorder = { viewModel.reorder(selectedOrder) },
                                modifier = contentModifier,
                            )

                            else -> AnimatedContent(
                                targetState = state.activeTab,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "swift_tabs",
                            ) { tab ->
                                when (tab) {
                                    SwiftTab.DISCOVER -> DiscoverScreen(
                                        state = state,
                                        onOpenAddressPicker = { viewModel.toggleAddressSheet(true) },
                                        onSearchChange = viewModel::updateSearch,
                                        onSelectCategory = viewModel::selectCategory,
                                        onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                                        onApplyWelcomePromo = {
                                            viewModel.updatePromo("WELCOME5")
                                            viewModel.selectTab(SwiftTab.CART)
                                        },
                                        onOpenVendor = viewModel::openVendor,
                                        onToggleFavoriteVendor = viewModel::toggleFavorite,
                                        onOpenOrder = viewModel::openOrder,
                                        onOpenParcel = { viewModel.selectTab(SwiftTab.PARCEL) },
                                        onOpenAccount = { viewModel.toggleAccountSheet(true) },
                                        modifier = contentModifier,
                                    )

                                    SwiftTab.PARCEL -> ParcelScreen(
                                        state = state,
                                        onBookParcel = viewModel::bookParcel,
                                        modifier = contentModifier,
                                    )

                                    SwiftTab.ORDERS -> OrdersScreen(
                                        state = state,
                                        onSetFilterActive = viewModel::setOrdersFilterActive,
                                        onOpenOrder = viewModel::openOrder,
                                        onReorder = viewModel::reorder,
                                        onAdvanceOrder = viewModel::advanceOrder,
                                        modifier = contentModifier,
                                    )

                                    SwiftTab.CART -> CartScreen(
                                        state = state,
                                        onChangeQty = viewModel::changeCartQuantity,
                                        onRemoveItem = viewModel::removeCartItem,
                                        onClearCart = viewModel::clearCart,
                                        onPromoChange = viewModel::updatePromo,
                                        onSelectTip = viewModel::selectTip,
                                        onDropoffNoteChange = viewModel::updateDropoffNote,
                                        onOpenAddressPicker = { viewModel.toggleAddressSheet(true) },
                                        onPlaceOrder = viewModel::placeOrder,
                                        onBrowseFood = { viewModel.selectTab(SwiftTab.DISCOVER) },
                                        modifier = contentModifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showAddressSheet) {
        AddressBookSheet(
            addresses = state.addresses,
            onSelectDefault = viewModel::setDefaultAddress,
            onAddAddress = viewModel::addAddress,
            onDeleteAddress = viewModel::deleteAddress,
            onDismiss = { viewModel.toggleAddressSheet(false) },
        )
    }

    val currentUser = viewModel.currentUser
    if (state.showAccountSheet && currentUser != null) {
        AccountSheet(
            user = currentUser,
            profile = state.userProfile,
            syncSnapshot = state.syncSnapshot,
            pendingCount = state.pendingSyncCount,
            profilePhotoBytes = state.profilePhotoBytes,
            profilePhotoSaving = state.profilePhotoSaving,
            onPickProfilePhoto = viewModel::updateProfilePhoto,
            onRemoveProfilePhoto = viewModel::removeProfilePhoto,
            onSyncNow = viewModel::syncNow,
            onSignOut = {
                viewModel.toggleAccountSheet(false)
                onSignOut()
            },
            onDismiss = { viewModel.toggleAccountSheet(false) },
        )
    }

    state.pendingCartSwitch?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissCartSwitch,
            title = { Text("Start a new bag?") },
            text = {
                Text(
                    "Your bag currently has items from ${state.cartVendor?.name ?: "another kitchen"}. " +
                        "Replace it to add ${pending.item.name} from ${pending.vendor.name}?",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmCartSwitch,
                    modifier = Modifier.testTag("confirm_switch_cart_button"),
                ) {
                    Text("Start new bag")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCartSwitch) {
                    Text("Keep current")
                }
            },
        )
    }
}
