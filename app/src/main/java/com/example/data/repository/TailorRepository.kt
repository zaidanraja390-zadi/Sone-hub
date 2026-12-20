package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.data.local.DesignEntity
import com.example.data.local.OrderEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.StoredSession
import com.example.data.local.TailorDao
import com.example.data.model.DesignItem
import com.example.data.model.OrderCounts
import com.example.data.model.OrderItem
import com.example.data.model.ShopInfo
import com.example.data.model.UserProfile
import com.example.data.remote.ApiClientFactory
import com.example.data.remote.LookupOrdersRpcRequest
import com.example.data.remote.SupabaseApiService
import com.example.data.remote.SupabaseAuthRequest
import com.example.data.remote.SupabaseDesignDto
import com.example.data.remote.SupabaseDesignPatch
import com.example.data.remote.SupabaseDesignWrite
import com.example.data.remote.SupabaseErrorDto
import com.example.data.remote.SupabaseOrderDto
import com.example.data.remote.SupabaseOrderInsert
import com.example.data.remote.SupabaseOrderPatch
import com.example.data.remote.SupabaseProfileDto
import com.example.data.remote.SupabaseProfileUpdate
import com.example.data.remote.SupabaseProfileUpsert
import com.example.data.remote.SupabaseRefreshRequest
import com.example.data.remote.SupabaseSignUpRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Failure(
        val message: String,
        val isKeyMissing: Boolean = false,
        val isUnauthorized: Boolean = false,
    ) : ApiResult<Nothing>()
}

