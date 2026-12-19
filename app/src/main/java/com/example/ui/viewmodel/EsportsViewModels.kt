package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.*
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "EsportsVM"
private const val STOP_TIMEOUT_MS = 5000L

private fun <T> Flow<T>.toUiState(scope: kotlinx.coroutines.CoroutineScope, label: String): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Stream failure ($label)", root)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load $label"))
        }
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

class MainViewModel(
    databaseId: String,
    val currentUserId: String
) : ViewModel() {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)
    val authRepo = AuthRepository(db)
    val tournamentRepo = TournamentRepository(db)
    val supportRepo = SupportAiRepository(db)
    val announcementRepo = AnnouncementRepository(db)
    val notifRepo = NotificationRepository(db)
    val adminRepo = AdminRepository(db)

    init {
        viewModelScope.launch {
            authRepo.ensureCurrentUserProfile()
        }
    }

    val profileState: StateFlow<UiState<UserProfile?>> =
        authRepo.observeProfile(currentUserId).toUiState(viewModelScope, "profile")

    val tournamentsState: StateFlow<UiState<List<Tournament>>> =
        tournamentRepo.observeTournaments().toUiState(viewModelScope, "tournaments")

    val myRegistrationsState: StateFlow<UiState<List<Registration>>> =
        tournamentRepo.observeMyRegistrations(currentUserId).toUiState(viewModelScope, "registrations")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        announcementRepo.observeMainGc().toUiState(viewModelScope, "announcements")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        notifRepo.observeMyNotifications(currentUserId).toUiState(viewModelScope, "notifications")

    val mySupportThreadsState: StateFlow<UiState<List<SupportThread>>> =
        supportRepo.observePlayerThreads(currentUserId).toUiState(viewModelScope, "supportThreads")

    val scrimScheduleState: StateFlow<UiState<ScrimSchedule>> =
        adminRepo.observeSchedule().toUiState(viewModelScope, "scrimSchedule")

    val paymentConfigState: StateFlow<UiState<PaymentConfig>> =
        adminRepo.observePaymentConfig().toUiState(viewModelScope, "paymentConfig")

    val sponsorsState: StateFlow<UiState<List<SponsorBanner>>> =
        adminRepo.observeSponsors().toUiState(viewModelScope, "sponsors")

    // Free Floating AI Bubble State
    private val _bubbleMessages = MutableStateFlow<List<BubbleChatMessage>>(emptyList())
    val bubbleMessages: StateFlow<List<BubbleChatMessage>> = _bubbleMessages.asStateFlow()

    private val _bubbleLoading = MutableStateFlow(false)
    val bubbleLoading: StateFlow<Boolean> = _bubbleLoading.asStateFlow()

    private val _bubbleError = MutableStateFlow<String?>(null)
    val bubbleError: StateFlow<String?> = _bubbleError.asStateFlow()

    private var bubbleStreamJob: Job? = null

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun showMessage(msg: String) {
        _actionMessage.value = msg
    }

    fun clearBubbleChat() {
        bubbleStreamJob?.cancel()
        _bubbleMessages.value = emptyList()
        _bubbleLoading.value = false
        _bubbleError.value = null
    }

    fun sendBubblePrompt(text: String) {
        val clean = text.trim()
        if (clean.isBlank() || _bubbleLoading.value) return
        val historySnapshot = _bubbleMessages.value
        val userMsg = BubbleChatMessage(id = UUID.randomUUID().toString(), isUser = true, text = clean)
        val aiId = UUID.randomUUID().toString()
        val placeholderAi = BubbleChatMessage(id = aiId, isUser = false, text = "", isStreaming = true)

        _bubbleMessages.value = historySnapshot + userMsg + placeholderAi
        _bubbleLoading.value = true
        _bubbleError.value = null

        bubbleStreamJob?.cancel()
        bubbleStreamJob = viewModelScope.launch {
            try {
                var gotText = false
                supportRepo.streamQuickBubbleReply(historySnapshot, clean).collect { partial ->
                    if (partial.isNotBlank()) {
                        gotText = true
                        _bubbleMessages.update { list ->
                            list.map { if (it.id == aiId) it.copy(text = partial, isStreaming = true) else it }
                        }
                    }
                }
                _bubbleMessages.update { list ->
                    list.map {
                        if (it.id == aiId) {
                            it.copy(
                                text = if (gotText) it.text else "Ask me anything about tournaments, JazzCash/Easypaisa payments, or scrims!",
                                isStreaming = false
                            )
                        } else it
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Bubble AI failed", e)
                _bubbleMessages.update { list -> list.filterNot { it.id == aiId && it.text.isBlank() } }
                _bubbleError.value = e.localizedMessage ?: "AI is temporarily unavailable."
            } finally {
                _bubbleLoading.value = false
            }
        }
    }

    fun observeTournament(id: String): Flow<Tournament?> =
        tournamentRepo.observeTournament(id).catch { e ->
            if (e is CancellationException) throw e
            emit(null)
        }

    fun observeApprovedParticipants(tournamentId: String): Flow<List<ParticipantPublic>> =
        tournamentRepo.observeApprovedParticipants(tournamentId).catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }

    fun observeSupportMessages(threadId: String, isAdmin: Boolean): Flow<List<SupportMessage>> =
        supportRepo.observeMessages(threadId, currentUserId, isAdmin).catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }

    fun observeMyChatMembership(tournamentId: String): Flow<TournamentChatMember?> =
        tournamentRepo.observeMyChatMembership(tournamentId, currentUserId).catch { e ->
            if (e is CancellationException) throw e
            emit(null)
        }

    fun observeTournamentChatMessages(tournamentId: String): Flow<List<TournamentChatMessage>> =
        tournamentRepo.observeTournamentChatMessages(tournamentId).catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }

    suspend fun saveProfile(
        displayName: String,
        ign: String,
        ffUid: String,
        region: String,
        teamName: String
    ): Result<Unit> = authRepo.updateProfile(displayName, ign, ffUid, region, teamName)

    suspend fun registerTeam(
        tournament: Tournament,
        teamName: String,
        phoneNumber: String,
        paymentMethod: String,
        paymentProofBase64: String
    ): Result<Unit> = tournamentRepo.registerTeam(
        tournament = tournament,
        teamName = teamName,
        phoneNumber = phoneNumber,
        paymentMethod = paymentMethod,
        paymentProofBase64 = paymentProofBase64
    )

    suspend fun createSupportThread(userIgn: String, subject: String, body: String): Result<String> =
        supportRepo.createThreadAndSend(userIgn, subject, body)

    suspend fun sendSupportMessage(threadId: String, text: String): Result<Unit> =
        supportRepo.sendPlayerMessageAndAutoReply(threadId, text)

    suspend fun markNotificationRead(id: String) {
        notifRepo.markRead(id)
    }

    suspend fun markAllNotificationsRead(list: List<AppNotification>): Result<Int> =
        notifRepo.markAllRead(list)

    suspend fun reportPost(announcementId: String, reason: String): Result<Unit> =
        announcementRepo.reportPost(announcementId, reason)

    suspend fun deleteAccount(): Result<Unit> = withContext(NonCancellable) {
        authRepo.deleteAccount()
    }
}

