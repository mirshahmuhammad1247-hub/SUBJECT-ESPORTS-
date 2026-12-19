package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Announcement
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

class AnnouncementRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeMainGc(): Flow<List<Announcement>> = flow {
        val path = "announcements"
        db.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<Announcement> { it.pinned }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                            .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    )
            }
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

    suspend fun postAnnouncement(
        title: String,
        body: String,
        pinned: Boolean,
        notifRepo: NotificationRepository
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        require(title.trim().length in 1..140) { "Title must be 1–140 characters." }
        require(body.trim().length in 1..3000) { "Body must be 1–3000 characters." }

        val ref = db.collection("announcements").document()
        ref.set(
            mapOf(
                "title" to title.trim(),
                "body" to body.trim(),
                "pinned" to pinned,
                "postType" to "announcement",
                "tournamentId" to "",
                "createdBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        notifRepo.sendTopicNotification(
            topic = "main_gc",
            title = title.trim(),
            body = body.trim().take(140),
            notifType = "announcement",
            referenceId = ref.id
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "announcements")
        Result.failure(e)
    }

    suspend fun togglePin(id: String, pinned: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("announcements").document(id).update("pinned", pinned).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "announcements/$id")
        Result.failure(e)
    }

    suspend fun deleteAnnouncement(id: String): Result<Unit> = try {
        requireUserId()
        db.collection("announcements").document(id).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "announcements/$id")
        Result.failure(e)
    }

    suspend fun reportPost(targetId: String, reason: String): Result<Unit> = try {
        val uid = requireUserId()
        require(reason.trim().length in 3..500) { "Reason must be 3–500 characters." }
        db.collection("reports").document().set(
            mapOf(
                "reporterId" to uid,
                "targetType" to "announcement",
                "targetId" to targetId,
                "reason" to reason.trim(),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reports")
        Result.failure(e)
    }
}
