package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.CreateOrderRequest
import com.example.data.model.DefaultDesignCategories
import com.example.data.model.DesignItem
import com.example.data.model.OrderCounts
import com.example.data.model.OrderItem
import com.example.data.model.RegisterRequest
import com.example.data.model.ShopInfo
import com.example.data.model.UpdateProfileRequest
import com.example.data.model.UserProfile
import com.example.data.repository.ApiResult
import com.example.data.repository.TailorRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CatalogFilter(
    val query: String = "",
    val category: String = "All",
    val minPrice: Double? = null,
    val maxPrice: Double? = null,
    val maxDays: Int? = null,
    val sort: String = "newest",
) {
    val activeFilterCount: Int
        get() = listOfNotNull(minPrice, maxPrice, maxDays).size +
            if (sort != "newest") 1 else 0
}

data class TailorUiState(
    val serverBaseUrl: String = "",
    val serverConnected: Boolean = false,
    val serverChecking: Boolean = false,
    val serverStatusMessage: String? = null,
    val currentUser: UserProfile? = null,
    val shopInfo: ShopInfo = ShopInfo(),
    val designs: List<DesignItem> = emptyList(),
    val categories: List<String> = DefaultDesignCategories,
    val filter: CatalogFilter = CatalogFilter(),
    val isLoadingCatalog: Boolean = false,
    val catalogError: String? = null,
    val selectedDesignId: Int? = null,
    val ownerOrders: List<OrderItem> = emptyList(),
    val orderCounts: OrderCounts = OrderCounts(),
    val orderStatusFilter: String = "all",
    val isLoadingOrders: Boolean = false,
    val ordersError: String? = null,
    val lookupResults: List<OrderItem> = emptyList(),
    val lookupPerformed: Boolean = false,
    val isLookingUpOrders: Boolean = false,
    val authBusy: Boolean = false,
    val authError: String? = null,
    val editorBusy: Boolean = false,
    val editorError: String? = null,
    val orderSubmitBusy: Boolean = false,
    val orderSubmitError: String? = null,
    val lastCreatedOrder: OrderItem? = null,
    val snackbarMessage: String? = null,
) {
    val isSignedIn: Boolean get() = currentUser != null
    val isServerConfigured: Boolean get() = serverBaseUrl.isNotBlank()
    val selectedDesign: DesignItem?
        get() = designs.firstOrNull { it.id == selectedDesignId }
}

