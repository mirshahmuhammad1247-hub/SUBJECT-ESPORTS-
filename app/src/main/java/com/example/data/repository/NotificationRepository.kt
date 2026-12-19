package com.example.data.repository

import com.example.BuildConfig
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppNotification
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

class NotificationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val http: OkHttpClient = OkHttpClient()
) {
    fun observeMyNotifications(uid: String): Flow<List<AppNotification>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "notifications"
        db.collection(path)
            .whereIn("userId", listOf(uid, "ALL"))
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<AppNotification> { it.createdAt?.seconds ?: 0L }
                            .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    )
                    .take(50)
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

    suspend fun markRead(notifId: String): Result<Unit> = try {
        require(notifId.isNotBlank())
        db.collection("notifications").document(notifId).update("read", true).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/$notifId")
        Result.failure(e)
    }

    suspend fun markAllRead(notifications: List<AppNotification>): Result<Int> = try {
        val uid = auth.currentUser?.uid ?: return Result.success(0)
        val targets = notifications.filter { it.userId == uid && !it.read && it.id.isNotBlank() }
        if (targets.isEmpty()) return Result.success(0)
        val batch = db.batch()
        targets.forEach { n ->
            batch.update(db.collection("notifications").document(n.id), "read", true)
        }
        batch.commit().await()
        Result.success(targets.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications")
        Result.failure(e)
    }

    suspend fun sendUserNotification(
        userId: String,
        title: String,
        body: String,
        notifType: String,
        referenceId: String
    ): Result<Unit> = try {
        val docRef = db.collection("notifications").document()
        docRef.set(
            mapOf(
                "userId" to userId,
                "title" to title.take(140),
                "body" to body.take(500),
                "notifType" to notifType.take(40),
                "referenceId" to referenceId.take(128),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        dispatchRemotePush(mapOf("userId" to userId, "title" to title, "body" to body, "type" to notifType))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }

    suspend fun sendTopicNotification(
        topic: String,
        title: String,
        body: String,
        notifType: String,
        referenceId: String
    ): Result<Unit> = try {
        val docRef = db.collection("notifications").document()
        docRef.set(
            mapOf(
                "userId" to "ALL",
                "title" to title.take(140),
                "body" to body.take(500),
                "notifType" to notifType.take(40),
                "referenceId" to referenceId.take(128),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        dispatchRemotePush(mapOf("topic" to topic, "title" to title, "body" to body, "type" to notifType))
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }

    private suspend fun dispatchRemotePush(payload: Map<String, String>) = withContext(Dispatchers.IO) {
        val url = BuildConfig.PUSH_DISPATCH_URL
        if (url.isBlank()) return@withContext
        val idToken = auth.currentUser?.getIdToken(false)?.await()?.token ?: return@withContext
        val json = JSONObject(payload).toString()
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $idToken")
            .post(json.toRequestBody("application/json".toMediaType()))
            .build()
        runCatching { http.newCall(request).execute().close() }
    }
}
