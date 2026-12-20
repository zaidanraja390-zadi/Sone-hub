package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.OrderCounts
import com.example.data.model.OrderItem
import com.example.data.model.OrderStatus
import com.example.ui.components.OrderStatusPill
import com.example.ui.theme.StatusActiveBg
import com.example.ui.theme.StatusActiveFg
import com.example.ui.theme.StatusCompletedBg
import com.example.ui.theme.StatusCompletedFg
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingFg
import com.example.ui.theme.StatusRejectedFg
import com.example.ui.util.formatPrice
import com.example.ui.util.launchDial
import com.example.ui.util.launchSms
import com.example.ui.viewmodel.TailorUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    uiState: TailorUiState,
    onStatusFilterChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onUpdateOrderStatus: (orderId: String, status: String, ownerNote: String?, quotedPrice: Double?) -> Unit,
    onLookupOrders: (String) -> Unit,
    onGoToAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!uiState.isSignedIn) {
        CustomerOrdersLookupView(
            uiState = uiState,
            onLookup = onLookupOrders,
            onGoToAccount = onGoToAccount,
            modifier = modifier,
        )
        return
    }

    var editingOrder by remember { mutableStateOf<OrderItem?>(null) }

    PullToRefreshBox(
        isRefreshing = uiState.isLoadingOrders,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.orders_title),
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = stringResource(R.string.orders_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Summary KPI Row (Pending vs Active vs Completed)
            item {
                OrderSummaryRow(counts = uiState.orderCounts)
            }

            // Filter Chips
            item {
                val tabs = listOf(
                    "all" to "All (${uiState.orderCounts.all})",
                    "pending" to "Pending (${uiState.orderCounts.pending})",
                    "active" to "Active (${uiState.orderCounts.activeCount})",
                    "completed" to "Completed (${uiState.orderCounts.completed})",
                    "rejected" to "Rejected (${uiState.orderCounts.rejected})",
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEach { (key, label) ->
                        FilterChip(
                            selected = uiState.orderStatusFilter == key,
                            onClick = { onStatusFilterChange(key) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("order_filter_$key"),
                        )
                    }
                }
            }

            if (uiState.ordersError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = uiState.ordersError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }

            if (uiState.ownerOrders.isEmpty() && !uiState.isLoadingOrders) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = stringResource(R.string.orders_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.orders_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(uiState.ownerOrders, key = { it.id }) { order ->
                    OwnerOrderCard(
                        order = order,
                        onAccept = {
                            onUpdateOrderStatus(order.id, OrderStatus.ACCEPTED.key, order.ownerNote, order.quotedPrice)
                        },
                        onReject = {
                            onUpdateOrderStatus(order.id, OrderStatus.REJECTED.key, order.ownerNote, order.quotedPrice)
                        },
                        onManageClick = { editingOrder = order },
                    )
                }
            }
        }
    }

    editingOrder?.let { target ->
        UpdateOrderStatusDialog(
            order = target,
            onDismiss = { editingOrder = null },
            onConfirm = { newStatus, note, price ->
                onUpdateOrderStatus(target.id, newStatus, note, price)
                editingOrder = null
            },
        )
    }
}

