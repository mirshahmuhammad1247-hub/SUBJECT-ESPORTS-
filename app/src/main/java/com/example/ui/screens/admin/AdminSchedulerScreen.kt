package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ScrimSchedule
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.formatShort
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminSchedulerScreen(
    mainViewModel: MainViewModel,
    adminViewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val scheduleState by mainViewModel.scrimScheduleState.collectAsStateWithLifecycle()
    val logsState by adminViewModel.scrimLogs.collectAsStateWithLifecycle()
    val tournamentsState by mainViewModel.tournamentsState.collectAsStateWithLifecycle()

    val remoteSchedule = (scheduleState as? UiState.Success)?.data ?: ScrimSchedule()
    val tournaments = (tournamentsState as? UiState.Success)?.data.orEmpty()

    var template by remember(remoteSchedule.updatedAt) { mutableStateOf(remoteSchedule.template) }
    var time by remember(remoteSchedule.updatedAt) { mutableStateOf(remoteSchedule.time) }
    var timezone by remember(remoteSchedule.updatedAt) { mutableStateOf(remoteSchedule.timezone) }
    var tournamentId by remember(remoteSchedule.updatedAt) { mutableStateOf(remoteSchedule.tournamentId) }
    var active by remember(remoteSchedule.updatedAt) { mutableStateOf(remoteSchedule.active) }
    var days by remember(remoteSchedule.updatedAt) { mutableStateOf(remoteSchedule.days.toSet()) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    val allDays = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = { Text("Daily Scrims Scheduler") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Post Active", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                OutlinedTextField(
                    value = template,
                    onValueChange = { template = it },
                    label = { Text("Message Template ({time}, {date}, {tournamentLink})") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(time, { time = it }, label = { Text("Time (HH:mm)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(timezone, { timezone = it }, label = { Text("IANA Timezone") }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text("Active Days", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allDays.forEach { d ->
                        FilterChip(
                            selected = d in days,
                            onClick = { days = if (d in days) days - d else days + d },
                            label = { Text(d, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                OutlinedTextField(
                    value = tournamentId,
                    onValueChange = { tournamentId = it },
                    label = { Text("Linked Tournament ID (e.g. ${tournaments.firstOrNull()?.id ?: "optional"})") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        scope.launch {
                            adminViewModel.adminRepo.saveSchedule(
                                remoteSchedule.copy(
                                    template = template,
                                    time = time,
                                    timezone = timezone,
                                    days = allDays.filter { it in days },
                                    tournamentId = tournamentId,
                                    active = active
                                )
                            ).onSuccess {
                                savedMsg = "Schedule saved! Executes automatically via GitHub Actions cron."
                            }.onFailure {
                                savedMsg = it.localizedMessage
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_schedule_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonEmber,
                        contentColor = BgObsidian
                    )
                ) { Text("Save Schedule") }
                savedMsg?.let { Text(it, color = EmeraldLive) }
                Spacer(Modifier.height(10.dp))
                Text("AUTO-POST EXECUTION LOGS", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
            }

            when (val logs = logsState) {
                is UiState.Loading -> item { CircularProgressIndicator(color = NeonEmber) }
                is UiState.Error -> item { ErrorStateBox(logs.message) }
                is UiState.Success -> {
                    if (logs.data.isEmpty()) {
                        item { Text("No auto-post runs logged yet.", color = TextMuted) }
                    } else {
                        items(logs.data, key = { it.id }) { log ->
                            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), border = BorderStroke(1.dp, BorderSlate)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text("${log.status.uppercase()} • ${log.executedAt.formatShort()}", color = CyberCyan)
                                    Text(log.message, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
