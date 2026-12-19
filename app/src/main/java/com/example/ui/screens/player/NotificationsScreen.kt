package com.example.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.formatShort
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val state by viewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadOwnedCount = (state as? UiState.Success)?.data?.count {
        it.userId == viewModel.currentUserId && !it.read
    } ?: 0

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (unreadOwnedCount > 0) {
                        TextButton(
                            onClick = {
                                val items = (state as? UiState.Success)?.data.orEmpty()
                                scope.launch { viewModel.markAllNotificationsRead(items) }
                            },
                            modifier = Modifier.testTag("mark_all_read_button")
                        ) {
                            Text("Mark All Read", color = NeonEmber, maxLines = 1, softWrap = false)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            when (val current = state) {
                is UiState.Loading -> CircularProgressIndicator(color = NeonEmber, modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> ErrorStateBox(current.message)
                is UiState.Success -> {
                    if (current.data.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.NotificationsNone, contentDescription = null, tint = TextMuted, modifier = Modifier.size(48.dp))
                            Text("No notifications yet.", color = TextMuted)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(current.data, key = { it.id }) { n ->
                                Card(
                                    onClick = {
                                        if (n.userId == viewModel.currentUserId && !n.read) {
                                            scope.launch { viewModel.markNotificationRead(n.id) }
                                        }
                                    },
                                    colors = CardDefaults.cardColors(containerColor = if (n.read) SurfaceDark else SurfaceElevated),
                                    border = BorderStroke(1.dp, if (n.read) BorderSlate else NeonEmber)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(n.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(n.body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                        Text(n.createdAt.formatShort(), style = MaterialTheme.typography.labelMedium, color = TextMuted)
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
