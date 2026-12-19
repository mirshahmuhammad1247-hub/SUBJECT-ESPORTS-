package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val APP_DISCLAIMER =
    "Unofficial Free Fire community app. Subject Esports is not affiliated with, endorsed by, or sponsored by Garena or Free Fire."

const val BOOTSTRAPPED_ADMIN_EMAIL = "mirshahmuhammad1247@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val role: String = "player",
    val displayName: String = "",
    val email: String = "",
    val ign: String = "",
    val ffUid: String = "",
    val region: String = "Asia / PK",
    val teamName: String = "",
    val fcmToken: String = "",
    val banned: Boolean = false,
    val muted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveAdmin: Boolean
        get() = !banned && (role == "admin" || email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true))
    val profileComplete: Boolean
        get() = ign.isNotBlank() && ffUid.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class Tournament(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val mode: String = "Squad BR",
    val startAt: Timestamp? = null,
    val slots: Int = 12,
    val registeredCount: Int = 0,
    val entryRules: String = "JazzCash / Easypaisa entry • Upload payment screenshot for Admin approval",
    val prizeInfo: String = "Community Championship Trophy & Custom Room Finals",
    val rules: String = "No hacks, mods, teaming, or unauthorized emulators. Respect admins.",
    val status: String = "upcoming",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerEntry(
    val ign: String = "",
    val ffUid: String = ""
)

@Keep
@IgnoreExtraProperties
data class Registration(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val tournamentTitle: String = "",
    val userId: String = "",
    val teamName: String = "",
    val contact: String = "",
    val paymentMethod: String = "jazzcash",
    val paymentProofBase64: String = "",
    val players: List<PlayerEntry> = emptyList(),
    val status: String = "pending",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentConfig(
    @DocumentId val id: String = "payment",
    val jazzCashNumber: String = "",
    val jazzCashName: String = "",
    val easypaisaNumber: String = "",
    val easypaisaName: String = "",
    val entryFeeNote: String = "Pay tournament fee & upload screenshot to get approved.",
    val instructions: String = "Send exact fee to JazzCash or Easypaisa below, then attach your payment screenshot.",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SponsorBanner(
    @DocumentId val id: String = "",
    val brandName: String = "",
    val tagline: String = "",
    val badgeText: String = "OFFICIAL SPONSOR",
    val linkUrl: String = "",
    val imageBase64: String = "",
    val orderIndex: Int = 0,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminInvite(
    @DocumentId val id: String = "",
    val email: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class BubbleChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class ParticipantPublic(
    @DocumentId val id: String = "",
    val teamName: String = "",
    val players: List<PlayerEntry> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class SupportThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userIgn: String = "",
    val subject: String = "",
    val status: String = "open",
    val priority: String = "normal",
    val classification: String = "FAQ_ANSWERABLE",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val aiSummary: String = "",
    val aiDraftReply: String = "",
    val unreadByAdmin: Boolean = false,
    val unreadByPlayer: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class SupportMessage(
    @DocumentId val id: String = "",
    val threadId: String = "",
    val threadOwnerId: String = "",
    val senderId: String = "",
    val senderRole: String = "player",
    val text: String = "",
    val aiGenerated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val pinned: Boolean = false,
    val postType: String = "announcement",
    val tournamentId: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScrimSchedule(
    @DocumentId val id: String = "dailyScrimsMain",
    val scheduleType: String = "dailyScrims",
    val template: String = "DAILY SCRIMS OPEN! Room ID & Pass drop 15 mins before {time}. Linked Event: {tournamentLink}",
    val time: String = "20:00",
    val timezone: String = "Asia/Karachi",
    val days: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"),
    val tournamentId: String = "",
    val active: Boolean = true,
    val lastRunAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScrimLog(
    @DocumentId val id: String = "",
    val scheduleId: String = "",
    val status: String = "",
    val message: String = "",
    @ServerTimestamp val executedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FaqEntry(
    @DocumentId val id: String = "",
    val question: String = "",
    val answer: String = "",
    val category: String = "General",
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val notifType: String = "general",
    val referenceId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val action: String = "",
    val target: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportItem(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val reason: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class AdminDashboardStats(
    val totalUsers: Int = 0,
    val totalTournaments: Int = 0,
    val pendingRegistrations: Int = 0,
    val unreadSupportCount: Int = 0,
    val activeSchedules: Int = 0
)

@Keep
@IgnoreExtraProperties
data class TournamentChatMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val teamName: String = "",
    val tournamentId: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TournamentChatMessage(
    @DocumentId val id: String = "",
    val tournamentId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val title: String = "",
    val text: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)
