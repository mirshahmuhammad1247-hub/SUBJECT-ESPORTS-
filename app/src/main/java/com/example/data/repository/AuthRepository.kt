package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAIL
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun signInWithGoogleToken(idToken: String): Result<UserProfile> = try {
        val cred = GoogleAuthProvider.getCredential(idToken, null)
        val res = auth.signInWithCredential(cred).await()
        val user = res.user ?: error("Google authentication returned no user.")
        val profile = ensureUserDocument(
            uid = user.uid,
            email = user.email.orEmpty(),
            displayName = user.displayName ?: "Player"
        )
        Result.success(profile)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid ?: "unknown"}")
        Result.failure(e)
    }

    suspend fun ensureCurrentUserProfile(): Result<UserProfile> = try {
        val user = auth.currentUser ?: error("User is not signed in.")
        val profile = ensureUserDocument(
            uid = user.uid,
            email = user.email.orEmpty(),
            displayName = user.displayName ?: "Player"
        )
        Result.success(profile)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid ?: "unknown"}")
        Result.failure(e)
    }

    private suspend fun ensureUserDocument(
        uid: String,
        email: String,
        displayName: String
    ): UserProfile {
        val ref = db.collection("users").document(uid)
        val snap = ref.get().await()
        val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrDefault("")
        val normalizedEmail = email.trim().lowercase()
        val isVerifiedBootstrapped = email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && auth.currentUser?.isEmailVerified == true
        val isInvitedAdmin = if (normalizedEmail.isNotBlank() && auth.currentUser?.isEmailVerified == true) {
            runCatching {
                db.collection("adminInvites").document(normalizedEmail).get().await().exists()
            }.getOrDefault(false)
        } else {
            false
        }
        val shouldBeAdmin = isVerifiedBootstrapped || isInvitedAdmin

        if (!snap.exists()) {
            val initialRole = if (shouldBeAdmin) "admin" else "player"
            val payload = mapOf(
                "uid" to uid,
                "role" to initialRole,
                "displayName" to displayName.take(60),
                "email" to email.take(120),
                "ign" to "",
                "ffUid" to "",
                "region" to "Asia / PK",
                "teamName" to "",
                "fcmToken" to token.take(512),
                "banned" to false,
                "muted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            return UserProfile(
                id = uid,
                uid = uid,
                role = initialRole,
                displayName = displayName.take(60),
                email = email.take(120),
                fcmToken = token.take(512)
            )
        }
        val current = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: UserProfile(id = uid, uid = uid, displayName = displayName, email = email)
        val updates = mutableMapOf<String, Any>()
        if (token.isNotBlank() && token != current.fcmToken) {
            updates["fcmToken"] = token.take(512)
        }
        if (shouldBeAdmin && current.role != "admin") {
            updates["role"] = "admin"
        }
        if (updates.isNotEmpty()) {
            updates["updatedAt"] = FieldValue.serverTimestamp()
            ref.update(updates).await()
        }
        return if (shouldBeAdmin && current.role != "admin") current.copy(role = "admin") else current
    }

    suspend fun updateProfile(
        displayName: String,
        ign: String,
        ffUid: String,
        region: String,
        teamName: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val validUid = requireUserId()
            require(displayName.trim().length <= 60) { "Display name must be 60 characters or fewer." }
            require(ign.trim().length <= 40) { "Free Fire IGN must be 40 characters or fewer." }
            require(ffUid.trim().length <= 30) { "Free Fire UID must be 30 characters or fewer." }
            db.collection("users").document(validUid).update(
                mapOf(
                    "displayName" to displayName.trim(),
                    "ign" to ign.trim(),
                    "ffUid" to ffUid.trim(),
                    "region" to region.trim().take(40),
                    "teamName" to teamName.trim().take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val user = auth.currentUser ?: error("Not signed in")
            db.collection("users").document(user.uid).delete().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
