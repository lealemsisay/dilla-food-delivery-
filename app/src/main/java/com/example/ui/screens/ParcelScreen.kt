package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.OrderCalculator
import com.example.data.model.ParcelSize
import com.example.data.model.ParcelSpeed
import com.example.ui.SwiftUiState
import com.example.ui.components.SwiftPill
import com.example.ui.theme.PriceMonoStyle

@Composable
fun ParcelScreen(
    state: SwiftUiState,
    onBookParcel: (
        pickupAddress: String,
        dropoffAddress: String,
        recipientName: String,
        packageNote: String,
        size: ParcelSize,
        speed: ParcelSpeed,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickup by remember(state.activeAddress?.id) {
        mutableStateOf(state.activeAddress?.street.orEmpty())
    }
    var dropoff by remember { mutableStateOf("") }
    var recipient by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedSize by remember { mutableStateOf(ParcelSize.SMALL) }
    var selectedSpeed by remember { mutableStateOf(ParcelSpeed.EXPRESS) }

    val estimateCents = OrderCalculator.estimateParcelCents(selectedSize, selectedSpeed)

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Send a Parcel", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Door-to-door courier pickup with live tracking",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Route inputs
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text("Route details", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = pickup,
                        onValueChange = { pickup = it },
                        label = { Text("Pickup address") },
                        leadingIcon = { Icon(Icons.Rounded.TripOrigin, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parcel_pickup_input"),
                    )
                    OutlinedTextField(
                        value = dropoff,
                        onValueChange = { dropoff = it },
                        label = { Text("Drop-off address") },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parcel_dropoff_input"),
                    )
                    OutlinedTextField(
                        value = recipient,
                        onValueChange = { recipient = it },
                        label = { Text("Recipient name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parcel_recipient_input"),
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Item notes (e.g., Keys, laptop charger, gate code)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parcel_note_input"),
                    )
                }
            }
        }

        // Package size selector
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text("Package size", style = MaterialTheme.typography.titleMedium)
                    val rows = ParcelSize.entries.chunked(2)
                    rows.forEach { pair ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            pair.forEach { size ->
                                val active = selectedSize == size
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = if (active) 1.5.dp else 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedSize = size }
                                        .testTag("parcel_size_${size.key}"),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Inventory2,
                                            contentDescription = null,
                                            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(size.label, style = MaterialTheme.typography.titleSmall)
                                        Text(size.weightHint, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(CurrencyFormat.formatCents(size.baseFeeCents), style = PriceMonoStyle, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Delivery speed tier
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
                    Text("Courier speed", style = MaterialTheme.typography.titleMedium)
                    ParcelSpeed.entries.forEach { speed ->
                        val active = selectedSpeed == speed
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (active) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                if (active) 1.5.dp else 1.dp,
                                if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSpeed = speed }
                                .testTag("parcel_speed_${speed.key}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(12.dp),
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(speed.label, style = MaterialTheme.typography.titleSmall)
                                        if (speed == ParcelSpeed.EXPRESS) {
                                            SwiftPill(
                                                text = "Fastest",
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                            )
                                        }
                                    }
                                    Text(speed.etaLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = if (speed.surchargeCents == 0) "Included" else "+${CurrencyFormat.formatCents(speed.surchargeCents)}",
                                    style = PriceMonoStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Transparent quote & CTA
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Base (${selectedSize.label})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(CurrencyFormat.formatCents(selectedSize.baseFeeCents), style = PriceMonoStyle)
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Speed (${selectedSpeed.label})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(CurrencyFormat.formatCents(selectedSpeed.surchargeCents), style = PriceMonoStyle)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Estimated total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(CurrencyFormat.formatCents(estimateCents), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Button(
                        onClick = { onBookParcel(pickup, dropoff, recipient, note, selectedSize, selectedSpeed) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("book_parcel_button"),
                    ) {
                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Book Courier · ${CurrencyFormat.formatCents(estimateCents)}")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
