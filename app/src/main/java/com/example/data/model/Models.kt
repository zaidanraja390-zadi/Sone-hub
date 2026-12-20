package com.example.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val ok: Boolean = false,
    val shopName: String = "Tailor Shop",
    val totalDesigns: Int = 0,
    val serverTime: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class UserProfile(
    val id: Int,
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
    val ownerId: Int? = null,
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
    val id: Int,
    val ownerId: Int,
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
    val id: Int,
    val orderCode: String,
    val ownerId: Int,
    val designId: Int? = null,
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
}

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val token: String,
    val user: UserProfile,
)

@JsonClass(generateAdapter = true)
data class UserResponse(
    val user: UserProfile,
)

@JsonClass(generateAdapter = true)
data class DesignsResponse(
    val designs: List<DesignItem> = emptyList(),
    val categories: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DesignResponse(
    val design: DesignItem,
)

@JsonClass(generateAdapter = true)
data class OrdersResponse(
    val orders: List<OrderItem> = emptyList(),
    val counts: OrderCounts = OrderCounts(),
)

@JsonClass(generateAdapter = true)
data class OrderResponse(
    val order: OrderItem,
)

@JsonClass(generateAdapter = true)
data class LookupOrdersResponse(
    val orders: List<OrderItem> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val email: String,
    val password: String,
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    val name: String,
    val shopName: String,
    val email: String,
    val password: String,
    val phone: String,
    val whatsapp: String = "",
    val address: String = "",
    val bio: String = "",
)

@JsonClass(generateAdapter = true)
data class UpdateProfileRequest(
    val name: String,
    val shopName: String,
    val phone: String,
    val whatsapp: String,
    val address: String,
    val bio: String,
)

@JsonClass(generateAdapter = true)
data class CreateOrderRequest(
    val designId: Int? = null,
    val designTitle: String? = null,
    val customerName: String,
    val customerPhone: String,
    val customerEmail: String = "",
    val measurements: String = "",
    val fabricNotes: String = "",
    val preferredDate: String = "",
)

@JsonClass(generateAdapter = true)
data class UpdateOrderStatusRequest(
    val status: String,
    val ownerNote: String? = null,
    val quotedPrice: Double? = null,
)

@JsonClass(generateAdapter = true)
data class ApiErrorResponse(
    val error: String = "Request failed.",
)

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
