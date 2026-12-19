package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FireGlowCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatShort
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminModerationScreen(
    adminViewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val usersState by adminViewModel.users.collectAsStateWithLifecycle()
    val invitesState by adminViewModel.adminInvites.collectAsStateWithLifecycle()
    val auditsState by adminViewModel.auditLogs.collectAsStateWithLifecycle()
    val reportsState by adminViewModel.reports.collectAsStateWithLifecycle()

    var tab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var inviteEmail by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val invites = (invitesState as? UiState.Success)?.data.orEmpty()
    val audits = (auditsState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()

    val filteredUsers = remember(users, searchQuery) {
        if (searchQuery.isBlank()) users
        else users.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
                it.email.contains(searchQuery, ignoreCase = true) ||
                it.ign.contains(searchQuery, ignoreCase = true)
        }
    }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Admins & Moderation",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonEmber,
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
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab, containerColor = SurfaceDark) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text("Users (${users.size})", maxLines = 1, softWrap = false) }
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text("Reports (${reports.size})", maxLines = 1, softWrap = false) }
                )
                Tab(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    text = { Text("Audit Logs", maxLines = 1, softWrap = false) }
                )
            }

            feedback?.let {
                Text(it, color = GoldAccent, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }

            when (tab) {
                0 -> {
                    if (usersState is UiState.Error) {
                        Box(Modifier.padding(16.dp)) { ErrorStateBox((usersState as UiState.Error).message) }
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            contentPadding = PaddingValues(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Grant Admin by Gmail Card
                            item {
                                FireGlowCard(isActive = true, glowColor = GoldAccent, containerColor = SurfaceDark) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                                            Text("MAKE NEW ADMIN BY GMAIL", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
                                        }
                                        Text(
                                            "Enter a player's Google email to promote them immediately or pre-authorize them before they sign in.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                        OutlinedTextField(
                                            value = inviteEmail,
                                            onValueChange = { inviteEmail = it },
                                            label = { Text("Player Gmail Address") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth().testTag("invite_admin_email_input")
                                        )
                                        Button(
                                            enabled = inviteEmail.contains("@"),
                                            onClick = {
                                                val emailToAdd = inviteEmail
                                                scope.launch {
                                                    adminViewModel.adminRepo.addAdminInvite(emailToAdd)
                                                        .onSuccess {
                                                            inviteEmail = ""
                                                            feedback = "Admin access granted to $emailToAdd!"
                                                        }
                                                        .onFailure { feedback = it.localizedMessage }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = NeonEmber, contentColor = BgObsidian),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("grant_admin_invite_button")
                                        ) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Grant Admin Access", maxLines = 1, softWrap = false)
                                        }

                                        if (invites.isNotEmpty()) {
                                            HorizontalDivider(color = BorderSlate)
                                            Text("AUTHORIZED ADMIN EMAILS", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                                            invites.forEach { inv ->
                                                Row(
                                                    Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        inv.email,
                                                        color = TextPrimary,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(onClick = {
                                                        scope.launch {
                                                            adminViewModel.adminRepo.removeAdminInvite(inv.email)
                                                                .onSuccess { feedback = "Removed invite for ${inv.email}" }
                                                        }
                                                    }) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Revoke invite", tint = CrimsonAlert)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    label = { Text("Search users by name, IGN, or Gmail") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            items(filteredUsers, key = { it.uid }) { u ->
                                val isRootOwner = u.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
                                val isSelf = u.uid == adminViewModel.currentUserId
                                val isCurrentlyAdmin = u.role == "admin" || isRootOwner

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                                    border = BorderStroke(1.dp, if (isCurrentlyAdmin) GoldAccent.copy(alpha = 0.6f) else BorderSlate)
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    u.displayName.ifBlank { "Community Member" },
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    u.email,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CyberCyan,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            StatusPill(if (u.banned) "banned" else if (isCurrentlyAdmin) "admin" else "player")
                                        }

                                        if (u.ign.isNotBlank() || u.ffUid.isNotBlank()) {
                                            Text(
                                                "IGN: ${u.ign.ifBlank { "-" }}  •  FF UID: ${u.ffUid.ifBlank { "-" }}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (!isRootOwner && !isSelf) {
                                                Button(
                                                    onClick = {
                                                        val targetRole = if (isCurrentlyAdmin) "player" else "admin"
                                                        scope.launch {
                                                            adminViewModel.adminRepo.setUserRole(u.uid, targetRole)
                                                                .onSuccess {
                                                                    feedback = "${u.displayName} is now ${targetRole.uppercase()}."
                                                                }
                                                                .onFailure { feedback = it.localizedMessage }
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = if (isCurrentlyAdmin) SurfaceElevated else GoldAccent,
                                                        contentColor = if (isCurrentlyAdmin) CrimsonAlert else BgObsidian
                                                    ),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Text(
                                                        if (isCurrentlyAdmin) "Remove Admin" else "Make Admin",
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                            if (!isCurrentlyAdmin) {
                                                OutlinedButton(
                                                    onClick = { scope.launch { adminViewModel.adminRepo.setUserModeration(u.uid, u.banned, !u.muted) } },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Text(if (u.muted) "Unmute" else "Mute", maxLines = 1, softWrap = false)
                                                }
                                                Button(
                                                    onClick = { scope.launch { adminViewModel.adminRepo.setUserModeration(u.uid, !u.banned, u.muted) } },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                                                ) {
                                                    Text(if (u.banned) "Unban" else "Ban", maxLines = 1, softWrap = false)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(reports, key = { it.id }) { r ->
                            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), border = BorderStroke(1.dp, BorderSlate)) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "${r.targetType}: ${r.targetId}",
                                            color = GoldAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        StatusPill(r.status)
                                    }
                                    Text(r.reason, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { scope.launch { adminViewModel.adminRepo.resolveReport(r.id, "resolved") } },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = BgObsidian),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("Resolve", maxLines = 1, softWrap = false) }
                                        OutlinedButton(
                                            onClick = { scope.launch { adminViewModel.adminRepo.resolveReport(r.id, "dismissed") } },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("Dismiss", maxLines = 1, softWrap = false) }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(audits, key = { it.id }) { a ->
                            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), border = BorderStroke(1.dp, BorderSlate)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${a.action} → ${a.target}", color = GoldAccent, style = MaterialTheme.typography.titleSmall)
                                    Text("${a.details} • ${a.createdAt.formatShort()}", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
