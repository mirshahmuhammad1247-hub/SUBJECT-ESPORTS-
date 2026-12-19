package com.example.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.StatusPill
import com.example.ui.components.formatShort
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportThreadListScreen(
    viewModel: MainViewModel,
    profile: UserProfile?,
    onOpenThread: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val threadsState by viewModel.mySupportThreadsState.collectAsStateWithLifecycle()
    var showNewDialog by remember { mutableStateOf(false) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = { Text("Admin AI Support", style = MaterialTheme.typography.headlineMedium) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewDialog = true; dialogError = null },
                containerColor = NeonEmber,
                contentColor = BgObsidian,
                modifier = Modifier.testTag("new_support_ticket_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Support Ticket", tint = BgObsidian)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                text = "Ask Admin AI about tournaments, rules, or schedules. Urgent reports (cheating, bans, abuse) escalate automatically to human Admins.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(12.dp))

            when (val state = threadsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonEmber)
                }
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(48.dp))
                                Text(
                                    "No support tickets yet.\nTap + to message Admin AI.",
                                    color = TextMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.data, key = { it.id }) { t ->
                                Card(
                                    onClick = { onOpenThread(t.id) },
                                    modifier = Modifier.fillMaxWidth().testTag("support_thread_${t.id}"),
                                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                                    border = BorderStroke(1.dp, BorderSlate)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                t.subject,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            StatusPill(t.status)
                                        }
                                        Text(
                                            "Updated: ${t.lastMessageAt.formatShort()} • Priority: ${t.priority.uppercase()}",
                                            color = TextMuted,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showNewDialog && profile != null) {
            var subject by remember { mutableStateOf("") }
            var body by remember { mutableStateOf("") }
            var sending by remember { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { if (!sending) showNewDialog = false },
                title = { Text("Contact Admin AI") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = { Text("Subject") },
                            modifier = Modifier.fillMaxWidth().testTag("support_subject_input")
                        )
                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text("Question or Report") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("support_message_input")
                        )
                        dialogError?.let { ErrorStateBox(it) }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !sending && subject.isNotBlank() && body.isNotBlank(),
                        onClick = {
                            scope.launch {
                                sending = true
                                dialogError = null
                                val ign = profile.ign.ifBlank { profile.displayName }
                                viewModel.createSupportThread(ign, subject, body)
                                    .onSuccess { threadId ->
                                        sending = false
                                        showNewDialog = false
                                        onOpenThread(threadId)
                                    }
                                    .onFailure { err ->
                                        sending = false
                                        dialogError = err.localizedMessage ?: "Failed to send message."
                                    }
                            }
                        },
                        modifier = Modifier.testTag("support_create_send_button")
                    ) {
                        Text(if (sending) "AI Thinking..." else "Send")
                    }
                },
                dismissButton = {
                    TextButton(enabled = !sending, onClick = { showNewDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportChatScreen(
    threadId: String,
    viewModel: MainViewModel,
    profile: UserProfile?,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val messages by viewModel.observeSupportMessages(threadId, isAdmin = false)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sendError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = { Text("Support Thread") },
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
        ) {
            val listState = rememberLazyListState()
            LaunchedEffect(messages.size) {
                if (messages.isNotEmpty()) {
                    listState.animateScrollToItem(messages.lastIndex)
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { m ->
                    val isPlayer = m.senderRole == "player"
                    val bubbleColor = when (m.senderRole) {
                        "player" -> NeonEmber.copy(alpha = 0.22f)
                        "admin" -> GoldAccent.copy(alpha = 0.22f)
                        else -> SurfaceElevated
                    }
                    val roleTag = when (m.senderRole) {
                        "player" -> "YOU"
                        "admin" -> "HUMAN ADMIN"
                        else -> "ADMIN AI"
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (isPlayer) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Surface(
                            color = bubbleColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BorderSlate),
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(roleTag, style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                                Text(m.text, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                Text(m.createdAt.formatShort(), style = MaterialTheme.typography.labelMedium, color = TextMuted)
                            }
                        }
                    }
                }
            }

            if (sending) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = CyberCyan,
                    trackColor = SurfaceDark
                )
            }
            sendError?.let {
                Box(Modifier.padding(horizontal = 12.dp)) { ErrorStateBox(it) }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Message Admin AI...") },
                    modifier = Modifier.weight(1f).testTag("support_reply_input")
                )
                IconButton(
                    enabled = !sending && input.isNotBlank() && profile != null,
                    onClick = {
                        val msg = input
                        input = ""
                        scope.launch {
                            sending = true
                            sendError = null
                            viewModel.sendSupportMessage(threadId, msg)
                                .onFailure { sendError = it.localizedMessage ?: "Failed to send." }
                            sending = false
                        }
                    },
                    modifier = Modifier.size(48.dp).testTag("support_reply_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = NeonEmber)
                }
            }
        }
    }
}
