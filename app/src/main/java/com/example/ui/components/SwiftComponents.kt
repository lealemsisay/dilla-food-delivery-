package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.SavedAddressEntity
import com.example.data.model.Vendor

@Composable
fun SwiftPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(13.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DeliveryHeroBanner(
    onApplyPromo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_delivery_hero)
    } else {
        null
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onApplyPromo)
            .testTag("hero_promo_banner"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 7.8f),
        ) {
            AsyncImage(
                model = R.drawable.img_delivery_hero,
                contentDescription = stringResource(R.string.cd_hero_delivery),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xF01B1B1E),
                                Color(0xBC1B1B1E),
                                Color(0x281B1B1E),
                            ),
                        ),
                    ),
            )
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            ) {
                SwiftPill(
                    text = "CODE: WELCOME5",
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "ETB 5 off your first\nSwiftDrop order",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        text = "Tap to apply promo · Food & express parcels",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }
        }
    }
}

@Composable
fun VendorArtwork(
    vendor: Vendor,
    aspectRatio: Float = 16f / 8.5f,
    modifier: Modifier = Modifier,
) {
    if (vendor.heroImageRes != null) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(vendor.heroImageRes)
        } else {
            null
        }
        AsyncImage(
            model = vendor.heroImageRes,
            contentDescription = vendor.name,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio),
        )
    } else {
        val accent = Color(vendor.accentHex)
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.88f),
                            accent.copy(alpha = 0.55f),
                        ),
                    ),
                ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restaurant,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column {
                    Text(
                        text = vendor.category.label.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Text(
                        text = vendor.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun RatingPill(rating: Float, reviewCount: Int? = null, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = if (reviewCount != null) "$rating ($reviewCount)" else "$rating",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
fun OrderStepperBar(
    currentStep: Int,
    isCancelled: Boolean,
    modifier: Modifier = Modifier,
) {
    val steps = listOf("Confirmed", "Preparing", "On the way", "Delivered")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth(),
    ) {
        steps.forEachIndexed { index, label ->
            val done = !isCancelled && index <= currentStep
            val active = !isCancelled && index == currentStep
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isCancelled -> MaterialTheme.colorScheme.errorContainer
                                done -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ),
                ) {
                    if (done && index < currentStep) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    } else if (active) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun LiveRouteMapCanvas(
    statusStep: Int,
    isParcel: Boolean,
    modifier: Modifier = Modifier,
) {
    val roadColor = MaterialTheme.colorScheme.outlineVariant
    val bgColor = MaterialTheme.colorScheme.surfaceContainerLow
    val routePrimary = MaterialTheme.colorScheme.primary
    val pickupColor = MaterialTheme.colorScheme.tertiary
    val dropoffColor = MaterialTheme.colorScheme.secondary

    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = bgColor)
                // Stylized subtle city blocks/roads
                val w = size.width
                val h = size.height
                listOf(0.22f, 0.48f, 0.76f).forEach { yFrac ->
                    drawLine(roadColor, Offset(0f, h * yFrac), Offset(w, h * yFrac), strokeWidth = 6f)
                }
                listOf(0.2f, 0.5f, 0.8f).forEach { xFrac ->
                    drawLine(roadColor, Offset(w * xFrac, 0f), Offset(w * xFrac, h), strokeWidth = 6f)
                }

                val p0 = Offset(w * 0.14f, h * 0.72f)
                val p1 = Offset(w * 0.36f, h * 0.24f)
                val p2 = Offset(w * 0.64f, h * 0.76f)
                val p3 = Offset(w * 0.86f, h * 0.28f)

                val fullPath = Path().apply {
                    moveTo(p0.x, p0.y)
                    cubicTo(p1.x, p1.y, p2.x, p2.y, p3.x, p3.y)
                }
                drawPath(fullPath, color = roadColor.copy(alpha = 0.9f), style = Stroke(width = 10f, cap = StrokeCap.Round))

                // Compute courier marker position along cubic bezier
                val t = when (statusStep) {
                    0 -> 0.08f
                    1 -> 0.32f
                    2 -> 0.70f
                    else -> 1.0f
                }
                val u = 1f - t
                val cx = u * u * u * p0.x + 3 * u * u * t * p1.x + 3 * u * t * t * p2.x + t * t * t * p3.x
                val cy = u * u * u * p0.y + 3 * u * u * t * p1.y + 3 * u * t * t * p2.y + t * t * t * p3.y

                // Active progress glow dot + pins
                drawCircle(color = pickupColor, radius = 14f, center = p0)
                drawCircle(color = Color.White, radius = 6f, center = p0)

                drawCircle(color = dropoffColor, radius = 14f, center = p3)
                drawCircle(color = Color.White, radius = 6f, center = p3)

                drawCircle(color = routePrimary.copy(alpha = 0.24f), radius = 34f, center = Offset(cx, cy))
                drawCircle(color = routePrimary, radius = 18f, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = 7f, center = Offset(cx, cy))
            }

            SwiftPill(
                text = if (isParcel) "Live courier route" else "Live kitchen → door",
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                icon = Icons.Rounded.LocalShipping,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressBookSheet(
    addresses: List<SavedAddressEntity>,
    onSelectDefault: (Long) -> Unit,
    onAddAddress: (label: String, street: String, instructions: String) -> Unit,
    onDeleteAddress: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var addingNew by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf("") }
    var street by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = if (addingNew) "Add delivery address" else "Deliver to",
                style = MaterialTheme.typography.titleLarge,
            )

            if (!addingNew) {
                addresses.forEach { addr ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (addr.isDefault) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (addr.isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDefault(addr.id) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Icon(
                                imageVector = if (addr.isDefault) Icons.Rounded.CheckCircle else Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (addr.isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(addr.label, style = MaterialTheme.typography.titleSmall)
                                Text(addr.street, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (addr.instructions.isNotBlank()) {
                                    Text(addr.instructions, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (addresses.size > 1) {
                                IconButton(onClick = { onDeleteAddress(addr.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete address", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                TextButton(
                    onClick = { addingNew = true },
                    modifier = Modifier.testTag("open_add_address_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add a new address")
                }
            } else {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label (e.g., Home, Gym, Studio)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = street,
                    onValueChange = { street = it },
                    label = { Text("Street address & apartment") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Drop-off instructions (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(
                        onClick = { addingNew = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Back")
                    }
                    Button(
                        onClick = { onAddAddress(label, street, instructions) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_new_address_button"),
                    ) {
                        Text("Save & use")
                    }
                }
            }
        }
    }
}
