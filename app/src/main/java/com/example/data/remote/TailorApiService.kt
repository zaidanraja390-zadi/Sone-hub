package com.example.data.remote

import com.example.data.model.AuthResponse
import com.example.data.model.CreateOrderRequest
import com.example.data.model.DesignResponse
import com.example.data.model.DesignsResponse
import com.example.data.model.HealthResponse
import com.example.data.model.LoginRequest
import com.example.data.model.LookupOrdersResponse
import com.example.data.model.OrderResponse
import com.example.data.model.OrdersResponse
import com.example.data.model.RegisterRequest
import com.example.data.model.ShopInfo
import com.example.data.model.UpdateOrderStatusRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.model.UserResponse
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface TailorApiService {
    @GET("api/health")
    suspend fun health(): Response<HealthResponse>

    @GET("api/shop")
    suspend fun getShopInfo(): Response<ShopInfo>

    @POST("api/auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<AuthResponse>

    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): Response<AuthResponse>

    @POST("api/auth/logout")
    suspend fun logout(): Response<Map<String, Boolean>>

    @GET("api/auth/me")
    suspend fun getMe(): Response<UserResponse>

    @PUT("api/auth/me")
    suspend fun updateMe(@Body body: UpdateProfileRequest): Response<UserResponse>

    @GET("api/designs")
    suspend fun getDesigns(
        @Query("q") query: String? = null,
        @Query("category") category: String? = null,
        @Query("minPrice") minPrice: Double? = null,
        @Query("maxPrice") maxPrice: Double? = null,
        @Query("maxDays") maxDays: Int? = null,
        @Query("sort") sort: String? = null,
    ): Response<DesignsResponse>

    @GET("api/designs/{id}")
    suspend fun getDesign(@Path("id") id: Int): Response<DesignResponse>

    @Multipart
    @POST("api/designs")
    suspend fun createDesign(
        @Part("title") title: RequestBody,
        @Part("description") description: RequestBody,
        @Part("category") category: RequestBody,
        @Part("price") price: RequestBody,
        @Part("turnaroundDays") turnaroundDays: RequestBody,
        @Part("turnaroundLabel") turnaroundLabel: RequestBody,
        @Part photos: List<MultipartBody.Part>,
    ): Response<DesignResponse>

    @Multipart
    @PUT("api/designs/{id}")
    suspend fun updateDesign(
        @Path("id") id: Int,
        @Part("title") title: RequestBody,
        @Part("description") description: RequestBody,
        @Part("category") category: RequestBody,
        @Part("price") price: RequestBody,
        @Part("turnaroundDays") turnaroundDays: RequestBody,
        @Part("turnaroundLabel") turnaroundLabel: RequestBody,
        @Part("keepPhotosJson") keepPhotosJson: RequestBody,
        @Part photos: List<MultipartBody.Part>,
    ): Response<DesignResponse>

    @DELETE("api/designs/{id}")
    suspend fun deleteDesign(@Path("id") id: Int): Response<Map<String, Boolean>>

    @POST("api/orders")
    suspend fun createOrder(@Body body: CreateOrderRequest): Response<OrderResponse>

    @GET("api/orders/lookup")
    suspend fun lookupOrders(@Query("contact") contact: String): Response<LookupOrdersResponse>

    @GET("api/orders")
    suspend fun getOrders(@Query("status") status: String? = null): Response<OrdersResponse>

    @PATCH("api/orders/{id}/status")
    suspend fun updateOrderStatus(
        @Path("id") id: Int,
        @Body body: UpdateOrderStatusRequest,
    ): Response<OrderResponse>

    @DELETE("api/orders/{id}")
    suspend fun deleteOrder(@Path("id") id: Int): Response<Map<String, Boolean>>
}
