package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.StaggeredFireEntrance
import com.example.ui.components.StatusPill
import com.example.ui.components.formatShort
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminTeamChatsListScreen(
    mainViewModel: MainViewModel,
    onOpenRoom: (String) -> Unit,
    onBack: () -> Unit
) {
    val tournamentsState by mainViewModel.tournamentsState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Joined Team Room Chats",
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
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text(
                "Select a tournament to message only its joined & approved teams.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(12.dp))
            when (val state = tournamentsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonEmber)
                }
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Text("Create a tournament first to manage its team chat room.", color = TextMuted)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(state.data, key = { _, t -> t.id }) { index, t ->
                                StaggeredFireEntrance(index = index) {
                                    FireGlowCard(
                                        isActive = t.status == "live",
                                        glowColor = NeonEmber,
                                        onClick = { onOpenRoom(t.id) },
                                        modifier = Modifier.fillMaxWidth().testTag("admin_room_${t.id}")
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(t.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                                Text(
                                                    "${t.mode} • ${t.registeredCount}/${t.slots} teams joined",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = TextSecondary
                                                )
                                            }
                                            StatusPill(t.status)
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
fun AdminTeamChatRoomScreen(
    tournamentId: String,
    mainViewModel: MainViewModel,
    adminViewModel: AdminViewModel,
    profile: UserProfile?,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val tournament by mainViewModel.observeTournament(tournamentId).collectAsStateWithLifecycle(initialValue = null)
    val members by adminViewModel.observeChatMembers(tournamentId).collectAsStateWithLifecycle(initialValue = emptyList())
    val messages by adminViewModel.observeTournamentChatMessages(tournamentId).collectAsStateWithLifecycle(initialValue = emptyList())

    var msgTitle by remember { mutableStateOf("") }
    var msgBody by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(tournamentId) {
        adminViewModel.tournamentRepo.syncApprovedChatMembers(tournamentId)
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val quickTags = listOf("ROOM ID & PASS", "MATCH STARTING", "LOBBY RULES", "FINAL CALL")

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            tournament?.title ?: "Team Room Admin",
                            style = MaterialTheme.typography.titleLarge,
                            color = NeonEmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${members.size} joined teams in this private chat",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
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
        Box(Modifier.fillMaxSize().padding(padding)) {
            FireEmberCanvas(modifier = Modifier.fillMaxSize(), emberCount = 16, intensity = 0.45f)

            Column(Modifier.fillMaxSize()) {
                // Joined Teams Strip
                Surface(color = SurfaceDark.copy(alpha = 0.95f), border = BorderStroke(1.dp, BorderSlate)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Groups, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(16.dp))
                                Text("JOINED SQUADS (${members.size})", style = MaterialTheme.typography.labelMedium, color = NeonEmber)
                            }
                            FireLivePulseBadge(label = "ADMIN SENDER", color = GoldAccent)
                        }
                        if (members.isEmpty()) {
                            Text(
                                "No approved teams yet. Approve a registration in Registrations Queue to add them automatically.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(members, key = { it.userId }) { m ->
                                    Surface(
                                        color = SurfaceElevated,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, NeonEmber.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            m.teamName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Messages Feed
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { m ->
                        FireMessageEntrance(messageKey = m.id) {
                            FireGlowCard(
                                isActive = m.pinned,
                                glowColor = NeonEmber,
                                containerColor = SurfaceDark.copy(alpha = 0.94f),
                                cornerRadius = 14.dp
                            ) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            m.title.ifBlank { m.senderName.uppercase() },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = GoldAccent,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row {
                                            IconButton(onClick = {
                                                scope.launch { adminViewModel.tournamentRepo.toggleTournamentChatPin(tournamentId, m.id, !m.pinned) }
                                            }) {
                                                Icon(
                                                    Icons.Default.PushPin,
                                                    contentDescription = "Pin message",
                                                    tint = if (m.pinned) NeonEmber else TextMuted
                                                )
                                            }
                                            IconButton(onClick = {
                                                scope.launch { adminViewModel.tournamentRepo.deleteTournamentChatMessage(tournamentId, m.id) }
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete message", tint = CrimsonAlert)
                                            }
                                        }
                                    }
                                    Text(m.text, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                    Text(m.createdAt.formatShort(), style = MaterialTheme.typography.labelMedium, color = TextMuted)
                                }
                            }
                        }
                    }
                }

                // Admin Broadcast Composer
                Surface(
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, NeonEmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        feedback?.let { Text(it, color = EmeraldLive, style = MaterialTheme.typography.bodyMedium) }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(quickTags) { tag ->
                                FilterChip(
                                    selected = msgTitle == tag,
                                    onClick = {
                                        if (msgTitle == tag) {
                                            msgTitle = ""
                                        } else {
                                            msgTitle = tag
                                            if (tag == "ROOM ID & PASS" && msgBody.isBlank()) {
                                                msgBody = "Room ID: \nPassword: \nMap: Bermuda\nMatch starts in 15 mins!"
                                            }
                                        }
                                    },
                                    label = { Text(tag) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = msgTitle,
                            onValueChange = { msgTitle = it },
                            label = { Text("Tag / Title (Optional, e.g. ROOM ID & PASS)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = msgBody,
                                onValueChange = { msgBody = it },
                                placeholder = { Text("Send message to joined teams...") },
                                modifier = Modifier.weight(1f).testTag("admin_team_chat_input")
                            )
                            IconButton(
                                enabled = !sending && msgBody.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        sending = true
                                        feedback = null
                                        val sender = profile?.ign?.ifBlank { profile.displayName } ?: "Admin"
                                        adminViewModel.tournamentRepo.sendTournamentChatMessage(
                                            tournamentId = tournamentId,
                                            tournamentTitle = tournament?.title ?: "Squad Room",
                                            senderName = sender,
                                            title = msgTitle,
                                            text = msgBody,
                                            pinned = pinned,
                                            notifRepo = adminViewModel.notifRepo
                                        ).onSuccess {
                                            msgBody = ""
                                            msgTitle = ""
                                            pinned = false
                                            feedback = "Sent to ${members.size} joined teams!"
                                        }.onFailure {
                                            feedback = it.localizedMessage ?: "Failed to send."
                                        }
                                        sending = false
                                    }
                                },
                                modifier = Modifier.size(48.dp).testTag("admin_team_chat_send_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to Joined Teams", tint = NeonEmber)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                            Text("Pin message to top of Team Room", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