@Composable
private fun OrderSummaryRow(counts: OrderCounts) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SummaryStatCard(
            label = "Pending",
            value = counts.pending.toString(),
            bg = StatusPendingBg,
            fg = StatusPendingFg,
            modifier = Modifier.weight(1f),
        )
        SummaryStatCard(
            label = "In Progress",
            value = counts.activeCount.toString(),
            bg = StatusActiveBg,
            fg = StatusActiveFg,
            modifier = Modifier.weight(1f),
        )
        SummaryStatCard(
            label = "Completed",
            value = counts.completed.toString(),
            bg = StatusCompletedBg,
            fg = StatusCompletedFg,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = bg,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = fg,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun OwnerOrderCard(
    order: OrderItem,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onManageClick: () -> Unit,
) {
    val context = LocalContext.current
    val dateLabel = remember(order.createdAt) {
        if (order.createdAt > 0L) {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(order.createdAt))
        } else {
            ""
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${order.orderCode}${if (dateLabel.isNotEmpty()) " • $dateLabel" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = order.designTitle,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OrderStatusPill(statusKey = order.status)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = order.customerName,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (order.customerPhone.isNotBlank()) {
                        Text(
                            text = order.customerPhone,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                order.quotedPrice?.let { price ->
                    Text(
                        text = formatPrice(price),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (order.measurements.isNotBlank()) {
                DetailNoteLine(label = "Measurements", value = order.measurements)
            }
            if (order.fabricNotes.isNotBlank()) {
                DetailNoteLine(label = "Fabric / Notes", value = order.fabricNotes)
            }
            if (order.preferredDate.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Outlined.Event,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = "Requested for: ${order.preferredDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (order.ownerNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Studio note: ${order.ownerNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Contact + Accept / Reject / Update Status Controls
            if (order.status.equals(OrderStatus.PENDING.key, ignoreCase = true)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRejectedFg),
                        modifier = Modifier.weight(1f).testTag("order_reject_${order.id}"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.orders_reject))
                    }
                    Button(
                        onClick = onAccept,
                        modifier = Modifier.weight(1f).testTag("order_accept_${order.id}"),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.orders_accept))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (order.customerPhone.isNotBlank()) {
                    OutlinedButton(
                        onClick = { launchDial(context, order.customerPhone) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        Icon(Icons.Outlined.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Call", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            launchSms(
                                context,
                                order.customerPhone,
                                "Hi ${order.customerName}, regarding your order ${order.orderCode} (${order.designTitle}): ",
                            )
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        Icon(Icons.Outlined.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Text", style = MaterialTheme.typography.labelMedium)
                    }
                }
                OutlinedButton(
                    onClick = onManageClick,
                    modifier = Modifier.weight(1.3f).testTag("order_manage_${order.id}"),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Status", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun DetailNoteLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun UpdateOrderStatusDialog(
    order: OrderItem,
    onDismiss: () -> Unit,
    onConfirm: (status: String, ownerNote: String?, quotedPrice: Double?) -> Unit,
) {
    var selectedStatus by remember { mutableStateOf(order.status) }
    var noteText by remember { mutableStateOf(order.ownerNote) }
    var priceText by remember {
        mutableStateOf(
            order.quotedPrice?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "",
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${order.orderCode}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(order.designTitle, style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OrderStatus.entries.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { st ->
                                FilterChip(
                                    selected = selectedStatus == st.key,
                                    onClick = { selectedStatus = st.key },
                                    label = { Text(st.label, maxLines = 1) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Quoted Price ($)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note for customer") },
                    placeholder = { Text("e.g. Ready for fitting Friday afternoon") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(selectedStatus, noteText.trim(), priceText.toDoubleOrNull())
                },
                modifier = Modifier.testTag("confirm_status_update_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun CustomerOrdersLookupView(
    uiState: TailorUiState,
    onLookup: (String) -> Unit,
    onGoToAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var contactInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.orders_title),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Text(
                    text = stringResource(R.string.orders_signin_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Track Your Order", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = contactInput,
                        onValueChange = { contactInput = it },
                        label = { Text(stringResource(R.string.orders_lookup_hint)) },
                        placeholder = { Text("Phone, email, or TS-XXXXXX") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("order_lookup_input"),
                    )
                    Button(
                        onClick = { onLookup(contactInput) },
                        enabled = contactInput.trim().length >= 4 && !uiState.isLookingUpOrders,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("order_lookup_button"),
                    ) {
                        if (uiState.isLookingUpOrders) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(stringResource(R.string.orders_lookup_button))
                        }
                    }
                }
            }
        }

        if (uiState.lookupPerformed && uiState.lookupResults.isEmpty() && !uiState.isLookingUpOrders) {
            item {
                Text(
                    text = uiState.ordersError ?: "No orders found matching that phone, email, or order code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        items(uiState.lookupResults, key = { it.id }) { order ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(order.orderCode, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        OrderStatusPill(statusKey = order.status)
                    }
                    Text(order.designTitle, style = MaterialTheme.typography.titleMedium)
                    order.quotedPrice?.let {
                        Text("Rate: ${formatPrice(it)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (order.ownerNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Tailor update: ${order.ownerNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Are you the studio owner?", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Sign in to accept, reject, and manage all orders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = onGoToAccount, modifier = Modifier.testTag("orders_goto_signin_button")) {
                        Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sign In")
                    }
                }
            }
        }
    }
}
