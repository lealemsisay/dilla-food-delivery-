package com.example

import com.example.data.firebase.AccountStatus
import com.example.data.firebase.AdminValidators
import com.example.data.firebase.ApplicationStatus
import com.example.data.firebase.OrderDateFilter
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.RestaurantApplicationDoc
import com.example.data.firebase.RestaurantDoc
import com.example.data.firebase.RiderApplicationDoc
import com.example.data.firebase.RoleDestination
import com.example.data.firebase.UserProfileDoc
import com.example.data.firebase.UserRole
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class AdministratorDashboardUnitTest {

    private val adminUser = UserProfileDoc(
        uid = "admin_1",
        displayName = "Admin One",
        email = AdminValidators.TRUSTED_ADMIN_EMAIL,
        role = UserRole.ADMINISTRATOR.wireValue,
    )
    private val otherAdmin = UserProfileDoc(
        uid = "admin_2",
        displayName = "Admin Two",
        email = "admin2@example.com",
        role = UserRole.ADMINISTRATOR.wireValue,
    )
    private val customer = UserProfileDoc(
        uid = "cust_1",
        displayName = "Abebe Kebede",
        email = "abebe@example.com",
        role = UserRole.CUSTOMER.wireValue,
    )
    private val owner = UserProfileDoc(
        uid = "owner_1",
        displayName = "Sara Tekle",
        email = "sara@example.com",
        role = UserRole.RESTAURANT_OWNER.wireValue,
    )
    private val riderActive = UserProfileDoc(
        uid = "rider_1",
        displayName = "Dawit Bekele",
        email = "dawit@example.com",
        role = UserRole.DELIVERY_RIDER.wireValue,
        accountStatus = AccountStatus.ACTIVE,
    )
    private val riderSuspended = UserProfileDoc(
        uid = "rider_2",
        displayName = "Yonas Ali",
        role = UserRole.DELIVERY_RIDER.wireValue,
        accountStatus = AccountStatus.SUSPENDED,
    )

    @Test
    fun canModifyUserAccount_protectsSelfAndAdministratorAccounts() {
        assertFalse(AdminValidators.canModifyUserAccount("admin_1", adminUser))
        assertFalse(AdminValidators.canModifyUserAccount("admin_1", otherAdmin))
        assertFalse(AdminValidators.canModifyUserAccount("", customer))
        assertTrue(AdminValidators.canModifyUserAccount("admin_1", customer))
        assertTrue(AdminValidators.canModifyUserAccount("admin_1", owner))
        assertTrue(AdminValidators.canModifyUserAccount("admin_1", riderActive))
    }

    @Test
    fun trustedAdminEmailAndRouting_requireVerifiedEmailAndPreserveRoles() {
        assertTrue(AdminValidators.isVerifiedTrustedAdminEmail(AdminValidators.TRUSTED_ADMIN_EMAIL, true))
        assertFalse(AdminValidators.isVerifiedTrustedAdminEmail(AdminValidators.TRUSTED_ADMIN_EMAIL, false))
        assertFalse(AdminValidators.isVerifiedTrustedAdminEmail("fake@example.com", true))

        assertEquals(
            RoleDestination.ADMINISTRATOR,
            AdminValidators.resolveEffectiveDestination(UserRole.CUSTOMER, hasTrustedAdminAccess = true),
        )
        assertEquals(
            RoleDestination.CUSTOMER,
            AdminValidators.resolveEffectiveDestination(UserRole.CUSTOMER, hasTrustedAdminAccess = false),
        )
        assertEquals(
            RoleDestination.DELIVERY_RIDER,
            AdminValidators.resolveEffectiveDestination(UserRole.DELIVERY_RIDER, hasTrustedAdminAccess = false),
        )
    }

    @Test
    fun computeMetrics_countsRealRecordsWithoutInvention() {
        val metrics = AdminValidators.computeMetrics(
            users = listOf(adminUser, customer, owner, riderActive, riderSuspended),
            restaurants = listOf(RestaurantDoc(id = "r1", ownerId = "owner_1", name = "Habesha")),
            restaurantApps = listOf(
                RestaurantApplicationDoc(id = "ra1", status = ApplicationStatus.PENDING.wireValue),
                RestaurantApplicationDoc(id = "ra2", status = ApplicationStatus.APPROVED.wireValue),
            ),
            riderApps = listOf(
                RiderApplicationDoc(id = "rd1", status = ApplicationStatus.PENDING.wireValue),
                RiderApplicationDoc(id = "rd2", status = ApplicationStatus.PENDING.wireValue),
                RiderApplicationDoc(id = "rd3", status = ApplicationStatus.REJECTED.wireValue),
            ),
            orders = listOf(
                OrderDoc(id = "o1", status = "CONFIRMED"),
                OrderDoc(id = "o2", status = "PREPARING"),
                OrderDoc(id = "o3", status = "DELIVERED"),
                OrderDoc(id = "o4", status = "CANCELLED"),
            ),
        )
        assertEquals(1, metrics.totalCustomers)
        assertEquals(1, metrics.totalRestaurantOwners)
        assertEquals(2, metrics.totalDeliveryRiders)
        assertEquals(1, metrics.totalRestaurants)
        assertEquals(1, metrics.pendingRestaurantApps)
        assertEquals(2, metrics.pendingRiderApps)
        assertEquals(2, metrics.activeOrders)
        assertEquals(1, metrics.completedOrders)
        assertEquals(1, metrics.cancelledOrders)
    }

    @Test
    fun filterUsers_supportsSearchAndRoleFilter() {
        val users = listOf(adminUser, customer, owner, riderActive)
        assertEquals(listOf(customer), AdminValidators.filterUsers(users, "abebe", null))
        assertEquals(listOf(owner), AdminValidators.filterUsers(users, "", UserRole.RESTAURANT_OWNER))
        assertTrue(AdminValidators.filterUsers(users, "sara", UserRole.DELIVERY_RIDER).isEmpty())
    }

    @Test
    fun filterOrders_supportsStatusRestaurantRiderDateAndSearch() {
        val now = 1_700_000_000_000L
        val recent = Timestamp(Date(now - 3_600_000L))
        val old = Timestamp(Date(now - 40L * 86_400_000L))
        val orders = listOf(
            OrderDoc(id = "o1", orderNumber = "SD-101", vendorId = "r1", riderId = null, status = "PREPARING", createdAt = recent),
            OrderDoc(id = "o2", orderNumber = "SD-102", vendorId = "r2", riderId = "rider_1", status = "DELIVERED", createdAt = recent),
            OrderDoc(id = "o3", orderNumber = "SD-103", vendorId = "r1", riderId = "rider_1", status = "PREPARING", createdAt = old),
        )

        val unassignedPreparing = AdminValidators.filterOrders(
            orders = orders,
            query = "sd-101",
            statusFilter = "PREPARING",
            restaurantFilterId = "r1",
            riderFilterId = AdminValidators.UNASSIGNED_RIDER_FILTER,
            dateFilter = OrderDateFilter.TODAY,
            nowMillis = now,
        )
        assertEquals(listOf("o1"), unassignedPreparing.map { it.id })

        val last7Days = AdminValidators.filterOrders(
            orders = orders,
            query = "",
            statusFilter = null,
            restaurantFilterId = null,
            riderFilterId = null,
            dateFilter = OrderDateFilter.LAST_7_DAYS,
            nowMillis = now,
        )
        assertEquals(listOf("o1", "o2"), last7Days.map { it.id })
    }

    @Test
    fun canAssignRider_blocksSuspendedNonRidersAndTerminalOrders() {
        val activeOrder = OrderDoc(id = "o1", status = "PREPARING")
        val deliveredOrder = OrderDoc(id = "o2", status = "DELIVERED")
        assertTrue(AdminValidators.canAssignRider(activeOrder, riderActive))
        assertFalse(AdminValidators.canAssignRider(activeOrder, riderSuspended))
        assertFalse(AdminValidators.canAssignRider(activeOrder, customer))
        assertFalse(AdminValidators.canAssignRider(deliveredOrder, riderActive))
    }
}
