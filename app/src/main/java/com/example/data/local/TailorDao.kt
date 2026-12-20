package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TailorDao {
    @Query("SELECT * FROM cached_designs ORDER BY updatedAt DESC")
    fun observeDesigns(): Flow<List<DesignEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDesigns(designs: List<DesignEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDesign(design: DesignEntity)

    @Query("DELETE FROM cached_designs WHERE id = :id")
    suspend fun deleteDesignById(id: String)

    @Query("DELETE FROM cached_designs")
    suspend fun clearDesigns()

    @Transaction
    suspend fun replaceAllDesigns(designs: List<DesignEntity>) {
        clearDesigns()
        if (designs.isNotEmpty()) upsertDesigns(designs)
    }

    @Query("SELECT * FROM cached_orders ORDER BY updatedAt DESC")
    fun observeOrders(): Flow<List<OrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrders(orders: List<OrderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrder(order: OrderEntity)

    @Query("DELETE FROM cached_orders WHERE id = :id")
    suspend fun deleteOrderById(id: String)

    @Query("DELETE FROM cached_orders")
    suspend fun clearOrders()

    @Transaction
    suspend fun replaceAllOrders(orders: List<OrderEntity>) {
        clearOrders()
        if (orders.isNotEmpty()) upsertOrders(orders)
    }
}
