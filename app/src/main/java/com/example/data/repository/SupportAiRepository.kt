package com.example.data.repository

import android.util.Log
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.BubbleChatMessage
import com.example.data.model.FaqEntry
import com.example.data.model.PaymentConfig
import com.example.data.model.SupportMessage
import com.example.data.model.SupportThread
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class SupportAiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val structuredSchema = Schema.obj(
        properties = mapOf(
            "classification" to Schema.enumeration(listOf("FAQ_ANSWERABLE", "NEEDS_ADMIN", "URGENT")),
            "priority" to Schema.enumeration(listOf("normal", "high", "urgent")),
            "playerReply" to Schema.string(description = "Concise reply shown directly to the player"),
            "adminDraftReply" to Schema.string(description = "Suggested reply draft for human admin review"),
            "aiSummary" to Schema.string(description = "Short 1-sentence ticket summary for admins")
        )
    )

    private fun buildSupportConfig(level: ThinkingLevel) = generationConfig {
        temperature = 0.2f
        responseMimeType = "application/json"
        responseSchema = structuredSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildBubbleConfig(level: ThinkingLevel) = generationConfig {
        temperature = 0.35f
        maxOutputTokens = 900
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Fast-first models: gemini-3.5-flash-lite with MINIMAL thinking for sub-second TTFT,
    // failing over to gemini-4-hydrogen (LOW thinking) only on transient availability errors.
    private val fastSupportModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildSupportConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val fallbackSupportModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildSupportConfig(ThinkingLevel.LOW)
        )
    }

    private val fastBubbleModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildBubbleConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are Subject AI, a fast free assistant inside Subject Esports (unofficial Free Fire community app). " +
                        "Answer in 2–4 crisp, helpful sentences. Cover tournament joining (send fee via JazzCash/Easypaisa, upload screenshot, enter team name + phone number, wait for Admin approval), " +
                        "joined-team private room chat (unlocks automatically after approval), Daily Scrims, and Free Fire strategy. " +
                        "NEVER provide hacks, cheats, injectors, or claim official Garena affiliation."
                )
            }
        )
    }

    private val fallbackBubbleModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildBubbleConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are Subject AI, a fast free assistant inside Subject Esports (unofficial Free Fire community app). " +
                        "Answer in 2–4 crisp, helpful sentences. NEVER provide hacks, cheats, injectors, or claim official Garena affiliation."
                )
            }
        )
    }

    @Volatile private var cachedFaqContext: String = ""
    @Volatile private var cachedPaymentContext: String = ""
    @Volatile private var lastCacheFetchMs: Long = 0L

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun loadFastContext(): Pair<String, String> {
        val now = System.currentTimeMillis()
        if (cachedFaqContext.isNotEmpty() && now - lastCacheFetchMs < CONTEXT_CACHE_MS) {
            return cachedFaqContext to cachedPaymentContext
        }
        val faqs = runCatching {
            db.collection("faqKnowledgeBase")
                .whereEqualTo("active", true)
                .get()
                .await()
                .toObjects(FaqEntry::class.java)
        }.getOrDefault(emptyList())

        val faqText = if (faqs.isEmpty()) {
            "No custom FAQs added yet. Give concise guidance about Subject Esports tournaments, JazzCash/Easypaisa registration screenshot approval, Joined Team Room Chats, and Main GC."
        } else {
            faqs.joinToString("\n") { "- [${it.category}] Q: ${it.question} | A: ${it.answer}" }
        }

        val paymentText = runCatching {
            val cfg = db.collection("appConfig").document("payment").get().await().toObject(PaymentConfig::class.java)
            if (cfg != null && (cfg.jazzCashNumber.isNotBlank() || cfg.easypaisaNumber.isNotBlank())) {
                "JazzCash: ${cfg.jazzCashNumber} (${cfg.jazzCashName}) | Easypaisa: ${cfg.easypaisaNumber} (${cfg.easypaisaName}) | Note: ${cfg.entryFeeNote}"
            } else {
                ""
            }
        }.getOrDefault("")

        cachedFaqContext = faqText
        cachedPaymentContext = paymentText
        lastCacheFetchMs = now
        return faqText to paymentText
    }

    private suspend fun runStreamWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        suspend fun streamFrom(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            return buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { streamFrom(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Fast primary model timed out; failing over to gemini-4-hydrogen", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Fast primary model transient failure; failing over to gemini-4-hydrogen", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) { streamFrom(fallback) }
    }

    fun streamQuickBubbleReply(
        history: List<BubbleChatMessage>,
        userMessage: String
    ): Flow<String> = flow {
        val (faqContext, paymentContext) = loadFastContext()
        val promptWithContext = buildString {
            if (paymentContext.isNotBlank()) {
                appendLine("Live Payment Info: $paymentContext")
            }
            appendLine("Community FAQs:\n$faqContext")
            appendLine()
            append("User: ${userMessage.trim()}")
        }

        val chatHistory: List<Content> = history
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(6)
            .map { msg ->
                content(if (msg.isUser) "user" else "model") { text(msg.text) }
            }

        suspend fun streamModel(model: GenerativeModel, emitChunk: suspend (String) -> Unit) {
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptWithContext).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emitChunk(buffer.toString())
                }
            }
        }

        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                streamModel(fastBubbleModel) { accumulated -> emit(accumulated) }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Bubble AI fast model timed out; failing over", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamModel(fallbackBubbleModel) { accumulated -> emit(accumulated) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Bubble AI transient error; failing over", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamModel(fallbackBubbleModel) { accumulated -> emit(accumulated) }
            }
        }
    }

    fun observePlayerThreads(uid: String): Flow<List<SupportThread>> = flow {
        if (uid.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "supportThreads"
        db.collection(path)
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SupportThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<SupportThread> { it.lastMessageAt?.seconds ?: 0L }
                            .thenByDescending { it.lastMessageAt?.nanoseconds ?: 0 }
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

    fun observeAllThreads(): Flow<List<SupportThread>> = flow {
        val path = "supportThreads"
        db.collection(path)
            .orderBy("lastMessageAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.toObjects(SupportThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    fun observeMessages(threadId: String, threadOwnerUid: String, isAdmin: Boolean): Flow<List<SupportMessage>> = flow {
        if (threadId.isBlank() || (!isAdmin && threadOwnerUid.isBlank())) {
            emit(emptyList())
            return@flow
        }
        val path = "supportMessages"
        val baseQuery = db.collection(path).whereEqualTo("threadId", threadId)
        val scopedQuery = if (isAdmin) baseQuery else baseQuery.whereEqualTo("threadOwnerId", threadOwnerUid)

        scopedQuery
            .snapshots()
            .map { snap ->
                snap.toObjects(SupportMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy<SupportMessage> { it.createdAt?.seconds ?: Long.MAX_VALUE }
                            .thenBy { it.createdAt?.nanoseconds ?: Int.MAX_VALUE }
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

    suspend fun createThreadAndSend(
        userIgn: String,
        subject: String,
        firstMessage: String
    ): Result<String> = try {
        val uid = requireUserId()
        require(subject.trim().length in 1..120) { "Subject must be 1–120 characters." }
        require(firstMessage.trim().length in 1..3000) { "Message must be 1–3000 characters." }

        val threadRef = db.collection("supportThreads").document()
        threadRef.set(
            mapOf(
                "userId" to uid,
                "userIgn" to userIgn.ifBlank { "Player" }.take(60),
                "subject" to subject.trim(),
                "status" to "open",
                "priority" to "normal",
                "classification" to "FAQ_ANSWERABLE",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "aiSummary" to "",
                "aiDraftReply" to "",
                "unreadByAdmin" to true,
                "unreadByPlayer" to false
            )
        ).await()

        sendPlayerMessageAndAutoReply(threadRef.id, firstMessage).getOrThrow()
        Result.success(threadRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "supportThreads")
        Result.failure(e)
    }

    suspend fun sendPlayerMessageAndAutoReply(
        threadId: String,
        text: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val trimmed = text.trim()
        require(trimmed.length in 1..3000) { "Message must be 1–3000 characters." }

        db.collection("supportMessages").document().set(
            mapOf(
                "threadId" to threadId,
                "threadOwnerId" to uid,
                "senderId" to uid,
                "senderRole" to "player",
                "text" to trimmed,
                "aiGenerated" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val (faqContext, paymentContext) = loadFastContext()

        val prompt = """
            You are "Admin AI", the fast support assistant for Subject Esports (unofficial Free Fire community app).
            RULES:
            1. NEVER provide cheats, hacks, injectors, scripts, mods, or account trading.
            2. NEVER claim official Garena/Free Fire affiliation.
            3. NEVER fabricate user PII.
            4. Classify strictly: "URGENT" (cheating/bans/abuse/scams/payment disputes), "NEEDS_ADMIN" (manual approval/room ID missing/dispute), or "FAQ_ANSWERABLE".
            5. Keep "playerReply" fast, direct, and helpful (2–4 sentences).

            PAYMENT INFO: ${paymentContext.ifBlank { "Configured in Tournament Registration" }}
            FAQS:
            $faqContext

            PLAYER MESSAGE:
            "$trimmed"
        """.trimIndent()

        val rawJson = runStreamWithFallback(fastSupportModel, fallbackSupportModel, prompt)
        if (rawJson.isBlank()) {
            error("Admin AI returned an empty response.")
        }
        val aiJson = JSONObject(rawJson)

        val classification = aiJson.optString("classification", "NEEDS_ADMIN")
            .takeIf { it in listOf("FAQ_ANSWERABLE", "NEEDS_ADMIN", "URGENT") } ?: "NEEDS_ADMIN"
        val priority = if (classification == "URGENT") "urgent" else {
            aiJson.optString("priority", "normal").takeIf { it in listOf("normal", "high", "urgent") } ?: "normal"
        }
        val playerReply = aiJson.optString("playerReply", "Your message has been queued for an Admin.").take(3000)
        val adminDraft = aiJson.optString("adminDraftReply", "").take(2000)
        val aiSummary = aiJson.optString("aiSummary", trimmed.take(120)).take(500)

        val newStatus = if (classification == "FAQ_ANSWERABLE") "ai_replied" else "escalated"

        db.collection("supportMessages").document().set(
            mapOf(
                "threadId" to threadId,
                "threadOwnerId" to uid,
                "senderId" to "admin_ai",
                "senderRole" to "ai",
                "text" to playerReply,
                "aiGenerated" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("supportThreads").document(threadId).update(
            mapOf(
                "status" to newStatus,
                "priority" to priority,
                "classification" to classification,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "aiSummary" to aiSummary,
                "aiDraftReply" to adminDraft,
                "unreadByAdmin" to (newStatus == "escalated"),
                "unreadByPlayer" to true
            )
        ).await()

        Result.success(Unit)
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Admin AI timed out after fallback", e)
        Result.failure(Exception("Admin AI timed out. Please try again in a moment.", e))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Support AI / Firestore error", e)
        if (e is FirebaseFirestoreException) {
            handleFirestoreError(e, OperationType.WRITE, "supportMessages")
        }
        Result.failure(e)
    }

    suspend fun sendAdminReply(
        thread: SupportThread,
        replyText: String,
        notifRepo: NotificationRepository
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val trimmed = replyText.trim()
        require(trimmed.length in 1..3000) { "Reply must be 1–3000 characters." }

        db.collection("supportMessages").document().set(
            mapOf(
                "threadId" to thread.id,
                "threadOwnerId" to thread.userId,
                "senderId" to adminUid,
                "senderRole" to "admin",
                "text" to trimmed,
                "aiGenerated" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("supportThreads").document(thread.id).update(
            mapOf(
                "status" to "open",
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadByAdmin" to false,
                "unreadByPlayer" to true,
                "aiDraftReply" to ""
            )
        ).await()

        notifRepo.sendUserNotification(
            userId = thread.userId,
            title = "Admin Support Reply",
            body = "Admin replied to: ${thread.subject}",
            notifType = "support",
            referenceId = thread.id
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "supportThreads/${thread.id}")
        Result.failure(e)
    }

    suspend fun updateThreadState(threadId: String, status: String, priority: String): Result<Unit> = try {
        requireUserId()
        db.collection("supportThreads").document(threadId).update(
            mapOf(
                "status" to status,
                "priority" to priority,
                "unreadByAdmin" to false
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "supportThreads/$threadId")
        Result.failure(e)
    }

    private companion object {
        const val TAG = "SupportAiRepo"
        const val CONTEXT_CACHE_MS = 60_000L
        const val PRIMARY_TIMEOUT_MS = 18_000L
        const val FALLBACK_TIMEOUT_MS = 28_000L
        val TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
