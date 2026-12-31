package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CurrencyFormat
import com.example.data.db.CartItemEntity
import com.example.data.model.MenuItem
import com.example.data.model.Vendor
import com.example.ui.components.RatingPill
import com.example.ui.components.SwiftPill
import com.example.ui.components.VendorArtwork
import com.example.ui.theme.PriceMonoStyle

@Composable
fun VendorDetailScreen(
    vendor: Vendor,
    cartItems: List<CartItemEntity>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToCart: (MenuItem, String) -> Unit,
    onChangeQty: (String, Int) -> Unit,
    onViewCart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val selectedNotes = remember(vendor.id) { mutableStateMapOf<String, String>() }
    val cartQtyMap = remember(cartItems) { cartItems.associate { it.itemId to it.quantity } }
    val totalCartCount = cartItems.sumOf { it.quantity }
    val totalCartCents = cartItems.sumOf { it.unitPriceCents * it.quantity }
    val groupedMenu = remember(vendor) { vendor.menu.groupBy { it.section } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = if (totalCartCount > 0) 92.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Box {
                    VendorArtwork(vendor = vendor, aspectRatio = 16f / 9f)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("vendor_back_button"),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_back),
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("vendor_fav_button"),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shape = MaterialTheme.shapes.small,
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = stringResource(R.string.cd_favorite),
                                    tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(vendor.name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                        RatingPill(rating = vendor.rating, reviewCount = vendor.reviewCount)
                    }
                    Text(
                        text = vendor.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SwiftPill(
                            text = CurrencyFormat.formatEtaRange(vendor.etaMinutes),
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                        SwiftPill(
                            text = "${CurrencyFormat.formatCents(vendor.deliveryFeeCents)} fee",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        SwiftPill(
                            text = "Min ${CurrencyFormat.formatCents(vendor.minOrderCents)}",
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            groupedMenu.forEach { (section, itemsInSection) ->
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(section, style = MaterialTheme.typography.titleLarge)
                    }
                }

                items(itemsInSection, key = { it.id }) { menuItem ->
                    val qty = cartQtyMap[menuItem.id] ?: 0
                    val chosenOption = selectedNotes[menuItem.id].orEmpty()
                    MenuItemCard(
                        item = menuItem,
                        quantityInCart = qty,
                        selectedOption = chosenOption,
                        onSelectOption = { opt ->
                            selectedNotes[menuItem.id] = if (chosenOption == opt) "" else opt
                        },
                        onAdd = { onAddToCart(menuItem, chosenOption) },
                        onChangeQty = { delta -> onChangeQty(menuItem.id, delta) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }

        if (totalCartCount > 0) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                Button(
                    onClick = onViewCart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("vendor_view_bag_button"),
                ) {
                    Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("View Bag · $totalCartCount items · ${CurrencyFormat.formatCents(totalCartCents)}")
                }
            }
        }
    }
}

@Composable
private fun MenuItemCard(
    item: MenuItem,
    quantityInCart: Int,
    selectedOption: String,
    onSelectOption: (String) -> Unit,
    onAdd: () -> Unit,
    onChangeQty: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium)
                        if (!item.tag.isNullOrBlank()) {
                            SwiftPill(
                                text = item.tag,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = CurrencyFormat.formatCents(item.priceCents),
                    style = PriceMonoStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (item.customizableOptions.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    item.customizableOptions.forEach { opt ->
                        FilterChip(
                            selected = selectedOption == opt,
                            onClick = { onSelectOption(opt) },
                            label = { Text(opt, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (quantityInCart == 0) {
                    Button(
                        onClick = onAdd,
                        modifier = Modifier.testTag("add_item_${item.id}"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onChangeQty(-1) },
                                modifier = Modifier.testTag("dec_item_${item.id}"),
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.cd_decrease_qty), modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "$quantityInCart",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            IconButton(
                                onClick = { onChangeQty(1) },
                                modifier = Modifier.testTag("inc_item_${item.id}"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_increase_qty), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
