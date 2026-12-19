package com.example.ui.screens.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ScrimSchedule
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import androidx.compose.foundation.lazy.itemsIndexed
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FireEmberCanvas
import com.example.ui.components.FireGlowCard
import com.example.ui.components.FireLivePulseBadge
import com.example.ui.components.FireShimmerSweep
import com.example.ui.components.SponsorBillboardCarousel
import com.example.ui.components.StaggeredFireEntrance
import com.example.ui.components.TournamentCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    profile: UserProfile?,
    onOpenTournament: (String) -> Unit,
    onOpenTeamChats: () -> Unit,
    onOpenMainGc: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAdmin: () -> Unit
) {
    val tournamentsState by viewModel.tournamentsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val scheduleState by viewModel.scrimScheduleState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val myRegsState by viewModel.myRegistrationsState.collectAsStateWithLifecycle()
    val sponsorsState by viewModel.sponsorsState.collectAsStateWithLifecycle()

    val unreadCount = (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0
    val joinedRoomsCount = (myRegsState as? UiState.Success)?.data?.count { it.status == "approved" } ?: 0
    val scrimSchedule = (scheduleState as? UiState.Success)?.data ?: ScrimSchedule()
    val latestPost = (announcementsState as? UiState.Success)?.data?.firstOrNull()
    val sponsors = (sponsorsState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_subject_esports_logo),
                            contentDescription = "Subject Esports logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "SUBJECT ESPORTS",
                                style = MaterialTheme.typography.titleLarge,
                                color = NeonEmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Welcome, ${profile?.ign?.ifBlank { profile.displayName } ?: "Player"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark),
                actions = {
                    if (profile?.effectiveAdmin == true) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier.testTag("open_admin_console_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Console",
                                tint = GoldAccent
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("open_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge(containerColor = NeonEmber, contentColor = BgObsidian) {
                                        Text(unreadCount.coerceAtMost(99).toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = TextPrimary
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (profile?.banned == true) {
                item {
                    ErrorStateBox("Your account is currently restricted by community moderators.")
                }
            }

            // Hero Banner with Fire Ember Canvas
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(158.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_esports_hero_subject_1796474827676),
                        contentDescription = "Free Fire community tournament arena banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(BgObsidian.copy(alpha = 0.94f), BgObsidian.copy(alpha = 0.35f))
                                )
                            )
                    )
                    FireEmberCanvas(modifier = Modifier.fillMaxSize(), emberCount = 22, intensity = 0.9f)
                    FireShimmerSweep(modifier = Modifier.fillMaxSize())
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(0.82f)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("COMMUNITY ARENA", style = MaterialTheme.typography.labelMedium, color = NeonEmber)
                        Text("Compete. Squad Up. Climb.", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                        Text(
                            "Enter Team Name, Phone & Payment Screenshot to join.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GoldAccent
                        )
                    }
                }
            }

            // Quick Arena Stats Strip
            item {
                val allTours = (tournamentsState as? UiState.Success)?.data.orEmpty()
                val liveCount = allTours.count { it.status == "live" }
                val openCount = allTours.count {
                    (it.status == "upcoming" || it.status == "live") && it.registeredCount < it.slots
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HomeStatPill(label = "LIVE NOW", value = liveCount.toString(), color = EmeraldLive, modifier = Modifier.weight(1f))
                    HomeStatPill(label = "OPEN SLOTS", value = openCount.toString(), color = CyberCyan, modifier = Modifier.weight(1f))
                    HomeStatPill(label = "MY ROOMS", value = joinedRoomsCount.toString(), color = NeonEmber, modifier = Modifier.weight(1f))
                }
            }

            // Sponsor Billboard Carousel
            item {
                SponsorBillboardCarousel(sponsors = sponsors)
            }

            // Exclusive Joined-Team Tour Chat Card
            item {
                FireGlowCard(
                    isActive = joinedRoomsCount > 0,
                    glowColor = NeonEmber,
                    containerColor = SurfaceElevated,
                    onClick = onOpenTeamChats,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_joined_team_chats_card")
                ) {
                    Box(Modifier.fillMaxWidth()) {
                        if (joinedRoomsCount > 0) {
                            FireShimmerSweep(modifier = Modifier.matchParentSize())
                        }
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(18.dp))
                                    Text(
                                        "TOUR CHAT ROOMS",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonEmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                if (joinedRoomsCount > 0) {
                                    FireLivePulseBadge(label = "$joinedRoomsCount UNLOCKED", color = EmeraldLive)
                                } else {
                                    Text("JOIN TO UNLOCK →", style = MaterialTheme.typography.labelMedium, color = CyberCyan, maxLines = 1, softWrap = false)
                                }
                            }
                            Text(
                                text = if (joinedRoomsCount > 0) {
                                    "Private Admin Tour Chat active for your approved tournaments."
                                } else {
                                    "Apply & get approved for a tournament to unlock its private Tour Chat."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Daily Scrims Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(16.dp))
                            Text("DAILY SCRIMS SCHEDULE", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
                        }
                        Text(
                            text = if (scrimSchedule.active) {
                                "Active: ${scrimSchedule.days.joinToString(", ")} at ${scrimSchedule.time} (${scrimSchedule.timezone})"
                            } else {
                                "Daily scrims auto-posts are currently paused."
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Room ID & Password alerts post automatically to Main GC.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Latest Main GC Card
            item {
                Card(
                    onClick = onOpenMainGc,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_latest_main_gc_card"),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                                Text("LATEST IN MAIN GC", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                            }
                            Text("View All →", style = MaterialTheme.typography.labelMedium, color = NeonEmber)
                        }
                        if (latestPost != null) {
                            Text(latestPost.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(latestPost.body, maxLines = 2, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        } else {
                            Text("No announcements posted yet.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                        }
                    }
                }
            }

            item {
                Text("UPCOMING & LIVE TOURNAMENTS", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            }

            when (val state = tournamentsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NeonEmber)
                    }
                }
                is UiState.Error -> item {
                    ErrorStateBox(state.message)
                }
                is UiState.Success -> {
                    val activeList = state.data.filter { it.status == "upcoming" || it.status == "live" }.take(3)
                    if (activeList.isEmpty()) {
                        item {
                            Text("No upcoming or live tournaments yet.", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        itemsIndexed(activeList, key = { _, t -> t.id }) { index, t ->
                            StaggeredFireEntrance(index = index) {
                                TournamentCard(tournament = t, onClick = { onOpenTournament(t.id) })
                            }
                        }
                    }
                }
            }

            item { DisclaimerBanner() }
        }
    }
}

@Composable
private fun HomeStatPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = SurfaceDark,
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = color,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

