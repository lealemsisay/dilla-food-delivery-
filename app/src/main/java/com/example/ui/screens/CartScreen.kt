package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormat
import com.example.data.db.CartItemEntity
import com.example.ui.SwiftUiState
import com.example.ui.theme.PriceMonoStyle

@Composable
fun CartScreen(
    state: SwiftUiState,
    onChangeQty: (String, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onPromoChange: (String) -> Unit,
    onSelectTip: (Int) -> Unit,
    onDropoffNoteChange: (String) -> Unit,
    onOpenAddressPicker: () -> Unit,
    onPlaceOrder: () -> Unit,
    onBrowseFood: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val breakdown = state.priceBreakdown

    if (state.cartItems.isEmpty()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ShoppingBag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(54.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(stringResource(R.string.empty_cart_title), style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_cart_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onBrowseFood,
                modifier = Modifier.testTag("empty_cart_browse_button"),
            ) {
                Text("Browse local kitchens")
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text("Your Bag", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = state.cartVendor?.name ?: "Order",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                TextButton(onClick = onClearCart, modifier = Modifier.testTag("clear_cart_button")) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Delivery address card
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAddressPicker)
                    .testTag("cart_address_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp),
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.activeAddress?.let { "Deliver to ${it.label}" } ?: "Add delivery address",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = state.activeAddress?.street ?: "Tap to choose destination",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Change", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        items(state.cartItems, key = { it.itemId }) { item ->
            CartItemRow(
                item = item,
                onDec = { onChangeQty(item.itemId, -1) },
                onInc = { onChangeQty(item.itemId, 1) },
                onRemove = { onRemoveItem(item.itemId) },
            )
        }

        // Drop-off note & quick instructions
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    Text("Drop-off instructions", style = MaterialTheme.typography.titleSmall)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        listOf("Leave at door", "Meet outside", "Call on arrival").forEach { preset ->
                            FilterChip(
                                selected = state.dropoffNote == preset,
                                onClick = { onDropoffNoteChange(preset) },
                                label = { Text(preset) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = state.dropoffNote,
                        onValueChange = onDropoffNoteChange,
                        placeholder = { Text("Gate code, floor, or note for courier…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Promo & Tip
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp),
                ) {
                    OutlinedTextField(
                        value = state.promoInput,
                        onValueChange = onPromoChange,
                        label = { Text(stringResource(R.string.promo_hint)) },
                        leadingIcon = { Icon(Icons.Rounded.LocalOffer, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (breakdown.appliedPromo != null) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Applied", tint = MaterialTheme.colorScheme.secondary)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("promo_code_input"),
                    )
                    if (breakdown.appliedPromo != null) {
                        Text(
                            text = "Applied: ${breakdown.appliedPromo.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    } else if (state.promoInput.isBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onPromoChange("WELCOME5") }) {
                                Text("WELCOME5")
                            }
                            OutlinedButton(onClick = { onPromoChange("FREEDEL") }) {
                                Text("FREEDEL")
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Courier tip", style = MaterialTheme.typography.titleSmall)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(0, 200, 400, 600).forEach { tip ->
                            FilterChip(
                                selected = state.tipCents == tip,
                                onClick = { onSelectTip(tip) },
                                label = { Text(if (tip == 0) "No tip" else CurrencyFormat.formatCents(tip)) },
                                modifier = Modifier.testTag("tip_$tip"),
                            )
                        }
                    }
                }
            }
        }

        // Price breakdown + Place Order
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    FeeRow("Subtotal", CurrencyFormat.formatCents(breakdown.subtotalCents))
                    FeeRow("Delivery fee", if (breakdown.deliveryFeeCents == 0) "FREE" else CurrencyFormat.formatCents(breakdown.deliveryFeeCents))
                    FeeRow("Service fee", CurrencyFormat.formatCents(breakdown.serviceFeeCents))
                    if (breakdown.discountCents > 0) {
                        FeeRow("Promo savings", CurrencyFormat.formatSignedCents(-breakdown.discountCents), highlight = true)
                    }
                    FeeRow("Courier tip", CurrencyFormat.formatCents(breakdown.tipCents))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = CurrencyFormat.formatCents(breakdown.totalCents),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onPlaceOrder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("place_order_button"),
                    ) {
                        Text("Place Order · ${CurrencyFormat.formatCents(breakdown.totalCents)}")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun CartItemRow(
    item: CartItemEntity,
    onDec: () -> Unit,
    onInc: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                if (item.note.isNotBlank()) {
                    Text(item.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = CurrencyFormat.formatCents(item.unitPriceCents * item.quantity),
                    style = PriceMonoStyle,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDec, modifier = Modifier.testTag("cart_dec_${item.itemId}")) {
                    Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.cd_decrease_qty), modifier = Modifier.size(18.dp))
                }
                Text("${item.quantity}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onInc, modifier = Modifier.testTag("cart_inc_${item.itemId}")) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_increase_qty), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onRemove, modifier = Modifier.testTag("cart_remove_${item.itemId}")) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_remove_item), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun FeeRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = PriceMonoStyle,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
