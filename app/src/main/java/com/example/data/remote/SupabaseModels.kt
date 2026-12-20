package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// --- Supabase Auth DTOs ---

@JsonClass(generateAdapter = true)
data class SupabaseAuthRequest(
    val email: String,
    val password: String,
)

@JsonClass(generateAdapter = true)
data class SupabaseSignUpRequest(
    val email: String,
    val password: String,
    val data: Map<String, String> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class SupabaseRefreshRequest(
    @Json(name = "refresh_token") val refreshToken: String,
)

@JsonClass(generateAdapter = true)
data class SupabaseAuthUser(
    val id: String,
    val email: String? = null,
    @Json(name = "user_metadata") val userMetadata: Map<String, Any?>? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseAuthResponse(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    val user: SupabaseAuthUser? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseErrorDto(
    val message: String? = null,
    val msg: String? = null,
    @Json(name = "error_description") val errorDescription: String? = null,
    val error: String? = null,
    val hint: String? = null,
) {
    fun bestMessage(): String? =
        listOfNotNull(message, msg, errorDescription, error, hint)
            .firstOrNull { it.isNotBlank() }
}

// --- Supabase PostgREST Table DTOs ---

@JsonClass(generateAdapter = true)
data class SupabaseProfileDto(
    val id: String,
    val name: String = "",
    @Json(name = "shop_name") val shopName: String = "Tailor Shop",
    val email: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val bio: String = "",
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseProfileUpsert(
    val id: String,
    val name: String,
    @Json(name = "shop_name") val shopName: String,
    val email: String,
    val phone: String,
    val whatsapp: String,
    val address: String,
    val bio: String,
)

@JsonClass(generateAdapter = true)
data class SupabaseProfileUpdate(
    val name: String,
    @Json(name = "shop_name") val shopName: String,
    val phone: String,
    val whatsapp: String,
    val address: String,
    val bio: String,
)

@JsonClass(generateAdapter = true)
data class SupabaseDesignDto(
    val id: String,
    @Json(name = "owner_id") val ownerId: String,
    val title: String,
    val description: String = "",
    val category: String = "Custom",
    val price: Double = 0.0,
    @Json(name = "turnaround_days") val turnaroundDays: Int = 7,
    @Json(name = "turnaround_label") val turnaroundLabel: String = "7 days",
    @Json(name = "photo_urls") val photoUrls: List<String> = emptyList(),
    @Json(name = "is_available") val isAvailable: Boolean = true,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
    val profiles: SupabaseProfileDto? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseDesignWrite(
    @Json(name = "owner_id") val ownerId: String,
    val title: String,
    val description: String,
    val category: String,
    val price: Double,
    @Json(name = "turnaround_days") val turnaroundDays: Int,
    @Json(name = "turnaround_label") val turnaroundLabel: String,
    @Json(name = "photo_urls") val photoUrls: List<String>,
    @Json(name = "is_available") val isAvailable: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class SupabaseDesignPatch(
    val title: String,
    val description: String,
    val category: String,
    val price: Double,
    @Json(name = "turnaround_days") val turnaroundDays: Int,
    @Json(name = "turnaround_label") val turnaroundLabel: String,
    @Json(name = "photo_urls") val photoUrls: List<String>,
)

@JsonClass(generateAdapter = true)
data class SupabaseOrderDto(
    val id: String,
    @Json(name = "order_code") val orderCode: String,
    @Json(name = "owner_id") val ownerId: String,
    @Json(name = "design_id") val designId: String? = null,
    @Json(name = "design_title") val designTitle: String,
    @Json(name = "customer_name") val customerName: String,
    @Json(name = "customer_phone") val customerPhone: String = "",
    @Json(name = "customer_email") val customerEmail: String = "",
    val measurements: String = "",
    @Json(name = "fabric_notes") val fabricNotes: String = "",
    @Json(name = "preferred_date") val preferredDate: String = "",
    @Json(name = "quoted_price") val quotedPrice: Double? = null,
    val status: String = "pending",
    @Json(name = "owner_note") val ownerNote: String = "",
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class SupabaseOrderInsert(
    @Json(name = "order_code") val orderCode: String,
    @Json(name = "owner_id") val ownerId: String,
    @Json(name = "design_id") val designId: String? = null,
    @Json(name = "design_title") val designTitle: String,
    @Json(name = "customer_name") val customerName: String,
    @Json(name = "customer_phone") val customerPhone: String,
    @Json(name = "customer_email") val customerEmail: String = "",
    val measurements: String = "",
    @Json(name = "fabric_notes") val fabricNotes: String = "",
    @Json(name = "preferred_date") val preferredDate: String = "",
    @Json(name = "quoted_price") val quotedPrice: Double? = null,
    val status: String = "pending",
)

@JsonClass(generateAdapter = true)
data class SupabaseOrderPatch(
    val status: String,
    @Json(name = "owner_note") val ownerNote: String? = null,
    @Json(name = "quoted_price") val quotedPrice: Double? = null,
)

@JsonClass(generateAdapter = true)
data class LookupOrdersRpcRequest(
    @Json(name = "p_contact") val contact: String,
)
