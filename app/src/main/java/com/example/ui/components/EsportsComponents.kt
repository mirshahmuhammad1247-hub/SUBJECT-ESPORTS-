package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.APP_DISCLAIMER
import com.example.data.model.Tournament
import com.example.ui.theme.*
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

fun Timestamp?.formatShort(): String {
    if (this == null) return "TBA"
    return SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(this.toDate())
}

@Composable
fun StatusPill(status: String, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status.lowercase()) {
        "live", "approved", "active", "success", "resolved" -> EmeraldLive.copy(alpha = 0.16f) to EmeraldLive
        "upcoming", "ai_replied", "open", "player" -> CyberCyan.copy(alpha = 0.16f) to CyberCyan
        "pending", "high", "admin" -> GoldAccent.copy(alpha = 0.16f) to GoldAccent
        "urgent", "escalated", "cancelled", "rejected", "banned", "error", "full" -> CrimsonAlert.copy(alpha = 0.18f) to CrimsonAlert
        else -> TextMuted.copy(alpha = 0.2f) to TextSecondary
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f))
    ) {
        Text(
            text = status.uppercase().replace("_", " "),
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun DisclaimerBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderSlate)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Community disclaimer",
                tint = GoldAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = APP_DISCLAIMER,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun TournamentCard(
    tournament: Tournament,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = tournament.status.equals("live", ignoreCase = true)
    val isFull = tournament.slots > 0 && tournament.registeredCount >= tournament.slots
    FireGlowCard(
        isActive = isLive,
        glowColor = if (isLive) EmeraldLive else NeonEmber,
        containerColor = SurfaceDark,
        cornerRadius = 16.dp,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("tournament_card_${tournament.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isLive) {
                FireShimmerSweep(modifier = Modifier.matchParentSize(), color = EmeraldLive)
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = NeonEmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tournament.mode.uppercase(),
                            color = NeonEmber,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isFull && tournament.status in listOf("upcoming", "live")) {
                            StatusPill("full")
                        }
                        if (isLive) {
                            FireLivePulseBadge(label = "LIVE", color = EmeraldLive)
                        } else {
                            StatusPill(tournament.status)
                        }
                    }
                }
                Text(
                    text = tournament.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Start: ${tournament.startAt.formatShort()}  •  Slots: ${tournament.registeredCount}/${tournament.slots}${if (isFull) " (FULL)" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isFull) CrimsonAlert else TextSecondary
                )
                val fillProgress = if (tournament.slots > 0) {
                    (tournament.registeredCount.toFloat() / tournament.slots.toFloat()).coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { fillProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = when {
                        isFull -> CrimsonAlert
                        fillProgress >= 0.75f -> GoldAccent
                        else -> EmeraldLive
                    },
                    trackColor = BorderSlate
                )
                Text(
                    text = "Prize: ${tournament.prizeInfo}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = GoldAccent
                )
            }
        }
    }
}

@Composable
fun ErrorStateBox(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = CrimsonAlert.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = CrimsonAlert)
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
    }
}
