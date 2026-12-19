package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Registration
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FireGlowCard
import com.example.ui.components.ImageUtils
import com.example.ui.components.StatusPill
import com.example.ui.components.aspectRatioClamped
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminRegistrationsScreen(
    adminViewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val regsState by adminViewModel.allRegistrations.collectAsStateWithLifecycle()
    var feedback by remember { mutableStateOf<String?>(null) }
    var inspectProofReg by remember { mutableStateOf<Registration?>(null) }
    var statusFilter by remember { mutableStateOf("all") }
    var confirmDeclineApproved by remember { mutableStateOf<Registration?>(null) }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Payment & Team Queue",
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
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text(
                "Verify each team's payment screenshot before approving them to join.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            feedback?.let {
                Text(it, color = GoldAccent)
                Spacer(Modifier.height(8.dp))
            }
            when (val state = regsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonEmber)
                }
                is UiState.Error -> ErrorStateBox(state.message)
                is UiState.Success -> {
                    val allRegs = state.data
                    val filterOptions = listOf(
                        "all" to "All (${allRegs.size})",
                        "pending" to "Pending (${allRegs.count { it.status == "pending" }})",
                        "approved" to "Approved (${allRegs.count { it.status == "approved" }})",
                        "rejected" to "Declined (${allRegs.count { it.status == "rejected" }})"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filterOptions) { (key, label) ->
                            FilterChip(
                                selected = statusFilter == key,
                                onClick = { statusFilter = key },
                                label = { Text(label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("reg_filter_$key")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val filteredRegs = if (statusFilter == "all") allRegs else allRegs.filter { it.status == statusFilter }
                    if (filteredRegs.isEmpty()) {
                        Text(
                            if (allRegs.isEmpty()) "No team registrations submitted yet."
                            else "No registrations match this filter.",
                            color = TextMuted
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(filteredRegs, key = { it.id }) { reg ->
                                val proofBitmap = remember(reg.paymentProofBase64) {
                                    ImageUtils.base64ToImageBitmap(reg.paymentProofBase64)
                                }
                                FireGlowCard(
                                    isActive = reg.status == "pending",
                                    glowColor = NeonEmber,
                                    containerColor = SurfaceDark
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    reg.teamName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    reg.tournamentTitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CyberCyan,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            StatusPill(reg.status)
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "Phone: ${reg.contact}",
                                                    color = TextSecondary,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        clipboard.setText(AnnotatedString(reg.contact))
                                                        feedback = "Copied phone: ${reg.contact}"
                                                    },
                                                    modifier = Modifier.testTag("copy_phone_${reg.id}")
                                                ) {
                                                    Icon(
                                                        Icons.Default.ContentCopy,
                                                        contentDescription = "Copy phone number",
                                                        tint = CyberCyan,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            StatusPill(reg.paymentMethod.ifBlank { "jazzcash" })
                                        }

                                        if (proofBitmap != null) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(proofBitmap.aspectRatioClamped(minRatio = 0.55f, maxRatio = 2.2f))
                                                    .heightIn(min = 120.dp, max = 280.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(BgObsidian)
                                                    .border(1.dp, NeonEmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                                    .clickable { inspectProofReg = reg }
                                            ) {
                                                Image(
                                                    bitmap = proofBitmap,
                                                    contentDescription = "Payment proof screenshot",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                Surface(
                                                    color = BgObsidian.copy(alpha = 0.78f),
                                                    shape = RoundedCornerShape(50),
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(8.dp)
                                                ) {
                                                    Row(
                                                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(Icons.Default.ZoomIn, contentDescription = null, tint = NeonEmber, modifier = Modifier.size(16.dp))
                                                        Text("Tap to Inspect", style = MaterialTheme.typography.labelMedium, color = NeonEmber)
                                                    }
                                                }
                                            }
                                        } else {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                                                Text("No payment screenshot attached.", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                                            }
                                        }

                                        val isApproved = reg.status == "approved"
                                        val isRejected = reg.status == "rejected"
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                enabled = !isApproved,
                                                onClick = {
                                                    scope.launch {
                                                        adminViewModel.tournamentRepo.reviewRegistration(reg, true, adminViewModel.notifRepo)
                                                            .onSuccess { feedback = "Approved ${reg.teamName} — Tour Chat unlocked!" }
                                                            .onFailure { feedback = it.localizedMessage }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = BgObsidian)
                                            ) { Text(if (isApproved) "Approved" else "Approve", maxLines = 1, softWrap = false) }
                                            OutlinedButton(
                                                enabled = !isRejected,
                                                onClick = {
                                                    if (isApproved) {
                                                        confirmDeclineApproved = reg
                                                    } else {
                                                        scope.launch {
                                                            adminViewModel.tournamentRepo.reviewRegistration(reg, false, adminViewModel.notifRepo)
                                                                .onSuccess { feedback = "Declined ${reg.teamName} (1 slot freed)." }
                                                                .onFailure { feedback = it.localizedMessage }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                                            ) { Text(if (isRejected) "Declined" else "Decline", maxLines = 1, softWrap = false) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        inspectProofReg?.let { reg ->
            val fullBmp = remember(reg.paymentProofBase64) { ImageUtils.base64ToImageBitmap(reg.paymentProofBase64) }
            Dialog(onDismissRequest = { inspectProofReg = null }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceDark,
                    border = BorderStroke(1.5.dp, NeonEmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(reg.teamName, style = MaterialTheme.typography.titleMedium, color = NeonEmber)
                                Text("${reg.paymentMethod.uppercase()} • ${reg.contact}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            IconButton(onClick = { inspectProofReg = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                            }
                        }
                        if (fullBmp != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(fullBmp.aspectRatioClamped(minRatio = 0.42f, maxRatio = 2.4f))
                                    .heightIn(max = 460.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BgObsidian)
                            ) {
                                Image(
                                    bitmap = fullBmp,
                                    contentDescription = "Full payment proof",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        val dialogApproved = reg.status == "approved"
                        val dialogRejected = reg.status == "rejected"
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                enabled = !dialogApproved,
                                onClick = {
                                    scope.launch {
                                        adminViewModel.tournamentRepo.reviewRegistration(reg, true, adminViewModel.notifRepo)
                                            .onSuccess {
                                                feedback = "Approved ${reg.teamName} — Tour Chat unlocked!"
                                                inspectProofReg = null
                                            }
                                            .onFailure { feedback = it.localizedMessage }
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldLive, contentColor = BgObsidian)
                            ) { Text(if (dialogApproved) "Approved" else "Approve") }
                            OutlinedButton(
                                enabled = !dialogRejected,
                                onClick = {
                                    if (dialogApproved) {
                                        inspectProofReg = null
                                        confirmDeclineApproved = reg
                                    } else {
                                        scope.launch {
                                            adminViewModel.tournamentRepo.reviewRegistration(reg, false, adminViewModel.notifRepo)
                                                .onSuccess {
                                                    feedback = "Declined ${reg.teamName} (1 slot freed)."
                                                    inspectProofReg = null
                                                }
                                                .onFailure { feedback = it.localizedMessage }
                                        }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert)
                            ) { Text(if (dialogRejected) "Declined" else "Decline") }
                        }
                    }
                }
            }
        }

        confirmDeclineApproved?.let { targetReg ->
            AlertDialog(
                onDismissRequest = { confirmDeclineApproved = null },
                title = { Text("Decline Approved Team?") },
                text = {
                    Text(
                        "Declining ${targetReg.teamName} will free 1 tournament slot and remove their access to Tour Chat. Continue?"
                    )
                },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = TextPrimary),
                        onClick = {
                            scope.launch {
                                adminViewModel.tournamentRepo.reviewRegistration(targetReg, false, adminViewModel.notifRepo)
                                    .onSuccess { feedback = "Declined ${targetReg.teamName} (1 slot freed & removed from Tour Chat)." }
                                    .onFailure { feedback = it.localizedMessage }
                                confirmDeclineApproved = null
                            }
                        }
                    ) { Text("Decline & Free Slot") }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeclineApproved = null }) { Text("Cancel") }
                }
            )
        }
    }
}
