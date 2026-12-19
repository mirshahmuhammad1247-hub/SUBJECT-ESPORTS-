package com.example.ui.screens.player

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PaymentConfig
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FireGlowCard
import com.example.ui.components.FireLivePulseBadge
import com.example.ui.components.FireShimmerSweep
import com.example.ui.components.ImageUtils
import com.example.ui.components.StaggeredFireEntrance
import com.example.ui.components.StatusPill
import com.example.ui.components.TournamentCard
import com.example.ui.components.aspectRatioClamped
import com.example.ui.components.formatShort
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentsListScreen(
    viewModel: MainViewModel,
    onOpenTournament: (String) -> Unit
) {
    val tournamentsState by viewModel.tournamentsState.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    val filters = listOf("all", "upcoming", "live", "completed", "cancelled")

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Tournaments",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tournaments or mode...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = TextMuted)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tournaments_search_input")
            )
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("filter_chip_$f")
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            when (val state = tournamentsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonEmber)
                }
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    val q = searchQuery.trim().lowercase()
                    val shown = state.data.filter { t ->
                        val matchesStatus = filter == "all" || t.status == filter
                        val matchesQuery = q.isEmpty() ||
                            t.title.lowercase().contains(q) ||
                            t.mode.lowercase().contains(q)
                        matchesStatus && matchesQuery
                    }
                    if (shown.isEmpty()) {
                        Text(
                            if (q.isNotEmpty()) "No tournaments match \"$searchQuery\"."
                            else "No tournaments match '$filter'.",
                            color = TextMuted
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(shown, key = { _, t -> t.id }) { index, t ->
                                StaggeredFireEntrance(index = index) {
                                    TournamentCard(tournament = t, onClick = { onOpenTournament(t.id) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentDetailScreen(
    tournamentId: String,
    viewModel: MainViewModel,
    profile: UserProfile?,
    onOpenTeamChat: (String) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val tournament by viewModel.observeTournament(tournamentId).collectAsStateWithLifecycle(initialValue = null)
    val participants by viewModel.observeApprovedParticipants(tournamentId).collectAsStateWithLifecycle(initialValue = emptyList())
    val membership by viewModel.observeMyChatMembership(tournamentId).collectAsStateWithLifecycle(initialValue = null)
    val myRegsState by viewModel.myRegistrationsState.collectAsStateWithLifecycle()
    val paymentState by viewModel.paymentConfigState.collectAsStateWithLifecycle()

    val paymentConfig = (paymentState as? UiState.Success)?.data ?: PaymentConfig()
    val myReg = (myRegsState as? UiState.Success)?.data?.firstOrNull { it.tournamentId == tournamentId }
    val roomUnlocked = membership != null || myReg?.status == "approved" || profile?.effectiveAdmin == true

    // Hoist dialog and screenshot state + launchers unconditionally so Activity picker transitions never drop results.
    var showRegDialog by rememberSaveable(tournamentId) { mutableStateOf(false) }
    var teamName by rememberSaveable(tournamentId) { mutableStateOf("") }
    var phoneNumber by rememberSaveable(tournamentId) { mutableStateOf("") }
    var paymentMethod by rememberSaveable(tournamentId) { mutableStateOf("jazzcash") }
    var proofBase64 by rememberSaveable(tournamentId) { mutableStateOf("") }
    var compressing by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile?.teamName) {
        if (teamName.isBlank() && !profile?.teamName.isNullOrBlank()) {
            teamName = profile?.teamName.orEmpty()
        }
    }

    val handleSelectedImage: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            scope.launch {
                compressing = true
                dialogError = null
                ImageUtils.uriToCompressedBase64(context, uri)
                    .onSuccess { encoded -> proofBase64 = encoded }
                    .onFailure { err ->
                        dialogError = err.localizedMessage ?: "Failed to load screenshot."
                    }
                compressing = false
            }
        }
    }

    val safFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = handleSelectedImage
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = handleSelectedImage
    )

    fun launchGalleryPicker() {
        dialogError = null
        val photoPickerAvailable = runCatching {
            ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)
        }.getOrDefault(false)
        if (photoPickerAvailable) {
            runCatching {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }.onFailure {
                runCatching { safFallbackLauncher.launch(arrayOf("image/*")) }
                    .onFailure { dialogError = "No photo or file picker found on this device." }
            }
        } else {
            runCatching { safFallbackLauncher.launch(arrayOf("image/*")) }
                .onFailure { dialogError = "Unable to open file picker." }
        }
    }

    fun launchFilesPicker() {
        dialogError = null
        runCatching {
            safFallbackLauncher.launch(arrayOf("image/*"))
        }.onFailure {
            dialogError = "Unable to open files on this device."
        }
    }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        tournament?.title ?: "Tournament",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    tournament?.let { t ->
                        IconButton(
                            onClick = {
                                val slotsLeft = (t.slots - t.registeredCount).coerceAtLeast(0)
                                val shareText = buildString {
                                    appendLine("🔥 ${t.title} — Subject Esports")
                                    appendLine("Mode: ${t.mode}")
                                    appendLine("Start: ${t.startAt.formatShort()}")
                                    appendLine("Slots: ${t.registeredCount}/${t.slots} ($slotsLeft open)")
                                    if (t.prizeInfo.isNotBlank()) appendLine("Prize: ${t.prizeInfo}")
                                    append("Join now in the Subject Esports app!")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Tournament"))
                                }
                            },
                            modifier = Modifier.testTag("share_tournament_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share Tournament", tint = NeonEmber)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        }
    ) { padding ->
        val t = tournament
        if (t == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NeonEmber)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(t.status)
                            StatusPill(t.mode)
                        }
                        Text(
                            t.description.ifBlank { "Community Free Fire tournament." },
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                        HorizontalDivider(color = BorderSlate)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("START TIME", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                                Text(t.startAt.formatShort(), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                            val slotsLeft = (t.slots - t.registeredCount).coerceAtLeast(0)
                            val isFullNow = t.slots > 0 && t.registeredCount >= t.slots
                            Column(horizontalAlignment = Alignment.End) {
                                Text("SLOTS", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                                Text(
                                    if (isFullNow) "${t.registeredCount} / ${t.slots} Teams (FULL)"
                                    else "${t.registeredCount} / ${t.slots} ($slotsLeft open)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isFullNow) CrimsonAlert else CyberCyan
                                )
                            }
                        }
                        val detailFill = if (t.slots > 0) (t.registeredCount.toFloat() / t.slots.toFloat()).coerceIn(0f, 1f) else 0f
                        val detailFillColor = when {
                            t.slots > 0 && t.registeredCount >= t.slots -> CrimsonAlert
                            detailFill >= 0.75f -> GoldAccent
                            else -> EmeraldLive
                        }
                        LinearProgressIndicator(
                            progress = { detailFill },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = detailFillColor,
                            trackColor = SurfaceElevated
                        )
                        Column {
                            Text("PRIZE POOL", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                            Text(t.prizeInfo, style = MaterialTheme.typography.titleMedium, color = GoldAccent)
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ENTRY & MATCH RULES", style = MaterialTheme.typography.labelMedium, color = NeonEmber)
                        Text(t.entryRules, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        HorizontalDivider(color = BorderSlate)
                        Text(t.rules, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    }
                }
            }

            item {
                PaymentAccountsCard(
                    config = paymentConfig,
                    onCopy = { label, num ->
                        clipboard.setText(AnnotatedString(num))
                        feedbackMsg = "$label number copied: $num"
                    }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (myReg != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                            border = BorderStroke(
                                1.dp,
                                when (myReg.status) {
                                    "approved" -> EmeraldLive
                                    "rejected" -> CrimsonAlert
                                    else -> GoldAccent
                                }
                            )
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Team: ${myReg.teamName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(myReg.status)
                                }
                                Text(
                                    text = when (myReg.status) {
                                        "approved" -> "Payment verified! Your team has officially joined this tournament."
                                        "rejected" -> "Previous screenshot was rejected. Please re-submit a valid payment screenshot below."
                                        else -> "Payment screenshot submitted (${myReg.paymentMethod.uppercase()}). Waiting for Admin approval to join."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    val isTourOpen = t.status == "upcoming" || t.status == "live"
                    val isFull = t.slots > 0 && t.registeredCount >= t.slots
                    val needsRegistration = myReg == null || myReg.status == "rejected"
                    val canSubmit = needsRegistration && isTourOpen && !isFull && profile?.banned != true

                    if (needsRegistration && isTourOpen && isFull) {
                        Surface(
                            color = CrimsonAlert.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("tournament_full_banner")
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "TOURNAMENT FULL (${t.registeredCount}/${t.slots} SLOTS RESERVED)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrimsonAlert
                                )
                                Text(
                                    "Please do NOT send payment right now. All slots are filled. If Admin declines any team's payment, 1 slot will open automatically.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    if (canSubmit) {
                        Button(
                            onClick = {
                                if (teamName.isBlank()) teamName = profile?.teamName.orEmpty()
                                dialogError = null
                                showRegDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("register_team_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonEmber,
                                contentColor = BgObsidian
                            )
                        ) {
                            Text(
                                if (myReg?.status == "rejected") "Re-Submit Payment & Screenshot"
                                else "Register Team & Upload Screenshot",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    feedbackMsg?.let {
                        Text(it, color = GoldAccent, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Exclusive Joined-Team Room Chat Access Card
            item {
                if (roomUnlocked) {
                    FireGlowCard(
                        isActive = true,
                        glowColor = NeonEmber,
                        containerColor = SurfaceElevated,
                        onClick = { onOpenTeamChat(tournamentId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tournament_open_team_chat_button")
                    ) {
                        Box(Modifier.fillMaxWidth()) {
                            FireShimmerSweep(modifier = Modifier.matchParentSize())
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Groups, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(18.dp))
                                        Text(
                                            "JOINED TEAM ROOM CHAT",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = NeonEmber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    FireLivePulseBadge(label = "UNLOCKED", color = EmeraldLive)
                                }
                                Text(
                                    "Tap to view private Admin Room ID, Password & squad alerts →",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                } else {
                    Surface(
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                            Text(
                                "Private Squad Room Chat unlocks automatically once Admin verifies payment and approves your team.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item {
                Text("JOINED TEAMS (${participants.size})", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
            }

            if (participants.isEmpty()) {
                item { Text("No approved teams yet.", color = TextMuted, style = MaterialTheme.typography.bodyMedium) }
            } else {
                items(participants, key = { it.id }) { p ->
                    Card(colors = CardDefaults.cardColors(containerColor = SurfaceElevated)) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                p.teamName,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusPill("approved")
                        }
                    }
                }
            }
        }

        if (showRegDialog) {
            val proofBitmap = remember(proofBase64) { ImageUtils.base64ToImageBitmap(proofBase64) }

            AlertDialog(
                onDismissRequest = { if (!submitting && !compressing) showRegDialog = false },
                title = {
                    Text(
                        "Join ${t.title}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonEmber,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (paymentConfig.jazzCashNumber.isNotBlank() || paymentConfig.easypaisaNumber.isNotBlank()) {
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BorderSlate)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("SEND FEE TO:", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
                                    if (paymentConfig.jazzCashNumber.isNotBlank()) {
                                        Text(
                                            "JazzCash: ${paymentConfig.jazzCashNumber} ${if (paymentConfig.jazzCashName.isNotBlank()) "(${paymentConfig.jazzCashName})" else ""}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                    if (paymentConfig.easypaisaNumber.isNotBlank()) {
                                        Text(
                                            "Easypaisa: ${paymentConfig.easypaisaNumber} ${if (paymentConfig.easypaisaName.isNotBlank()) "(${paymentConfig.easypaisaName})" else ""}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = teamName,
                            onValueChange = { teamName = it },
                            label = { Text("Team Name*") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("reg_team_name_input")
                        )

                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("Phone / WhatsApp Number*") },
                            placeholder = { Text("03XX-XXXXXXX") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("reg_phone_input")
                        )

                        Text("Payment Method*", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = paymentMethod == "jazzcash",
                                onClick = { paymentMethod = "jazzcash" },
                                label = { Text("JazzCash", maxLines = 1, softWrap = false) }
                            )
                            FilterChip(
                                selected = paymentMethod == "easypaisa",
                                onClick = { paymentMethod = "easypaisa" },
                                label = { Text("Easypaisa", maxLines = 1, softWrap = false) }
                            )
                        }

                        Text("Payment Screenshot*", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        OutlinedButton(
                            onClick = { launchGalleryPicker() },
                            enabled = !compressing && !submitting,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pick_payment_screenshot_button")
                        ) {
                            Icon(
                                if (proofBase64.isNotBlank()) Icons.Default.CheckCircle else Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = if (proofBase64.isNotBlank()) EmeraldLive else NeonEmber
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    compressing -> "Compressing..."
                                    proofBase64.isNotBlank() -> "Change Screenshot (Photos)"
                                    else -> "Select from Photos / Gallery"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { launchFilesPicker() },
                            enabled = !compressing && !submitting,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).testTag("pick_payment_file_button")
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CyberCyan)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Browse Files / Screenshots Folder",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = CyberCyan
                            )
                        }

                        val remaining = (t.slots - t.registeredCount).coerceAtLeast(0)
                        Text(
                            "Open slots: $remaining / ${t.slots} (submitting holds 1 slot while Admin checks payment).",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyberCyan
                        )

                        if (proofBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(proofBitmap.aspectRatioClamped(minRatio = 0.45f, maxRatio = 2.2f))
                                    .heightIn(max = 260.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BgObsidian)
                                    .border(1.dp, EmeraldLive, RoundedCornerShape(10.dp))
                            ) {
                                Image(
                                    bitmap = proofBitmap,
                                    contentDescription = "Selected payment screenshot preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        dialogError?.let {
                            ErrorStateBox(it)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !submitting && !compressing &&
                            teamName.trim().isNotBlank() &&
                            phoneNumber.trim().length >= 7 &&
                            proofBase64.isNotBlank(),
                        onClick = {
                            scope.launch {
                                submitting = true
                                dialogError = null
                                viewModel.registerTeam(
                                    tournament = t,
                                    teamName = teamName,
                                    phoneNumber = phoneNumber,
                                    paymentMethod = paymentMethod,
                                    paymentProofBase64 = proofBase64
                                ).onSuccess {
                                    feedbackMsg = "Submitted! Admin will inspect your payment screenshot to approve your team."
                                    proofBase64 = ""
                                    showRegDialog = false
                                }.onFailure {
                                    dialogError = it.localizedMessage ?: "Failed to register."
                                }
                                submitting = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonEmber, contentColor = BgObsidian),
                        modifier = Modifier.testTag("submit_registration_button")
                    ) {
                        Text(if (submitting) "Submitting..." else "Submit")
                    }
                },
                dismissButton = {
                    TextButton(enabled = !submitting, onClick = { showRegDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun PaymentAccountsCard(
    config: PaymentConfig,
    onCopy: (String, String) -> Unit
) {
    Surface(
        color = SurfaceDark,
        border = BorderStroke(1.dp, NeonEmber.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(18.dp))
                Text("PAYMENT ACCOUNTS (JAZZCASH / EASYPAISA)", style = MaterialTheme.typography.labelMedium, color = NeonEmber)
            }
            if (config.entryFeeNote.isNotBlank()) {
                Text(config.entryFeeNote, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = GoldAccent)
            }
            if (config.jazzCashNumber.isBlank() && config.easypaisaNumber.isBlank()) {
                Text(
                    "Admin has not set JazzCash / Easypaisa numbers yet. Check Main GC or ask Subject AI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            } else {
                if (config.jazzCashNumber.isNotBlank()) {
                    PaymentRow(
                        label = "JazzCash",
                        number = config.jazzCashNumber,
                        holder = config.jazzCashName,
                        onCopy = { onCopy("JazzCash", config.jazzCashNumber) }
                    )
                }
                if (config.easypaisaNumber.isNotBlank()) {
                    PaymentRow(
                        label = "Easypaisa",
                        number = config.easypaisaNumber,
                        holder = config.easypaisaName,
                        onCopy = { onCopy("Easypaisa", config.easypaisaNumber) }
                    )
                }
            }
            if (config.instructions.isNotBlank()) {
                Text(config.instructions, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun PaymentRow(
    label: String,
    number: String,
    holder: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceElevated, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = CyberCyan)
            Text(number, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            if (holder.isNotBlank()) {
                Text("Account: $holder", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
        IconButton(onClick = onCopy) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy $label number", tint = NeonEmber)
        }
    }
}
