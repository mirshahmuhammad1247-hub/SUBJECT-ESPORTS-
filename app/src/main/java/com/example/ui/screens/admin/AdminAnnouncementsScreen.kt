package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminAnnouncementsScreen(
    mainViewModel: MainViewModel,
    adminViewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val announcementsState by mainViewModel.announcementsState.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = { Text("Main GC Composer") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(title, { title = it }, label = { Text("Announcement Title") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(body, { body = it }, label = { Text("Message Body") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                Text("Pin to top of Main GC", color = TextPrimary)
            }
            Button(
                onClick = {
                    scope.launch {
                        adminViewModel.announcementRepo.postAnnouncement(title, body, pinned, adminViewModel.notifRepo)
                            .onSuccess {
                                title = ""; body = ""; pinned = false
                                feedback = "Broadcast posted to Main GC!"
                            }
                            .onFailure { feedback = it.localizedMessage }
                    }
                },
                enabled = title.isNotBlank() && body.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("broadcast_announcement_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonEmber,
                    contentColor = BgObsidian
                )
            ) { Text("Broadcast to Main GC") }

            feedback?.let { Text(it, color = EmeraldLive) }
            HorizontalDivider(color = BorderSlate)

            when (val state = announcementsState) {
                is UiState.Loading -> CircularProgressIndicator(color = NeonEmber)
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.data, key = { it.id }) { p ->
                            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), border = BorderStroke(1.dp, BorderSlate)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(p.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
                                        Text(p.body, maxLines = 2, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    IconButton(onClick = { scope.launch { adminViewModel.announcementRepo.togglePin(p.id, !p.pinned) } }) {
                                        Icon(Icons.Default.PushPin, contentDescription = "Toggle Pin", tint = if (p.pinned) GoldAccent else TextMuted)
                                    }
                                    IconButton(onClick = { scope.launch { adminViewModel.announcementRepo.deleteAnnouncement(p.id) } }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Post", tint = CrimsonAlert)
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
