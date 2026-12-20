package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.DesignEntity
import com.example.data.local.OrderEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.StoredSession
import com.example.data.local.TailorDao
import com.example.data.model.ApiErrorResponse
import com.example.data.model.CreateOrderRequest
import com.example.data.model.DesignItem
import com.example.data.model.HealthResponse
import com.example.data.model.LoginRequest
import com.example.data.model.OrderCounts
import com.example.data.model.OrderItem
import com.example.data.model.RegisterRequest
import com.example.data.model.ShopInfo
import com.example.data.model.UpdateOrderStatusRequest
import com.example.data.model.UpdateProfileRequest
import com.example.data.model.UserProfile
import com.example.data.remote.ApiClientFactory
import com.example.data.remote.TailorApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Failure(val message: String, val isServerNotConfigured: Boolean = false, val isUnauthorized: Boolean = false) : ApiResult<Nothing>()
}

class TailorRepository(
    private val context: Context,
    private val prefs: PreferencesManager,
    private val dao: TailorDao,
) {
    private val errorAdapter = ApiClientFactory.moshi.adapter(ApiErrorResponse::class.java)

    @Volatile
    private var cachedBaseUrl: String = ""

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedService: TailorApiService? = null

    val sessionFlow: Flow<StoredSession> = prefs.sessionFlow

    val cachedDesignsFlow: Flow<List<DesignItem>> = dao.observeDesigns().map { list ->
        list.map { it.toModel() }
    }

    val cachedOrdersFlow: Flow<List<OrderItem>> = dao.observeOrders().map { list ->
        list.map { it.toModel() }
    }

    private suspend fun requireService(): ApiResult<TailorApiService> {
        val snapshot = prefs.getSessionSnapshot()
        val url = snapshot.serverBaseUrl
        cachedToken = snapshot.authToken
        if (url.isBlank()) {
            return ApiResult.Failure(
                message = "No server URL configured yet.",
                isServerNotConfigured = true,
            )
        }
        val current = cachedService
        if (current != null && cachedBaseUrl == url) {
            return ApiResult.Success(current)
        }
        return try {
            val built = ApiClientFactory.create(url) { cachedToken }
            cachedBaseUrl = url
            cachedService = built
            ApiResult.Success(built)
        } catch (e: IllegalArgumentException) {
            ApiResult.Failure("Invalid server URL. Example: https://api.example.com/")
        }
    }

    private fun <T> parseError(response: Response<T>): ApiResult.Failure {
        val rawBody = runCatching { response.errorBody()?.string() }.getOrNull()
        val parsed = rawBody?.let { runCatching { errorAdapter.fromJson(it)?.error }.getOrNull() }
        val message = parsed?.takeIf { it.isNotBlank() } ?: "Server error (${response.code()})"
        return ApiResult.Failure(
            message = message,
            isUnauthorized = response.code() == 401,
        )
    }

    private fun mapThrowable(e: Throwable): ApiResult.Failure = when (e) {
        is IOException -> ApiResult.Failure(
            "Unable to reach your server. Check the URL and confirm your server is running."
        )
        else -> ApiResult.Failure(e.localizedMessage ?: "Unexpected network error.")
    }

    suspend fun saveAndTestServerUrl(rawUrl: String): ApiResult<HealthResponse> = withContext(Dispatchers.IO) {
        val normalized = PreferencesManager.normalizeBaseUrl(rawUrl)
        if (normalized.isBlank()) {
            prefs.saveServerBaseUrl("")
            cachedBaseUrl = ""
            cachedService = null
            return@withContext ApiResult.Failure("Please enter a valid server URL.", isServerNotConfigured = true)
        }
        return@withContext try {
            val tempService = ApiClientFactory.create(normalized) { cachedToken }
            val resp = tempService.health()
            if (resp.isSuccessful && resp.body() != null) {
                prefs.saveServerBaseUrl(normalized)
                cachedBaseUrl = normalized
                cachedService = tempService
                ApiResult.Success(resp.body()!!)
            } else {
                parseError(resp)
            }
        } catch (e: IllegalArgumentException) {
            ApiResult.Failure("Server URL must look like http://10.0.2.2:3000/ or https://example.com/")
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun checkHealth(): ApiResult<HealthResponse> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.health()
            if (resp.isSuccessful && resp.body() != null) {
                ApiResult.Success(resp.body()!!)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun fetchShopInfo(): ApiResult<ShopInfo> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.getShopInfo()
            if (resp.isSuccessful && resp.body() != null) {
                ApiResult.Success(resp.body()!!)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun login(email: String, password: String): ApiResult<UserProfile> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.login(LoginRequest(email.trim(), password))
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                cachedToken = body.token
                prefs.saveAuthSession(body.token, body.user)
                ApiResult.Success(body.user)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun register(request: RegisterRequest): ApiResult<UserProfile> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.register(request)
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                cachedToken = body.token
                prefs.saveAuthSession(body.token, body.user)
                ApiResult.Success(body.user)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun refreshProfile(): ApiResult<UserProfile> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        if (cachedToken.isNullOrBlank()) {
            return@withContext ApiResult.Failure("Not signed in.", isUnauthorized = true)
        }
        return@withContext try {
            val resp = svc.getMe()
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                prefs.saveUserProfile(body.user)
                ApiResult.Success(body.user)
            } else {
                val err = parseError(resp)
                if (err.isUnauthorized) logoutLocalOnly()
                err
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun updateProfile(request: UpdateProfileRequest): ApiResult<UserProfile> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.updateMe(request)
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                prefs.saveUserProfile(body.user)
                ApiResult.Success(body.user)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        val svc = (requireService() as? ApiResult.Success)?.data
        if (svc != null && !cachedToken.isNullOrBlank()) {
            runCatching { svc.logout() }
        }
        logoutLocalOnly()
    }

    private suspend fun logoutLocalOnly() {
        cachedToken = null
        prefs.clearAuthSession()
        dao.clearOrders()
    }

    suspend fun fetchDesigns(
        query: String? = null,
        category: String? = null,
        minPrice: Double? = null,
        maxPrice: Double? = null,
        maxDays: Int? = null,
        sort: String? = null,
        replaceCache: Boolean = false,
    ): ApiResult<Pair<List<DesignItem>, List<String>>> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.getDesigns(
                query = query?.takeIf { it.isNotBlank() },
                category = category?.takeIf { it.isNotBlank() && !it.equals("All", ignoreCase = true) },
                minPrice = minPrice,
                maxPrice = maxPrice,
                maxDays = maxDays,
                sort = sort?.takeIf { it.isNotBlank() },
            )
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                if (replaceCache) {
                    dao.replaceAllDesigns(body.designs.map { DesignEntity.fromModel(it) })
                }
                ApiResult.Success(body.designs to body.categories)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun saveDesign(
        editingId: Int?,
        title: String,
        description: String,
        category: String,
        price: Double,
        turnaroundDays: Int,
        turnaroundLabel: String,
        keepExistingPhotos: List<String>,
        newPhotoUris: List<Uri>,
    ): ApiResult<DesignItem> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        val tempFiles = mutableListOf<File>()
        try {
            val photoParts = newPhotoUris.mapNotNull { uri ->
                val temp = copyUriToTempImage(uri) ?: return@mapNotNull null
                tempFiles.add(temp)
                val mime = detectMimeType(uri)
                val reqBody = temp.asRequestBody(mime.toMediaTypeOrNull())
                MultipartBody.Part.createFormData("photos", temp.name, reqBody)
            }
            val textType = "text/plain".toMediaType()
            val titlePart = title.trim().toRequestBody(textType)
            val descPart = description.trim().toRequestBody(textType)
            val catPart = category.trim().ifEmpty { "Custom" }.toRequestBody(textType)
            val pricePart = price.toString().toRequestBody(textType)
            val daysPart = turnaroundDays.coerceAtLeast(1).toString().toRequestBody(textType)
            val labelPart = turnaroundLabel.trim().ifEmpty { "$turnaroundDays days" }.toRequestBody(textType)

            val resp = if (editingId == null) {
                svc.createDesign(
                    title = titlePart,
                    description = descPart,
                    category = catPart,
                    price = pricePart,
                    turnaroundDays = daysPart,
                    turnaroundLabel = labelPart,
                    photos = photoParts,
                )
            } else {
                val keepAdapter = ApiClientFactory.moshi.adapter(List::class.java)
                val keepJson = keepAdapter.toJson(keepExistingPhotos).toRequestBody(textType)
                svc.updateDesign(
                    id = editingId,
                    title = titlePart,
                    description = descPart,
                    category = catPart,
                    price = pricePart,
                    turnaroundDays = daysPart,
                    turnaroundLabel = labelPart,
                    keepPhotosJson = keepJson,
                    photos = photoParts,
                )
            }

            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                dao.upsertDesign(DesignEntity.fromModel(body.design))
                ApiResult.Success(body.design)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        } finally {
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    suspend fun deleteDesign(id: Int): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.deleteDesign(id)
            if (resp.isSuccessful) {
                dao.deleteDesignById(id)
                ApiResult.Success(Unit)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun submitOrder(request: CreateOrderRequest): ApiResult<OrderItem> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.createOrder(request)
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                ApiResult.Success(body.order)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun lookupCustomerOrders(contact: String): ApiResult<List<OrderItem>> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.lookupOrders(contact.trim())
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                ApiResult.Success(body.orders)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun fetchOwnerOrders(statusFilter: String = "all"): ApiResult<Pair<List<OrderItem>, OrderCounts>> =
        withContext(Dispatchers.IO) {
            val svc = when (val r = requireService()) {
                is ApiResult.Success -> r.data
                is ApiResult.Failure -> return@withContext r
            }
            return@withContext try {
                val resp = svc.getOrders(statusFilter)
                val body = resp.body()
                if (resp.isSuccessful && body != null) {
                    if (statusFilter.equals("all", ignoreCase = true)) {
                        dao.replaceAllOrders(body.orders.map { OrderEntity.fromModel(it) })
                    } else {
                        dao.upsertOrders(body.orders.map { OrderEntity.fromModel(it) })
                    }
                    ApiResult.Success(body.orders to body.counts)
                } else {
                    val err = parseError(resp)
                    if (err.isUnauthorized) logoutLocalOnly()
                    err
                }
            } catch (e: Throwable) {
                mapThrowable(e)
            }
        }

    suspend fun updateOrderStatus(
        orderId: Int,
        status: String,
        ownerNote: String? = null,
        quotedPrice: Double? = null,
    ): ApiResult<OrderItem> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.updateOrderStatus(
                orderId,
                UpdateOrderStatusRequest(status = status, ownerNote = ownerNote, quotedPrice = quotedPrice),
            )
            val body = resp.body()
            if (resp.isSuccessful && body != null) {
                dao.upsertOrder(OrderEntity.fromModel(body.order))
                ApiResult.Success(body.order)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun deleteOrder(orderId: Int): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val svc = when (val r = requireService()) {
            is ApiResult.Success -> r.data
            is ApiResult.Failure -> return@withContext r
        }
        return@withContext try {
            val resp = svc.deleteOrder(orderId)
            if (resp.isSuccessful) {
                dao.deleteOrderById(orderId)
                ApiResult.Success(Unit)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    private fun detectMimeType(uri: Uri): String {
        val resolved = context.contentResolver.getType(uri)
        return when (resolved) {
            "image/png", "image/webp", "image/jpeg" -> resolved
            else -> "image/jpeg"
        }
    }

    private fun copyUriToTempImage(uri: Uri): File? {
        val mime = detectMimeType(uri)
        val ext = when (mime) {
            "image/png" -> ".png"
            "image/webp" -> ".webp"
            else -> ".jpg"
        }
        val outFile = File(context.cacheDir, "upload_${UUID.randomUUID()}$ext")
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (outFile.length() > 0L) outFile else {
                outFile.delete()
                null
            }
        }.getOrNull()
    }
}
