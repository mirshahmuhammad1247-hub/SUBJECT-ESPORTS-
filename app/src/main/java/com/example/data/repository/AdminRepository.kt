package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminDashboardStats
import com.example.data.model.AdminInvite
import com.example.data.model.AuditLog
import com.example.data.model.FaqEntry
import com.example.data.model.PaymentConfig
import com.example.data.model.ReportItem
import com.example.data.model.ScrimLog
import com.example.data.model.ScrimSchedule
import com.example.data.model.SponsorBanner
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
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

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    suspend fun fetchDashboardStats(): Result<AdminDashboardStats> = try {
        requireUserId()
        val users = db.collection("users").get().await().size()
        val tournaments = db.collection("tournaments").get().await().size()
        val pendingRegs = db.collection("registrations").whereEqualTo("status", "pending").get().await().size()
        val unreadSupport = db.collection("supportThreads").whereEqualTo("unreadByAdmin", true).get().await().size()
        val activeSchedules = db.collection("schedules").whereEqualTo("active", true).get().await().size()
        Result.success(AdminDashboardStats(users, tournaments, pendingRegs, unreadSupport, activeSchedules))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "adminDashboardStats")
        Result.failure(e)
    }

    fun observeUsers(): Flow<List<UserProfile>> = flow {
        val path = "users"
        db.collection(path)
            .snapshots()
            .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun setUserModeration(targetUid: String, banned: Boolean, muted: Boolean): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("users").document(targetUid).update(
            mapOf(
                "banned" to banned,
                "muted" to muted,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit(adminUid, "USER_MODERATION", targetUid, "banned=$banned, muted=$muted")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
        Result.failure(e)
    }

    suspend fun setUserRole(targetUid: String, role: String): Result<Unit> = try {
        val adminUid = requireUserId()
        require(role in listOf("player", "admin"))
        db.collection("users").document(targetUid).update(
            mapOf(
                "role" to role,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit(adminUid, "ROLE_CHANGE", targetUid, "role=$role")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
        Result.failure(e)
    }

    fun observeSchedule(): Flow<ScrimSchedule> = flow {
        val path = "schedules/dailyScrimsMain"
        db.collection("schedules").document("dailyScrimsMain")
            .snapshots()
            .map { snap -> snap.toObject(ScrimSchedule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: ScrimSchedule() }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun saveSchedule(schedule: ScrimSchedule): Result<Unit> = try {
        val adminUid = requireUserId()
        val payload = mapOf(
            "scheduleType" to "dailyScrims",
            "template" to schedule.template.trim().take(1000),
            "time" to schedule.time.trim().take(10),
            "timezone" to schedule.timezone.trim().take(60),
            "days" to schedule.days.take(7),
            "tournamentId" to schedule.tournamentId.trim().take(128),
            "active" to schedule.active,
            "lastRunAt" to schedule.lastRunAt,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("schedules").document("dailyScrimsMain").set(payload).await()
        logAudit(adminUid, "UPDATE_SCRIM_SCHEDULE", "dailyScrimsMain", "active=${schedule.active}, time=${schedule.time}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "schedules/dailyScrimsMain")
        Result.failure(e)
    }

    fun observeScrimLogs(): Flow<List<ScrimLog>> = flow {
        val path = "scrimLogs"
        db.collection(path)
            .orderBy("executedAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snap -> snap.toObjects(ScrimLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    fun observeFaqs(): Flow<List<FaqEntry>> = flow {
        val path = "faqKnowledgeBase"
        db.collection(path)
            .snapshots()
            .map { snap -> snap.toObjects(FaqEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun saveFaq(faq: FaqEntry): Result<Unit> {
        val ref = if (faq.id.isBlank()) db.collection("faqKnowledgeBase").document()
        else db.collection("faqKnowledgeBase").document(faq.id)
        return try {
            requireUserId()
            require(faq.question.trim().length in 2..300) { "Question must be 2–300 characters." }
            require(faq.answer.trim().length in 2..1500) { "Answer must be 2–1500 characters." }
            ref.set(
                mapOf(
                    "question" to faq.question.trim(),
                    "answer" to faq.answer.trim(),
                    "category" to faq.category.trim().ifBlank { "General" }.take(50),
                    "active" to faq.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "faqKnowledgeBase/${ref.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteFaq(id: String): Result<Unit> = try {
        requireUserId()
        db.collection("faqKnowledgeBase").document(id).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "faqKnowledgeBase/$id")
        Result.failure(e)
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val path = "auditLogs"
        db.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { snap -> snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    fun observeReports(): Flow<List<ReportItem>> = flow {
        val path = "reports"
        db.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { snap -> snap.toObjects(ReportItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun resolveReport(reportId: String, status: String): Result<Unit> = try {
        val adminUid = requireUserId()
        require(status in listOf("open", "resolved", "dismissed"))
        db.collection("reports").document(reportId).update("status", status).await()
        logAudit(adminUid, "REPORT_STATUS", reportId, "status=$status")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
        Result.failure(e)
    }

    suspend fun logAudit(actorId: String, action: String, target: String, details: String) {
        runCatching {
            db.collection("auditLogs").document().set(
                mapOf(
                    "actorId" to actorId.take(128),
                    "action" to action.take(80),
                    "target" to target.take(128),
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observePaymentConfig(): Flow<PaymentConfig> = flow {
        val path = "appConfig/payment"
        db.collection("appConfig").document("payment")
            .snapshots()
            .map { snap -> snap.toObject(PaymentConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: PaymentConfig() }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                throw error
            }
            .collect { emit(it) }
    }

    suspend fun savePaymentConfig(config: PaymentConfig): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("appConfig").document("payment").set(
            mapOf(
                "jazzCashNumber" to config.jazzCashNumber.trim().take(30),
                "jazzCashName" to config.jazzCashName.trim().take(80),
                "easypaisaNumber" to config.easypaisaNumber.trim().take(30),
                "easypaisaName" to config.easypaisaName.trim().take(80),
                "entryFeeNote" to config.entryFeeNote.trim().take(140),
                "instructions" to config.instructions.trim().take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit(adminUid, "UPDATE_PAYMENT_CONFIG", "appConfig/payment", "JazzCash=${config.jazzCashNumber}, Easypaisa=${config.easypaisaNumber}")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "appConfig/payment")
        Result.failure(e)
    }

    fun observeSponsors(): Flow<List<SponsorBanner>> = flow {
        val path = "sponsors"
        db.collection(path)
            .snapshots()
            .map { snap ->
                snap.toObjects(SponsorBanner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<SponsorBanner> { it.orderIndex }.thenByDescending { it.createdAt?.seconds ?: 0L })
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

    suspend fun saveSponsor(sponsor: SponsorBanner): Result<Unit> {
        val ref = if (sponsor.id.isBlank()) db.collection("sponsors").document()
        else db.collection("sponsors").document(sponsor.id)
        return try {
            val adminUid = requireUserId()
            require(sponsor.brandName.trim().length in 1..80) { "Sponsor name must be 1–80 characters." }
            require(sponsor.imageBase64.length <= 450_000) { "Sponsor image is too large." }
            if (sponsor.id.isBlank()) {
                ref.set(
                    mapOf(
                        "brandName" to sponsor.brandName.trim().take(80),
                        "tagline" to sponsor.tagline.trim().take(180),
                        "badgeText" to sponsor.badgeText.trim().ifBlank { "SPONSOR" }.take(30),
                        "linkUrl" to sponsor.linkUrl.trim().take(300),
                        "imageBase64" to sponsor.imageBase64,
                        "orderIndex" to sponsor.orderIndex.coerceIn(0, 500),
                        "active" to sponsor.active,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "brandName" to sponsor.brandName.trim().take(80),
                        "tagline" to sponsor.tagline.trim().take(180),
                        "badgeText" to sponsor.badgeText.trim().ifBlank { "SPONSOR" }.take(30),
                        "linkUrl" to sponsor.linkUrl.trim().take(300),
                        "imageBase64" to sponsor.imageBase64,
                        "orderIndex" to sponsor.orderIndex.coerceIn(0, 500),
                        "active" to sponsor.active
                    )
                ).await()
            }
            logAudit(adminUid, "SAVE_SPONSOR", ref.id, sponsor.brandName.trim())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "sponsors/${ref.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteSponsor(id: String): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("sponsors").document(id).delete().await()
        logAudit(adminUid, "DELETE_SPONSOR", id, "deleted")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "sponsors/$id")
        Result.failure(e)
    }

    fun observeAdminInvites(): Flow<List<AdminInvite>> = flow {
        val path = "adminInvites"
        db.collection(path)
            .snapshots()
            .map { snap -> snap.toObjects(AdminInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun addAdminInvite(email: String): Result<Unit> = try {
        val adminUid = requireUserId()
        val normalized = email.trim().lowercase()
        require(normalized.contains("@") && normalized.length in 3..120) { "Enter a valid Gmail/email address." }
        db.collection("adminInvites").document(normalized).set(
            mapOf(
                "email" to normalized,
                "addedBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        // If user already exists, upgrade their user doc immediately too
        runCatching {
            val matching = db.collection("users").whereEqualTo("email", email.trim()).get().await()
            matching.documents.forEach { doc ->
                doc.reference.update(mapOf("role" to "admin", "updatedAt" to FieldValue.serverTimestamp())).await()
            }
        }
        logAudit(adminUid, "ADD_ADMIN_INVITE", normalized, "granted admin access")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "adminInvites/$email")
        Result.failure(e)
    }

    suspend fun removeAdminInvite(emailKey: String): Result<Unit> = try {
        val adminUid = requireUserId()
        db.collection("adminInvites").document(emailKey.trim().lowercase()).delete().await()
        logAudit(adminUid, "REMOVE_ADMIN_INVITE", emailKey, "revoked invite")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "adminInvites/$emailKey")
        Result.failure(e)
    }
}
