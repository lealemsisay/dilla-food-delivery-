package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R

enum class DeliveryCategory(val label: String) {
    ALL("All"),
    BURGERS("Burgers"),
    PIZZA("Pizza"),
    ETHIOPIAN("Ethiopian"),
    COFFEE("Coffee"),
    GROCERIES("Groceries"),
}

enum class ParcelSize(
    val key: String,
    val label: String,
    val weightHint: String,
    val baseFeeCents: Int,
) {
    ENVELOPE("envelope", "Document", "Up to 0.5 kg", 299),
    SMALL("small", "Small Box", "Up to 3 kg", 499),
    MEDIUM("medium", "Medium Crate", "Up to 8 kg", 799),
    FRAGILE("fragile", "Fragile Care", "Extra padding", 999),
}

enum class ParcelSpeed(
    val key: String,
    val label: String,
    val etaLabel: String,
    val etaMinutes: Int,
    val surchargeCents: Int,
) {
    EXPRESS("express", "Express", "25–35 min", 30, 350),
    STANDARD("standard", "Standard", "60–90 min", 75, 100),
    ECONOMY("economy", "Same-Day", "2–4 hrs", 180, 0),
}

enum class PromoCode(
    val code: String,
    val description: String,
    val flatDiscountCents: Int = 0,
    val freeDelivery: Boolean = false,
) {
    WELCOME5("WELCOME5", "ETB 5.00 off your order", flatDiscountCents = 500),
    FREEDEL("FREEDEL", "Free delivery fee", freeDelivery = true),
    BUNDLE3("BUNDLE3", "ETB 3.00 off orders over ETB 15", flatDiscountCents = 300);

    companion object {
        fun match(raw: String): PromoCode? =
            entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) }
    }
}

data class MenuItem(
    val id: String,
    val vendorId: String,
    val section: String,
    val name: String,
    val description: String,
    val priceCents: Int,
    val tag: String? = null,
    val customizableOptions: List<String> = emptyList(),
)

data class Vendor(
    val id: String,
    val name: String,
    val tagline: String,
    val category: DeliveryCategory,
    val rating: Float,
    val reviewCount: Int,
    val etaMinutes: Int,
    val distanceKm: Float,
    val deliveryFeeCents: Int,
    val minOrderCents: Int,
    val badge: String?,
    @DrawableRes val heroImageRes: Int?,
    val accentHex: Long,
    val menu: List<MenuItem>,
)

