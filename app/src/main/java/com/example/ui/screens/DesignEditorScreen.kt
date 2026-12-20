package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DefaultDesignCategories
import com.example.data.model.DesignItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignEditorScreen(
    existingDesign: DesignItem?,
    isBusy: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSave: (
        editingId: String?,
        title: String,
        description: String,
        category: String,
        price: Double,
        turnaroundDays: Int,
        turnaroundLabel: String,
        keepExistingPhotos: List<String>,
        newPhotoUris: List<Uri>,
    ) -> Unit,
) {
    var title by remember(existingDesign?.id) { mutableStateOf(existingDesign?.title ?: "") }
    var description by remember(existingDesign?.id) { mutableStateOf(existingDesign?.description ?: "") }
    var category by remember(existingDesign?.id) { mutableStateOf(existingDesign?.category ?: DefaultDesignCategories.first()) }
    var priceText by remember(existingDesign?.id) {
        mutableStateOf(
            existingDesign?.price?.let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            } ?: "",
        )
    }
    var turnaroundDaysText by remember(existingDesign?.id) {
        mutableStateOf((existingDesign?.turnaroundDays ?: 7).toString())
    }
    var turnaroundLabel by remember(existingDesign?.id) {
        mutableStateOf(existingDesign?.turnaroundLabel ?: "")
    }

    val existingPhotos = remember(existingDesign?.id) {
        mutableStateListOf<String>().apply {
            if (existingDesign != null) addAll(existingDesign.photoUrls)
        }
    }
    val newPhotoUris = remember(existingDesign?.id) { mutableStateListOf<Uri>() }
    var localError by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6),
    ) { uris ->
        val remaining = (6 - existingPhotos.size - newPhotoUris.size).coerceAtLeast(0)
        newPhotoUris.addAll(uris.take(remaining))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            if (existingDesign == null) R.string.studio_add_design else R.string.studio_edit_design,
                        ),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Photos Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Photos (${existingPhotos.size + newPhotoUris.size}/6)",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (existingPhotos.size + newPhotoUris.size < 6) {
                        Surface(
                            modifier = Modifier
                                .size(96.dp)
                                .testTag("editor_add_photo_button")
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = stringResource(R.string.studio_add_photo),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Add Photo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    existingPhotos.forEach { url ->
                        PhotoPreviewTile(
                            model = url,
                            onRemove = { existingPhotos.remove(url) },
                        )
                    }

                    newPhotoUris.forEach { uri ->
                        PhotoPreviewTile(
                            model = uri,
                            onRemove = { newPhotoUris.remove(uri) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; localError = null },
                label = { Text(stringResource(R.string.studio_field_title)) },
                placeholder = { Text("e.g. Emerald Silk Evening Gown") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.studio_field_category), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DefaultDesignCategories.forEach { cat ->
                        FilterChip(
                            selected = category.equals(cat, ignoreCase = true),
                            onClick = { category = cat },
                            label = { Text(cat) },
                        )
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Custom category name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("editor_category_input"),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { c -> c.isDigit() || c == '.' }; localError = null },
                    label = { Text(stringResource(R.string.studio_field_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("editor_price_input"),
                )
                OutlinedTextField(
                    value = turnaroundDaysText,
                    onValueChange = { turnaroundDaysText = it.filter { c -> c.isDigit() } },
                    label = { Text(stringResource(R.string.studio_field_turnaround)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("editor_turnaround_days_input"),
                )
            }

            OutlinedTextField(
                value = turnaroundLabel,
                onValueChange = { turnaroundLabel = it },
                label = { Text(stringResource(R.string.studio_field_turnaround_label)) },
                placeholder = { Text("e.g. 5–7 business days") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("editor_turnaround_label_input"),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.studio_field_description)) },
                placeholder = { Text("Describe fabrics, tailoring options, fitting sessions, and inclusions…") },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth().testTag("editor_description_input"),
            )

            val displayError = localError ?: errorMessage
            if (!displayError.isNullOrBlank()) {
                Text(
                    text = displayError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = {
                    val price = priceText.toDoubleOrNull()
                    val days = turnaroundDaysText.toIntOrNull()?.coerceAtLeast(1) ?: 7
                    when {
                        title.trim().isEmpty() -> localError = "Please enter a design title."
                        price == null || price < 0.0 -> localError = "Please enter a valid price."
                        else -> onSave(
                            existingDesign?.id,
                            title,
                            description,
                            category,
                            price,
                            days,
                            turnaroundLabel.ifBlank { "$days days" },
                            existingPhotos.toList(),
                            newPhotoUris.toList(),
                        )
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("editor_save_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (existingDesign == null) "Publish Design" else "Save Changes")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PhotoPreviewTile(
    model: Any,
    onRemove: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        AsyncImage(
            model = model,
            contentDescription = "Selected design photo",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .minimumInteractiveComponentSize()
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.TopEnd,
        ) {
            Box(
                modifier = Modifier
                    .padding(4.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove photo",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
