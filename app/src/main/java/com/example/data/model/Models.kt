package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class UserProfile(
    val id: String,
    val name: String,
    val shopName: String,
    val email: String,
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val bio: String = "",
    val createdAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class ShopInfo(
    val ownerId: String? = null,
    val shopName: String = "Tailor Shop",
    val ownerName: String = "",
    val email: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val bio: String = "",
)

@JsonClass(generateAdapter = true)
data class DesignItem(
    val id: String,
    val ownerId: String,
    val ownerName: String = "",
    val shopName: String = "Tailor Shop",
    val shopPhone: String = "",
    val shopEmail: String = "",
    val shopWhatsapp: String = "",
    val shopAddress: String = "",
    val title: String,
    val description: String = "",
    val category: String,
    val price: Double,
    val turnaroundDays: Int = 7,
    val turnaroundLabel: String = "7 days",
    val photoUrls: List<String> = emptyList(),
    val isAvailable: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OrderItem(
    val id: String,
    val orderCode: String,
    val ownerId: String,
    val designId: String? = null,
    val designTitle: String,
    val customerName: String,
    val customerPhone: String = "",
    val customerEmail: String = "",
    val measurements: String = "",
    val fabricNotes: String = "",
    val preferredDate: String = "",
    val quotedPrice: Double? = null,
    val status: String = "pending",
    val ownerNote: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class OrderCounts(
    val all: Int = 0,
    val pending: Int = 0,
    val accepted: Int = 0,
    val in_progress: Int = 0,
    val ready: Int = 0,
    val completed: Int = 0,
    val rejected: Int = 0,
) {
    val activeCount: Int get() = accepted + in_progress + ready

    companion object {
        fun fromOrders(orders: List<OrderItem>): OrderCounts {
            var pending = 0
            var accepted = 0
            var inProgress = 0
            var ready = 0
            var completed = 0
            var rejected = 0
            orders.forEach { order ->
                when (order.status.lowercase()) {
                    "pending" -> pending++
                    "accepted" -> accepted++
                    "in_progress" -> inProgress++
                    "ready" -> ready++
                    "completed" -> completed++
                    "rejected" -> rejected++
                }
            }
            return OrderCounts(
                all = orders.size,
                pending = pending,
                accepted = accepted,
                in_progress = inProgress,
                ready = ready,
                completed = completed,
                rejected = rejected,
            )
        }
    }
}

enum class OrderStatus(val key: String, val label: String) {
    PENDING("pending", "Pending"),
    ACCEPTED("accepted", "Accepted"),
    IN_PROGRESS("in_progress", "In Progress"),
    READY("ready", "Ready for Pickup"),
    COMPLETED("completed", "Completed"),
    REJECTED("rejected", "Rejected");

    companion object {
        fun fromKey(key: String): OrderStatus =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: PENDING
    }
}

val DefaultDesignCategories = listOf(
    "Bridal",
    "Evening Wear",
    "Suits & Blazers",
    "Everyday Dress",
    "Traditional",
    "Alterations",
    "Custom",
)
