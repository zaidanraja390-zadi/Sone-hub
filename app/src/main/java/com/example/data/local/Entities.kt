package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.DesignItem
import com.example.data.model.OrderItem

@Entity(tableName = "cached_designs")
data class DesignEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val ownerName: String,
    val shopName: String,
    val shopPhone: String,
    val shopEmail: String,
    val shopWhatsapp: String,
    val shopAddress: String,
    val title: String,
    val description: String,
    val category: String,
    val price: Double,
    val turnaroundDays: Int,
    val turnaroundLabel: String,
    val photoUrlsJoined: String,
    val isAvailable: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun toModel(): DesignItem = DesignItem(
        id = id,
        ownerId = ownerId,
        ownerName = ownerName,
        shopName = shopName,
        shopPhone = shopPhone,
        shopEmail = shopEmail,
        shopWhatsapp = shopWhatsapp,
        shopAddress = shopAddress,
        title = title,
        description = description,
        category = category,
        price = price,
        turnaroundDays = turnaroundDays,
        turnaroundLabel = turnaroundLabel,
        photoUrls = if (photoUrlsJoined.isBlank()) emptyList() else photoUrlsJoined.split("\n"),
        isAvailable = isAvailable,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromModel(item: DesignItem): DesignEntity = DesignEntity(
            id = item.id,
            ownerId = item.ownerId,
            ownerName = item.ownerName,
            shopName = item.shopName,
            shopPhone = item.shopPhone,
            shopEmail = item.shopEmail,
            shopWhatsapp = item.shopWhatsapp,
            shopAddress = item.shopAddress,
            title = item.title,
            description = item.description,
            category = item.category,
            price = item.price,
            turnaroundDays = item.turnaroundDays,
            turnaroundLabel = item.turnaroundLabel,
            photoUrlsJoined = item.photoUrls.joinToString("\n"),
            isAvailable = item.isAvailable,
            createdAt = item.createdAt,
            updatedAt = item.updatedAt,
        )
    }
}

@Entity(tableName = "cached_orders")
data class OrderEntity(
    @PrimaryKey val id: String,
    val orderCode: String,
    val ownerId: String,
    val designId: String?,
    val designTitle: String,
    val customerName: String,
    val customerPhone: String,
    val customerEmail: String,
    val measurements: String,
    val fabricNotes: String,
    val preferredDate: String,
    val quotedPrice: Double?,
    val status: String,
    val ownerNote: String,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun toModel(): OrderItem = OrderItem(
        id = id,
        orderCode = orderCode,
        ownerId = ownerId,
        designId = designId,
        designTitle = designTitle,
        customerName = customerName,
        customerPhone = customerPhone,
        customerEmail = customerEmail,
        measurements = measurements,
        fabricNotes = fabricNotes,
        preferredDate = preferredDate,
        quotedPrice = quotedPrice,
        status = status,
        ownerNote = ownerNote,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    companion object {
        fun fromModel(item: OrderItem): OrderEntity = OrderEntity(
            id = item.id,
            orderCode = item.orderCode,
            ownerId = item.ownerId,
            designId = item.designId,
            designTitle = item.designTitle,
            customerName = item.customerName,
            customerPhone = item.customerPhone,
            customerEmail = item.customerEmail,
            measurements = item.measurements,
            fabricNotes = item.fabricNotes,
            preferredDate = item.preferredDate,
            quotedPrice = item.quotedPrice,
            status = item.status,
            ownerNote = item.ownerNote,
            createdAt = item.createdAt,
            updatedAt = item.updatedAt,
        )
    }
}
