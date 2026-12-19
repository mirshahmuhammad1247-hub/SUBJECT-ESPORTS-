package com.example.ui.screens.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SponsorBanner
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FireGlowCard
import com.example.ui.components.ImageUtils
import com.example.ui.components.StatusPill
import com.example.ui.components.aspectRatioClamped
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSponsorsScreen(
    adminViewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val sponsorsState by adminViewModel.sponsors.collectAsStateWithLifecycle()

    var editing by remember { mutableStateOf<SponsorBanner?>(null) }
    var pickedImageBase64 by remember { mutableStateOf("") }
    var compressing by remember { mutableStateOf(false) }
    var dialogErrMsg by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val handleBannerSelected: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            scope.launch {
                compressing = true
                dialogErrMsg = null
                ImageUtils.uriToCompressedBase64(context, uri, maxDimension = 900, quality = 68)
                    .onSuccess { pickedImageBase64 = it }
                    .onFailure { dialogErrMsg = it.localizedMessage ?: "Failed to read selected image." }
                compressing = false
            }
        }
    }

    // Hoisted unconditionally outside dialog so Activity result callbacks never get lost
    val safFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handleBannerSelected
    )
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handleBannerSelected
    )

    fun openGalleryPicker() {
        dialogErrMsg = null
        val available = runCatching {
            ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)
        }.getOrDefault(false)
        if (available) {
            runCatching {
                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }.onFailure {
                runCatching { safFallbackLauncher.launch(arrayOf("image/*")) }
                    .onFailure { dialogErrMsg = "Unable to open gallery." }
            }
        } else {
            runCatching { safFallbackLauncher.launch(arrayOf("image/*")) }
                .onFailure { dialogErrMsg = "Unable to open file picker." }
        }
    }

    fun openFilesPicker() {
        dialogErrMsg = null
        runCatching { safFallbackLauncher.launch(arrayOf("image/*")) }
            .onFailure { dialogErrMsg = "Unable to open files." }
    }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Sponsor Billboard",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    pickedImageBase64 = ""
                    dialogErrMsg = null
                    editing = SponsorBanner()
                },
                containerColor = NeonEmber,
                contentColor = BgObsidian,
                modifier = Modifier.testTag("add_sponsor_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Sponsor", tint = BgObsidian)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text(
                "Add sponsors to run live in the Home Screen Billboard Carousel.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            feedback?.let {
                Text(it, color = EmeraldLive, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }

            when (val state = sponsorsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonEmber)
                }
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Text("No sponsors yet. Tap + to add your first sponsor slide.", color = TextMuted)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.data, key = { it.id }) { s ->
                                val bmp = remember(s.imageBase64) { ImageUtils.base64ToImageBitmap(s.imageBase64) }
                                FireGlowCard(isActive = s.active, glowColor = NeonEmber, containerColor = SurfaceDark) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (bmp != null) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(bmp.aspectRatioClamped(minRatio = 0.8f, maxRatio = 2.8f))
                                                    .heightIn(min = 100.dp, max = 220.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(BgObsidian)
                                            ) {
                                                Image(
                                                    bitmap = bmp,
                                                    contentDescription = s.brandName,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    s.brandName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (s.tagline.isNotBlank()) {
                                                    Text(
                                                        s.tagline,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = TextSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            StatusPill(if (s.active) "live" else "paused")
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    pickedImageBase64 = s.imageBase64
                                                    dialogErrMsg = null
                                                    editing = s
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Edit", maxLines = 1, softWrap = false)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch {
                                                        adminViewModel.adminRepo.deleteSponsor(s.id)
                                                            .onSuccess { feedback = "Removed ${s.brandName}." }
                                                            .onFailure { feedback = it.localizedMessage }
                                                    }
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Delete", maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        editing?.let { initial ->
            var brandName by remember(initial.id) { mutableStateOf(initial.brandName) }
            var tagline by remember(initial.id) { mutableStateOf(initial.tagline) }
            var badgeText by remember(initial.id) { mutableStateOf(initial.badgeText.ifBlank { "OFFICIAL SPONSOR" }) }
            var linkUrl by remember(initial.id) { mutableStateOf(initial.linkUrl) }
            var orderStr by remember(initial.id) { mutableStateOf(initial.orderIndex.toString()) }
            var active by remember(initial.id) { mutableStateOf(initial.active) }
            var saving by remember { mutableStateOf(false) }

            val previewBmp = remember(pickedImageBase64) { ImageUtils.base64ToImageBitmap(pickedImageBase64) }

            AlertDialog(
                onDismissRequest = { if (!saving && !compressing) editing = null },
                title = {
                    Text(
                        if (initial.id.isBlank()) "Add Sponsor Slide" else "Edit Sponsor",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldAccent
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(brandName, { brandName = it }, label = { Text("Sponsor Brand Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(tagline, { tagline = it }, label = { Text("Tagline / Offer") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(badgeText, { badgeText = it }, label = { Text("Badge (e.g. PARTNER)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(linkUrl, { linkUrl = it }, label = { Text("Website / Link (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            orderStr,
                            { orderStr = it.filter { c -> c.isDigit() } },
                            label = { Text("Slide Order (0, 1, 2...)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = { openGalleryPicker() },
                            enabled = !compressing && !saving,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = NeonEmber)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    compressing -> "Processing Image..."
                                    pickedImageBase64.isNotBlank() -> "Change Banner (Photos)"
                                    else -> "Pick Banner (Photos / Gallery)"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { openFilesPicker() },
                            enabled = !compressing && !saving,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CyberCyan)
                            Spacer(Modifier.width(6.dp))
                            Text("Browse Files / Screenshots", maxLines = 1, overflow = TextOverflow.Ellipsis, color = CyberCyan)
                        }
                        if (previewBmp != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(previewBmp.aspectRatioClamped(minRatio = 0.7f, maxRatio = 2.8f))
                                    .heightIn(min = 96.dp, max = 200.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(BgObsidian)
                                    .border(1.dp, NeonEmber, RoundedCornerShape(8.dp))
                            ) {
                                Image(
                                    bitmap = previewBmp,
                                    contentDescription = "Banner preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            TextButton(onClick = { pickedImageBase64 = "" }) {
                                Text("Remove Banner Image", color = CrimsonAlert)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = active, onCheckedChange = { active = it })
                            Text("Show in Home Carousel", color = TextPrimary)
                        }
                        dialogErrMsg?.let { ErrorStateBox(it) }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !saving && !compressing && brandName.isNotBlank(),
                        onClick = {
                            scope.launch {
                                saving = true
                                dialogErrMsg = null
                                adminViewModel.adminRepo.saveSponsor(
                                    initial.copy(
                                        brandName = brandName,
                                        tagline = tagline,
                                        badgeText = badgeText,
                                        linkUrl = linkUrl,
                                        imageBase64 = pickedImageBase64,
                                        orderIndex = orderStr.toIntOrNull() ?: 0,
                                        active = active
                                    )
                                ).onSuccess {
                                    feedback = "Sponsor saved!"
                                    editing = null
                                }.onFailure {
                                    dialogErrMsg = it.localizedMessage
                                }
                                saving = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonEmber, contentColor = BgObsidian)
                    ) { Text(if (saving) "Saving..." else "Save") }
                },
                dismissButton = {
                    TextButton(enabled = !saving, onClick = { editing = null }) { Text("Cancel") }
                }
            )
        }
    }
}
