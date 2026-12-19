package com.example.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FireEmberCanvas
import com.example.ui.components.FireGlowCard
import com.example.ui.components.FireLivePulseBadge
import com.example.ui.components.FireMessageEntrance
import com.example.ui.components.FireShimmerSweep
import com.example.ui.components.StaggeredFireEntrance
import com.example.ui.components.formatShort
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamChatHubScreen(
    viewModel: MainViewModel,
    profile: UserProfile? = null,
    onOpenTeamChat: (String) -> Unit,
    onOpenTournament: (String) -> Unit = {},
    onBrowseTournaments: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val myRegsState by viewModel.myRegistrationsState.collectAsStateWithLifecycle()
    val tournamentsState by viewModel.tournamentsState.collectAsStateWithLifecycle()

    val isAdmin = profile?.effectiveAdmin == true
    val allRegs = (myRegsState as? UiState.Success)?.data.orEmpty()
    val joinedRegs = allRegs.filter { it.status == "approved" }
    val pendingOrDeclinedRegs = allRegs.filter { it.status != "approved" }
    val tournaments = (tournamentsState as? UiState.Success)?.data.orEmpty()
    val tournamentsMap = tournaments.associateBy { it.id }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Tournament Chat",
                            style = MaterialTheme.typography.headlineMedium,
                            color = NeonEmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (isAdmin) "Admin broadcast rooms for joined teams"
                            else "Teams join Tour Chat automatically once approved",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isAdmin) {
                when (val tState = tournamentsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonEmber)
                    }
                    is UiState.Error -> ErrorStateBox(tState.message)
                    is UiState.Success -> {
                        if (tState.data.isEmpty()) {
                            Text("Create a tournament first to open its Tour Chat room.", color = TextMuted)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(tState.data, key = { _, t -> t.id }) { index, t ->
                                    StaggeredFireEntrance(index = index) {
                                        FireGlowCard(
                                            isActive = true,
                                            glowColor = NeonEmber,
                                            containerColor = SurfaceDark,
                                            onClick = { onOpenTeamChat(t.id) },
                                            modifier = Modifier.fillMaxWidth().testTag("admin_tour_chat_card_${t.id}")
                                        ) {
                                            Box(Modifier.fillMaxWidth()) {
                                                FireShimmerSweep(modifier = Modifier.matchParentSize())
                                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Row(
                                                        Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        FireLivePulseBadge(label = "ADMIN ROOM", color = NeonEmber)
                                                        Text("OPEN CHAT →", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
                                                    }
                                                    Text(t.title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                                                    Text(
                                                        "${t.mode} • ${t.registeredCount}/${t.slots} slots • Approved teams can read",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                return@Column
            }

            when (val state = myRegsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonEmber)
                }
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    if (allRegs.isEmpty()) {
                        FireGlowCard(
                            isActive = true,
                            glowColor = NeonEmber,
                            containerColor = SurfaceDark,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(Modifier.fillMaxWidth()) {
                                FireEmberCanvas(modifier = Modifier.matchParentSize(), emberCount = 16, intensity = 0.7f)
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(42.dp))
                                    Text(
                                        "No Joined Tour Chats Yet",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = TextPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Apply to a tournament and once Admin checks your payment and approves your team, you will automatically join its Tour Chat.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = onBrowseTournaments,
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonEmber, contentColor = BgObsidian),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Text("Browse Tournaments")
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (joinedRegs.isNotEmpty()) {
                                item {
                                    Text(
                                        "JOINED TOUR CHATS (${joinedRegs.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldLive
                                    )
                                }
                                itemsIndexed(joinedRegs, key = { _, r -> r.id }) { index, reg ->
                                    val tour = tournamentsMap[reg.tournamentId]
                                    StaggeredFireEntrance(index = index) {
                                        FireGlowCard(
                                            isActive = true,
                                            glowColor = NeonEmber,
                                            containerColor = SurfaceDark,
                                            onClick = { onOpenTeamChat(reg.tournamentId) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("team_room_card_${reg.tournamentId}")
                                        ) {
                                            Box(Modifier.fillMaxWidth()) {
                                                FireShimmerSweep(modifier = Modifier.matchParentSize())
                                                Column(
                                                    Modifier.fillMaxWidth().padding(16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(Modifier.weight(1f)) {
                                                            FireLivePulseBadge(label = "JOINED • ${reg.teamName}", color = EmeraldLive)
                                                        }
                                                        Spacer(Modifier.width(8.dp))
                                                        Text("OPEN ROOM →", style = MaterialTheme.typography.labelMedium, color = NeonEmber, maxLines = 1, softWrap = false)
                                                    }
                                                    Text(
                                                        tour?.title ?: reg.tournamentTitle,
                                                        style = MaterialTheme.typography.headlineMedium,
                                                        color = TextPrimary
                                                    )
                                                    Text(
                                                        "Admin-only Room ID, Password & live match alerts for joined teams.",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (pendingOrDeclinedRegs.isNotEmpty()) {
                                item {
                                    Text(
                                        "APPLIED TOURNAMENTS",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GoldAccent
                                    )
                                }
                                items(pendingOrDeclinedRegs, key = { it.id }) { reg ->
                                    val tour = tournamentsMap[reg.tournamentId]
                                    Card(
                                        onClick = { onOpenTournament(reg.tournamentId) },
                                        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                                        border = BorderStroke(
                                            1.dp,
                                            if (reg.status == "rejected") CrimsonAlert.copy(alpha = 0.45f)
                                            else GoldAccent.copy(alpha = 0.45f)
                                        )
                                    ) {
                                        Column(
                                            Modifier.fillMaxWidth().padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    tour?.title ?: reg.tournamentTitle,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                com.example.ui.components.StatusPill(reg.status)
                                            }
                                            Text(
                                                if (reg.status == "rejected") {
                                                    "Team ${reg.teamName} was declined (slot freed). Tap to inspect tournament."
                                                } else {
                                                    "Team ${reg.teamName} applied. You will join Tour Chat automatically when Admin approves your payment."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary
                                            )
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamRoomChatScreen(
    tournamentId: String,
    viewModel: MainViewModel,
    profile: UserProfile?,
    onBack: () -> Unit
) {
    val tournament by viewModel.observeTournament(tournamentId).collectAsStateWithLifecycle(initialValue = null)
    val membership by viewModel.observeMyChatMembership(tournamentId).collectAsStateWithLifecycle(initialValue = null)
    val canAccess = membership != null || profile?.effectiveAdmin == true

    val messages by if (canAccess) {
        viewModel.observeTournamentChatMessages(tournamentId).collectAsStateWithLifecycle(initialValue = emptyList())
    } else {
        remember { mutableStateOf(emptyList()) }
    }

    val pinnedMessages = remember(messages) { messages.filter { it.pinned } }
    val listState = rememberLazyListState()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
    LaunchedEffect(copiedNotice) {
        if (copiedNotice != null) {
            kotlinx.coroutines.delay(2000)
            copiedNotice = null
        }
    }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            tournament?.title ?: "Squad Room Chat",
                            style = MaterialTheme.typography.titleLarge,
                            color = NeonEmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            membership?.let { "Joined Team: ${it.teamName}" } ?: "Exclusive Joined-Teams Room",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyberCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        }
    ) { padding ->
        if (!canAccess) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                FireGlowCard(isActive = true, glowColor = CrimsonAlert, containerColor = SurfaceDark) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(48.dp))
                        Text(
                            "Joined Teams Only",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "Your team has not joined this tournament yet. Once an Admin approves your registration, this private room chat unlocks automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            FireEmberCanvas(
                modifier = Modifier.fillMaxSize(),
                emberCount = 22,
                intensity = 0.65f
            )

            Column(modifier = Modifier.fillMaxSize()) {
                // Fire atmospheric status header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(SurfaceDark.copy(alpha = 0.96f), SurfaceElevated.copy(alpha = 0.92f))
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FireLivePulseBadge(label = "ADMIN BROADCAST ONLY", color = NeonEmber)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Groups, contentDescription = null, tint = EmeraldLive, modifier = Modifier.size(16.dp))
                            Text(
                                membership?.teamName ?: "ADMIN",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldLive
                            )
                        }
                    }
                }

                // Sticky Pinned Alert Banner
                if (pinnedMessages.isNotEmpty()) {
                    val latestPin = pinnedMessages.last()
                    FireGlowCard(
                        isActive = true,
                        glowColor = GoldAccent,
                        containerColor = SurfaceElevated,
                        cornerRadius = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = NeonEmber, modifier = Modifier.size(18.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    latestPin.title.ifBlank { "PINNED ROOM INTEL" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonEmber
                                )
                                Text(latestPin.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                        }
                    }
                }

                // Messages Feed
                if (messages.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(48.dp))
                            Text("Squad Room Ready", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, textAlign = TextAlign.Center)
                            Text(
                                "You're in! Watch this private room for Admin Room ID, Password, and match calls.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    copiedNotice?.let { notice ->
                        Surface(
                            color = EmeraldLive.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, EmeraldLive.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Text(
                                notice,
                                color = EmeraldLive,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            FireMessageEntrance(messageKey = msg.id) {
                                FireGlowCard(
                                    isActive = msg.pinned,
                                    glowColor = NeonEmber,
                                    containerColor = SurfaceDark.copy(alpha = 0.94f),
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(Modifier.fillMaxWidth()) {
                                        if (msg.pinned) {
                                            FireShimmerSweep(modifier = Modifier.matchParentSize())
                                        }
                                        Column(
                                            Modifier.fillMaxWidth().padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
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
                                                    Icon(
                                                        Icons.Default.Shield,
                                                        contentDescription = "Admin",
                                                        tint = NeonEmber,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Text(
                                                        msg.senderName.uppercase(),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = NeonEmber,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (msg.pinned) {
                                                        Icon(
                                                            Icons.Default.PushPin,
                                                            contentDescription = "Pinned",
                                                            tint = GoldAccent,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            val content = if (msg.title.isNotBlank()) "${msg.title}\n${msg.text}" else msg.text
                                                            clipboard.setText(AnnotatedString(content))
                                                            copiedNotice = "Copied message to clipboard!"
                                                        },
                                                        modifier = Modifier.testTag("copy_room_msg_${msg.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Default.ContentCopy,
                                                            contentDescription = "Copy message",
                                                            tint = CyberCyan,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (msg.title.isNotBlank()) {
                                                Text(
                                                    msg.title,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = GoldAccent
                                                )
                                            }
                                            Text(msg.text, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                            Text(msg.createdAt.formatShort(), style = MaterialTheme.typography.labelMedium, color = TextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Read-Only Footer Notice (Players cannot send messages)
                Surface(
                    color = SurfaceDark.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, BorderSlate),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Only Admins can send messages here. All joined teams can view updates.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}
