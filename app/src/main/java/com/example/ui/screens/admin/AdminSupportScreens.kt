package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.FaqEntry
import com.example.data.model.SupportThread
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminSupportInboxScreen(
    adminViewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val threadsState by adminViewModel.allThreads.collectAsStateWithLifecycle()
    val faqsState by adminViewModel.faqs.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var activeThread by remember { mutableStateOf<SupportThread?>(null) }
    var showNewFaq by remember { mutableStateOf(false) }

    val threads = (threadsState as? UiState.Success)?.data.orEmpty()
    val faqs = (faqsState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = { Text("Admin Support & AI FAQ") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        },
        floatingActionButton = {
            if (selectedTab == 1) {
                FloatingActionButton(
                    onClick = { showNewFaq = true },
                    containerColor = NeonEmber,
                    contentColor = BgObsidian,
                    modifier = Modifier.testTag("add_faq_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add FAQ", tint = BgObsidian)
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab, containerColor = SurfaceDark) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Inbox (${threads.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("FAQ KB (${faqs.size})") })
            }

            if (selectedTab == 0) {
                when (threadsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonEmber)
                    }
                    is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateBox((threadsState as UiState.Error).message) }
                    is UiState.Success -> {
                        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(threads, key = { it.id }) { t ->
                                Card(
                                    onClick = { activeThread = t },
                                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                                    border = BorderStroke(1.dp, if (t.priority == "urgent") CrimsonAlert else BorderSlate)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "${t.subject} (${t.userIgn})",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            StatusPill(t.status)
                                        }
                                        Text("Priority: ${t.priority.uppercase()} • ${t.classification}", color = GoldAccent, style = MaterialTheme.typography.labelMedium)
                                        if (t.aiSummary.isNotBlank()) Text("AI Summary: ${t.aiSummary}", color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                when (faqsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonEmber)
                    }
                    is UiState.Error -> Box(Modifier.padding(16.dp)) { ErrorStateBox((faqsState as UiState.Error).message) }
                    is UiState.Success -> {
                        LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(faqs, key = { it.id }) { faq ->
                                Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), border = BorderStroke(1.dp, BorderSlate)) {
                                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("[${faq.category}] ${faq.question}", style = MaterialTheme.typography.titleMedium, color = CyberCyan)
                                            Text(faq.answer, color = TextSecondary)
                                        }
                                        IconButton(onClick = { scope.launch { adminViewModel.adminRepo.deleteFaq(faq.id) } }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete FAQ", tint = CrimsonAlert)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        activeThread?.let { thread ->
            val messages by adminViewModel.observeThreadMessages(thread.id)
                .collectAsStateWithLifecycle(initialValue = emptyList())
            var draftReply by remember(thread.id) { mutableStateOf(thread.aiDraftReply) }
            var status by remember(thread.id) { mutableStateOf(thread.status) }
            var priority by remember(thread.id) { mutableStateOf(thread.priority) }

            AlertDialog(
                onDismissRequest = { activeThread = null },
                title = { Text("${thread.subject} • ${thread.userIgn}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyColumn(Modifier.heightIn(max = 180.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(messages, key = { it.id }) { m ->
                                Text("[${m.senderRole.uppercase()}] ${m.text}", color = if (m.senderRole == "player") TextPrimary else CyberCyan)
                            }
                        }
                        OutlinedTextField(
                            value = draftReply,
                            onValueChange = { draftReply = it },
                            label = { Text("Admin Reply (AI Draft pre-filled — edit & approve)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Status", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("open", "closed", "escalated").forEach { st ->
                                FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.uppercase(), maxLines = 1, softWrap = false) })
                            }
                        }
                        Text("Priority", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("normal", "high", "urgent").forEach { pr ->
                                FilterChip(selected = priority == pr, onClick = { priority = pr }, label = { Text(pr.uppercase(), maxLines = 1, softWrap = false) })
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        scope.launch {
                            adminViewModel.supportRepo.updateThreadState(thread.id, status, priority)
                            if (draftReply.isNotBlank()) {
                                adminViewModel.supportRepo.sendAdminReply(thread, draftReply, adminViewModel.notifRepo)
                            }
                            activeThread = null
                        }
                    }) { Text("Approve & Send") }
                },
                dismissButton = { TextButton(onClick = { activeThread = null }) { Text("Close") } }
            )
        }

        if (showNewFaq) {
            var category by remember { mutableStateOf("Tournaments") }
            var question by remember { mutableStateOf("") }
            var answer by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showNewFaq = false },
                title = { Text("Add FAQ Knowledge Entry") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(category, { category = it }, label = { Text("Category") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(question, { question = it }, label = { Text("Question") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(answer, { answer = it }, label = { Text("Verified Answer") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                },
                confirmButton = {
                    Button(
                        enabled = question.trim().length >= 2 && answer.trim().length >= 2,
                        onClick = {
                            scope.launch {
                                adminViewModel.adminRepo.saveFaq(FaqEntry(category = category, question = question, answer = answer, active = true))
                                showNewFaq = false
                            }
                        }
                    ) { Text("Save FAQ") }
                },
                dismissButton = { TextButton(onClick = { showNewFaq = false }) { Text("Cancel") } }
            )
        }
    }
}
