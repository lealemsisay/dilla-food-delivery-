package com.example.data.model

import com.example.data.db.CartItemEntity

data class CartPriceBreakdown(
    val subtotalCents: Int,
    val deliveryFeeCents: Int,
    val serviceFeeCents: Int,
    val discountCents: Int,
    val tipCents: Int,
    val totalCents: Int,
    val appliedPromo: PromoCode?,
)

object OrderCalculator {
    fun calculateCartTotals(
        items: List<CartItemEntity>,
        baseDeliveryFeeCents: Int,
        promoRaw: String,
        tipCents: Int,
    ): CartPriceBreakdown {
        if (items.isEmpty()) {
            return CartPriceBreakdown(0, 0, 0, 0, 0, 0, null)
        }
        val subtotal = items.sumOf { it.unitPriceCents * it.quantity }
        val serviceFee = (subtotal * 0.08).toInt().coerceIn(99, 499)
        val promo = PromoCode.match(promoRaw)

        var delivery = baseDeliveryFeeCents
        var discount = 0
        var validPromo: PromoCode? = null

        if (promo != null) {
            when (promo) {
                PromoCode.FREEDEL -> {
                    discount = delivery
                    delivery = 0
                    validPromo = promo
                }
                PromoCode.WELCOME5 -> {
                    discount = promo.flatDiscountCents.coerceAtMost(subtotal)
                    validPromo = promo
                }
                PromoCode.BUNDLE3 -> {
                    if (subtotal >= 1500) {
                        discount = promo.flatDiscountCents.coerceAtMost(subtotal)
                        validPromo = promo
                    }
                }
            }
        }

        val safeTip = tipCents.coerceAtLeast(0)
        val total = (subtotal + baseDeliveryFeeCents + serviceFee - discount + safeTip).coerceAtLeast(0)
        return CartPriceBreakdown(
            subtotalCents = subtotal,
            deliveryFeeCents = if (promo == PromoCode.FREEDEL) 0 else baseDeliveryFeeCents,
            serviceFeeCents = serviceFee,
            discountCents = discount,
            tipCents = safeTip,
            totalCents = total,
            appliedPromo = validPromo,
        )
    }

    fun estimateParcelCents(
        size: ParcelSize,
        speed: ParcelSpeed,
        isSameDayDiscount: Boolean = false,
    ): Int {
        val raw = size.baseFeeCents + speed.surchargeCents
        return if (isSameDayDiscount) (raw - 100).coerceAtLeast(199) else raw
    }
}
