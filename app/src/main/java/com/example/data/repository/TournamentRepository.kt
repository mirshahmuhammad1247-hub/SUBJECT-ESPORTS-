package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ParticipantPublic
import com.example.data.model.PlayerEntry
import com.example.data.model.Registration
import com.example.data.model.Tournament
import com.example.data.model.TournamentChatMember
import com.example.data.model.TournamentChatMessage
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class TournamentRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeTournaments(): Flow<List<Tournament>> = flow {
        val path = "tournaments"
        db.collection(path)
            .orderBy("startAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeTournament(id: String): Flow<Tournament?> = flow {
        if (id.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "tournaments/$id"
        db.collection("tournaments").document(id)
            .snapshots()
            .map { snap -> snap.toObject(Tournament::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeApprovedParticipants(tournamentId: String): Flow<List<ParticipantPublic>> = flow {
        if (tournamentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "tournaments/$tournamentId/participants"
        db.collection("tournaments").document(tournamentId).collection("participants")
            .snapshots()
            .map { snap -> snap.toObjects(ParticipantPublic::class.java) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeMyRegistrations(uid: String): Flow<List<Registration>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "registrations"
        db.collection(path)
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Registration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<Registration> { it.createdAt?.seconds ?: 0L }
                            .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeAllRegistrations(): Flow<List<Registration>> = flow {
        val path = "registrations"
        db.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(Registration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun registerTeam(
        tournament: Tournament,
        teamName: String,
        phoneNumber: String,
        paymentMethod: String,
        paymentProofBase64: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(tournament.id.isNotBlank()) { "Invalid tournament." }
        require(teamName.trim().length in 1..60) { "Team name must be 1–60 characters." }
        val cleanPhone = phoneNumber.trim()
        require(cleanPhone.length in 7..30) { "Enter a valid phone number (7–30 digits)." }
        val method = paymentMethod.lowercase().takeIf { it in listOf("jazzcash", "easypaisa") } ?: "jazzcash"
        require(paymentProofBase64.isNotBlank() && paymentProofBase64.length <= 450_000) {
            "Please upload a payment screenshot for Admin verification."
        }

        // Guard against any legacy random-ID active registration by this user for this tournament
        val existingActive = db.collection("registrations")
            .whereEqualTo("userId", uid)
            .get()
            .await()
            .documents
            .any {
                it.getString("tournamentId") == tournament.id &&
                    it.getString("status") != "rejected"
            }

        if (existingActive) {
            error("You have already submitted an active registration for this tournament.")
        }

        val deterministicRegId = "${tournament.id}_$uid"
        val tourRef = db.collection("tournaments").document(tournament.id)
        val regRef = db.collection("registrations").document(deterministicRegId)

        db.runTransaction { tx ->
            val tourSnap = tx.get(tourRef)
            if (!tourSnap.exists()) {
                throw IllegalStateException("Tournament no longer exists.")
            }
            val tourStatus = tourSnap.getString("status").orEmpty()
            if (tourStatus !in listOf("upcoming", "live")) {
                throw IllegalStateException("Registrations are closed for this tournament ($tourStatus).")
            }
            val slots = (tourSnap.getLong("slots") ?: 12L).toInt().coerceIn(2, 500)
            val currentCount = (tourSnap.getLong("registeredCount") ?: 0L).toInt().coerceAtLeast(0)
            if (currentCount >= slots) {
                throw IllegalStateException("Tournament is full ($currentCount/$slots teams). Wait for a slot to open if an admin declines a team.")
            }

            val regSnap = tx.get(regRef)
            if (regSnap.exists() && regSnap.getString("status") != "rejected") {
                throw IllegalStateException("You have already submitted an active registration for this tournament.")
            }

            tx.update(tourRef, "registeredCount", currentCount + 1)

            if (regSnap.exists()) {
                tx.update(
                    regRef,
                    mapOf(
                        "tournamentTitle" to tournament.title.take(100),
                        "teamName" to teamName.trim(),
                        "contact" to cleanPhone,
                        "paymentMethod" to method,
                        "paymentProofBase64" to paymentProofBase64,
                        "players" to emptyList<Map<String, String>>(),
                        "status" to "pending",
                        "reviewedBy" to ""
                    )
                )
            } else {
                tx.set(
                    regRef,
                    mapOf(
                        "tournamentId" to tournament.id,
                        "tournamentTitle" to tournament.title.take(100),
                        "userId" to uid,
                        "teamName" to teamName.trim(),
                        "contact" to cleanPhone,
                        "paymentMethod" to method,
                        "paymentProofBase64" to paymentProofBase64,
                        "players" to emptyList<Map<String, String>>(),
                        "status" to "pending",
                        "reviewedBy" to "",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            null
        }.await()

        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "registrations")
        Result.failure(e)
    }

    suspend fun saveTournament(t: Tournament): Result<Unit> {
        val adminUid = auth.currentUser?.uid ?: "unauthenticated"
        val isNew = t.id.isBlank()
        val ref = if (isNew) db.collection("tournaments").document() else db.collection("tournaments").document(t.id)
        return try {
            val uid = requireUserId()
            require(t.title.trim().length in 2..100) { "Title must be 2–100 characters." }
            require(t.mode.trim().length in 2..40) { "Mode must be 2–40 characters." }
            require(t.slots in 2..500) { "Slots must be between 2 and 500." }

            val startTs = t.startAt ?: Timestamp(Date(System.currentTimeMillis() + 24L * 3600_000L))
            if (isNew) {
                ref.set(
                    mapOf(
                        "title" to t.title.trim(),
                        "description" to t.description.trim().take(1000),
                        "mode" to t.mode.trim(),
                        "startAt" to startTs,
                        "slots" to t.slots,
                        "registeredCount" to 0,
                        "entryRules" to t.entryRules.trim().take(300),
                        "prizeInfo" to t.prizeInfo.trim().take(300),
                        "rules" to t.rules.trim().take(2000),
                        "status" to t.status,
                        "createdBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to t.title.trim(),
                        "description" to t.description.trim().take(1000),
                        "mode" to t.mode.trim(),
                        "startAt" to startTs,
                        "slots" to t.slots,
                        "entryRules" to t.entryRules.trim().take(300),
                        "prizeInfo" to t.prizeInfo.trim().take(300),
                        "rules" to t.rules.trim().take(2000),
                        "status" to t.status
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, "tournaments/${ref.id} ($adminUid)")
            Result.failure(e)
        }
    }

    suspend fun deleteTournament(tournamentId: String): Result<Unit> = try {
        requireUserId()
        require(tournamentId.isNotBlank()) { "Invalid tournament ID." }
        db.collection("tournaments").document(tournamentId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "tournaments/$tournamentId")
        Result.failure(e)
    }

    suspend fun reviewRegistration(
        reg: Registration,
        approve: Boolean,
        notifRepo: NotificationRepository
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val newStatus = if (approve) "approved" else "rejected"
        val regRef = db.collection("registrations").document(reg.id)
        val tourRef = db.collection("tournaments").document(reg.tournamentId)
        val participantRef = tourRef.collection("participants").document(reg.id)
        val chatMemberRef = tourRef.collection("chatMembers").document(reg.userId)
        val isDeterministicId = reg.id == "${reg.tournamentId}_${reg.userId}"

        db.runTransaction { tx ->
            val tourSnap = tx.get(tourRef)
            val regSnap = tx.get(regRef)
            val currentStatus = regSnap.getString("status") ?: reg.status
            val slots = (tourSnap.getLong("slots") ?: 12L).toInt().coerceIn(2, 500)
            val currentCount = (tourSnap.getLong("registeredCount") ?: 0L).toInt().coerceAtLeast(0)

            tx.update(regRef, mapOf("status" to newStatus, "reviewedBy" to adminUid))

            if (approve) {
                val needsSlotIncrement = currentStatus == "rejected" || (!isDeterministicId && currentStatus == "pending")
                if (needsSlotIncrement) {
                    if (currentCount >= slots) {
                        throw IllegalStateException("Cannot approve: tournament is already full ($currentCount/$slots).")
                    }
                    tx.update(tourRef, "registeredCount", currentCount + 1)
                }
                tx.set(
                    participantRef,
                    mapOf(
                        "teamName" to reg.teamName.take(60),
                        "players" to reg.players.map { mapOf("ign" to it.ign, "ffUid" to it.ffUid) }
                    )
                )
                tx.set(
                    chatMemberRef,
                    mapOf(
                        "userId" to reg.userId,
                        "teamName" to reg.teamName.take(60),
                        "tournamentId" to reg.tournamentId,
                        "joinedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val hadReservedSlot = (isDeterministicId && currentStatus == "pending") || currentStatus == "approved"
                if (hadReservedSlot && tourSnap.exists()) {
                    tx.update(tourRef, "registeredCount", (currentCount - 1).coerceAtLeast(0))
                }
                tx.delete(participantRef)
                tx.delete(chatMemberRef)
            }
            null
        }.await()

        val title = if (approve) "Tour Chat Unlocked!" else "Registration Declined"
        val body = if (approve) {
            "Team ${reg.teamName} was approved for ${reg.tournamentTitle}! Open Tour Chat for Room ID & updates."
        } else {
            "Team ${reg.teamName} was declined for ${reg.tournamentTitle} and the slot has been freed. Check Admin Support for details."
        }
        notifRepo.sendUserNotification(reg.userId, title, body, "registration", reg.tournamentId)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "registrations/${reg.id}")
        Result.failure(e)
    }

    fun observeMyChatMembership(tournamentId: String, uid: String): Flow<TournamentChatMember?> = flow {
        if (tournamentId.isBlank() || uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "tournaments/$tournamentId/chatMembers/$uid"
        db.collection("tournaments").document(tournamentId)
            .collection("chatMembers").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(TournamentChatMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    fun observeChatMembers(tournamentId: String): Flow<List<TournamentChatMember>> = flow {
        if (tournamentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "tournaments/$tournamentId/chatMembers"
        db.collection("tournaments").document(tournamentId).collection("chatMembers")
            .snapshots()
            .map { snap ->
                snap.toObjects(TournamentChatMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.teamName.lowercase() }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    fun observeTournamentChatMessages(tournamentId: String): Flow<List<TournamentChatMessage>> = flow {
        if (tournamentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "tournaments/$tournamentId/chatMessages"
        db.collection("tournaments").document(tournamentId).collection("chatMessages")
            .snapshots()
            .map { snap ->
                snap.toObjects(TournamentChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<TournamentChatMessage> { it.createdAt?.seconds ?: Long.MAX_VALUE }
                            .thenBy { it.createdAt?.nanoseconds ?: Int.MAX_VALUE }
                    )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun sendTournamentChatMessage(
        tournamentId: String,
        tournamentTitle: String,
        senderName: String,
        title: String,
        text: String,
        pinned: Boolean,
        notifRepo: NotificationRepository
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        require(tournamentId.isNotBlank()) { "Invalid tournament." }
        val trimmedText = text.trim()
        require(trimmedText.length in 1..3000) { "Message must be 1–3000 characters." }

        val tourRef = db.collection("tournaments").document(tournamentId)
        val msgRef = tourRef.collection("chatMessages").document()
        msgRef.set(
            mapOf(
                "tournamentId" to tournamentId,
                "senderId" to adminUid,
                "senderName" to senderName.trim().ifBlank { "Admin" }.take(60),
                "title" to title.trim().take(100),
                "text" to trimmedText,
                "pinned" to pinned,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val members = tourRef.collection("chatMembers").get().await()
            .toObjects(TournamentChatMember::class.java)
        val notifTitle = if (title.isNotBlank()) "${tournamentTitle}: ${title.trim()}" else "Team Room: $tournamentTitle"
        members.forEach { member ->
            notifRepo.sendUserNotification(
                userId = member.userId,
                title = notifTitle.take(140),
                body = trimmedText.take(200),
                notifType = "team_chat",
                referenceId = tournamentId
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "tournaments/$tournamentId/chatMessages")
        Result.failure(e)
    }

    suspend fun toggleTournamentChatPin(tournamentId: String, messageId: String, pinned: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("tournaments").document(tournamentId)
            .collection("chatMessages").document(messageId)
            .update("pinned", pinned).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "tournaments/$tournamentId/chatMessages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteTournamentChatMessage(tournamentId: String, messageId: String): Result<Unit> = try {
        requireUserId()
        db.collection("tournaments").document(tournamentId)
            .collection("chatMessages").document(messageId)
            .delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "tournaments/$tournamentId/chatMessages/$messageId")
        Result.failure(e)
    }

    suspend fun syncApprovedChatMembers(tournamentId: String): Result<Int> = try {
        requireUserId()
        if (tournamentId.isBlank()) return Result.success(0)
        val approvedRegs = db.collection("registrations")
            .whereEqualTo("tournamentId", tournamentId)
            .get()
            .await()
            .toObjects(Registration::class.java)
            .filter { it.status == "approved" }

        if (approvedRegs.isEmpty()) return Result.success(0)

        val tourRef = db.collection("tournaments").document(tournamentId)
        val existingIds = tourRef.collection("chatMembers").get().await().documents.map { it.id }.toSet()
        val missing = approvedRegs.filter { it.userId.isNotBlank() && it.userId !in existingIds }
        if (missing.isEmpty()) return Result.success(0)

        val batch = db.batch()
        missing.forEach { reg ->
            val ref = tourRef.collection("chatMembers").document(reg.userId)
            batch.set(
                ref,
                mapOf(
                    "userId" to reg.userId,
                    "teamName" to reg.teamName.take(60),
                    "tournamentId" to tournamentId,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Result.success(missing.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "tournaments/$tournamentId/chatMembers")
        Result.failure(e)
    }
}
