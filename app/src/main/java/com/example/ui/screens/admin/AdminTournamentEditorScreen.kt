package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Tournament
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.Date

import androidx.compose.material.icons.filled.Groups
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminTournamentEditorScreen(
    mainViewModel: MainViewModel,
    adminViewModel: AdminViewModel,
    onOpenTeamChat: (String) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val tournamentsState by mainViewModel.tournamentsState.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Tournament?>(null) }
    var confirmDelete by remember { mutableStateOf<Tournament?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = { Text("Manage Tournaments") },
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
                onClick = { editing = Tournament() },
                containerColor = NeonEmber,
                contentColor = BgObsidian,
                modifier = Modifier.testTag("create_tournament_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create Tournament", tint = BgObsidian)
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            feedback?.let {
                Text(it, color = GoldAccent)
                Spacer(Modifier.height(8.dp))
            }
            when (val state = tournamentsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonEmber)
                }
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.data, key = { it.id }) { t ->
                            Card(
                                onClick = { editing = t },
                                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                                border = BorderStroke(1.dp, BorderSlate)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            t.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${t.mode} • ${t.registeredCount}/${t.slots} slots",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = { onOpenTeamChat(t.id) },
                                        modifier = Modifier.testTag("admin_open_team_chat_${t.id}")
                                    ) {
                                        Icon(Icons.Default.Groups, contentDescription = "Open Team Room Chat", tint = NeonEmber)
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    StatusPill(t.status)
                                }
                            }
                        }
                    }
                }
            }
        }

        editing?.let { initial ->
            var title by remember(initial) { mutableStateOf(initial.title) }
            var mode by remember(initial) { mutableStateOf(initial.mode) }
            var desc by remember(initial) { mutableStateOf(initial.description) }
            var slots by remember(initial) { mutableStateOf(initial.slots.toString()) }
            var entryRules by remember(initial) { mutableStateOf(initial.entryRules) }
            var prize by remember(initial) { mutableStateOf(initial.prizeInfo) }
            var rules by remember(initial) { mutableStateOf(initial.rules) }
            var status by remember(initial) { mutableStateOf(initial.status) }
            var hoursFromNow by remember(initial) { mutableStateOf("24") }

            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text(if (initial.id.isBlank()) "New Tournament" else "Edit Tournament") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(title, { title = it }, label = { Text("Title*") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(mode, { mode = it }, label = { Text("Mode (Squad BR / Clash Squad)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = slots,
                            onValueChange = { slots = it.filter { c -> c.isDigit() } },
                            label = { Text("Total Team Slots (default 12, range 2-500)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("tournament_slots_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(12, 24, 48).forEach { preset ->
                                FilterChip(
                                    selected = slots.toIntOrNull() == preset,
                                    onClick = { slots = preset.toString() },
                                    label = { Text("$preset Teams", maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                        OutlinedTextField(hoursFromNow, { hoursFromNow = it }, label = { Text("Starts in (hours, if new)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(prize, { prize = it }, label = { Text("Prize Info") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(entryRules, { entryRules = it }, label = { Text("Entry Rules") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(rules, { rules = it }, label = { Text("Match Rules") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        Text("Status", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("upcoming", "live", "completed", "cancelled").forEach { st ->
                                FilterChip(
                                    selected = status == st,
                                    onClick = { status = st },
                                    label = { Text(st.replaceFirstChar { it.uppercase() }, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                        if (initial.id.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { confirmDelete = initial },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                                border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("delete_tournament_button")
                            ) {
                                Text("Delete Tournament")
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = title.trim().length >= 2,
                        onClick = {
                            val h = hoursFromNow.toLongOrNull() ?: 24L
                            val startTs = if (initial.id.isBlank()) Timestamp(Date(System.currentTimeMillis() + h * 3600_000L)) else initial.startAt
                            scope.launch {
                                adminViewModel.tournamentRepo.saveTournament(
                                    initial.copy(
                                        title = title,
                                        mode = mode,
                                        description = desc,
                                        slots = (slots.toIntOrNull() ?: 12).coerceIn(2, 500),
                                        entryRules = entryRules,
                                        prizeInfo = prize,
                                        rules = rules,
                                        status = status,
                                        startAt = startTs
                                    )
                                ).onSuccess { feedback = "Tournament saved!" }
                                    .onFailure { feedback = it.localizedMessage }
                                editing = null
                            }
                        },
                        modifier = Modifier.testTag("save_tournament_button")
                    ) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } }
            )
        }

        confirmDelete?.let { target ->
            AlertDialog(
                onDismissRequest = { confirmDelete = null },
                title = { Text("Delete Tournament?") },
                text = { Text("Delete \"${target.title}\" permanently? This cannot be undone.") },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = TextPrimary),
                        onClick = {
                            scope.launch {
                                adminViewModel.tournamentRepo.deleteTournament(target.id)
                                    .onSuccess {
                                        feedback = "Deleted \"${target.title}\"."
                                        editing = null
                                    }
                                    .onFailure { feedback = it.localizedMessage ?: "Failed to delete tournament." }
                                confirmDelete = null
                            }
                        },
                        modifier = Modifier.testTag("confirm_delete_tournament_button")
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
                }
            )
        }
    }
}