class TailorRepository(
    private val context: Context,
    private val prefs: PreferencesManager,
    private val dao: TailorDao,
) {
    private val errorAdapter = ApiClientFactory.moshi.adapter(SupabaseErrorDto::class.java)

    val supabaseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/')

    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var cachedRefreshToken: String? = null

    private val api: SupabaseApiService = ApiClientFactory.create(
        supabaseUrl = supabaseUrl,
        anonKeyProvider = { BuildConfig.SUPABASE_ANON_KEY },
        accessTokenProvider = { cachedAccessToken },
    )

    val isAnonKeyConfigured: Boolean
        get() {
            val key = BuildConfig.SUPABASE_ANON_KEY.trim()
            return key.isNotEmpty() && !key.equals("YOUR_SUPABASE_ANON_KEY", ignoreCase = true)
        }

    val sessionFlow: Flow<StoredSession> = prefs.sessionFlow

    val cachedDesignsFlow: Flow<List<DesignItem>> = dao.observeDesigns().map { list ->
        list.map { it.toModel() }
    }

    val cachedOrdersFlow: Flow<List<OrderItem>> = dao.observeOrders().map { list ->
        list.map { it.toModel() }
    }

    private suspend fun ensureReady(): ApiResult<Unit> {
        if (!isAnonKeyConfigured) {
            return ApiResult.Failure(
                message = "Supabase anon key is missing. Add SUPABASE_ANON_KEY in AI Studio Secrets.",
                isKeyMissing = true,
            )
        }
        val snapshot = prefs.getSessionSnapshot()
        cachedAccessToken = snapshot.accessToken
        cachedRefreshToken = snapshot.refreshToken
        return ApiResult.Success(Unit)
    }

    private fun <T> parseError(response: Response<T>): ApiResult.Failure {
        val rawBody = runCatching { response.errorBody()?.string() }.getOrNull()
        val parsed = rawBody?.let { runCatching { errorAdapter.fromJson(it)?.bestMessage() }.getOrNull() }
        val message = parsed?.takeIf { it.isNotBlank() } ?: "Supabase error (${response.code()})"
        return ApiResult.Failure(
            message = message,
            isUnauthorized = response.code() == 401,
        )
    }

    private fun mapThrowable(e: Throwable): ApiResult.Failure = when (e) {
        is IOException -> ApiResult.Failure("Unable to reach Supabase. Check your internet connection.")
        else -> ApiResult.Failure(e.localizedMessage ?: "Unexpected network error.")
    }

    private suspend fun tryRefreshToken(): Boolean {
        val rt = cachedRefreshToken ?: return false
        return try {
            // Temporarily clear access token so interceptor sends anon key for refresh
            val prevAccess = cachedAccessToken
            cachedAccessToken = null
            val resp = api.refreshSession(SupabaseRefreshRequest(rt))
            val body = resp.body()
            if (resp.isSuccessful && body != null && !body.accessToken.isNullOrBlank()) {
                cachedAccessToken = body.accessToken
                cachedRefreshToken = body.refreshToken ?: rt
                prefs.saveTokens(body.accessToken, body.refreshToken)
                true
            } else {
                cachedAccessToken = prevAccess
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun checkConnection(): ApiResult<Int> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        return@withContext try {
            val resp = api.getDesigns(select = "id", availableFilter = "eq.true")
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body()?.size ?: 0)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun fetchShopInfo(): ApiResult<ShopInfo> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        return@withContext try {
            val resp = api.getProfiles(limit = 1)
            if (resp.isSuccessful) {
                val first = resp.body()?.firstOrNull()
                if (first != null) {
                    ApiResult.Success(
                        ShopInfo(
                            ownerId = first.id,
                            shopName = first.shopName.ifBlank { "Tailor Shop" },
                            ownerName = first.name,
                            email = first.email,
                            phone = first.phone,
                            whatsapp = first.whatsapp,
                            address = first.address,
                            bio = first.bio,
                        ),
                    )
                } else {
                    ApiResult.Success(ShopInfo())
                }
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun signIn(email: String, password: String): ApiResult<UserProfile> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        return@withContext try {
            val resp = api.signIn(SupabaseAuthRequest(email.trim(), password))
            val body = resp.body()
            val token = body?.accessToken
            val authUser = body?.user
            if (!resp.isSuccessful || token.isNullOrBlank() || authUser == null) {
                return@withContext parseError(resp)
            }

            cachedAccessToken = token
            cachedRefreshToken = body.refreshToken

            val meta = authUser.userMetadata.orEmpty()
            val existingProfile = fetchProfileRow(authUser.id)
            val profile = existingProfile ?: upsertProfileRow(
                SupabaseProfileUpsert(
                    id = authUser.id,
                    name = (meta["name"] as? String).orEmpty().ifBlank { authUser.email?.substringBefore('@').orEmpty() },
                    shopName = (meta["shop_name"] as? String).orEmpty().ifBlank { "Tailor Shop" },
                    email = authUser.email.orEmpty(),
                    phone = (meta["phone"] as? String).orEmpty(),
                    whatsapp = (meta["whatsapp"] as? String).orEmpty(),
                    address = (meta["address"] as? String).orEmpty(),
                    bio = "",
                ),
            )

            val model = profile?.toUserProfile() ?: UserProfile(
                id = authUser.id,
                name = authUser.email?.substringBefore('@').orEmpty(),
                shopName = "Tailor Shop",
                email = authUser.email.orEmpty(),
            )
            prefs.saveAuthSession(token, body.refreshToken, model)
            ApiResult.Success(model)
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun register(
        name: String,
        shopName: String,
        email: String,
        password: String,
        phone: String,
        whatsapp: String,
        address: String,
    ): ApiResult<UserProfile?> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        return@withContext try {
            val cleanShop = shopName.trim().ifEmpty { "Tailor Shop" }
            val resp = api.signUp(
                SupabaseSignUpRequest(
                    email = email.trim(),
                    password = password,
                    data = mapOf(
                        "name" to name.trim(),
                        "shop_name" to cleanShop,
                        "phone" to phone.trim(),
                        "whatsapp" to whatsapp.trim(),
                        "address" to address.trim(),
                    ),
                ),
            )
            val body = resp.body()
            if (!resp.isSuccessful || body == null) {
                return@withContext parseError(resp)
            }

            val token = body.accessToken
            val authUser = body.user
            if (token.isNullOrBlank() || authUser == null) {
                // Email confirmation is enabled in Supabase project settings
                return@withContext ApiResult.Success(null)
            }

            cachedAccessToken = token
            cachedRefreshToken = body.refreshToken

            val created = upsertProfileRow(
                SupabaseProfileUpsert(
                    id = authUser.id,
                    name = name.trim(),
                    shopName = cleanShop,
                    email = email.trim(),
                    phone = phone.trim(),
                    whatsapp = whatsapp.trim(),
                    address = address.trim(),
                    bio = "",
                ),
            )
            val model = created?.toUserProfile() ?: UserProfile(
                id = authUser.id,
                name = name.trim(),
                shopName = cleanShop,
                email = email.trim(),
                phone = phone.trim(),
                whatsapp = whatsapp.trim(),
                address = address.trim(),
            )
            prefs.saveAuthSession(token, body.refreshToken, model)
            ApiResult.Success(model)
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun refreshProfile(): ApiResult<UserProfile> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        val snapshot = prefs.getSessionSnapshot()
        val userId = snapshot.user?.id ?: return@withContext ApiResult.Failure("Not signed in.", isUnauthorized = true)
        return@withContext try {
            var resp = api.getProfiles(idFilter = "eq.$userId", limit = 1)
            if (resp.code() == 401 && tryRefreshToken()) {
                resp = api.getProfiles(idFilter = "eq.$userId", limit = 1)
            }
            if (resp.isSuccessful) {
                val dto = resp.body()?.firstOrNull()
                if (dto != null) {
                    val model = dto.toUserProfile()
                    prefs.saveUserProfile(model)
                    ApiResult.Success(model)
                } else {
                    ApiResult.Failure("Profile not found.")
                }
            } else {
                val err = parseError(resp)
                if (err.isUnauthorized) logoutLocalOnly()
                err
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun updateProfile(
        name: String,
        shopName: String,
        phone: String,
        whatsapp: String,
        address: String,
        bio: String,
    ): ApiResult<UserProfile> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        val userId = prefs.getSessionSnapshot().user?.id
            ?: return@withContext ApiResult.Failure("Please sign in first.", isUnauthorized = true)

        return@withContext try {
            val payload = SupabaseProfileUpdate(
                name = name.trim(),
                shopName = shopName.trim().ifEmpty { "Tailor Shop" },
                phone = phone.trim(),
                whatsapp = whatsapp.trim(),
                address = address.trim(),
                bio = bio.trim(),
            )
            var resp = api.updateProfile("eq.$userId", payload)
            if (resp.code() == 401 && tryRefreshToken()) {
                resp = api.updateProfile("eq.$userId", payload)
            }
            if (resp.isSuccessful) {
                val updated = resp.body()?.firstOrNull()?.toUserProfile()
                    ?: return@withContext ApiResult.Failure("Profile update returned empty response.")
                prefs.saveUserProfile(updated)
                ApiResult.Success(updated)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        if (isAnonKeyConfigured && !cachedAccessToken.isNullOrBlank()) {
            runCatching { api.logout() }
        }
        logoutLocalOnly()
    }

    private suspend fun logoutLocalOnly() {
        cachedAccessToken = null
        cachedRefreshToken = null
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
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }

        val sanitizedQuery = query
            ?.trim()
            ?.replace(Regex("[,()*\\\\]"), " ")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val searchOr = sanitizedQuery?.let {
            "(title.ilike.*$it*,description.ilike.*$it*,category.ilike.*$it*)"
        }

        val catFilter = category
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("All", ignoreCase = true) }
            ?.let { "eq.$it" }

        val priceTerms = buildList {
            if (minPrice != null) add("price.gte.$minPrice")
            if (maxPrice != null) add("price.lte.$maxPrice")
        }
        val priceAnd = if (priceTerms.isNotEmpty()) "(${priceTerms.joinToString(",")})" else null

        val daysFilter = maxDays?.takeIf { it > 0 }?.let { "lte.$it" }

        val orderClause = when (sort) {
            "price_asc" -> "price.asc"
            "price_desc" -> "price.desc"
            "fastest" -> "turnaround_days.asc"
            else -> "updated_at.desc"
        }

        return@withContext try {
            val resp = api.getDesigns(
                searchOr = searchOr,
                categoryFilter = catFilter,
                priceAndFilter = priceAnd,
                turnaroundFilter = daysFilter,
                order = orderClause,
            )
            if (resp.isSuccessful) {
                val items = resp.body().orEmpty().map { it.toDesignItem() }
                if (replaceCache) {
                    dao.replaceAllDesigns(items.map { DesignEntity.fromModel(it) })
                }
                val categories = items.map { it.category }.distinct().sorted()
                ApiResult.Success(items to categories)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun saveDesign(
        editingId: String?,
        title: String,
        description: String,
        category: String,
        price: Double,
        turnaroundDays: Int,
        turnaroundLabel: String,
        keepExistingPhotos: List<String>,
        newPhotoUris: List<Uri>,
    ): ApiResult<DesignItem> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        val user = prefs.getSessionSnapshot().user
            ?: return@withContext ApiResult.Failure("Please sign in first.", isUnauthorized = true)

        try {
            val uploadedUrls = mutableListOf<String>()
            for (uri in newPhotoUris) {
                when (val uploadRes = uploadPhoto(user.id, uri)) {
                    is ApiResult.Success -> uploadedUrls.add(uploadRes.data)
                    is ApiResult.Failure -> return@withContext uploadRes
                }
            }

            val finalPhotos = (keepExistingPhotos + uploadedUrls).take(6)
            val safeCategory = category.trim().ifEmpty { "Custom" }
            val safeDays = turnaroundDays.coerceAtLeast(1)
            val safeLabel = turnaroundLabel.trim().ifEmpty { "$safeDays days" }

            var resp = if (editingId == null) {
                api.createDesign(
                    SupabaseDesignWrite(
                        ownerId = user.id,
                        title = title.trim(),
                        description = description.trim(),
                        category = safeCategory,
                        price = price,
                        turnaroundDays = safeDays,
                        turnaroundLabel = safeLabel,
                        photoUrls = finalPhotos,
                        isAvailable = true,
                    ),
                )
            } else {
                api.updateDesign(
                    idFilter = "eq.$editingId",
                    body = SupabaseDesignPatch(
                        title = title.trim(),
                        description = description.trim(),
                        category = safeCategory,
                        price = price,
                        turnaroundDays = safeDays,
                        turnaroundLabel = safeLabel,
                        photoUrls = finalPhotos,
                    ),
                )
            }

            if (resp.code() == 401 && tryRefreshToken()) {
                resp = if (editingId == null) {
                    api.createDesign(
                        SupabaseDesignWrite(
                            ownerId = user.id,
                            title = title.trim(),
                            description = description.trim(),
                            category = safeCategory,
                            price = price,
                            turnaroundDays = safeDays,
                            turnaroundLabel = safeLabel,
                            photoUrls = finalPhotos,
                            isAvailable = true,
                        ),
                    )
                } else {
                    api.updateDesign(
                        idFilter = "eq.$editingId",
                        body = SupabaseDesignPatch(
                            title = title.trim(),
                            description = description.trim(),
                            category = safeCategory,
                            price = price,
                            turnaroundDays = safeDays,
                            turnaroundLabel = safeLabel,
                            photoUrls = finalPhotos,
                        ),
                    )
                }
            }

            if (resp.isSuccessful) {
                val created = resp.body()?.firstOrNull()?.toDesignItem(fallbackOwner = user)
                    ?: return@withContext ApiResult.Failure("Design saved but returned empty response.")
                dao.upsertDesign(DesignEntity.fromModel(created))
                ApiResult.Success(created)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun deleteDesign(id: String): ApiResult<Unit> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        return@withContext try {
            var resp = api.deleteDesign("eq.$id")
            if (resp.code() == 401 && tryRefreshToken()) {
                resp = api.deleteDesign("eq.$id")
            }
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

    suspend fun submitOrder(
        design: DesignItem?,
        designTitle: String?,
        fallbackShopOwnerId: String?,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        measurements: String,
        fabricNotes: String,
        preferredDate: String,
    ): ApiResult<OrderItem> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }

        val resolvedOwnerId = design?.ownerId ?: fallbackShopOwnerId ?: run {
            val shopResp = fetchShopInfo()
            (shopResp as? ApiResult.Success)?.data?.ownerId
        }
        if (resolvedOwnerId.isNullOrBlank()) {
            return@withContext ApiResult.Failure(
                "No studio owner account exists in Supabase yet. Ask the owner to register first.",
            )
        }

        val orderCode = "TS-${UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)}"
        return@withContext try {
            val payload = SupabaseOrderInsert(
                orderCode = orderCode,
                ownerId = resolvedOwnerId,
                designId = design?.id,
                designTitle = design?.title ?: designTitle?.trim().orEmpty().ifEmpty { "Custom Tailoring Request" },
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                customerEmail = customerEmail.trim().lowercase(Locale.US),
                measurements = measurements.trim(),
                fabricNotes = fabricNotes.trim(),
                preferredDate = preferredDate.trim(),
                quotedPrice = design?.price,
                status = "pending",
            )
            // Public order requests use anon/authenticated INSERT policy; no need to send expired token
            val resp = api.createOrder(payload)
            if (resp.isSuccessful) {
                val created = resp.body()?.firstOrNull()?.toOrderItem()
                    ?: OrderItem(
                        id = orderCode,
                        orderCode = orderCode,
                        ownerId = resolvedOwnerId,
                        designId = design?.id,
                        designTitle = payload.designTitle,
                        customerName = payload.customerName,
                        customerPhone = payload.customerPhone,
                        customerEmail = payload.customerEmail,
                        measurements = payload.measurements,
                        fabricNotes = payload.fabricNotes,
                        preferredDate = payload.preferredDate,
                        quotedPrice = payload.quotedPrice,
                        status = "pending",
                    )
                ApiResult.Success(created)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun lookupCustomerOrders(contact: String): ApiResult<List<OrderItem>> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        return@withContext try {
            val resp = api.lookupOrders(LookupOrdersRpcRequest(contact.trim()))
            if (resp.isSuccessful) {
                ApiResult.Success(resp.body().orEmpty().map { it.toOrderItem() })
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    suspend fun fetchOwnerOrders(statusFilter: String = "all"): ApiResult<Pair<List<OrderItem>, OrderCounts>> =
        withContext(Dispatchers.IO) {
            when (val ready = ensureReady()) {
                is ApiResult.Failure -> return@withContext ready
                is ApiResult.Success -> Unit
            }
            val ownerId = prefs.getSessionSnapshot().user?.id
                ?: return@withContext ApiResult.Failure("Not signed in.", isUnauthorized = true)

            return@withContext try {
                var resp = api.getOrders(ownerFilter = "eq.$ownerId")
                if (resp.code() == 401 && tryRefreshToken()) {
                    resp = api.getOrders(ownerFilter = "eq.$ownerId")
                }
                if (resp.isSuccessful) {
                    val allOrders = resp.body().orEmpty().map { it.toOrderItem() }
                    dao.replaceAllOrders(allOrders.map { OrderEntity.fromModel(it) })
                    val counts = OrderCounts.fromOrders(allOrders)
                    val filtered = when (statusFilter.lowercase(Locale.US)) {
                        "all", "" -> allOrders
                        "active" -> allOrders.filter { it.status in setOf("accepted", "in_progress", "ready") }
                        else -> allOrders.filter { it.status.equals(statusFilter, ignoreCase = true) }
                    }
                    ApiResult.Success(filtered to counts)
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
        orderId: String,
        status: String,
        ownerNote: String? = null,
        quotedPrice: Double? = null,
    ): ApiResult<OrderItem> = withContext(Dispatchers.IO) {
        when (val ready = ensureReady()) {
            is ApiResult.Failure -> return@withContext ready
            is ApiResult.Success -> Unit
        }
        return@withContext try {
            val payload = SupabaseOrderPatch(
                status = status,
                ownerNote = ownerNote,
                quotedPrice = quotedPrice,
            )
            var resp = api.updateOrder("eq.$orderId", payload)
            if (resp.code() == 401 && tryRefreshToken()) {
                resp = api.updateOrder("eq.$orderId", payload)
            }
            if (resp.isSuccessful) {
                val updated = resp.body()?.firstOrNull()?.toOrderItem()
                    ?: return@withContext ApiResult.Failure("Order update returned empty response.")
                dao.upsertOrder(OrderEntity.fromModel(updated))
                ApiResult.Success(updated)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        }
    }

    private suspend fun fetchProfileRow(userId: String): SupabaseProfileDto? {
        val resp = runCatching { api.getProfiles(idFilter = "eq.$userId", limit = 1) }.getOrNull()
        return if (resp?.isSuccessful == true) resp.body()?.firstOrNull() else null
    }

    private suspend fun upsertProfileRow(body: SupabaseProfileUpsert): SupabaseProfileDto? {
        val resp = runCatching { api.upsertProfile(body) }.getOrNull()
        return if (resp?.isSuccessful == true) resp.body()?.firstOrNull() else null
    }

    private suspend fun uploadPhoto(userId: String, uri: Uri): ApiResult<String> {
        val temp = copyUriToTempImage(uri)
            ?: return ApiResult.Failure("Could not read selected image.")
        return try {
            val mime = detectMimeType(uri)
            val ext = when (mime) {
                "image/png" -> ".png"
                "image/webp" -> ".webp"
                else -> ".jpg"
            }
            val filename = "${UUID.randomUUID()}$ext"
            val body = temp.asRequestBody(mime.toMediaTypeOrNull())
            var resp = api.uploadDesignPhoto(userId, filename, mime, "true", body)
            if (resp.code() == 401 && tryRefreshToken()) {
                resp = api.uploadDesignPhoto(userId, filename, mime, "true", body)
            }
            if (resp.isSuccessful) {
                val publicUrl = "$supabaseUrl/storage/v1/object/public/design-photos/$userId/$filename"
                ApiResult.Success(publicUrl)
            } else {
                parseError(resp)
            }
        } catch (e: Throwable) {
            mapThrowable(e)
        } finally {
            runCatching { temp.delete() }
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

    private fun SupabaseProfileDto.toUserProfile(): UserProfile = UserProfile(
        id = id,
        name = name,
        shopName = shopName.ifBlank { "Tailor Shop" },
        email = email,
        phone = phone,
        whatsapp = whatsapp,
        address = address,
        bio = bio,
        createdAt = parseIsoTimestamp(createdAt),
    )

    private fun SupabaseDesignDto.toDesignItem(fallbackOwner: UserProfile? = null): DesignItem = DesignItem(
        id = id,
        ownerId = ownerId,
        ownerName = profiles?.name ?: fallbackOwner?.name.orEmpty(),
        shopName = profiles?.shopName?.ifBlank { "Tailor Shop" } ?: fallbackOwner?.shopName ?: "Tailor Shop",
        shopPhone = profiles?.phone ?: fallbackOwner?.phone.orEmpty(),
        shopEmail = profiles?.email ?: fallbackOwner?.email.orEmpty(),
        shopWhatsapp = profiles?.whatsapp ?: fallbackOwner?.whatsapp.orEmpty(),
        shopAddress = profiles?.address ?: fallbackOwner?.address.orEmpty(),
        title = title,
        description = description,
        category = category,
        price = price,
        turnaroundDays = turnaroundDays,
        turnaroundLabel = turnaroundLabel,
        photoUrls = photoUrls,
        isAvailable = isAvailable,
        createdAt = parseIsoTimestamp(createdAt),
        updatedAt = parseIsoTimestamp(updatedAt),
    )

    private fun SupabaseOrderDto.toOrderItem(): OrderItem = OrderItem(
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
        createdAt = parseIsoTimestamp(createdAt),
        updatedAt = parseIsoTimestamp(updatedAt),
    )

    private fun parseIsoTimestamp(raw: String?): Long {
        if (raw.isNullOrBlank()) return System.currentTimeMillis()
        // Normalize fractional seconds to 3 digits and strip colon in timezone offset for SimpleDateFormat compatibility
        val normalized = raw
            .replace(Regex("(\\.\\d{3})\\d+"), "$1")
            .replace("Z", "+0000")
            .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd HH:mm:ssZ",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(normalized)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return System.currentTimeMillis()
    }
}
