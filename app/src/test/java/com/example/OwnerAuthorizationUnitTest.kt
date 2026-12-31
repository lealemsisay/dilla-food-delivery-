package com.example

import com.example.data.firebase.OwnerValidators
import com.example.data.firebase.RoleDestination
import com.example.data.firebase.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnerAuthorizationUnitTest {

    @Test
    fun canOwnerManageRestaurant_enforcesExactUidMatch() {
        assertTrue(OwnerValidators.canOwnerManageRestaurant("owner_a", "owner_a"))
        assertFalse(OwnerValidators.canOwnerManageRestaurant("owner_b", "owner_a"))
        assertFalse(OwnerValidators.canOwnerManageRestaurant("", "owner_a"))
        assertFalse(OwnerValidators.canOwnerManageRestaurant(null, "owner_a"))
        assertFalse(OwnerValidators.canOwnerManageRestaurant("owner_a", null))
    }

    @Test
    fun canOwnerManageOrder_enforcesExactRestaurantOwnerIdMatch() {
        assertTrue(OwnerValidators.canOwnerManageOrder("owner_a", "owner_a"))
        assertFalse(OwnerValidators.canOwnerManageOrder("owner_b", "owner_a"))
        assertFalse(OwnerValidators.canOwnerManageOrder("owner_a", ""))
        assertFalse(OwnerValidators.canOwnerManageOrder("owner_a", null))
    }

    @Test
    fun parsePriceCents_validatesBoundsAndFormats() {
        assertEquals(1650, OwnerValidators.parsePriceCents("16.50"))
        assertEquals(1200, OwnerValidators.parsePriceCents("$12"))
        assertEquals(0, OwnerValidators.parsePriceCents("0"))
        assertNull(OwnerValidators.parsePriceCents("-5.00"))
        assertNull(OwnerValidators.parsePriceCents("99999.00"))
        assertNull(OwnerValidators.parsePriceCents("abc"))
    }

    @Test
    fun allowedNextTransitions_preventsChangesAfterTerminalStates() {
        assertEquals(2, OwnerValidators.allowedNextTransitions("CONFIRMED", 25).size)
        assertEquals(2, OwnerValidators.allowedNextTransitions("PREPARING", 20).size)
        assertEquals(1, OwnerValidators.allowedNextTransitions("PICKED_UP", 10).size)
        assertTrue(OwnerValidators.allowedNextTransitions("DELIVERED", 0).isEmpty())
        assertTrue(OwnerValidators.allowedNextTransitions("CANCELLED", 0).isEmpty())
    }

    @Test
    fun resolveRoleDestination_routesExactlyFourRolesAndDefaultsSafely() {
        assertEquals(RoleDestination.CUSTOMER, OwnerValidators.resolveRoleDestination(null))
        assertEquals(RoleDestination.CUSTOMER, OwnerValidators.resolveRoleDestination(UserRole.CUSTOMER))
        assertEquals(RoleDestination.RESTAURANT_OWNER, OwnerValidators.resolveRoleDestination(UserRole.RESTAURANT_OWNER))
        assertEquals(RoleDestination.DELIVERY_RIDER, OwnerValidators.resolveRoleDestination(UserRole.DELIVERY_RIDER))
        assertEquals(RoleDestination.ADMINISTRATOR, OwnerValidators.resolveRoleDestination(UserRole.ADMINISTRATOR))
    }
}
