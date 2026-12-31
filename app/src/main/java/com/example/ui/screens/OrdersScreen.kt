package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.example.data.db.DeliveryOrderEntity
import com.example.data.db.OrderStatus
import com.example.data.db.OrderType
import com.example.ui.SwiftUiState
import com.example.ui.components.LiveRouteMapCanvas
import com.example.ui.components.OrderStepperBar
import com.example.ui.components.SwiftPill
import com.example.ui.theme.PriceMonoStyle

@Composable
fun OrdersScreen(
    state: SwiftUiState,
    onSetFilterActive: (Boolean) -> Unit,
    onOpenOrder: (Long) -> Unit,
    onReorder: (DeliveryOrderEntity) -> Unit,
    onAdvanceOrder: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayed = if (state.ordersFilterActive) state.activeOrders else state.pastOrders

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Orders", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Live courier tracking & reorder history",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.ordersFilterActive,
                    onClick = { onSetFilterActive(true) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("orders_tab_active"),
                ) {
                    Text("Active (${state.activeOrders.size})")
                }
                SegmentedButton(
                    selected = !state.ordersFilterActive,
                    onClick = { onSetFilterActive(false) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("orders_tab_past"),
                ) {
                    Text("Past (${state.pastOrders.size})")
                }
            }
        }

        if (displayed.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(stringResource(R.string.empty_orders_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = stringResource(R.string.empty_orders_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(displayed, key = { it.id }) { order ->
                OrderSummaryCard(
                    order = order,
                    onOpen = { onOpenOrder(order.id) },
                    onReorder = { onReorder(order) },
                    onAdvance = { onAdvanceOrder(order.id) },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun OrderSummaryCard(
    order: DeliveryOrderEntity,
    onOpen: () -> Unit,
    onReorder: () -> Unit,
    onAdvance: () -> Unit,
) {
    val isLive = order.status != OrderStatus.DELIVERED && order.status != OrderStatus.CANCELLED
    val isCancelled = order.status == OrderStatus.CANCELLED

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("order_card_${order.id}"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (order.orderType == OrderType.PARCEL) Icons.Rounded.LocalShipping else Icons.Rounded.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(order.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${order.orderNumber} · ${CurrencyFormat.formatTimestamp(order.createdAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                SwiftPill(
                    text = order.status.replace('_', ' '),
                    containerColor = when {
                        isCancelled -> MaterialTheme.colorScheme.errorContainer
                        order.status == OrderStatus.DELIVERED -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = when {
                        isCancelled -> MaterialTheme.colorScheme.onErrorContainer
                        order.status == OrderStatus.DELIVERED -> MaterialTheme.colorScheme.onSecondaryContainer
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    },
                )
            }

            Text(
                text = order.itemsSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )

            if (isLive) {
                OrderStepperBar(currentStep = order.statusStep, isCancelled = false)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = CurrencyFormat.formatCents(order.totalCents),
                    style = PriceMonoStyle,
                )
                if (isLive) {
                    TextButton(
                        onClick = onAdvance,
                        modifier = Modifier.testTag("advance_order_${order.id}"),
                    ) {
                        Text("Advance status →")
                    }
                } else if (order.orderType == OrderType.FOOD && order.vendorId != null) {
                    OutlinedButton(
                        onClick = onReorder,
                        modifier = Modifier.testTag("reorder_${order.id}"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reorder")
                    }
                }
            }
        }
    }
}

@Composable
fun OrderDetailScreen(
    order: DeliveryOrderEntity,
    onBack: () -> Unit,
    onAdvance: () -> Unit,
    onCancel: () -> Unit,
    onRate: (Int) -> Unit,
    onReorder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val isLive = order.status != OrderStatus.DELIVERED && order.status != OrderStatus.CANCELLED
    val isCancelled = order.status == OrderStatus.CANCELLED

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("order_detail_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Column {
                    Text(order.title, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${order.orderNumber} · ${if (isLive) "ETA ${order.etaMinutes} min" else order.status}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        item {
            LiveRouteMapCanvas(
                statusStep = order.statusStep,
                isParcel = order.orderType == OrderType.PARCEL,
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    OrderStepperBar(currentStep = order.statusStep, isCancelled = isCancelled)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            Text("Courier · ${order.courierName}", style = MaterialTheme.typography.titleSmall)
                            Text(order.courierVehicle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isLive) {
                            SwiftPill(
                                text = "${order.etaMinutes} min away",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }

                    if (isLive) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = onAdvance,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_advance_button"),
                            ) {
                                Text(if (order.statusStep == 2) "Mark Delivered" else "Advance Status")
                            }
                            if (order.statusStep <= 1) {
                                OutlinedButton(
                                    onClick = onCancel,
                                    modifier = Modifier.testTag("detail_cancel_button"),
                                ) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Delivery summary & receipt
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
                    Text("Receipt", style = MaterialTheme.typography.titleMedium)
                    Text("From: ${order.pickupLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("To: ${order.dropoffAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (order.dropoffInstructions.isNotBlank()) {
                        Text("Note: ${order.dropoffInstructions}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReceiptRow("Subtotal", CurrencyFormat.formatCents(order.subtotalCents))
                    if (order.deliveryFeeCents > 0) ReceiptRow("Delivery fee", CurrencyFormat.formatCents(order.deliveryFeeCents))
                    if (order.serviceFeeCents > 0) ReceiptRow("Service fee", CurrencyFormat.formatCents(order.serviceFeeCents))
                    if (order.discountCents > 0) ReceiptRow("Promo discount", CurrencyFormat.formatSignedCents(-order.discountCents))
                    if (order.tipCents > 0) ReceiptRow("Courier tip", CurrencyFormat.formatCents(order.tipCents))
                    ReceiptRow("Total", CurrencyFormat.formatCents(order.totalCents), bold = true)
                }
            }
        }

        if (order.status == OrderStatus.DELIVERED) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp),
                    ) {
                        Text("Rate your delivery", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { onRate(star) },
                                    modifier = Modifier.testTag("rate_star_$star"),
                                ) {
                                    Icon(
                                        imageVector = if (star <= order.userRating) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Rate $star stars",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        }
                        if (order.orderType == OrderType.FOOD && order.vendorId != null) {
                            OutlinedButton(onClick = onReorder, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reorder these items")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String, bold: Boolean = false) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
        Text(
            text = value,
            style = PriceMonoStyle,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
