package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdminDashboardStats
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FireGlowCard
import com.example.ui.components.StaggeredFireEntrance
import com.example.ui.navigation.Routes
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel

private data class AdminMenuItem(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminViewModel: AdminViewModel,
    profile: UserProfile?,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    if (profile?.effectiveAdmin != true) {
        Scaffold(
            containerColor = BgObsidian,
            topBar = {
                TopAppBar(
                    title = { Text("Admin Console", style = MaterialTheme.typography.headlineMedium) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
                )
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                ErrorStateBox("Admin access required.")
            }
        }
        return
    }

    val statsState by adminViewModel.stats.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { adminViewModel.refreshStats() }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Admin Console",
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
        val stats = (statsState as? UiState.Success)?.data ?: AdminDashboardStats()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (statsState is UiState.Error) {
                item { ErrorStateBox((statsState as UiState.Error).message) }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatCard("Users", stats.totalUsers.toString(), Modifier.weight(1f))
                    StatCard("Tournaments", stats.totalTournaments.toString(), Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatCard("Pending Queue", stats.pendingRegistrations.toString(), Modifier.weight(1f))
                    StatCard("Unread Support", stats.unreadSupportCount.toString(), Modifier.weight(1f))
                }
            }
            item {
                StatCard("Active Scrim Schedules", stats.activeSchedules.toString(), Modifier.fillMaxWidth())
            }

            val menu = listOf(
                AdminMenuItem(
                    "Payment & Team Queue",
                    "Inspect JazzCash/Easypaisa screenshots & approve teams",
                    Routes.ADMIN_REGISTRATIONS,
                    Icons.Default.ReceiptLong
                ),
                AdminMenuItem(
                    "JazzCash & Easypaisa Setup",
                    "Set your receiving numbers & entry fee instructions",
                    Routes.ADMIN_PAYMENT,
                    Icons.Default.AccountBalanceWallet
                ),
                AdminMenuItem(
                    "Sponsor Billboard",
                    "Manage running Home Screen carousel slides",
                    Routes.ADMIN_SPONSORS,
                    Icons.Default.ViewCarousel
                ),
                AdminMenuItem(
                    "Make Admins & Moderation",
                    "Promote admins by Gmail or tap, mute & ban users",
                    Routes.ADMIN_MODERATION,
                    Icons.Default.AdminPanelSettings
                ),
                AdminMenuItem(
                    "Tour Chat Rooms",
                    "Send private Room ID & alerts to approved teams",
                    Routes.ADMIN_TEAM_CHATS,
                    Icons.Default.Groups
                ),
                AdminMenuItem(
                    "Tournament Editor",
                    "Create, edit, or cancel tournaments",
                    Routes.ADMIN_TOURNAMENTS,
                    Icons.Default.EmojiEvents
                ),
                AdminMenuItem(
                    "Support Inbox & FAQs",
                    "Reply to tickets, approve AI drafts, edit FAQ",
                    Routes.ADMIN_SUPPORT,
                    Icons.Default.SupportAgent
                ),
                AdminMenuItem(
                    "Main GC Composer",
                    "Post & pin community broadcasts",
                    Routes.ADMIN_ANNOUNCEMENTS,
                    Icons.Default.Campaign
                ),
                AdminMenuItem(
                    "Daily Scrims Scheduler",
                    "Template, timing, pause/resume & execution logs",
                    Routes.ADMIN_SCHEDULER,
                    Icons.Default.Schedule
                )
            )

            menu.forEachIndexed { index, item ->
                item {
                    StaggeredFireEntrance(index = index) {
                        FireGlowCard(
                            isActive = index == 0,
                            glowColor = NeonEmber,
                            onClick = { onNavigate(item.route) },
                            modifier = Modifier.fillMaxWidth().testTag("admin_menu_${item.route}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(item.icon, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(24.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = NeonEmber)
                                    Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
        border = BorderStroke(1.dp, BorderSlate)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.headlineLarge, color = GoldAccent)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
