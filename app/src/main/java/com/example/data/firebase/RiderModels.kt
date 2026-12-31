package com.example.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties

enum class RiderStage(val wireValue: String, val label: String, val stepIndex: Int) {
    ASSIGNED("ASSIGNED", "Assigned", 0),
    ACCEPTED("ACCEPTED", "Accepted", 1),
    ARRIVED_AT_RESTAURANT("ARRIVED_AT_RESTAURANT", "Arrived at pickup", 2),
    PICKED_UP("PICKED_UP", "Picked up", 3),
    ON_THE_WAY("ON_THE_WAY", "On the way", 4),
    DELIVERED("DELIVERED", "Delivered", 5);

    companion object {
        fun fromWire(value: String?): RiderStage =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: ASSIGNED
    }
}

@Keep
@IgnoreExtraProperties
data class RiderProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val available: Boolean = false,
    val vehicleLabel: String = "",
    val phone: String = "",
    val updatedAt: Timestamp? = null,
)

data class RiderTransition(
    val stage: RiderStage,
    val orderStatus: String?,
    val statusStep: Int?,
    val defaultEtaMinutes: Int,
    val actionLabel: String,
)

/**
 * Pure Kotlin authorization and workflow transition validators for Delivery Rider actions.
 * Rules mirror firestore.rules so invalid actions are prevented both client-side and server-side.
 */
object RiderValidators {
    const val MIN_ETA_MINUTES = 1
    const val MAX_ETA_MINUTES = 240

    fun canRiderManageOrder(authenticatedUid: String?, orderRiderId: String?): Boolean =
        !authenticatedUid.isNullOrBlank() && authenticatedUid == orderRiderId

    fun isTerminalOrderStatus(status: String?): Boolean =
        status == "DELIVERED" || status == "CANCELLED"

    fun resolveCurrentStage(order: OrderDoc): RiderStage = when {
        order.status == "DELIVERED" -> RiderStage.DELIVERED
        !order.riderStage.isNullOrBlank() -> RiderStage.fromWire(order.riderStage)
        else -> RiderStage.ASSIGNED
    }

    fun isValidStageTransition(fromStage: RiderStage, toStage: RiderStage): Boolean = when (fromStage) {
        RiderStage.ASSIGNED -> toStage == RiderStage.ACCEPTED
        RiderStage.ACCEPTED -> toStage == RiderStage.ARRIVED_AT_RESTAURANT
        RiderStage.ARRIVED_AT_RESTAURANT -> toStage == RiderStage.PICKED_UP
        RiderStage.PICKED_UP -> toStage == RiderStage.ON_THE_WAY
        RiderStage.ON_THE_WAY -> toStage == RiderStage.DELIVERED
        RiderStage.DELIVERED -> false
    }

    fun nextTransitionFor(order: OrderDoc): RiderTransition? {
        if (isTerminalOrderStatus(order.status)) return null
        val currentEta = order.etaMinutes.coerceIn(5, MAX_ETA_MINUTES)
        return when (resolveCurrentStage(order)) {
            RiderStage.ASSIGNED -> RiderTransition(
                stage = RiderStage.ACCEPTED,
                orderStatus = null,
                statusStep = null,
                defaultEtaMinutes = currentEta,
                actionLabel = "Accept delivery",
            )
            RiderStage.ACCEPTED -> RiderTransition(
                stage = RiderStage.ARRIVED_AT_RESTAURANT,
                orderStatus = null,
                statusStep = null,
                defaultEtaMinutes = currentEta,
                actionLabel = "Arrived at pickup",
            )
            RiderStage.ARRIVED_AT_RESTAURANT -> RiderTransition(
                stage = RiderStage.PICKED_UP,
                orderStatus = "PICKED_UP",
                statusStep = 2,
                defaultEtaMinutes = (currentEta * 2 / 3).coerceIn(5, MAX_ETA_MINUTES),
                actionLabel = "Confirm picked up",
            )
            RiderStage.PICKED_UP -> RiderTransition(
                stage = RiderStage.ON_THE_WAY,
                orderStatus = "PICKED_UP",
                statusStep = 2,
                defaultEtaMinutes = currentEta.coerceIn(5, MAX_ETA_MINUTES),
                actionLabel = "Start on the way",
            )
            RiderStage.ON_THE_WAY -> RiderTransition(
                stage = RiderStage.DELIVERED,
                orderStatus = "DELIVERED",
                statusStep = 3,
                defaultEtaMinutes = 0,
                actionLabel = "Mark delivered",
            )
            RiderStage.DELIVERED -> null
        }
    }

    fun parseEtaMinutes(rawInput: String): Int? {
        val value = rawInput.trim().toIntOrNull() ?: return null
        return if (value in MIN_ETA_MINUTES..MAX_ETA_MINUTES) value else null
    }
}

object RiderMappers {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun DocumentSnapshot.toRiderProfileDoc(): RiderProfileDoc = RiderProfileDoc(
        id = id,
        userId = getString("userId").orEmpty(),
        available = getBoolean("available") ?: false,
        vehicleLabel = getString("vehicleLabel").orEmpty(),
        phone = getString("phone").orEmpty(),
        updatedAt = getTimestamp("updatedAt", estimate),
    )
}
