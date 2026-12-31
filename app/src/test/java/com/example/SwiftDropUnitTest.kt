package com.example

import com.example.core.CurrencyFormat
import com.example.data.db.CartItemEntity
import com.example.data.model.DeliveryCatalog
import com.example.data.model.OrderCalculator
import com.example.data.model.ParcelSize
import com.example.data.model.ParcelSpeed
import com.example.data.model.PromoCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SwiftDropUnitTest {

    @Test
    fun catalog_hasUniqueVendorsAndMenuItems() {
        val vendorIds = DeliveryCatalog.vendors.map { it.id }
        assertEquals(vendorIds.size, vendorIds.toSet().size)
        val itemIds = DeliveryCatalog.vendors.flatMap { v -> v.menu.map { it.id } }
        assertEquals(itemIds.size, itemIds.toSet().size)
        assertTrue(itemIds.isNotEmpty())
        DeliveryCatalog.vendors.forEach { v ->
            assertTrue(v.menu.all { it.priceCents > 0 })
        }
    }

    @Test
    fun calculator_appliesWelcome5AndFreeDelAndBundle3Correctly() {
        val items = listOf(
            CartItemEntity(
                itemId = "es_1",
                vendorId = "ember_smash",
                vendorName = "Ember Smash",
                name = "Double Ember Smash",
                unitPriceCents = 1200,
                quantity = 1,
            ),
        )
        val welcome = OrderCalculator.calculateCartTotals(items, baseDeliveryFeeCents = 199, promoRaw = "welcome5", tipCents = 200)
        assertEquals(1200, welcome.subtotalCents)
        assertEquals(99, welcome.serviceFeeCents)
        assertEquals(500, welcome.discountCents)
        assertEquals(PromoCode.WELCOME5, welcome.appliedPromo)
        assertEquals(1200 + 199 + 99 - 500 + 200, welcome.totalCents)

        val freeDel = OrderCalculator.calculateCartTotals(items, baseDeliveryFeeCents = 249, promoRaw = "FREEDEL", tipCents = 0)
        assertEquals(0, freeDel.deliveryFeeCents)
        assertEquals(249, freeDel.discountCents)
        assertEquals(PromoCode.FREEDEL, freeDel.appliedPromo)
        assertEquals(1200 + 99, freeDel.totalCents)

        // BUNDLE3 requires subtotal >= $15.00
        val bundleTooSmall = OrderCalculator.calculateCartTotals(items, baseDeliveryFeeCents = 199, promoRaw = "BUNDLE3", tipCents = 0)
        assertNull(bundleTooSmall.appliedPromo)
        assertEquals(0, bundleTooSmall.discountCents)

        val twoItems = listOf(items.first().copy(quantity = 2))
        val bundleApplied = OrderCalculator.calculateCartTotals(twoItems, baseDeliveryFeeCents = 199, promoRaw = "BUNDLE3", tipCents = 0)
        assertNotNull(bundleApplied.appliedPromo)
        assertEquals(300, bundleApplied.discountCents)
    }

    @Test
    fun calculator_estimatesParcelFaresAndFormatsCurrency() {
        val expressSmall = OrderCalculator.estimateParcelCents(ParcelSize.SMALL, ParcelSpeed.EXPRESS)
        assertEquals(849, expressSmall)
        assertEquals("ETB 8.49", CurrencyFormat.formatCents(expressSmall))
        assertEquals("-ETB 5.00", CurrencyFormat.formatSignedCents(-500))
    }
}
