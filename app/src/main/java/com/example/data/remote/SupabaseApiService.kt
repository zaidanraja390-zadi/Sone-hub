package com.example.data.remote

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface SupabaseApiService {
    // --- Supabase Auth ---
    @POST("auth/v1/signup")
    suspend fun signUp(@Body body: SupabaseSignUpRequest): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun signIn(@Body body: SupabaseAuthRequest): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshSession(@Body body: SupabaseRefreshRequest): Response<SupabaseAuthResponse>

    @POST("auth/v1/logout")
    suspend fun logout(): Response<ResponseBody>

    @GET("auth/v1/user")
    suspend fun getAuthUser(): Response<SupabaseAuthUser>

    // --- Profiles ---
    @GET("rest/v1/profiles")
    suspend fun getProfiles(
        @Query("select") select: String = "*",
        @Query("id") idFilter: String? = null,
        @Query("order") order: String = "created_at.asc",
        @Query("limit") limit: Int? = null,
    ): Response<List<SupabaseProfileDto>>

    @Headers("Prefer: resolution=merge-duplicates,return=representation")
    @POST("rest/v1/profiles")
    suspend fun upsertProfile(
        @Body body: SupabaseProfileUpsert,
    ): Response<List<SupabaseProfileDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/profiles")
    suspend fun updateProfile(
        @Query("id") idFilter: String,
        @Body body: SupabaseProfileUpdate,
    ): Response<List<SupabaseProfileDto>>

    // --- Designs ---
    @GET("rest/v1/tailor_designs")
    suspend fun getDesigns(
        @Query("select") select: String = "*,profiles(id,name,shop_name,email,phone,whatsapp,address,bio)",
        @Query("is_available") availableFilter: String = "eq.true",
        @Query("or") searchOr: String? = null,
        @Query("category") categoryFilter: String? = null,
        @Query("and") priceAndFilter: String? = null,
        @Query("turnaround_days") turnaroundFilter: String? = null,
        @Query("order") order: String = "updated_at.desc",
    ): Response<List<SupabaseDesignDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/tailor_designs")
    suspend fun createDesign(
        @Body body: SupabaseDesignWrite,
    ): Response<List<SupabaseDesignDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/tailor_designs")
    suspend fun updateDesign(
        @Query("id") idFilter: String,
        @Body body: SupabaseDesignPatch,
    ): Response<List<SupabaseDesignDto>>

    @DELETE("rest/v1/tailor_designs")
    suspend fun deleteDesign(
        @Query("id") idFilter: String,
    ): Response<ResponseBody>

    // --- Orders ---
    @GET("rest/v1/tailor_orders")
    suspend fun getOrders(
        @Query("select") select: String = "*",
        @Query("owner_id") ownerFilter: String,
        @Query("status") statusFilter: String? = null,
        @Query("order") order: String = "updated_at.desc",
    ): Response<List<SupabaseOrderDto>>

    @Headers("Prefer: return=representation")
    @POST("rest/v1/tailor_orders")
    suspend fun createOrder(
        @Body body: SupabaseOrderInsert,
    ): Response<List<SupabaseOrderDto>>

    @Headers("Prefer: return=representation")
    @PATCH("rest/v1/tailor_orders")
    suspend fun updateOrder(
        @Query("id") idFilter: String,
        @Body body: SupabaseOrderPatch,
    ): Response<List<SupabaseOrderDto>>

    @DELETE("rest/v1/tailor_orders")
    suspend fun deleteOrder(
        @Query("id") idFilter: String,
    ): Response<ResponseBody>

    @POST("rest/v1/rpc/lookup_tailor_orders")
    suspend fun lookupOrders(
        @Body body: LookupOrdersRpcRequest,
    ): Response<List<SupabaseOrderDto>>

    // --- Supabase Storage ---
    @POST("storage/v1/object/design-photos/{folder}/{filename}")
    suspend fun uploadDesignPhoto(
        @Path("folder") folder: String,
        @Path("filename") filename: String,
        @Header("Content-Type") contentType: String,
        @Header("x-upsert") upsert: String = "true",
        @Body fileBody: RequestBody,
    ): Response<ResponseBody>

    @DELETE("storage/v1/object/design-photos/{folder}/{filename}")
    suspend fun deleteDesignPhoto(
        @Path("folder") folder: String,
        @Path("filename") filename: String,
    ): Response<ResponseBody>
}
