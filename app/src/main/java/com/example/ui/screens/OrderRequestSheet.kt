package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DesignItem
import com.example.data.model.OrderItem
import com.example.ui.theme.StatusCompletedFg
import com.example.ui.util.formatPrice

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderRequestSheet(
    design: DesignItem?,
    isBusy: Boolean,
    errorMessage: String?,
    createdOrder: OrderItem?,
    onSubmit: (
        design: DesignItem?,
        designTitle: String?,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        measurements: String,
        fabricNotes: String,
        preferredDate: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customTitle by remember { mutableStateOf("") }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerEmail by remember { mutableStateOf("") }
    var measurements by remember { mutableStateOf("") }
    var fabricNotes by remember { mutableStateOf("") }
    var preferredDate by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        if (createdOrder != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .padding(bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = StatusCompletedFg,
                    modifier = Modifier.size(56.dp),
                )
                Text(
                    text = stringResource(R.string.order_submitted_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "Order Code: ${createdOrder.orderCode}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.order_submitted_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("order_done_button"),
                ) {
                    Text("Done")
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.order_form_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                if (design != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(design.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${design.category} • Starting at ${formatPrice(design.price)} • ${design.turnaroundLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = customTitle,
                        onValueChange = { customTitle = it },
                        label = { Text("What would you like tailored?") },
                        placeholder = { Text("e.g. Custom silk blouse, suit alteration") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("order_custom_title_input"),
                    )
                }

                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it; localError = null },
                    label = { Text(stringResource(R.string.order_customer_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("order_name_input"),
                )

                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it; localError = null },
                    label = { Text(stringResource(R.string.order_customer_phone)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().testTag("order_phone_input"),
                )

                OutlinedTextField(
                    value = customerEmail,
                    onValueChange = { customerEmail = it },
                    label = { Text(stringResource(R.string.order_customer_email)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("order_email_input"),
                )

                OutlinedTextField(
                    value = measurements,
                    onValueChange = { measurements = it },
                    label = { Text(stringResource(R.string.order_measurements)) },
                    placeholder = { Text("Bust, waist, hip, sleeve length, or standard size") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("order_measurements_input"),
                )

                OutlinedTextField(
                    value = fabricNotes,
                    onValueChange = { fabricNotes = it },
                    label = { Text(stringResource(R.string.order_fabric_notes)) },
                    placeholder = { Text("Color preference, fabric type, neckline, notes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("order_notes_input"),
                )

                OutlinedTextField(
                    value = preferredDate,
                    onValueChange = { preferredDate = it },
                    label = { Text(stringResource(R.string.order_preferred_date)) },
                    placeholder = { Text("e.g. June 15 or ASAP") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("order_date_input"),
                )

                val displayError = localError ?: errorMessage
                if (!displayError.isNullOrBlank()) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        when {
                            customerName.trim().isEmpty() -> localError = "Please enter your name."
                            customerPhone.trim().isEmpty() -> localError = "Please enter a phone number so the tailor can reach you."
                            else -> onSubmit(
                                design,
                                design?.title ?: customTitle.trim().ifEmpty { "Custom Tailoring Request" },
                                customerName,
                                customerPhone,
                                customerEmail,
                                measurements,
                                fabricNotes,
                                preferredDate,
                            )
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("order_submit_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.order_submit))
                    }
                }
            }
        }
    }
}
