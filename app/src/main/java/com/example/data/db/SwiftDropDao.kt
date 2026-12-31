package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SwiftDropDao {

    // Cart
    @Query("SELECT * FROM cart_items ORDER BY name ASC")
    fun observeCart(): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items WHERE itemId = :itemId LIMIT 1")
    suspend fun getCartItem(itemId: String): CartItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCartItem(item: CartItemEntity)

    @Query("DELETE FROM cart_items WHERE itemId = :itemId")
    suspend fun removeCartItem(itemId: String)

    @Query("DELETE FROM cart_items")
    suspend fun clearCart()

    // Orders
    @Query("SELECT * FROM delivery_orders ORDER BY createdAt DESC")
    fun observeOrders(): Flow<List<DeliveryOrderEntity>>

    @Query("SELECT * FROM delivery_orders WHERE id = :id LIMIT 1")
    suspend fun getOrderById(id: Long): DeliveryOrderEntity?

    @Query("SELECT * FROM delivery_orders WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getOrderByRemoteId(remoteId: String): DeliveryOrderEntity?

    @Query("SELECT * FROM delivery_orders WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingOrders(): List<DeliveryOrderEntity>

    @Query("SELECT * FROM delivery_orders")
    suspend fun getAllOrders(): List<DeliveryOrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: DeliveryOrderEntity): Long

    @Update
    suspend fun updateOrder(order: DeliveryOrderEntity)

    @Query(
        "UPDATE delivery_orders SET status = :status, statusStep = :step, etaMinutes = :eta, " +
            "updatedAt = :updatedAt, syncStatus = :syncStatus WHERE id = :id",
    )
    suspend fun updateOrderProgress(
        id: Long,
        status: String,
        step: Int,
        eta: Int,
        updatedAt: Long = System.currentTimeMillis(),
        syncStatus: String = "PENDING",
    )

    @Query(
        "UPDATE delivery_orders SET userRating = :rating, updatedAt = :updatedAt, " +
            "syncStatus = :syncStatus WHERE id = :id",
    )
    suspend fun rateOrder(
        id: Long,
        rating: Int,
        updatedAt: Long = System.currentTimeMillis(),
        syncStatus: String = "PENDING",
    )

    @Query(
        "UPDATE delivery_orders SET ownerUid = :ownerUid, remoteId = :remoteId, " +
            "syncStatus = :syncStatus, updatedAtRemote = :updatedAtRemote WHERE id = :id",
    )
    suspend fun markOrderSync(
        id: Long,
        ownerUid: String,
        remoteId: String,
        syncStatus: String,
        updatedAtRemote: Long,
    )

    @Query("DELETE FROM delivery_orders WHERE id = :id")
    suspend fun deleteOrder(id: Long)

    // Saved Addresses
    @Query("SELECT * FROM saved_addresses ORDER BY isDefault DESC, id ASC")
    fun observeAddresses(): Flow<List<SavedAddressEntity>>

    @Query("SELECT COUNT(*) FROM saved_addresses")
    suspend fun countAddresses(): Int

    @Query("SELECT * FROM saved_addresses")
    suspend fun getAllAddresses(): List<SavedAddressEntity>

    @Query("SELECT * FROM saved_addresses WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getAddressByRemoteId(remoteId: String): SavedAddressEntity?

    @Query("SELECT * FROM saved_addresses WHERE id = :id LIMIT 1")
    suspend fun getAddressById(id: Long): SavedAddressEntity?

    @Query("SELECT * FROM saved_addresses WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingAddresses(): List<SavedAddressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAddress(address: SavedAddressEntity): Long

    @Update
    suspend fun updateAddress(address: SavedAddressEntity)

    @Query(
        "UPDATE saved_addresses SET isDefault = CASE WHEN id = :defaultId THEN 1 ELSE 0 END, " +
            "updatedAt = :updatedAt, syncStatus = 'PENDING'",
    )
    suspend fun setDefaultAddress(defaultId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query(
        "UPDATE saved_addresses SET ownerUid = :ownerUid, remoteId = :remoteId, " +
            "syncStatus = :syncStatus, updatedAtRemote = :updatedAtRemote WHERE id = :id",
    )
    suspend fun markAddressSync(
        id: Long,
        ownerUid: String,
        remoteId: String,
        syncStatus: String,
        updatedAtRemote: Long,
    )

    @Query("DELETE FROM saved_addresses WHERE id = :id")
    suspend fun deleteAddress(id: Long)

    // Favorites
    @Query("SELECT vendorId FROM favorite_vendors")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT * FROM favorite_vendors")
    suspend fun getAllFavorites(): List<FavoriteVendorEntity>

    @Query("SELECT * FROM favorite_vendors WHERE vendorId = :vendorId LIMIT 1")
    suspend fun getFavorite(vendorId: String): FavoriteVendorEntity?

    @Query("SELECT * FROM favorite_vendors WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingFavorites(): List<FavoriteVendorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(fav: FavoriteVendorEntity)

    @Query("DELETE FROM favorite_vendors WHERE vendorId = :vendorId")
    suspend fun removeFavorite(vendorId: String)

    // Pending counts for UI sync badge
    @Query(
        "SELECT (SELECT COUNT(*) FROM delivery_orders WHERE syncStatus != 'SYNCED') + " +
            "(SELECT COUNT(*) FROM saved_addresses WHERE syncStatus != 'SYNCED') + " +
            "(SELECT COUNT(*) FROM favorite_vendors WHERE syncStatus != 'SYNCED')",
    )
    fun observePendingSyncCount(): Flow<Int>
}
