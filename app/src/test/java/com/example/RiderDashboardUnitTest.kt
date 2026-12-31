package com.example

import com.example.core.CurrencyFormat
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.OwnerValidators
import com.example.data.firebase.RiderStage
import com.example.data.firebase.RiderValidators
import com.example.data.firebase.RoleDestination
import com.example.data.firebase.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RiderDashboardUnitTest {

    @Test
    fun canRiderManageOrder_enforcesExactRiderUidMatch() {
        assertTrue(RiderValidators.canRiderManageOrder("rider_a", "rider_a"))
        assertFalse(RiderValidators.canRiderManageOrder("rider_b", "rider_a"))
        assertFalse(RiderValidators.canRiderManageOrder("", "rider_a"))
        assertFalse(RiderValidators.canRiderManageOrder(null, "rider_a"))
        assertFalse(RiderValidators.canRiderManageOrder("rider_a", null))
        assertFalse(RiderValidators.canRiderManageOrder("rider_a", ""))
    }

    @Test
    fun riderStage_fromWire_defaultsSafelyToAssigned() {
        assertEquals(RiderStage.ASSIGNED, RiderStage.fromWire(null))
        assertEquals(RiderStage.ASSIGNED, RiderStage.fromWire(""))
        assertEquals(RiderStage.ASSIGNED, RiderStage.fromWire("UNKNOWN"))
        assertEquals(RiderStage.ARRIVED_AT_RESTAURANT, RiderStage.fromWire("ARRIVED_AT_RESTAURANT"))
        assertEquals(RiderStage.ON_THE_WAY, RiderStage.fromWire("on_the_way"))
        assertEquals(RiderStage.DELIVERED, RiderStage.fromWire("DELIVERED"))
    }

    @Test
    fun isValidStageTransition_enforcesStrictSequentialWorkflow() {
        assertTrue(RiderValidators.isValidStageTransition(RiderStage.ASSIGNED, RiderStage.ACCEPTED))
        assertTrue(RiderValidators.isValidStageTransition(RiderStage.ACCEPTED, RiderStage.ARRIVED_AT_RESTAURANT))
        assertTrue(RiderValidators.isValidStageTransition(RiderStage.ARRIVED_AT_RESTAURANT, RiderStage.PICKED_UP))
        assertTrue(RiderValidators.isValidStageTransition(RiderStage.PICKED_UP, RiderStage.ON_THE_WAY))
        assertTrue(RiderValidators.isValidStageTransition(RiderStage.ON_THE_WAY, RiderStage.DELIVERED))

        // Disallow skipping or backwards transitions
        assertFalse(RiderValidators.isValidStageTransition(RiderStage.ASSIGNED, RiderStage.DELIVERED))
        assertFalse(RiderValidators.isValidStageTransition(RiderStage.ASSIGNED, RiderStage.PICKED_UP))
        assertFalse(RiderValidators.isValidStageTransition(RiderStage.ACCEPTED, RiderStage.PICKED_UP))
        assertFalse(RiderValidators.isValidStageTransition(RiderStage.PICKED_UP, RiderStage.ACCEPTED))
        assertFalse(RiderValidators.isValidStageTransition(RiderStage.DELIVERED, RiderStage.ON_THE_WAY))
    }

    @Test
    fun nextTransitionFor_mapsOrderStatusAndBlocksTerminalOrders() {
        val base = OrderDoc(
            id = "ord_1",
            orderNumber = "SD-1001",
            riderId = "rider_a",
            status = "PREPARING",
            statusStep = 1,
            riderStage = "ASSIGNED",
            etaMinutes = 30,
        )
        val t1 = RiderValidators.nextTransitionFor(base)
        assertNotNull(t1)
        assertEquals(RiderStage.ACCEPTED, t1!!.stage)
        assertNull(t1.orderStatus)

        val t3 = RiderValidators.nextTransitionFor(base.copy(riderStage = "ARRIVED_AT_RESTAURANT"))
        assertNotNull(t3)
        assertEquals(RiderStage.PICKED_UP, t3!!.stage)
        assertEquals("PICKED_UP", t3.orderStatus)
        assertEquals(2, t3.statusStep)

        val t5 = RiderValidators.nextTransitionFor(base.copy(status = "PICKED_UP", statusStep = 2, riderStage = "ON_THE_WAY"))
        assertNotNull(t5)
        assertEquals(RiderStage.DELIVERED, t5!!.stage)
        assertEquals("DELIVERED", t5.orderStatus)
        assertEquals(3, t5.statusStep)
        assertEquals(0, t5.defaultEtaMinutes)

        assertNull(RiderValidators.nextTransitionFor(base.copy(status = "DELIVERED", statusStep = 3)))
        assertNull(RiderValidators.nextTransitionFor(base.copy(status = "CANCELLED")))
    }

    @Test
    fun parseEtaMinutes_enforcesValidRange() {
        assertEquals(1, RiderValidators.parseEtaMinutes("1"))
        assertEquals(25, RiderValidators.parseEtaMinutes(" 25 "))
        assertEquals(240, RiderValidators.parseEtaMinutes("240"))
        assertNull(RiderValidators.parseEtaMinutes("0"))
        assertNull(RiderValidators.parseEtaMinutes("-10"))
        assertNull(RiderValidators.parseEtaMinutes("241"))
        assertNull(RiderValidators.parseEtaMinutes("abc"))
        assertNull(RiderValidators.parseEtaMinutes(""))
    }

    @Test
    fun roleRoutingAndBirrFormatting_stayConsistent() {
        assertEquals(RoleDestination.DELIVERY_RIDER, OwnerValidators.resolveRoleDestination(UserRole.DELIVERY_RIDER))
        assertEquals(RoleDestination.ADMINISTRATOR, OwnerValidators.resolveRoleDestination(UserRole.ADMINISTRATOR))
        assertEquals("ETB 45.00", CurrencyFormat.formatCents(4500))
        assertEquals(12500, OwnerValidators.parsePriceCents("ETB 125.00"))
    }
}
