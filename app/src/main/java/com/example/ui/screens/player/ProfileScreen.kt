package com.example.ui.screens.player

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    profile: UserProfile?,
    onOpenAdmin: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var displayName by remember(profile?.uid) { mutableStateOf(profile?.displayName.orEmpty()) }
    var ign by remember(profile?.uid) { mutableStateOf(profile?.ign.orEmpty()) }
    var ffUid by remember(profile?.uid) { mutableStateOf(profile?.ffUid.orEmpty()) }
    var region by remember(profile?.uid) { mutableStateOf(profile?.region.orEmpty()) }
    var teamName by remember(profile?.uid) { mutableStateOf(profile?.teamName.orEmpty()) }

    val myRegsState by viewModel.myRegistrationsState.collectAsStateWithLifecycle()
    val myRegs = (myRegsState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(profile) {
        if (profile != null && displayName.isEmpty() && ign.isEmpty() && ffUid.isEmpty() && teamName.isEmpty()) {
            displayName = profile.displayName
            ign = profile.ign
            ffUid = profile.ffUid
            region = profile.region
            teamName = profile.teamName
        }
    }

    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = { Text("Player Profile", style = MaterialTheme.typography.headlineMedium) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceDark)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(if (profile?.effectiveAdmin == true) "admin" else (profile?.role ?: "player"))
                if (profile?.banned == true) StatusPill("banned")
            }

            if (profile?.effectiveAdmin == true) {
                Button(
                    onClick = onOpenAdmin,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("profile_open_admin_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = BgObsidian)
                ) {
                    Text("Open Admin Console")
                }
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Display Name") },
                modifier = Modifier.fillMaxWidth().testTag("profile_display_name_input")
            )
            OutlinedTextField(
                value = ign,
                onValueChange = { ign = it },
                label = { Text("Free Fire IGN") },
                modifier = Modifier.fillMaxWidth().testTag("profile_ign_input")
            )
            OutlinedTextField(
                value = ffUid,
                onValueChange = { ffUid = it },
                label = { Text("Free Fire UID") },
                modifier = Modifier.fillMaxWidth().testTag("profile_ff_uid_input")
            )
            OutlinedTextField(
                value = region,
                onValueChange = { region = it },
                label = { Text("Region (e.g. Asia / PK / MENA)") },
                modifier = Modifier.fillMaxWidth().testTag("profile_region_input")
            )
            OutlinedTextField(
                value = teamName,
                onValueChange = { teamName = it },
                label = { Text("Team Name (Optional)") },
                modifier = Modifier.fillMaxWidth().testTag("profile_team_input")
            )

            feedbackMsg?.let { Text(it, color = EmeraldLive) }

            Button(
                onClick = {
                    scope.launch {
                        viewModel.saveProfile(displayName, ign, ffUid, region, teamName)
                            .onSuccess { feedbackMsg = "Profile saved!" }
                            .onFailure { feedbackMsg = it.localizedMessage ?: "Failed to save profile." }
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_profile_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonEmber,
                    contentColor = BgObsidian
                )
            ) {
                Text("Save Profile")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PRIVACY_POLICY_URL)))
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Privacy Policy", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.TERMS_URL)))
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) { Text("Terms", maxLines = 1, softWrap = false) }
            }

            if (myRegs.isNotEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("profile_my_applications_card"),
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("MY APPLICATIONS (${myRegs.size})", style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                        myRegs.forEach { reg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        reg.tournamentTitle.ifBlank { "Tournament" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "Team: ${reg.teamName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusPill(reg.status)
                            }
                        }
                    }
                }
            }

            DisclaimerBanner()

            TextButton(
                onClick = { showDeleteConfirm = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("delete_account_button")
            ) {
                Text("Delete Account & Data", color = CrimsonAlert)
            }

            OutlinedButton(
                onClick = { signOutUser(credentialManager, scope) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sign_out_button"),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
            ) {
                Text("Sign Out")
            }

            Text(
                text = "Subject Esports v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            )
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete Account?") },
                text = { Text("This permanently deletes your Subject Esports profile and signs you out.") },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                        onClick = {
                            scope.launch {
                                viewModel.deleteAccount()
                                    .onFailure {
                                        feedbackMsg = "Please sign out and sign back in before deleting your account."
                                    }
                                showDeleteConfirm = false
                            }
                        }
                    ) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
            )
        }
    }
}
