package com.example.ui.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PaymentConfig
import com.example.data.model.UiState
import com.example.ui.components.FireGlowCard
import com.example.ui.theme.*
import com.example.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPaymentSettingsScreen(
    adminViewModel: AdminViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val configState by adminViewModel.paymentConfig.collectAsStateWithLifecycle()
    val currentConfig = (configState as? UiState.Success)?.data ?: PaymentConfig()

    var jazzCashNumber by remember(currentConfig) { mutableStateOf(currentConfig.jazzCashNumber) }
    var jazzCashName by remember(currentConfig) { mutableStateOf(currentConfig.jazzCashName) }
    var easypaisaNumber by remember(currentConfig) { mutableStateOf(currentConfig.easypaisaNumber) }
    var easypaisaName by remember(currentConfig) { mutableStateOf(currentConfig.easypaisaName) }
    var entryFeeNote by remember(currentConfig) { mutableStateOf(currentConfig.entryFeeNote) }
    var instructions by remember(currentConfig) { mutableStateOf(currentConfig.instructions) }
    var saving by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "JazzCash & Easypaisa",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FireGlowCard(isActive = true, glowColor = NeonEmber, containerColor = SurfaceDark) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = NeonEmber)
                        Text("PAYMENT RECEIVING ACCOUNTS", style = MaterialTheme.typography.labelMedium, color = NeonEmber)
                    }
                    Text(
                        "Teams will see these numbers when registering for a tournament and must upload a payment screenshot before you approve them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            OutlinedTextField(
                value = jazzCashNumber,
                onValueChange = { jazzCashNumber = it },
                label = { Text("JazzCash Mobile Number") },
                placeholder = { Text("03XX-XXXXXXX") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_jazzcash_number_input")
            )
            OutlinedTextField(
                value = jazzCashName,
                onValueChange = { jazzCashName = it },
                label = { Text("JazzCash Account Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = BorderSlate)

            OutlinedTextField(
                value = easypaisaNumber,
                onValueChange = { easypaisaNumber = it },
                label = { Text("Easypaisa Mobile Number") },
                placeholder = { Text("03XX-XXXXXXX") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_easypaisa_number_input")
            )
            OutlinedTextField(
                value = easypaisaName,
                onValueChange = { easypaisaName = it },
                label = { Text("Easypaisa Account Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(color = BorderSlate)

            OutlinedTextField(
                value = entryFeeNote,
                onValueChange = { entryFeeNote = it },
                label = { Text("Entry Fee Headline (e.g. Rs. 500 per Squad)") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text("Payment Instructions for Teams") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            feedback?.let { Text(it, color = EmeraldLive, style = MaterialTheme.typography.bodyMedium) }

            Button(
                enabled = !saving,
                onClick = {
                    scope.launch {
                        saving = true
                        feedback = null
                        adminViewModel.adminRepo.savePaymentConfig(
                            PaymentConfig(
                                jazzCashNumber = jazzCashNumber,
                                jazzCashName = jazzCashName,
                                easypaisaNumber = easypaisaNumber,
                                easypaisaName = easypaisaName,
                                entryFeeNote = entryFeeNote,
                                instructions = instructions
                            )
                        ).onSuccess {
                            feedback = "Payment numbers saved & synced live!"
                        }.onFailure {
                            feedback = it.localizedMessage ?: "Failed to save payment numbers."
                        }
                        saving = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonEmber, contentColor = BgObsidian),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("save_payment_config_button")
            ) {
                Text(if (saving) "Saving..." else "Save Payment Numbers")
            }
        }
    }
}
