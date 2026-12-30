package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AnnaDao {

    // Restaurant config
    @Query("SELECT * FROM restaurant_config WHERE id = 1")
    fun observeConfig(): Flow<RestaurantConfigEntity?>

    @Query("SELECT * FROM restaurant_config WHERE id = 1")
    suspend fun getConfigOnce(): RestaurantConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveConfig(config: RestaurantConfigEntity)

    // Menu
    @Query("SELECT * FROM menu_items ORDER BY category ASC, name ASC")
    fun observeMenuItems(): Flow<List<MenuItemEntity>>

    @Query("SELECT COUNT(*) FROM menu_items")
    suspend fun countMenuItems(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMenuItem(item: MenuItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMenuItems(items: List<MenuItemEntity>)

    @Query("DELETE FROM menu_items WHERE id = :id")
    suspend fun deleteMenuItemById(id: Int)

    @Query("UPDATE menu_items SET available = :available WHERE id = :id")
    suspend fun setMenuItemAvailability(id: Int, available: Boolean)

    @Query("UPDATE menu_items SET ratingSum = ratingSum + :stars, ratingCount = ratingCount + 1 WHERE id = :id")
    suspend fun addRatingToMenuItem(id: Int, stars: Double)

    // Orders
    @Query("SELECT * FROM orders ORDER BY updatedAt DESC")
    fun observeOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE id = :id LIMIT 1")
    suspend fun getOrderById(id: Int): OrderEntity?

    @Query("SELECT COUNT(*) FROM orders WHERE utrReference = :utr AND utrReference != ''")
    suspend fun countOrdersWithUtr(utr: String): Int

    @Query("SELECT COUNT(*) FROM orders WHERE tableNumber = :tableNumber AND createdAt >= :sinceMillis")
    suspend fun countRecentOrdersForTable(tableNumber: Int, sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrders(orders: List<OrderEntity>)

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Query("UPDATE orders SET chefAlertAcknowledged = 1, updatedAt = :now WHERE id = :id")
    suspend fun acknowledgeChefAlert(id: Int, now: Long)

    @Query("UPDATE orders SET rated = 1, updatedAt = :now WHERE id = :id")
    suspend fun markOrderRated(id: Int, now: Long)

    // Ratings
    @Query("SELECT * FROM dish_ratings ORDER BY createdAt DESC LIMIT 50")
    fun observeRatings(): Flow<List<DishRatingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRating(rating: DishRatingEntity)

    // Notifications
    @Query("SELECT * FROM customer_notifications ORDER BY createdAt DESC LIMIT 30")
    fun observeNotifications(): Flow<List<CustomerNotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: CustomerNotificationEntity)

    @Query("UPDATE customer_notifications SET readFlag = 1")
    suspend fun markAllNotificationsRead()

    // Monthly menu change logs
    @Query("SELECT * FROM menu_change_logs ORDER BY createdAt DESC LIMIT 24")
    fun observeMenuChangeLogs(): Flow<List<MenuChangeLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMenuChangeLog(log: MenuChangeLogEntity)

    // Owner-only subscription alerts (never queried by Customer/Chef/Biller screens)
    @Query("SELECT * FROM owner_subscription_alerts ORDER BY createdAt DESC LIMIT 20")
    fun observeOwnerSubscriptionAlerts(): Flow<List<OwnerSubscriptionAlertEntity>>

    @Query("SELECT COUNT(*) FROM owner_subscription_alerts")
    suspend fun countOwnerSubscriptionAlerts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOwnerSubscriptionAlert(alert: OwnerSubscriptionAlertEntity)

    @Query("UPDATE owner_subscription_alerts SET readFlag = 1")
    suspend fun markAllOwnerSubscriptionAlertsRead()

    // Owner subscription payment receipts
    @Query("SELECT * FROM subscription_payment_logs ORDER BY createdAt DESC LIMIT 20")
    fun observeSubscriptionPaymentLogs(): Flow<List<SubscriptionPaymentLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscriptionPaymentLog(log: SubscriptionPaymentLogEntity)
}