object DeliveryCatalog {
    val vendors: List<Vendor> = listOf(
        Vendor(
            id = "ember_smash",
            name = "Ember Smash",
            tagline = "Double-seared smash burgers, garlic fries & house sauces",
            category = DeliveryCategory.BURGERS,
            rating = 4.9f,
            reviewCount = 418,
            etaMinutes = 20,
            distanceKm = 1.4f,
            deliveryFeeCents = 199,
            minOrderCents = 800,
            badge = "Most Loved",
            heroImageRes = R.drawable.img_food_spread,
            accentHex = 0xFFE84F27,
            menu = listOf(
                MenuItem(
                    id = "es_1",
                    vendorId = "ember_smash",
                    section = "Signature Burgers",
                    name = "Double Ember Smash",
                    description = "Two crispy-edged beef patties, aged cheddar, charred onions, pickles, house coral sauce on toasted brioche.",
                    priceCents = 1295,
                    tag = "Popular",
                    customizableOptions = listOf("No onions", "Extra cheese", "Spicy sauce", "Gluten-free bun"),
                ),
                MenuItem(
                    id = "es_2",
                    vendorId = "ember_smash",
                    section = "Signature Burgers",
                    name = "Crispy Chili Chicken",
                    description = "Buttermilk fried thigh, crunchy slaw, pickled jalapeño, honey-berbere glaze.",
                    priceCents = 1150,
                    tag = "Spicy",
                    customizableOptions = listOf("Mild glaze", "Extra pickles", "Side ranch"),
                ),
                MenuItem(
                    id = "es_3",
                    vendorId = "ember_smash",
                    section = "Sides & Shakes",
                    name = "Rosemary Garlic Fries",
                    description = "Hand-cut skin-on potatoes tossed in sea salt and warm herb oil with smoky dip.",
                    priceCents = 495,
                    customizableOptions = listOf("Extra dip", "Truffle dust"),
                ),
                MenuItem(
                    id = "es_4",
                    vendorId = "ember_smash",
                    section = "Sides & Shakes",
                    name = "Salted Caramel Shake",
                    description = "Thick hand-spun vanilla bean custard blended with toasted caramel.",
                    priceCents = 575,
                ),
            ),
        ),
        Vendor(
            id = "forno_bianco",
            name = "Forno Bianco",
            tagline = "Wood-fired sourdough pies & antipasti baked to order",
            category = DeliveryCategory.PIZZA,
            rating = 4.8f,
            reviewCount = 309,
            etaMinutes = 25,
            distanceKm = 2.1f,
            deliveryFeeCents = 249,
            minOrderCents = 1000,
            badge = "Free over ETB 25",
            heroImageRes = R.drawable.img_delivery_hero,
            accentHex = 0xFFD98218,
            menu = listOf(
                MenuItem(
                    id = "fb_1",
                    vendorId = "forno_bianco",
                    section = "Wood-Fired Pies",
                    name = "Margherita Classica",
                    description = "San Marzano tomato, fior di latte mozzarella, sweet basil, cold-pressed olive oil.",
                    priceCents = 1450,
                    tag = "Popular",
                    customizableOptions = listOf("Extra basil", "Chili oil", "Crispy bake"),
                ),
                MenuItem(
                    id = "fb_2",
                    vendorId = "forno_bianco",
                    section = "Wood-Fired Pies",
                    name = "Prosciutto & Cherry Tomato",
                    description = "Blistered heirloom tomatoes, Kalamata olives, shaved prosciutto, fresh arugula.",
                    priceCents = 1795,
                    customizableOptions = listOf("No olives", "Add burrata"),
                ),
                MenuItem(
                    id = "fb_3",
                    vendorId = "forno_bianco",
                    section = "Starters",
                    name = "Garlic Herb Flatbread",
                    description = "Charred sourdough flatbread brushed with rosemary butter and sea salt.",
                    priceCents = 695,
                ),
            ),
        ),
        Vendor(
            id = "habesha_hearth",
            name = "Habesha Hearth",
            tagline = "Traditional Ethiopian platters, slow-simmered wots & fresh injera",
            category = DeliveryCategory.ETHIOPIAN,
            rating = 4.9f,
            reviewCount = 524,
            etaMinutes = 30,
            distanceKm = 1.9f,
            deliveryFeeCents = 149,
            minOrderCents = 1200,
            badge = "Local Icon",
            heroImageRes = null,
            accentHex = 0xFF1E7B4F,
            menu = listOf(
                MenuItem(
                    id = "hh_1",
                    vendorId = "habesha_hearth",
                    section = "Platters",
                    name = "Beyeaynetu Veggie Combo",
                    description = "Vibrant sampler of misir wot, shiro, gomen, atakilt, and beets over 100% teff injera.",
                    priceCents = 1550,
                    tag = "Popular",
                    customizableOptions = listOf("Extra injera", "Spicy mitmita", "No beets"),
                ),
                MenuItem(
                    id = "hh_2",
                    vendorId = "habesha_hearth",
                    section = "Platters",
                    name = "Doro Wot Royal",
                    description = "Slow-braised spiced chicken drumstick, caramelized red onion, berbere, and boiled egg.",
                    priceCents = 1850,
                    tag = "Chef Pick",
                    customizableOptions = listOf("Medium spice", "Extra ayib cheese"),
                ),
                MenuItem(
                    id = "hh_3",
                    vendorId = "habesha_hearth",
                    section = "Starters & Drinks",
                    name = "Crispy Lentil Sambusa (3 pcs)",
                    description = "Golden flaky pastry pockets stuffed with spiced lentils and jalapeño.",
                    priceCents = 625,
                ),
            ),
        ),
        Vendor(
            id = "roast_fold",
            name = "Roast & Fold",
            tagline = "Single-origin espresso bar, iced drinks & laminated pastries",
            category = DeliveryCategory.COFFEE,
            rating = 4.7f,
            reviewCount = 198,
            etaMinutes = 15,
            distanceKm = 0.8f,
            deliveryFeeCents = 99,
            minOrderCents = 500,
            badge = "15 min",
            heroImageRes = null,
            accentHex = 0xFF5D4037,
            menu = listOf(
                MenuItem(
                    id = "rf_1",
                    vendorId = "roast_fold",
                    section = "Coffee Bar",
                    name = "Yirgacheffe Pour-Over",
                    description = "Bright floral single-origin filter coffee with bergamot and honey notes.",
                    priceCents = 495,
                    tag = "Single Origin",
                    customizableOptions = listOf("Hot", "Iced", "Oat milk side"),
                ),
                MenuItem(
                    id = "rf_2",
                    vendorId = "roast_fold",
                    section = "Coffee Bar",
                    name = "Spiced Honey Latte",
                    description = "Double espresso, velvety steamed milk, wildflower honey, pinch of cardamom.",
                    priceCents = 550,
                    customizableOptions = listOf("Oat milk", "Extra shot", "Less sweet"),
                ),
                MenuItem(
                    id = "rf_3",
                    vendorId = "roast_fold",
                    section = "Bakery",
                    name = "Almond Butter Croissant",
                    description = "Twice-baked flaky croissant filled with toasted almond frangipane.",
                    priceCents = 475,
                ),
            ),
        ),
        Vendor(
            id = "greenleaf_market",
            name = "GreenLeaf Express",
            tagline = "Farm produce, pantry essentials & cold drinks delivered fast",
            category = DeliveryCategory.GROCERIES,
            rating = 4.8f,
            reviewCount = 264,
            etaMinutes = 22,
            distanceKm = 1.6f,
            deliveryFeeCents = 199,
            minOrderCents = 1000,
            badge = "Fresh Daily",
            heroImageRes = null,
            accentHex = 0xFF2E7D32,
            menu = listOf(
                MenuItem(
                    id = "gl_1",
                    vendorId = "greenleaf_market",
                    section = "Produce Box",
                    name = "Seasonal Salad Kit",
                    description = "Crisp baby greens, cherry tomatoes, cucumber, avocado, and lemon herb dressing.",
                    priceCents = 895,
                ),
                MenuItem(
                    id = "gl_2",
                    vendorId = "greenleaf_market",
                    section = "Pantry",
                    name = "Sourdough Country Loaf",
                    description = "Warm naturally leavened boule baked fresh this morning.",
                    priceCents = 650,
                    tag = "Fresh",
                ),
                MenuItem(
                    id = "gl_3",
                    vendorId = "greenleaf_market",
                    section = "Cold Drinks",
                    name = "Cold-Pressed Mango Ginger",
                    description = "500ml bottle pressed from ripe mangoes, lime, and fresh ginger root.",
                    priceCents = 525,
                ),
            ),
        ),
    )

    fun vendorById(id: String): Vendor? = vendors.firstOrNull { it.id == id }
    fun menuItemById(id: String): MenuItem? = vendors.flatMap { it.menu }.firstOrNull { it.id == id }
}
