package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class MajlisRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
    val firestore: FirebaseFirestore get() = db

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun safeId(prefix: String): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        val suffix = (1..14).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return "${prefix}_$suffix"
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..8).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun <T> Flow<T>.logStreamErrors(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val ex = fsError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- Initialization ---

    suspend fun ensureUserInitialized(user: FirebaseUser): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == user.uid)
        val profileRef = db.collection("profiles").document(uid)
        val privateRef = db.collection("users").document(uid)
        val profileSnap = profileRef.get().await()

        val pendingName = PendingRegistration.displayName
        val pendingTag = PendingRegistration.usernameTag
        PendingRegistration.displayName = null
        PendingRegistration.usernameTag = null

        val displayName = (pendingName?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "عضو مجلس").take(50)
        val rawTag = (pendingTag?.takeIf { it.isNotBlank() }
            ?: (user.email?.substringBefore("@") ?: "majlis_${uid.take(4)}")
                .replace(Regex("[^a-zA-Z0-9_]"), "")
                .lowercase())
            .take(24)
            .ifBlank { "user_${uid.take(4)}" }
        val photo = user.photoUrl?.toString()?.take(500) ?: ""

        if (!profileSnap.exists()) {
            val profileData = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to displayName,
                "usernameTag" to rawTag,
                "status" to "online",
                "bio" to "",
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photo.isNotBlank()) profileData["photoUrl"] = photo
            profileRef.set(profileData).await()
        } else {
            profileRef.update(
                mapOf(
                    "status" to "online",
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val privateSnap = privateRef.get().await()
        if (!privateSnap.exists()) {
            privateRef.set(
                mapOf(
                    "userId" to uid,
                    "email" to (user.email ?: "").take(120),
                    "ringtoneEnabled" to true,
                    "backgroundCallListener" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Seed a starter Majlis if the user has none yet
        val existingMajlises = db.collection("majlises")
            .whereArrayContains("memberUids", uid)
            .get()
            .await()
        if (existingMajlises.isEmpty) {
            seedStarterMajlis(uid, displayName)
        }

        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "profiles/${user.uid}")
        Result.failure(e)
    }

    private suspend fun seedStarterMajlis(uid: String, displayName: String) {
        val majlisId = safeId("mj")
        val inviteCode = generateInviteCode()
        val majlisRef = db.collection("majlises").document(majlisId)

        majlisRef.set(
            mapOf(
                "ownerId" to uid,
                "name" to "مجلس الأصدقاء",
                "description" to "مساحتك الأولى للدردشة النصية وغرف الصوت والمكالمات",
                "inviteCode" to inviteCode,
                "iconKey" to "dome",
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("majlis_invites").document(inviteCode).set(
            mapOf(
                "inviteCode" to inviteCode,
                "majlisId" to majlisId,
                "majlisName" to "مجلس الأصدقاء",
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val generalTextId = safeId("ch")
        val introsTextId = safeId("ch")
        val mainVoiceId = safeId("vc")
        val gamesVoiceId = safeId("vc")

        val channels = listOf(
            Triple(generalTextId, "الدردشة-العامة", "text" to "سوالف ونقاشات يومية"),
            Triple(introsTextId, "الترحيب-والأخبار", "text" to "أهلاً بكم في مجلس الأصدقاء"),
            Triple(mainVoiceId, "ديوانية الصوت", "voice" to "غرفة صوتية مفتوحة للجميع"),
            Triple(gamesVoiceId, "سهرة الألعاب", "voice" to "تجمع صوتي للعب والسمر")
        )

        channels.forEach { (chId, name, kindAndTopic) ->
            majlisRef.collection("channels").document(chId).set(
                mapOf(
                    "majlisId" to majlisId,
                    "name" to name,
                    "kind" to kindAndTopic.first,
                    "topic" to kindAndTopic.second,
                    "memberUids" to listOf(uid),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Welcome system message
        majlisRef.collection("channels").document(generalTextId)
            .collection("messages").document(safeId("msg"))
            .set(
                mapOf(
                    "majlisId" to majlisId,
                    "channelId" to generalTextId,
                    "senderId" to uid,
                    "senderName" to displayName,
                    "body" to "أهلاً بك في تطبيق مجلس! شارك رمز الدعوة ($inviteCode) مع أصدقائك للانضمام إلى الدردشة النصية وغرف الصوت.",
                    "kind" to "system",
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    // --- Real-time Streams ---

    fun observeProfiles(): Flow<List<PublicProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("profiles")
                .whereIn("status", listOf("online", "in_voice", "dnd", "offline"))
                .snapshots()
                .map { snap -> snap.toObjects(PublicProfile::class.java, estimate) }
                .logStreamErrors(uid, OperationType.LIST, "profiles")
        )
    }

    fun observeMyPrivateUser(uid: String): Flow<PrivateUser?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(PrivateUser::class.java, estimate) }
            .logStreamErrors(uid, OperationType.GET, "users/$uid")

    fun observeMyMajlises(uid: String): Flow<List<Majlis>> =
        db.collection("majlises")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Majlis::class.java, estimate)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(uid, OperationType.LIST, "majlises")

    fun observeChannels(majlisId: String, uid: String): Flow<List<Channel>> =
        db.collection("majlises").document(majlisId)
            .collection("channels")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Channel::class.java, estimate)
                    .sortedWith(compareBy({ it.kind != "text" }, { it.createdAt ?: Timestamp(0, 0) }))
            }
            .logStreamErrors(uid, OperationType.LIST, "majlises/$majlisId/channels")

    fun observeMessages(majlisId: String, channelId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, estimate)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(uid, OperationType.LIST, "majlises/$majlisId/channels/$channelId/messages")

    fun observeVoiceMembers(majlisId: String, channelId: String, uid: String): Flow<List<VoiceMember>> =
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("voice_members")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(VoiceMember::class.java, estimate)
                    .sortedBy { it.joinedAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(uid, OperationType.LIST, "majlises/$majlisId/channels/$channelId/voice_members")

    fun observeScreenFrames(majlisId: String, channelId: String, uid: String): Flow<List<ScreenShareFrame>> =
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("screen_frames")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ScreenShareFrame::class.java, estimate)
                    .sortedByDescending { it.seq }
            }
            .logStreamErrors(uid, OperationType.LIST, "majlises/$majlisId/channels/$channelId/screen_frames")

    fun observeDirectThreads(uid: String): Flow<List<DirectThread>> =
        db.collection("direct_threads")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(DirectThread::class.java, estimate)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(uid, OperationType.LIST, "direct_threads")

    fun observeDirectMessages(threadId: String, uid: String): Flow<List<DirectMessage>> =
        db.collection("direct_threads").document(threadId)
            .collection("messages")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(DirectMessage::class.java, estimate)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(uid, OperationType.LIST, "direct_threads/$threadId/messages")

    fun observeCalls(uid: String): Flow<List<CallSignal>> =
        db.collection("calls")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CallSignal::class.java, estimate)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(uid, OperationType.LIST, "calls")

    fun observeTyping(threadId: String, uid: String): Flow<List<TypingStatus>> =
        db.collection("direct_threads").document(threadId)
            .collection("typing")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snap -> snap.toObjects(TypingStatus::class.java, estimate) }
            .logStreamErrors(uid, OperationType.LIST, "direct_threads/$threadId/typing")

    fun observeStories(uid: String): Flow<List<StoryItem>> =
        db.collection("stories")
            .whereGreaterThan("expiresAtMillis", 0L)
            .snapshots()
            .map { snap ->
                val now = System.currentTimeMillis()
                snap.toObjects(StoryItem::class.java, estimate)
                    .filter { it.expiresAtMillis > now }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(uid, OperationType.LIST, "stories")

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> =
        db.collection("users").document(uid)
            .collection("blocks")
            .snapshots()
            .map { snap -> snap.toObjects(BlockedUser::class.java, estimate) }
            .logStreamErrors(uid, OperationType.LIST, "users/$uid/blocks")

    suspend fun getProfileDisplayName(uid: String): String? = runCatching {
        db.collection("profiles").document(uid).get().await().getString("displayName")
    }.getOrNull()

    suspend fun getProfileSummary(uid: String): PublicProfile? = runCatching {
        val doc = db.collection("profiles").document(uid).get().await()
        PublicProfile(
            userId = uid,
            displayName = doc.getString("displayName").orEmpty(),
            photoUrl = doc.getString("photoUrl").orEmpty()
        )
    }.getOrNull()

    // --- Stories ---

    suspend fun publishStory(
        profile: PublicProfile,
        text: String,
        imageBase64: String = "",
        bgColorKey: String = "ocean",
        videoBase64: String = "",
        videoDurationSec: Long = 0L
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanText = text.trim().take(280)
        require(cleanText.isNotEmpty() || imageBase64.isNotBlank() || videoBase64.isNotBlank()) {
            "أضف نصاً أو صورة أو فيديو للقصة"
        }
        val mediaType = when {
            videoBase64.isNotBlank() -> "video"
            imageBase64.isNotBlank() -> "image"
            else -> "text"
        }
        val data = mutableMapOf<String, Any>(
            "userId" to uid,
            "authorName" to profile.displayName.ifBlank { "عضو مجلس" }.take(50),
            "bgColorKey" to bgColorKey.take(24),
            "mediaType" to mediaType,
            "expiresAtMillis" to (System.currentTimeMillis() + 86_400_000L),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (profile.photoUrl.isNotBlank()) data["authorPhoto"] = profile.photoUrl.take(500)
        if (cleanText.isNotBlank()) data["text"] = cleanText
        if (imageBase64.isNotBlank()) {
            require(imageBase64.length <= 260_000) { "حجم الصورة كبير جداً" }
            data["imageBase64"] = imageBase64
        }
        if (videoBase64.isNotBlank()) {
            require(videoBase64.length <= 650_000) { "حجم الفيديو كبير جداً، اختر مقطعاً أقصر أو أصغر من 450 ك.ب" }
            require(imageBase64.length + videoBase64.length <= 800_000) { "حجم الوسائط كبير جداً، اختر فيديو أصغر" }
            data["videoBase64"] = videoBase64
            data["videoDurationSec"] = videoDurationSec.coerceIn(0L, 120L)
        }
        db.collection("stories").document(safeId("st")).set(data).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "stories")
        Result.failure(e)
    }

    fun observeStoryViewers(storyId: String, ownerUid: String): Flow<List<StoryViewer>> =
        db.collection("stories").document(storyId)
            .collection("viewers")
            .whereEqualTo("storyOwnerId", ownerUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(StoryViewer::class.java, estimate)
                    .sortedByDescending { it.viewedAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(ownerUid, OperationType.LIST, "stories/$storyId/viewers")

    suspend fun recordStoryView(story: StoryItem, viewer: PublicProfile): Result<Unit> = try {
        val uid = requireUserId()
        if (story.id.isBlank() || story.userId.isBlank() || story.userId == uid) {
            return Result.success(Unit)
        }
        val data = mutableMapOf<String, Any>(
            "userId" to uid,
            "storyOwnerId" to story.userId,
            "displayName" to viewer.displayName.ifBlank { "عضو مجلس" }.take(50),
            "viewedAt" to FieldValue.serverTimestamp()
        )
        if (viewer.photoUrl.isNotBlank()) data["photoUrl"] = viewer.photoUrl.take(500)
        db.collection("stories").document(story.id)
            .collection("viewers").document(uid)
            .set(data, com.google.firebase.firestore.SetOptions.merge())
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "stories/${story.id}/viewers")
        Result.failure(e)
    }

    suspend fun reactToStory(story: StoryItem, viewer: PublicProfile, emoji: String): Result<Unit> = try {
        val uid = requireUserId()
        if (story.id.isBlank() || story.userId.isBlank() || story.userId == uid) {
            return Result.success(Unit)
        }
        val data = mutableMapOf<String, Any>(
            "userId" to uid,
            "storyOwnerId" to story.userId,
            "displayName" to viewer.displayName.ifBlank { "عضو مجلس" }.take(50),
            "reaction" to emoji.take(16),
            "viewedAt" to FieldValue.serverTimestamp()
        )
        if (viewer.photoUrl.isNotBlank()) data["photoUrl"] = viewer.photoUrl.take(500)
        db.collection("stories").document(story.id)
            .collection("viewers").document(uid)
            .set(data, com.google.firebase.firestore.SetOptions.merge())
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "stories/${story.id}/viewers")
        Result.failure(e)
    }

    suspend fun deleteStory(storyId: String): Result<Unit> = try {
        requireUserId()
        db.collection("stories").document(storyId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "stories/$storyId")
        Result.failure(e)
    }

    // --- Block & Report ---

    suspend fun blockUser(target: PublicProfile): Result<Unit> = try {
        val uid = requireUserId()
        require(target.userId.isNotBlank() && target.userId != uid) { "مستخدم غير صالح" }
        val data = mutableMapOf<String, Any>(
            "blockedUid" to target.userId,
            "displayName" to target.displayName.ifBlank { "عضو مجلس" }.take(50),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (target.photoUrl.isNotBlank()) data["photoUrl"] = target.photoUrl.take(500)
        db.collection("users").document(uid)
            .collection("blocks").document(target.userId)
            .set(data).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "blocks")
        Result.failure(e)
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid)
            .collection("blocks").document(targetUid)
            .delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "blocks/$targetUid")
        Result.failure(e)
    }

    suspend fun submitReport(targetUid: String, reason: String, details: String = ""): Result<Unit> = try {
        val uid = requireUserId()
        val cleanReason = reason.trim().take(400)
        require(cleanReason.length >= 2) { "يرجى اختيار سبب البلاغ" }
        val data = mutableMapOf<String, Any>(
            "reporterId" to uid,
            "targetUid" to targetUid.take(128),
            "reason" to cleanReason,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (details.isNotBlank()) data["details"] = details.trim().take(600)
        db.collection("reports").document(safeId("rep")).set(data).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reports")
        Result.failure(e)
    }

    // --- Group Admin Controls ---

    suspend fun addMajlisMember(majlis: Majlis, memberUid: String): Result<Unit> = try {
        requireUserId()
        require(memberUid.isNotBlank())
        if (memberUid in majlis.memberUids) return Result.success(Unit)
        require(majlis.memberUids.size < 50) { "اكتمل الحد الأقصى لأعضاء المجلس" }
        val updated = (majlis.memberUids + memberUid).distinct().take(50)
        db.collection("majlises").document(majlis.id).update(
            mapOf("memberUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/${majlis.id}")
        Result.failure(e)
    }

    suspend fun removeMajlisMember(majlis: Majlis, targetUid: String): Result<Unit> = try {
        val uid = requireUserId()
        require(targetUid != majlis.ownerId) { "لا يمكن إزالة منشئ المجموعة" }
        val updatedMembers = majlis.memberUids.filter { it != targetUid }
        val updates = mutableMapOf<String, Any>(
            "memberUids" to updatedMembers,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (uid == majlis.ownerId && targetUid in majlis.adminUids) {
            updates["adminUids"] = majlis.adminUids.filter { it != targetUid }
        }
        db.collection("majlises").document(majlis.id).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/${majlis.id}")
        Result.failure(e)
    }

    suspend fun setMajlisAdmin(majlis: Majlis, targetUid: String, makeAdmin: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        require(uid == majlis.ownerId) { "فقط منشئ المجموعة يغيّر صلاحيات المشرفين" }
        val updatedAdmins = if (makeAdmin) {
            (majlis.adminUids + targetUid).distinct().take(20)
        } else {
            majlis.adminUids.filter { it != targetUid }
        }
        db.collection("majlises").document(majlis.id).update(
            mapOf("adminUids" to updatedAdmins, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/${majlis.id}")
        Result.failure(e)
    }

    // --- Pin, Disappearing Timer, Edit & Unsend ---

    suspend fun pinDirectMessage(threadId: String, messageId: String, text: String, senderName: String): Result<Unit> = try {
        requireUserId()
        db.collection("direct_threads").document(threadId).update(
            mapOf(
                "pinnedMessageId" to messageId.take(128),
                "pinnedMessageText" to text.take(240),
                "pinnedMessageSender" to senderName.take(50),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId")
        Result.failure(e)
    }

    suspend fun pinChannelMessage(
        majlisId: String,
        channelId: String,
        messageId: String,
        text: String,
        senderName: String
    ): Result<Unit> = try {
        requireUserId()
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId).update(
                mapOf(
                    "pinnedMessageId" to messageId.take(128),
                    "pinnedMessageText" to text.take(240),
                    "pinnedMessageSender" to senderName.take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId/channels/$channelId")
        Result.failure(e)
    }

    suspend fun setDirectDisappearTimer(threadId: String, seconds: Long): Result<Unit> = try {
        requireUserId()
        db.collection("direct_threads").document(threadId).update(
            mapOf(
                "disappearAfterSec" to seconds.coerceIn(0L, 86_400L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId")
        Result.failure(e)
    }

    suspend fun setChannelDisappearTimer(majlisId: String, channelId: String, seconds: Long): Result<Unit> = try {
        requireUserId()
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId).update(
                mapOf(
                    "disappearAfterSec" to seconds.coerceIn(0L, 86_400L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId/channels/$channelId")
        Result.failure(e)
    }

    suspend fun updateWatchTogetherState(
        threadId: String,
        otherUid: String,
        url: String,
        title: String,
        playing: Boolean,
        positionSec: Long
    ): Result<Unit> = try {
        val uid = requireUserId()
        val participants = listOf(uid, otherUid).sorted()
        val threadRef = db.collection("direct_threads").document(threadId)
        val snap = threadRef.get().await()
        val watchFields = mapOf(
            "watchUrl" to url.trim().take(400),
            "watchTitle" to title.trim().take(120),
            "watchPlaying" to playing,
            "watchPositionSec" to positionSec.coerceAtLeast(0L),
            "watchUpdatedAtMillis" to System.currentTimeMillis(),
            "watchHostUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!snap.exists()) {
            threadRef.set(
                watchFields + mapOf(
                    "participantUids" to participants,
                    "lastMessage" to if (url.isNotBlank()) "بدأ جلسة مشاهدة معاً" else "",
                    "lastSenderId" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            threadRef.update(watchFields).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId")
        Result.failure(e)
    }

    private suspend fun syncDirectThreadLastMessageIfLatest(
        threadId: String,
        messageId: String,
        newPreview: String,
        currentUid: String
    ) {
        runCatching {
            val threadRef = db.collection("direct_threads").document(threadId)
            val latestSnap = threadRef.collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
            val latestDoc = latestSnap.documents.firstOrNull() ?: return
            if (latestDoc.id != messageId) return
            val threadSnap = threadRef.get().await()
            if (threadSnap.exists() && threadSnap.getString("lastSenderId") == currentUid) {
                // Only update lastMessage (keep updatedAt unchanged to avoid re-sorting or firing a notification)
                threadRef.update(mapOf("lastMessage" to newPreview.take(180))).await()
            }
        }
    }

    suspend fun editDirectMessage(threadId: String, messageId: String, newBody: String): Result<Unit> = try {
        val uid = requireUserId()
        val clean = newBody.trim().take(1500)
        require(clean.isNotEmpty()) { "الرسالة لا يمكن أن تكون فارغة" }
        db.collection("direct_threads").document(threadId)
            .collection("messages").document(messageId).update(
                mapOf(
                    "body" to clean,
                    "edited" to true,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        syncDirectThreadLastMessageIfLatest(threadId, messageId, clean, uid)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun unsendDirectMessage(threadId: String, messageId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("direct_threads").document(threadId)
            .collection("messages").document(messageId).update(
                mapOf(
                    "body" to "تم حذف هذه الرسالة",
                    "deleted" to true,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        syncDirectThreadLastMessageIfLatest(threadId, messageId, "تم حذف هذه الرسالة", uid)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun restoreDirectMessage(threadId: String, messageId: String, originalBody: String): Result<Unit> = try {
        val uid = requireUserId()
        val clean = originalBody.ifBlank { "رسالة" }.take(1500)
        db.collection("direct_threads").document(threadId)
            .collection("messages").document(messageId).update(
                mapOf(
                    "body" to clean,
                    "deleted" to false,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        syncDirectThreadLastMessageIfLatest(threadId, messageId, clean, uid)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun editChannelMessage(
        majlisId: String,
        channelId: String,
        messageId: String,
        newBody: String
    ): Result<Unit> = try {
        requireUserId()
        val clean = newBody.trim().take(1500)
        require(clean.isNotEmpty()) { "الرسالة لا يمكن أن تكون فارغة" }
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("messages").document(messageId).update(
                mapOf(
                    "body" to clean,
                    "edited" to true,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId/channels/$channelId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun unsendChannelMessage(
        majlisId: String,
        channelId: String,
        messageId: String
    ): Result<Unit> = try {
        requireUserId()
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("messages").document(messageId).update(
                mapOf(
                    "body" to "تم حذف هذه الرسالة",
                    "deleted" to true,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId/channels/$channelId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun restoreChannelMessage(
        majlisId: String,
        channelId: String,
        messageId: String,
        originalBody: String
    ): Result<Unit> = try {
        requireUserId()
        val clean = originalBody.ifBlank { "رسالة" }.take(1500)
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("messages").document(messageId).update(
                mapOf(
                    "body" to clean,
                    "deleted" to false,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId/channels/$channelId/messages/$messageId")
        Result.failure(e)
    }

    fun observeMyArchivedStories(uid: String): Flow<List<StoryItem>> =
        db.collection("stories")
            .whereGreaterThan("expiresAtMillis", 0L)
            .snapshots()
            .map { snap ->
                snap.toObjects(StoryItem::class.java, estimate)
                    .filter { it.userId == uid }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .logStreamErrors(uid, OperationType.LIST, "stories_archive")

    suspend fun updateActivityAndQuietMode(activityStatus: String, quietMode: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("profiles").document(uid).update(
            mapOf(
                "activityStatus" to activityStatus.trim().take(40),
                "quietMode" to quietMode,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "profiles/$uidOrAnon")
        Result.failure(e)
    }

    suspend fun setMajlisBroadcast(majlisId: String, isBroadcast: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("majlises").document(majlisId).update(
            mapOf(
                "isBroadcast" to isBroadcast,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId")
        Result.failure(e)
    }

    fun observeDirectWhiteboard(threadId: String, uid: String): Flow<WhiteboardState?> =
        db.collection("direct_threads").document(threadId)
            .collection("whiteboards").document("shared")
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(WhiteboardState::class.java, estimate) else null }
            .logStreamErrors(uid, OperationType.GET, "direct_threads/$threadId/whiteboards/shared")

    suspend fun saveDirectWhiteboard(threadId: String, otherUid: String, strokesJson: String): Result<Unit> = try {
        val uid = requireUserId()
        val members = listOf(uid, otherUid).sorted()
        db.collection("direct_threads").document(threadId)
            .collection("whiteboards").document("shared")
            .set(
                mapOf(
                    "strokesJson" to strokesJson.take(180_000),
                    "updatedBy" to uid,
                    "memberUids" to members,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId/whiteboards/shared")
        Result.failure(e)
    }

    fun observeChannelWhiteboard(majlisId: String, channelId: String, uid: String): Flow<WhiteboardState?> =
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("whiteboards").document("shared")
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(WhiteboardState::class.java, estimate) else null }
            .logStreamErrors(uid, OperationType.GET, "majlises/$majlisId/channels/$channelId/whiteboards/shared")

    suspend fun saveChannelWhiteboard(
        majlisId: String,
        channelId: String,
        memberUids: List<String>,
        strokesJson: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val members = (memberUids + uid).filter { it.isNotBlank() }.distinct().take(50)
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("whiteboards").document("shared")
            .set(
                mapOf(
                    "strokesJson" to strokesJson.take(180_000),
                    "updatedBy" to uid,
                    "memberUids" to members,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId/channels/$channelId/whiteboards/shared")
        Result.failure(e)
    }

    suspend fun deleteExpiredDirectMessages(threadId: String, messageIds: List<String>) {
        if (messageIds.isEmpty()) return
        runCatching {
            val batch = db.batch()
            val col = db.collection("direct_threads").document(threadId).collection("messages")
            messageIds.take(30).forEach { batch.delete(col.document(it)) }
            batch.commit().await()
        }
    }

    suspend fun deleteExpiredChannelMessages(majlisId: String, channelId: String, messageIds: List<String>) {
        if (messageIds.isEmpty()) return
        runCatching {
            val batch = db.batch()
            val col = db.collection("majlises").document(majlisId)
                .collection("channels").document(channelId).collection("messages")
            messageIds.take(30).forEach { batch.delete(col.document(it)) }
            batch.commit().await()
        }
    }

    // --- Presence & Typing ---

    suspend fun updatePresence(isOnline: Boolean, keepStatus: String? = null): Result<Unit> = try {
        val uid = requireUserId()
        val statusToWrite = when {
            !isOnline -> "offline"
            keepStatus in listOf("in_voice", "dnd") -> keepStatus!!
            else -> "online"
        }
        db.collection("profiles").document(uid).update(
            mapOf(
                "status" to statusToWrite,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Result.failure(IllegalStateException("تعذر تحديث حالة الاتصال"))
    }

    suspend fun setTyping(threadId: String, otherUid: String, isTyping: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (otherUid.isBlank() || otherUid == uid) return
        val participants = listOf(uid, otherUid).sorted()
        runCatching {
            db.collection("direct_threads").document(threadId)
                .collection("typing").document(uid)
                .set(
                    mapOf(
                        "userId" to uid,
                        "isTyping" to isTyping,
                        "participantUids" to participants,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }

    suspend fun markDirectMessagesStatus(
        threadId: String,
        messageIds: List<String>,
        newStatus: String
    ) {
        if (messageIds.isEmpty()) return
        if (newStatus !in listOf("delivered", "read")) return
        val uid = auth.currentUser?.uid ?: return
        runCatching {
            val threadRef = db.collection("direct_threads").document(threadId)
            val batch = db.batch()
            val col = threadRef.collection("messages")
            messageIds.take(40).forEach { msgId ->
                batch.update(col.document(msgId), "status", newStatus)
            }
            if (newStatus == "read") {
                val snap = threadRef.get().await()
                val lastSender = snap.getString("lastSenderId").orEmpty()
                if (snap.exists() && lastSender.isNotBlank() && lastSender != uid) {
                    batch.update(threadRef, "lastMessageStatus", "read")
                }
            }
            batch.commit().await()
        }
    }

    suspend fun toggleDirectMessageReaction(
        threadId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val updated = currentReactions.toMutableMap()
        if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
        db.collection("direct_threads").document(threadId)
            .collection("messages").document(messageId)
            .update("reactions", updated.entries.take(50).associate { it.key to it.value })
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun toggleChannelMessageReaction(
        majlisId: String,
        channelId: String,
        messageId: String,
        currentReactions: Map<String, String>,
        emoji: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val updated = currentReactions.toMutableMap()
        if (updated[uid] == emoji) updated.remove(uid) else updated[uid] = emoji
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("messages").document(messageId)
            .update("reactions", updated.entries.take(50).associate { it.key to it.value })
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId/channels/$channelId/messages/$messageId")
        Result.failure(e)
    }

    // --- Profile & Preferences Mutations ---

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        status: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanName = displayName.trim().take(50)
        require(cleanName.isNotEmpty()) { "الاسم لا يمكن أن يكون فارغاً" }
        val cleanStatus = if (status in listOf("online", "in_voice", "dnd", "offline")) status else "online"
        db.collection("profiles").document(uid).update(
            mapOf(
                "displayName" to cleanName,
                "bio" to bio.trim().take(160),
                "status" to cleanStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "profiles")
        Result.failure(e)
    }

    suspend fun updatePreferences(
        ringtoneEnabled: Boolean,
        backgroundCallListener: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).update(
            mapOf(
                "ringtoneEnabled" to ringtoneEnabled,
                "backgroundCallListener" to backgroundCallListener,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users")
        Result.failure(e)
    }

    // --- Majlis & Channel Mutations ---

    suspend fun renameMajlis(majlisId: String, newName: String): Result<Unit> = try {
        requireUserId()
        val cleanName = newName.trim().take(60)
        require(cleanName.isNotEmpty()) { "اسم المجموعة مطلوب" }
        db.collection("majlises").document(majlisId).update(
            mapOf(
                "name" to cleanName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId")
        Result.failure(e)
    }

    suspend fun createMajlis(
        name: String,
        description: String,
        iconKey: String,
        initialMemberUids: List<String> = emptyList()
    ): Result<String> = try {
        val uid = requireUserId()
        val cleanName = name.trim().take(60)
        require(cleanName.isNotEmpty()) { "اسم المجلس مطلوب" }
        val safeIcon = if (iconKey in listOf("dome", "lantern", "mic", "coffee", "game", "star")) iconKey else "dome"
        val majlisId = safeId("mj")
        val inviteCode = generateInviteCode()
        val majlisRef = db.collection("majlises").document(majlisId)
        val members = (listOf(uid) + initialMemberUids).filter { it.isNotBlank() }.distinct().take(50)

        majlisRef.set(
            mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "description" to description.trim().take(240),
                "inviteCode" to inviteCode,
                "iconKey" to safeIcon,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("majlis_invites").document(inviteCode).set(
            mapOf(
                "inviteCode" to inviteCode,
                "majlisId" to majlisId,
                "majlisName" to cleanName,
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // Default text & voice channels
        majlisRef.collection("channels").document(safeId("ch")).set(
            mapOf(
                "majlisId" to majlisId,
                "name" to "العام",
                "kind" to "text",
                "topic" to "محادثة المجموعة",
                "memberUids" to members,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        majlisRef.collection("channels").document(safeId("vc")).set(
            mapOf(
                "majlisId" to majlisId,
                "name" to "المكالمة الجماعية",
                "kind" to "voice",
                "topic" to "غرفة صوت وفيديو للمجموعة",
                "memberUids" to members,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        Result.success(majlisId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "majlises")
        Result.failure(e)
    }

    data class CreatedGroup(
        val majlisId: String,
        val textChannelId: String,
        val voiceChannelId: String
    )

    suspend fun createGroupWithInvite(
        name: String,
        creator: PublicProfile,
        memberProfiles: List<PublicProfile>,
        startCallType: String? = null // "video" | "audio" | null
    ): Result<CreatedGroup> = try {
        val uid = requireUserId()
        val cleanName = name.trim().take(60).ifBlank { "مجموعة جديدة" }
        val majlisId = safeId("mj")
        val textChannelId = safeId("ch")
        val voiceChannelId = safeId("vc")
        val inviteCode = generateInviteCode()
        val members = (listOf(uid) + memberProfiles.map { it.userId }).filter { it.isNotBlank() }.distinct().take(50)

        val majlisRef = db.collection("majlises").document(majlisId)
        majlisRef.set(
            mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "description" to "محادثة ومكالمة جماعية",
                "inviteCode" to inviteCode,
                "iconKey" to "mic",
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        db.collection("majlis_invites").document(inviteCode).set(
            mapOf(
                "inviteCode" to inviteCode,
                "majlisId" to majlisId,
                "majlisName" to cleanName,
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val textRef = majlisRef.collection("channels").document(textChannelId)
        textRef.set(
            mapOf(
                "majlisId" to majlisId,
                "name" to "العام",
                "kind" to "text",
                "topic" to "محادثة المجموعة",
                "memberUids" to members,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        majlisRef.collection("channels").document(voiceChannelId).set(
            mapOf(
                "majlisId" to majlisId,
                "name" to "المكالمة الجماعية",
                "kind" to "voice",
                "topic" to "غرفة صوت وفيديو للمجموعة",
                "memberUids" to members,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val addedNames = memberProfiles.joinToString("، ") { it.displayName.substringBefore(" ") }
        val systemText = if (addedNames.isNotBlank()) {
            "تمت إضافة $addedNames بواسطة ${creator.displayName.ifBlank { "عضو مجلس" }} في المجموعة."
        } else {
            "تم إنشاء المجموعة بواسطة ${creator.displayName.ifBlank { "عضو مجلس" }}."
        }
        val sysMsgId = safeId("msg")
        textRef.collection("messages").document(sysMsgId).set(
            mapOf(
                "majlisId" to majlisId,
                "channelId" to textChannelId,
                "senderId" to uid,
                "senderName" to creator.displayName.ifBlank { "عضو مجلس" }.take(50),
                "body" to systemText.take(200),
                "kind" to "system",
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        if (startCallType != null) {
            val callLabel = if (startCallType == "video") "مكالمة فيديو جماعية" else "مكالمة صوتية جماعية"
            val callLogId = safeId("msg")
            val callPayload = mutableMapOf<String, Any>(
                "majlisId" to majlisId,
                "channelId" to textChannelId,
                "senderId" to uid,
                "senderName" to creator.displayName.ifBlank { "عضو مجلس" }.take(50),
                "body" to callLabel,
                "kind" to "call_log",
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (creator.photoUrl.isNotBlank()) {
                callPayload["senderPhoto"] = creator.photoUrl.take(500)
            }
            textRef.collection("messages").document(callLogId).set(callPayload).await()
        }

        Result.success(CreatedGroup(majlisId, textChannelId, voiceChannelId))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "majlises")
        Result.failure(e)
    }

    suspend fun joinMajlisByCode(rawCode: String): Result<String> = try {
        val uid = requireUserId()
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        require(code.length in 4..16) { "رمز الدعوة غير صالح" }

        val inviteSnap = db.collection("majlis_invites").document(code).get().await()
        if (!inviteSnap.exists()) {
            return Result.failure(IllegalArgumentException("لم يتم العثور على مجلس بهذا الرمز"))
        }
        val majlisId = inviteSnap.getString("majlisId")
            ?: return Result.failure(IllegalStateException("بيانات الدعوة غير مكتملة"))

        val majlisRef = db.collection("majlises").document(majlisId)
        val majlisSnap = majlisRef.get().await()
        if (!majlisSnap.exists()) {
            return Result.failure(IllegalArgumentException("هذا المجلس لم يعد موجوداً"))
        }
        val currentMembers = (majlisSnap.get("memberUids") as? List<*>)
            ?.filterIsInstance<String>()
            ?: emptyList()

        if (uid !in currentMembers) {
            require(currentMembers.size < 50) { "اكتمل الحد الأقصى لأعضاء المجلس" }
            val updatedMembers = currentMembers + uid
            majlisRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        Result.success(majlisId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises")
        Result.failure(e)
    }

    suspend fun createChannel(
        majlis: Majlis,
        name: String,
        kind: String,
        topic: String
    ): Result<String> = try {
        val uid = requireUserId()
        val cleanName = name.trim().take(50)
        require(cleanName.isNotEmpty()) { "اسم القناة مطلوب" }
        val safeKind = if (kind == "voice") "voice" else "text"
        val channelId = safeId(if (safeKind == "voice") "vc" else "ch")

        db.collection("majlises").document(majlis.id)
            .collection("channels").document(channelId)
            .set(
                mapOf(
                    "majlisId" to majlis.id,
                    "name" to cleanName,
                    "kind" to safeKind,
                    "topic" to topic.trim().take(160),
                    "memberUids" to majlis.memberUids.ifEmpty { listOf(uid) }.take(50),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(channelId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "majlises/${majlis.id}/channels")
        Result.failure(e)
    }

    // --- Messaging ---

    suspend fun sendChannelMessage(
        majlis: Majlis,
        channel: Channel,
        senderProfile: PublicProfile,
        body: String,
        kind: String = "text",
        replyTo: MessageReplyDraft? = null,
        media: EncodedMediaPayload? = null,
        location: LocationAttachment? = null,
        disappearAfterSec: Long = 0L,
        effect: String = "",
        spoiler: Boolean = false
    ): Result<Unit> = try {
        val uid = requireUserId()
        val cleanBody = body.trim().take(1500)
        require(cleanBody.isNotEmpty()) { "الرسالة فارغة" }
        val safeKind = if (kind in listOf("text", "call_log", "system", "voice", "image", "file", "location", "poll", "event", "sticker")) kind else "text"

        val data = mutableMapOf<String, Any>(
            "majlisId" to majlis.id,
            "channelId" to channel.id,
            "senderId" to uid,
            "senderName" to senderProfile.displayName.ifBlank { "عضو مجلس" }.take(50),
            "body" to cleanBody,
            "kind" to safeKind,
            "memberUids" to majlis.memberUids.ifEmpty { listOf(uid) }.take(50),
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (senderProfile.photoUrl.isNotBlank()) {
            data["senderPhoto"] = senderProfile.photoUrl.take(500)
        }
        if (replyTo != null && replyTo.messageId.isNotBlank()) {
            data["replyToId"] = replyTo.messageId.take(128)
            data["replyToSender"] = replyTo.senderName.take(50)
            data["replyToPreview"] = replyTo.preview.take(120)
        }
        if (media != null && media.base64.isNotBlank()) {
            require(media.base64.length <= 260_000) { "حجم المرفق كبير جداً" }
            data["mediaBase64"] = media.base64
            data["mediaMime"] = media.mime.take(80)
            data["mediaName"] = media.name.take(120)
            data["mediaDurationSec"] = media.durationSec.coerceIn(0L, 120L)
        }
        if (location != null) {
            data["latitude"] = location.latitude
            data["longitude"] = location.longitude
            data["locationLabel"] = location.label.take(160)
        }
        if (effect.isNotBlank()) {
            data["effect"] = effect.take(24)
        }
        if (spoiler) {
            data["spoiler"] = true
        }
        if (disappearAfterSec > 0L) {
            data["expiresAtMillis"] = System.currentTimeMillis() + disappearAfterSec.coerceIn(10L, 86_400L) * 1000L
        }

        db.collection("majlises").document(majlis.id)
            .collection("channels").document(channel.id)
            .collection("messages").document(safeId("msg"))
            .set(data)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "majlises/${majlis.id}/channels/${channel.id}/messages")
        Result.failure(e)
    }

    suspend fun sendDirectMessage(
        otherUid: String,
        senderProfile: PublicProfile,
        body: String,
        kind: String = "text",
        replyTo: MessageReplyDraft? = null,
        media: EncodedMediaPayload? = null,
        location: LocationAttachment? = null,
        disappearAfterSec: Long = 0L,
        effect: String = "",
        spoiler: Boolean = false
    ): Result<String> = try {
        val uid = requireUserId()
        require(otherUid.isNotBlank() && otherUid != uid) { "مستلم غير صالح" }
        val cleanBody = body.trim().take(1500)
        require(cleanBody.isNotEmpty()) { "الرسالة فارغة" }
        val safeKind = if (kind in listOf("text", "call_log", "voice", "image", "file", "location", "poll", "event", "sticker")) kind else "text"
        val preview = when (safeKind) {
            "voice" -> "رسالة صوتية"
            "image" -> "صورة"
            "file" -> media?.name?.ifBlank { "ملف" } ?: "ملف"
            "location" -> "موقع مباشر"
            "poll" -> "استطلاع رأي"
            "event" -> "حدث جديد"
            "sticker" -> "ملصق متحرك"
            else -> if (spoiler) "رسالة مخفية" else cleanBody
        }.take(200)

        val participants = listOf(uid, otherUid).sorted()
        val threadId = participants.joinToString("_")
        val threadRef = db.collection("direct_threads").document(threadId)
        val threadSnap = threadRef.get().await()

        if (!threadSnap.exists()) {
            threadRef.set(
                mapOf(
                    "participantUids" to participants,
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "lastMessageStatus" to "sent",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            threadRef.update(
                mapOf(
                    "lastMessage" to preview,
                    "lastSenderId" to uid,
                    "lastMessageStatus" to "sent",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val msgData = mutableMapOf<String, Any>(
            "threadId" to threadId,
            "senderId" to uid,
            "senderName" to senderProfile.displayName.ifBlank { "عضو مجلس" }.take(50),
            "body" to cleanBody,
            "kind" to safeKind,
            "status" to "sent",
            "participantUids" to participants,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (senderProfile.photoUrl.isNotBlank()) {
            msgData["senderPhoto"] = senderProfile.photoUrl.take(500)
        }
        if (replyTo != null && replyTo.messageId.isNotBlank()) {
            msgData["replyToId"] = replyTo.messageId.take(128)
            msgData["replyToSender"] = replyTo.senderName.take(50)
            msgData["replyToPreview"] = replyTo.preview.take(120)
        }
        if (media != null && media.base64.isNotBlank()) {
            require(media.base64.length <= 260_000) { "حجم المرفق كبير جداً" }
            msgData["mediaBase64"] = media.base64
            msgData["mediaMime"] = media.mime.take(80)
            msgData["mediaName"] = media.name.take(120)
            msgData["mediaDurationSec"] = media.durationSec.coerceIn(0L, 120L)
        }
        if (location != null) {
            msgData["latitude"] = location.latitude
            msgData["longitude"] = location.longitude
            msgData["locationLabel"] = location.label.take(160)
        }
        if (effect.isNotBlank()) {
            msgData["effect"] = effect.take(24)
        }
        if (spoiler) {
            msgData["spoiler"] = true
        }
        if (disappearAfterSec > 0L) {
            msgData["expiresAtMillis"] = System.currentTimeMillis() + disappearAfterSec.coerceIn(10L, 86_400L) * 1000L
        }

        threadRef.collection("messages").document(safeId("dm")).set(msgData).await()
        Result.success(threadId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "direct_threads")
        Result.failure(e)
    }

    // --- Voice Room Presence ---

    suspend fun joinVoiceRoom(
        majlis: Majlis,
        channel: Channel,
        profile: PublicProfile
    ): Result<Unit> = try {
        val uid = requireUserId()
        val data = mutableMapOf<String, Any>(
            "userId" to uid,
            "displayName" to profile.displayName.ifBlank { "عضو مجلس" }.take(50),
            "muted" to false,
            "deafened" to false,
            "speaking" to false,
            "screenSharing" to false,
            "audioLevel" to 0,
            "memberUids" to majlis.memberUids.ifEmpty { listOf(uid) }.take(50),
            "joinedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (profile.photoUrl.isNotBlank()) data["photoUrl"] = profile.photoUrl.take(500)

        db.collection("majlises").document(majlis.id)
            .collection("channels").document(channel.id)
            .collection("voice_members").document(uid)
            .set(data)
            .await()

        db.collection("profiles").document(uid).update(
            mapOf(
                "status" to "in_voice",
                "activeMajlisId" to majlis.id,
                "activeChannelId" to channel.id,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "majlises/${majlis.id}/channels/${channel.id}/voice_members")
        Result.failure(e)
    }

    suspend fun updateVoiceState(
        majlisId: String,
        channelId: String,
        muted: Boolean,
        deafened: Boolean,
        speaking: Boolean,
        audioLevel: Int,
        screenSharing: Boolean = false
    ): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("voice_members").document(uid)
            .update(
                mapOf(
                    "muted" to muted,
                    "deafened" to deafened,
                    "speaking" to speaking,
                    "screenSharing" to screenSharing,
                    "audioLevel" to audioLevel.coerceIn(0, 100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "voice_members/$uidOrAnon")
        Result.failure(e)
    }

    private val uidOrAnon: String get() = auth.currentUser?.uid ?: "unauth"

    suspend fun clearScreenFrame(majlisId: String, channelId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("screen_frames").document(uid)
            .delete()
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "screen_frames")
        Result.failure(e)
    }

    suspend fun leaveVoiceRoom(majlisId: String, channelId: String): Result<Unit> = try {
        val uid = requireUserId()
        runCatching {
            db.collection("majlises").document(majlisId)
                .collection("channels").document(channelId)
                .collection("screen_frames").document(uid)
                .delete()
                .await()
        }
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("voice_members").document(uid)
            .delete()
            .await()

        db.collection("profiles").document(uid).update(
            mapOf(
                "status" to "online",
                "activeMajlisId" to "",
                "activeChannelId" to "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "voice_members")
        Result.failure(e)
    }

    // --- Call Signaling (Ringing & Outside-App Notifications) ---

    suspend fun startCall(
        caller: PublicProfile,
        callee: PublicProfile,
        majlisId: String = "",
        channelId: String = "",
        channelName: String = "",
        kind: String = "direct"
    ): Result<String> = try {
        val uid = requireUserId()
        require(callee.userId.isNotBlank() && callee.userId != uid) { "لا يمكن الاتصال بنفسك" }
        val callId = safeId("call")
        val payload = mutableMapOf<String, Any>(
            "callerId" to uid,
            "callerName" to caller.displayName.ifBlank { "عضو مجلس" }.take(50),
            "calleeId" to callee.userId,
            "calleeName" to callee.displayName.ifBlank { "عضو مجلس" }.take(50),
            "kind" to if (kind == "voice_invite") "voice_invite" else "direct",
            "status" to "ringing",
            "participantUids" to listOf(uid, callee.userId),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (caller.photoUrl.isNotBlank()) payload["callerPhoto"] = caller.photoUrl.take(500)
        if (callee.photoUrl.isNotBlank()) payload["calleePhoto"] = callee.photoUrl.take(500)
        if (majlisId.isNotBlank()) payload["majlisId"] = majlisId.take(128)
        if (channelId.isNotBlank()) payload["channelId"] = channelId.take(128)
        if (channelName.isNotBlank()) payload["channelName"] = channelName.take(60)

        db.collection("calls").document(callId).set(payload).await()
        Result.success(callId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "calls")
        Result.failure(e)
    }

    suspend fun updateCallStatus(callId: String, newStatus: String): Result<Unit> = try {
        requireUserId()
        require(newStatus in listOf("answered", "declined", "ended", "missed"))
        db.collection("calls").document(callId).update(
            mapOf(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "calls/$callId")
        Result.failure(e)
    }

    // --- Remote Config, Updates, Announcements, Games, Voice Bio ---

    fun observeVersionConfig(): Flow<AppVersionConfig?> =
        db.collection("app_settings").document("version")
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(AppVersionConfig::class.java) else null }
            .logStreamErrors("system", OperationType.GET, "app_settings/version")

    fun observeLiveConfig(): Flow<LiveRemoteConfig?> =
        db.collection("app_settings").document("live_config")
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(LiveRemoteConfig::class.java) else null }
            .logStreamErrors("system", OperationType.GET, "app_settings/live_config")

    fun observeGlobalAnnouncement(): Flow<GlobalAnnouncement?> =
        db.collection("announcements").document("global")
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(GlobalAnnouncement::class.java) else null }
            .logStreamErrors("system", OperationType.GET, "announcements/global")

    suspend fun updateDirectGameBody(threadId: String, messageId: String, nextBody: String): Result<Unit> = try {
        requireUserId()
        db.collection("direct_threads").document(threadId)
            .collection("messages").document(messageId)
            .update("body", nextBody.take(1500))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "direct_threads/$threadId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun updateChannelGameBody(
        majlisId: String,
        channelId: String,
        messageId: String,
        nextBody: String
    ): Result<Unit> = try {
        requireUserId()
        db.collection("majlises").document(majlisId)
            .collection("channels").document(channelId)
            .collection("messages").document(messageId)
            .update("body", nextBody.take(1500))
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "majlises/$majlisId/channels/$channelId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun updateVoiceBio(base64: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("profiles").document(uid).update(
            mapOf(
                "voiceBioBase64" to base64.take(94_000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "profiles/$uidOrAnon")
        Result.failure(e)
    }

    suspend fun setOpenToChat(untilMillis: Long): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("profiles").document(uid).update(
            mapOf(
                "openToChatUntilMillis" to untilMillis.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "profiles/$uidOrAnon")
        Result.failure(e)
    }

    suspend fun fetchDirectPreviewMessages(threadId: String, limitCount: Long = 4L): List<DirectMessage> = try {
        db.collection("direct_threads").document(threadId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .get()
            .await()
            .toObjects(DirectMessage::class.java, estimate)
            .reversed()
    } catch (_: Exception) {
        emptyList()
    }

    companion object {
        fun enableOfflinePersistence(db: FirebaseFirestore) {
            runCatching {
                db.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(persistentCacheSettings {})
                }
            }
        }
    }
}
