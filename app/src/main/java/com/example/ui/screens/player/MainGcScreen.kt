package com.example.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Flag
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
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FireGlowCard
import com.example.ui.components.FireMessageEntrance
import com.example.ui.components.FireShimmerSweep
import com.example.ui.components.StatusPill
import com.example.ui.components.formatShort
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainGcScreen(
    viewModel: MainViewModel,
    onOpenTeamChats: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    var reportTargetId by remember { mutableStateOf<String?>(null) }
    var reportSuccess by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Main GC",
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Admin-only broadcasts",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = onOpenTeamChats,
                        modifier = Modifier.testTag("main_gc_open_team_rooms")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Team Rooms", color = NeonEmber, maxLines = 1, softWrap = false)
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
                .padding(16.dp)
        ) {
            reportSuccess?.let {
                Text(it, color = EmeraldLive, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }

            when (val state = announcementsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonEmber)
                }
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(48.dp))
                                Text("No announcements in Main GC yet.", color = TextMuted)
                            }
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(state.data, key = { it.id }) { post ->
                                FireMessageEntrance(messageKey = post.id) {
                                    FireGlowCard(
                                        isActive = post.pinned,
                                        glowColor = GoldAccent,
                                        containerColor = SurfaceDark,
                                        cornerRadius = 14.dp
                                    ) {
                                        Box(Modifier.fillMaxWidth()) {
                                            if (post.pinned) {
                                                FireShimmerSweep(modifier = Modifier.matchParentSize())
                                            }
                                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        if (post.pinned) {
                                                            Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = GoldAccent, modifier = Modifier.size(16.dp))
                                                        }
                                                        if (post.postType == "daily_scrims") {
                                                            StatusPill("DAILY SCRIMS")
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = { reportTargetId = post.id },
                                                        modifier = Modifier.size(48.dp).testTag("report_post_${post.id}")
                                                    ) {
                                                        Icon(Icons.Default.Flag, contentDescription = "Report announcement", tint = TextMuted, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                Text(post.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                                Text(post.body, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                                                Text(post.createdAt.formatShort(), style = MaterialTheme.typography.labelMedium, color = TextMuted)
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

        reportTargetId?.let { targetId ->
            var reason by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { reportTargetId = null },
                title = { Text("Report Post") },
                text = {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (min 3 chars)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        enabled = reason.trim().length >= 3,
                        onClick = {
                            scope.launch {
                                viewModel.reportPost(targetId, reason)
                                    .onSuccess { reportSuccess = "Report submitted to moderators." }
                                reportTargetId = null
                            }
                        }
                    ) { Text("Submit") }
                },
                dismissButton = { TextButton(onClick = { reportTargetId = null }) { Text("Cancel") } }
            )
        }
    }
}
