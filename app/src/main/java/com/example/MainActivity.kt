package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.DesignItem
import com.example.ui.components.ServerUrlDialog
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.DesignDetailScreen
import com.example.ui.screens.DesignEditorScreen
import com.example.ui.screens.OrderRequestSheet
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.TailorShopTheme
import com.example.ui.viewmodel.TailorViewModel

object TailorRoutes {
    const val ROUTE_CATALOG = "catalog"
    const val ROUTE_ORDERS = "orders"
    const val ROUTE_STUDIO = "studio"
    const val ROUTE_ACCOUNT = "account"
    const val ROUTE_DETAIL = "design_detail/{designId}"
    const val ROUTE_EDITOR_NEW = "design_editor_new"
    const val ROUTE_EDITOR_EDIT = "design_editor/{designId}"

    fun detail(id: Int) = "design_detail/$id"
    fun edit(id: Int) = "design_editor/$id"
}

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val iconSelected: ImageVector,
    val iconUnselected: ImageVector,
    val testTag: String,
)

private val TopLevelTabs = listOf(
    TopLevelTab(TailorRoutes.ROUTE_CATALOG, R.string.nav_catalog, Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_catalog"),
    TopLevelTab(TailorRoutes.ROUTE_ORDERS, R.string.nav_orders, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_orders"),
    TopLevelTab(TailorRoutes.ROUTE_STUDIO, R.string.nav_studio, Icons.Rounded.Checkroom, Icons.Outlined.Checkroom, "nav_studio"),
    TopLevelTab(TailorRoutes.ROUTE_ACCOUNT, R.string.nav_account, Icons.Rounded.Person, Icons.Outlined.Person, "nav_account"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as TailorShopApp
        setContent {
            TailorShopTheme {
                val vm: TailorViewModel = viewModel(
                    factory = TailorViewModel.Factory(app.repository),
                )
                TailorShopRoot(viewModel = vm)
            }
        }
    }
}

@Composable
private fun TailorShopRoot(viewModel: TailorViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TailorRoutes.ROUTE_CATALOG
    val showChrome = currentRoute in TopLevelTabs.map { it.route }

    val snackbarHostState = remember { SnackbarHostState() }
    var showServerDialog by remember { mutableStateOf(false) }
    var orderSheetTarget by remember { mutableStateOf<Pair<Boolean, DesignItem?>>(false to null) }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (currentRoute == TailorRoutes.ROUTE_STUDIO && uiState.isSignedIn) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            viewModel.clearEditorError()
                            navController.navigate(TailorRoutes.ROUTE_EDITOR_NEW)
                        },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.studio_add_design)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("studio_add_fab"),
                    )
                }
            },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        TopLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val pendingCount = if (tab.route == TailorRoutes.ROUTE_ORDERS && uiState.isSignedIn) {
                                uiState.orderCounts.pending
                            } else {
                                0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (pendingCount > 0) {
                                                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                                    Text(pendingCount.toString())
                                                }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.iconSelected else tab.iconUnselected,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        TopLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val pendingCount = if (tab.route == TailorRoutes.ROUTE_ORDERS && uiState.isSignedIn) {
                                uiState.orderCounts.pending
                            } else {
                                0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (pendingCount > 0) {
                                                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                                    Text(pendingCount.toString())
                                                }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.iconSelected else tab.iconUnselected,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = TailorRoutes.ROUTE_CATALOG,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(TailorRoutes.ROUTE_CATALOG) {
                        CatalogScreen(
                            uiState = uiState,
                            onSearchChange = viewModel::updateSearchQuery,
                            onCategorySelect = viewModel::updateCategory,
                            onApplyFilters = viewModel::applyFilters,
                            onResetFilters = viewModel::resetFilters,
                            onRefresh = { viewModel.refreshAll(silent = false) },
                            onOpenServerDialog = { showServerDialog = true },
                            onDesignClick = { design ->
                                viewModel.selectDesign(design.id)
                                navController.navigate(TailorRoutes.detail(design.id))
                            },
                            onCustomOrderClick = {
                                viewModel.clearOrderSubmissionState()
                                orderSheetTarget = true to null
                            },
                            onCreateDesignClick = {
                                viewModel.clearEditorError()
                                navController.navigate(TailorRoutes.ROUTE_EDITOR_NEW)
                            },
                        )
                    }

                    composable(TailorRoutes.ROUTE_ORDERS) {
                        OrdersScreen(
                            uiState = uiState,
                            onStatusFilterChange = viewModel::setOrderStatusFilter,
                            onRefresh = viewModel::refreshOwnerOrders,
                            onUpdateOrderStatus = viewModel::updateOrderStatus,
                            onLookupOrders = viewModel::lookupOrders,
                            onGoToAccount = { navigateToTab(TailorRoutes.ROUTE_ACCOUNT) },
                        )
                    }

                    composable(TailorRoutes.ROUTE_STUDIO) {
                        StudioScreen(
                            uiState = uiState,
                            onAddDesign = {
                                viewModel.clearEditorError()
                                navController.navigate(TailorRoutes.ROUTE_EDITOR_NEW)
                            },
                            onEditDesign = { design ->
                                viewModel.clearEditorError()
                                navController.navigate(TailorRoutes.edit(design.id))
                            },
                            onDeleteDesign = { id -> viewModel.deleteDesign(id) },
                            onGoToAccount = { navigateToTab(TailorRoutes.ROUTE_ACCOUNT) },
                        )
                    }

                    composable(TailorRoutes.ROUTE_ACCOUNT) {
                        AccountScreen(
                            uiState = uiState,
                            onOpenServerDialog = { showServerDialog = true },
                            onSignIn = { email, password -> viewModel.signIn(email, password) },
                            onRegister = { name, shop, email, pw, phone, wa, addr ->
                                viewModel.register(name, shop, email, pw, phone, wa, addr)
                            },
                            onUpdateProfile = viewModel::updateProfile,
                            onSignOut = viewModel::signOut,
                        )
                    }

                    composable(
                        route = TailorRoutes.ROUTE_DETAIL,
                        arguments = listOf(navArgument("designId") { type = NavType.IntType }),
                    ) { entry ->
                        val designId = entry.arguments?.getInt("designId")
                        val design = uiState.designs.firstOrNull { it.id == designId }
                        if (design != null) {
                            DesignDetailScreen(
                                design = design,
                                isOwner = uiState.currentUser?.id == design.ownerId,
                                onBack = { navController.popBackStack() },
                                onEditClick = {
                                    viewModel.clearEditorError()
                                    navController.navigate(TailorRoutes.edit(design.id))
                                },
                                onRequestOrderClick = {
                                    viewModel.clearOrderSubmissionState()
                                    orderSheetTarget = true to design
                                },
                            )
                        } else {
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        }
                    }

                    composable(TailorRoutes.ROUTE_EDITOR_NEW) {
                        DesignEditorScreen(
                            existingDesign = null,
                            isBusy = uiState.editorBusy,
                            errorMessage = uiState.editorError,
                            onBack = { navController.popBackStack() },
                            onSave = { id, title, desc, cat, price, days, label, keep, newUris ->
                                viewModel.saveDesign(
                                    editingId = id,
                                    title = title,
                                    description = desc,
                                    category = cat,
                                    price = price,
                                    turnaroundDays = days,
                                    turnaroundLabel = label,
                                    keepExistingPhotos = keep,
                                    newPhotoUris = newUris,
                                    onSuccess = { navController.popBackStack() },
                                )
                            },
                        )
                    }

                    composable(
                        route = TailorRoutes.ROUTE_EDITOR_EDIT,
                        arguments = listOf(navArgument("designId") { type = NavType.IntType }),
                    ) { entry ->
                        val designId = entry.arguments?.getInt("designId")
                        val existing = uiState.designs.firstOrNull { it.id == designId }
                        DesignEditorScreen(
                            existingDesign = existing,
                            isBusy = uiState.editorBusy,
                            errorMessage = uiState.editorError,
                            onBack = { navController.popBackStack() },
                            onSave = { id, title, desc, cat, price, days, label, keep, newUris ->
                                viewModel.saveDesign(
                                    editingId = id,
                                    title = title,
                                    description = desc,
                                    category = cat,
                                    price = price,
                                    turnaroundDays = days,
                                    turnaroundLabel = label,
                                    keepExistingPhotos = keep,
                                    newPhotoUris = newUris,
                                    onSuccess = { navController.popBackStack() },
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    if (showServerDialog) {
        ServerUrlDialog(
            currentUrl = uiState.serverBaseUrl,
            isChecking = uiState.serverChecking,
            statusMessage = uiState.serverStatusMessage,
            onDismiss = { showServerDialog = false },
            onSaveAndTest = { rawUrl ->
                viewModel.configureServerUrl(rawUrl) { ok ->
                    if (ok) showServerDialog = false
                }
            },
        )
    }

    if (orderSheetTarget.first) {
        OrderRequestSheet(
            design = orderSheetTarget.second,
            isBusy = uiState.orderSubmitBusy,
            errorMessage = uiState.orderSubmitError,
            createdOrder = uiState.lastCreatedOrder,
            onSubmit = { designId, designTitle, name, phone, email, measurements, notes, date ->
                viewModel.submitOrderRequest(
                    designId = designId,
                    designTitle = designTitle,
                    customerName = name,
                    customerPhone = phone,
                    customerEmail = email,
                    measurements = measurements,
                    fabricNotes = notes,
                    preferredDate = date,
                )
            },
            onDismiss = {
                orderSheetTarget = false to null
                viewModel.clearOrderSubmissionState()
            },
        )
    }
}
