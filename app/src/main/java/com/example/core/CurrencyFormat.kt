package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CurrencyFormat {
    fun formatCents(cents: Int): String {
        val safe = cents.coerceAtLeast(0)
        return String.format(Locale.US, "ETB %d.%02d", safe / 100, safe % 100)
    }

    fun formatSignedCents(cents: Int): String {
        return if (cents < 0) {
            "-${formatCents(-cents)}"
        } else {
            formatCents(cents)
        }
    }

    fun formatTimestamp(epochMs: Long): String {
        val fmt = SimpleDateFormat("MMM d · h:mm a", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatEtaRange(minMinutes: Int): String {
        val lo = minMinutes.coerceAtLeast(10)
        return "$lo–${lo + 10} min"
    }
}