class AdminViewModel(
    databaseId: String,
    val currentUserId: String
) : ViewModel() {

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)
    val tournamentRepo = TournamentRepository(db)
    val supportRepo = SupportAiRepository(db)
    val announcementRepo = AnnouncementRepository(db)
    val notifRepo = NotificationRepository(db)
    val adminRepo = AdminRepository(db)

    private val _stats = MutableStateFlow<UiState<AdminDashboardStats>>(UiState.Loading)
    val stats: StateFlow<UiState<AdminDashboardStats>> = _stats.asStateFlow()

    val allRegistrations: StateFlow<UiState<List<Registration>>> =
        tournamentRepo.observeAllRegistrations().toUiState(viewModelScope, "allRegistrations")

    val allThreads: StateFlow<UiState<List<SupportThread>>> =
        supportRepo.observeAllThreads().toUiState(viewModelScope, "allSupportThreads")

    val faqs: StateFlow<UiState<List<FaqEntry>>> =
        adminRepo.observeFaqs().toUiState(viewModelScope, "faqs")

    val users: StateFlow<UiState<List<UserProfile>>> =
        adminRepo.observeUsers().toUiState(viewModelScope, "users")

    val adminInvites: StateFlow<UiState<List<AdminInvite>>> =
        adminRepo.observeAdminInvites().toUiState(viewModelScope, "adminInvites")

    val sponsors: StateFlow<UiState<List<SponsorBanner>>> =
        adminRepo.observeSponsors().toUiState(viewModelScope, "sponsors")

    val paymentConfig: StateFlow<UiState<PaymentConfig>> =
        adminRepo.observePaymentConfig().toUiState(viewModelScope, "paymentConfig")

    val scrimLogs: StateFlow<UiState<List<ScrimLog>>> =
        adminRepo.observeScrimLogs().toUiState(viewModelScope, "scrimLogs")

    val auditLogs: StateFlow<UiState<List<AuditLog>>> =
        adminRepo.observeAuditLogs().toUiState(viewModelScope, "auditLogs")

    val reports: StateFlow<UiState<List<ReportItem>>> =
        adminRepo.observeReports().toUiState(viewModelScope, "reports")

    fun refreshStats() {
        viewModelScope.launch {
            _stats.value = UiState.Loading
            adminRepo.fetchDashboardStats()
                .onSuccess { _stats.value = UiState.Success(it) }
                .onFailure { _stats.value = UiState.Error(it.localizedMessage ?: "Failed to load stats") }
        }
    }

    fun observeThreadMessages(threadId: String): Flow<List<SupportMessage>> =
        supportRepo.observeMessages(threadId, currentUserId, isAdmin = true).catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }

    fun observeChatMembers(tournamentId: String): Flow<List<TournamentChatMember>> =
        tournamentRepo.observeChatMembers(tournamentId).catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }

    fun observeTournamentChatMessages(tournamentId: String): Flow<List<TournamentChatMessage>> =
        tournamentRepo.observeTournamentChatMessages(tournamentId).catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }
}