class TailorViewModel(
    private val repository: TailorRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TailorUiState())
    val uiState: StateFlow<TailorUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var initialLoaded = false

    init {
        viewModelScope.launch {
            repository.sessionFlow.collect { session ->
                val urlChanged = session.serverBaseUrl != _uiState.value.serverBaseUrl
                val wasSignedIn = _uiState.value.currentUser != null
                _uiState.update {
                    it.copy(
                        serverBaseUrl = session.serverBaseUrl,
                        currentUser = if (session.authToken != null) session.user else null,
                    )
                }
                if (!initialLoaded || urlChanged) {
                    initialLoaded = true
                    if (session.serverBaseUrl.isNotBlank()) {
                        refreshAll(silent = false)
                        if (session.authToken != null) {
                            repository.refreshProfile()
                            loadOwnerOrders("all")
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                serverConnected = false,
                                serverStatusMessage = "Not configured",
                            )
                        }
                    }
                } else if (!wasSignedIn && session.authToken != null) {
                    loadOwnerOrders(_uiState.value.orderStatusFilter)
                }
            }
        }

        viewModelScope.launch {
            repository.cachedDesignsFlow.collect { cached ->
                if (_uiState.value.designs.isEmpty() && cached.isNotEmpty()) {
                    val cats = (DefaultDesignCategories + cached.map { it.category }).distinct()
                    _uiState.update { it.copy(designs = cached, categories = cats) }
                }
            }
        }

        viewModelScope.launch {
            repository.cachedOrdersFlow.collect { cached ->
                if (_uiState.value.isSignedIn && _uiState.value.ownerOrders.isEmpty() && cached.isNotEmpty()) {
                    _uiState.update { it.copy(ownerOrders = cached) }
                }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun clearEditorError() {
        _uiState.update { it.copy(editorError = null) }
    }

    fun clearOrderSubmissionState() {
        _uiState.update { it.copy(orderSubmitError = null, lastCreatedOrder = null) }
    }

    fun selectDesign(designId: Int?) {
        _uiState.update { it.copy(selectedDesignId = designId) }
    }

    fun configureServerUrl(rawUrl: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(serverChecking = true, serverStatusMessage = "Testing connection…") }
            when (val res = repository.saveAndTestServerUrl(rawUrl)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            serverChecking = false,
                            serverConnected = true,
                            serverStatusMessage = "Connected to ${res.data.shopName} (${res.data.totalDesigns} designs)",
                            snackbarMessage = "Connected to Tailor Shop server",
                        )
                    }
                    refreshAll(silent = false)
                    onDone(true)
                }
                is ApiResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            serverChecking = false,
                            serverConnected = false,
                            serverStatusMessage = res.message,
                            snackbarMessage = res.message,
                        )
                    }
                    onDone(false)
                }
            }
        }
    }

    fun refreshAll(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLoadingCatalog = true, catalogError = null, serverChecking = true) }
            }
            when (val health = repository.checkHealth()) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            serverChecking = false,
                            serverConnected = true,
                            serverStatusMessage = "Connected (${health.data.totalDesigns} shared designs)",
                        )
                    }
                }
                is ApiResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            serverChecking = false,
                            serverConnected = false,
                            serverStatusMessage = health.message,
                            isLoadingCatalog = false,
                            catalogError = health.message,
                        )
                    }
                    return@launch
                }
            }

            launch {
                val shop = repository.fetchShopInfo()
                if (shop is ApiResult.Success) {
                    _uiState.update { it.copy(shopInfo = shop.data) }
                }
            }

            loadCatalog(_uiState.value.filter)
            if (_uiState.value.isSignedIn) {
                loadOwnerOrders(_uiState.value.orderStatusFilter)
            }
        }
    }

    fun updateSearchQuery(newQuery: String) {
        val next = _uiState.value.filter.copy(query = newQuery)
        _uiState.update { it.copy(filter = next) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(280)
            loadCatalog(next)
        }
    }

    fun updateCategory(category: String) {
        val next = _uiState.value.filter.copy(category = category)
        _uiState.update { it.copy(filter = next) }
        viewModelScope.launch { loadCatalog(next) }
    }

    fun applyFilters(minPrice: Double?, maxPrice: Double?, maxDays: Int?, sort: String) {
        val next = _uiState.value.filter.copy(
            minPrice = minPrice,
            maxPrice = maxPrice,
            maxDays = maxDays,
            sort = sort,
        )
        _uiState.update { it.copy(filter = next) }
        viewModelScope.launch { loadCatalog(next) }
    }

    fun resetFilters() {
        val next = CatalogFilter()
        _uiState.update { it.copy(filter = next) }
        viewModelScope.launch { loadCatalog(next) }
    }

    private suspend fun loadCatalog(filter: CatalogFilter) {
        val isUnfiltered = filter.query.isBlank() &&
            filter.category.equals("All", ignoreCase = true) &&
            filter.minPrice == null &&
            filter.maxPrice == null &&
            filter.maxDays == null

        _uiState.update { it.copy(isLoadingCatalog = true, catalogError = null) }
        when (
            val res = repository.fetchDesigns(
                query = filter.query,
                category = filter.category,
                minPrice = filter.minPrice,
                maxPrice = filter.maxPrice,
                maxDays = filter.maxDays,
                sort = filter.sort,
                replaceCache = isUnfiltered,
            )
        ) {
            is ApiResult.Success -> {
                val (items, serverCats) = res.data
                val mergedCats = (DefaultDesignCategories + serverCats).distinct()
                _uiState.update {
                    it.copy(
                        designs = items,
                        categories = mergedCats,
                        isLoadingCatalog = false,
                        catalogError = null,
                        serverConnected = true,
                    )
                }
            }
            is ApiResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isLoadingCatalog = false,
                        catalogError = res.message,
                    )
                }
            }
        }
    }

    fun signIn(email: String, password: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            when (val res = repository.login(email, password)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            currentUser = res.data,
                            snackbarMessage = "Welcome back, ${res.data.name}",
                        )
                    }
                    refreshAll(silent = true)
                    onSuccess()
                }
                is ApiResult.Failure -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun register(
        name: String,
        shopName: String,
        email: String,
        password: String,
        phone: String,
        whatsapp: String,
        address: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            val req = RegisterRequest(
                name = name.trim(),
                shopName = shopName.trim().ifEmpty { "Tailor Shop" },
                email = email.trim(),
                password = password,
                phone = phone.trim(),
                whatsapp = whatsapp.trim(),
                address = address.trim(),
            )
            when (val res = repository.register(req)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            currentUser = res.data,
                            snackbarMessage = "Account created for ${res.data.shopName}",
                        )
                    }
                    refreshAll(silent = true)
                    onSuccess()
                }
                is ApiResult.Failure -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun updateProfile(
        name: String,
        shopName: String,
        phone: String,
        whatsapp: String,
        address: String,
        bio: String,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authError = null) }
            val res = repository.updateProfile(
                UpdateProfileRequest(
                    name = name.trim(),
                    shopName = shopName.trim().ifEmpty { "Tailor Shop" },
                    phone = phone.trim(),
                    whatsapp = whatsapp.trim(),
                    address = address.trim(),
                    bio = bio.trim(),
                ),
            )
            when (res) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            currentUser = res.data,
                            snackbarMessage = "Studio details saved",
                        )
                    }
                    val shop = repository.fetchShopInfo()
                    if (shop is ApiResult.Success) {
                        _uiState.update { it.copy(shopInfo = shop.data) }
                    }
                }
                is ApiResult.Failure -> {
                    _uiState.update { it.copy(authBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.logout()
            _uiState.update {
                it.copy(
                    currentUser = null,
                    ownerOrders = emptyList(),
                    orderCounts = OrderCounts(),
                    snackbarMessage = "Signed out",
                )
            }
        }
    }

    fun saveDesign(
        editingId: Int?,
        title: String,
        description: String,
        category: String,
        price: Double,
        turnaroundDays: Int,
        turnaroundLabel: String,
        keepExistingPhotos: List<String>,
        newPhotoUris: List<Uri>,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(editorBusy = true, editorError = null) }
            when (
                val res = repository.saveDesign(
                    editingId = editingId,
                    title = title,
                    description = description,
                    category = category,
                    price = price,
                    turnaroundDays = turnaroundDays,
                    turnaroundLabel = turnaroundLabel,
                    keepExistingPhotos = keepExistingPhotos,
                    newPhotoUris = newPhotoUris,
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            editorBusy = false,
                            snackbarMessage = if (editingId == null) "Design published to everyone" else "Design updated",
                        )
                    }
                    loadCatalog(_uiState.value.filter)
                    onSuccess()
                }
                is ApiResult.Failure -> {
                    _uiState.update { it.copy(editorBusy = false, editorError = res.message) }
                }
            }
        }
    }

    fun deleteDesign(id: Int, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.deleteDesign(id)) {
                is ApiResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            designs = state.designs.filterNot { it.id == id },
                            snackbarMessage = "Design deleted",
                        )
                    }
                    onDone()
                }
                is ApiResult.Failure -> {
                    _uiState.update { it.copy(snackbarMessage = res.message) }
                }
            }
        }
    }

    fun submitOrderRequest(
        designId: Int?,
        designTitle: String?,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        measurements: String,
        fabricNotes: String,
        preferredDate: String,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(orderSubmitBusy = true, orderSubmitError = null, lastCreatedOrder = null) }
            val res = repository.submitOrder(
                CreateOrderRequest(
                    designId = designId,
                    designTitle = designTitle,
                    customerName = customerName.trim(),
                    customerPhone = customerPhone.trim(),
                    customerEmail = customerEmail.trim(),
                    measurements = measurements.trim(),
                    fabricNotes = fabricNotes.trim(),
                    preferredDate = preferredDate.trim(),
                ),
            )
            when (res) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            orderSubmitBusy = false,
                            lastCreatedOrder = res.data,
                            snackbarMessage = "Order ${res.data.orderCode} sent!",
                        )
                    }
                    if (_uiState.value.isSignedIn) {
                        loadOwnerOrders(_uiState.value.orderStatusFilter)
                    }
                }
                is ApiResult.Failure -> {
                    _uiState.update { it.copy(orderSubmitBusy = false, orderSubmitError = res.message) }
                }
            }
        }
    }

    fun setOrderStatusFilter(status: String) {
        _uiState.update { it.copy(orderStatusFilter = status) }
        viewModelScope.launch { loadOwnerOrders(status) }
    }

    fun refreshOwnerOrders() {
        viewModelScope.launch { loadOwnerOrders(_uiState.value.orderStatusFilter) }
    }

    private suspend fun loadOwnerOrders(statusFilter: String) {
        _uiState.update { it.copy(isLoadingOrders = true, ordersError = null) }
        when (val res = repository.fetchOwnerOrders(statusFilter)) {
            is ApiResult.Success -> {
                _uiState.update {
                    it.copy(
                        ownerOrders = res.data.first,
                        orderCounts = res.data.second,
                        isLoadingOrders = false,
                        ordersError = null,
                    )
                }
            }
            is ApiResult.Failure -> {
                _uiState.update {
                    it.copy(
                        isLoadingOrders = false,
                        ordersError = res.message,
                        currentUser = if (res.isUnauthorized) null else it.currentUser,
                    )
                }
            }
        }
    }

    fun updateOrderStatus(
        orderId: Int,
        newStatus: String,
        ownerNote: String? = null,
        quotedPrice: Double? = null,
    ) {
        viewModelScope.launch {
            when (val res = repository.updateOrderStatus(orderId, newStatus, ownerNote, quotedPrice)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(snackbarMessage = "Order updated to ${res.data.status.replace('_', ' ')}") }
                    loadOwnerOrders(_uiState.value.orderStatusFilter)
                }
                is ApiResult.Failure -> {
                    _uiState.update { it.copy(snackbarMessage = res.message) }
                }
            }
        }
    }

    fun lookupOrders(contact: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLookingUpOrders = true, ordersError = null, lookupPerformed = true) }
            when (val res = repository.lookupCustomerOrders(contact)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLookingUpOrders = false,
                            lookupResults = res.data,
                        )
                    }
                }
                is ApiResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isLookingUpOrders = false,
                            ordersError = res.message,
                            lookupResults = emptyList(),
                        )
                    }
                }
            }
        }
    }

    class Factory(private val repository: TailorRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TailorViewModel(repository) as T
    }
}
