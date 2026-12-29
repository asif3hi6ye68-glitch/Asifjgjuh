package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.CommentItem
import com.example.data.model.SubscriptionItem
import com.example.data.model.UserLike
import com.example.data.model.VideoItem
import com.example.util.YouTubeHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VideoRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    /**
     * Observes videos with optional category and Shorts filtering.
     */
    fun observeVideos(category: String = "All", isShortsOnly: Boolean? = null): Flow<List<VideoItem>> = flow {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "videos"
        var query: Query = db.collection(path)
        if (isShortsOnly != null) {
            query = query.whereEqualTo("isShort", isShortsOnly)
        }
        if (category != "All" && category.isNotBlank()) {
            query = query.whereEqualTo("category", category)
        }

        emitAll(
            query.snapshots()
                .map { snapshot -> snapshot.toObjects(VideoItem::class.java) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    fun observeVideo(videoId: String): Flow<VideoItem?> = flow {
        val path = "videos/$videoId"
        emitAll(
            db.collection("videos").document(videoId).snapshots()
                .map { snapshot -> snapshot.toObject(VideoItem::class.java) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.GET, path)
                    emit(null)
                }
        )
    }

    fun observeUserVideos(userId: String): Flow<List<VideoItem>> = flow {
        val path = "videos"
        emitAll(
            db.collection("videos").whereEqualTo("userId", userId).snapshots()
                .map { snapshot -> snapshot.toObjects(VideoItem::class.java) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    suspend fun publishVideo(video: VideoItem): Result<String> {
        val uid = requireUserId()
        val docRef = db.collection("videos").document()
        val ytId = video.youtubeVideoId.ifBlank {
            YouTubeHelper.extractVideoId(video.videoUrl) ?: ""
        }
        val thumb = if (video.thumbnailUrl.isNotBlank()) {
            video.thumbnailUrl
        } else {
            YouTubeHelper.getThumbnailUrl(ytId)
        }

        val payload = mutableMapOf<String, Any>(
            "userId" to uid,
            "channelName" to video.channelName,
            "channelAvatar" to video.channelAvatar,
            "title" to video.title,
            "description" to video.description,
            "videoUrl" to video.videoUrl,
            "youtubeVideoId" to ytId,
            "thumbnailUrl" to thumb,
            "isShort" to video.isShort,
            "category" to video.category,
            "viewsCount" to 0L,
            "likesCount" to 0L,
            "commentsCount" to 0L,
            "durationSeconds" to video.durationSeconds,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun incrementViews(videoId: String) {
        val path = "videos/$videoId"
        try {
            db.collection("videos").document(videoId).update(
                mapOf(
                    "viewsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
        }
    }

    suspend fun toggleLikeVideo(video: VideoItem, userId: String, shouldLike: Boolean) {
        val likeDoc = db.collection("users").document(userId).collection("likes").document(video.id)
        val videoDoc = db.collection("videos").document(video.id)

        try {
            if (shouldLike) {
                val likePayload = mapOf(
                    "videoId" to video.id,
                    "userId" to userId,
                    "videoTitle" to video.title,
                    "thumbnailUrl" to video.thumbnailUrl,
                    "channelName" to video.channelName,
                    "isShort" to video.isShort,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                likeDoc.set(likePayload).await()
                videoDoc.update(
                    mapOf(
                        "likesCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                likeDoc.delete().await()
                videoDoc.update(
                    mapOf(
                        "likesCount" to FieldValue.increment(-1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, likeDoc.path)
        }
    }

    fun isLikedByMe(videoId: String, userId: String): Flow<Boolean> = callbackFlow {
        val doc = db.collection("users").document(userId).collection("likes").document(videoId)
        val registration = doc.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(false)
                return@addSnapshotListener
            }
            trySend(snapshot != null && snapshot.exists())
        }
        awaitClose { registration.remove() }
    }

    fun observeLikedVideos(userId: String): Flow<List<UserLike>> = flow {
        val path = "users/$userId/likes"
        emitAll(
            db.collection("users").document(userId).collection("likes")
                .snapshots()
                .map { snapshot -> snapshot.toObjects(UserLike::class.java) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    fun observeComments(videoId: String): Flow<List<CommentItem>> = flow {
        val path = "videos/$videoId/comments"
        emitAll(
            db.collection("videos").document(videoId).collection("comments")
                .snapshots()
                .map { snapshot -> snapshot.toObjects(CommentItem::class.java) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    suspend fun addComment(videoId: String, comment: CommentItem): Result<String> {
        val uid = requireUserId()
        val commentRef = db.collection("videos").document(videoId).collection("comments").document()
        val videoRef = db.collection("videos").document(videoId)

        val payload = mapOf(
            "videoId" to videoId,
            "userId" to uid,
            "userName" to comment.userName,
            "userAvatar" to comment.userAvatar,
            "text" to comment.text,
            "likesCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp()
        )

        return try {
            commentRef.set(payload).await()
            videoRef.update(
                mapOf(
                    "commentsCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(commentRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleSubscription(
        channelId: String,
        channelName: String,
        channelAvatar: String,
        userId: String,
        shouldSubscribe: Boolean
    ) {
        val subDoc = db.collection("users").document(userId).collection("subscriptions").document(channelId)
        val channelUserDoc = db.collection("users").document(channelId)

        try {
            if (shouldSubscribe) {
                val payload = mapOf(
                    "channelId" to channelId,
                    "channelName" to channelName,
                    "channelAvatar" to channelAvatar,
                    "userId" to userId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                subDoc.set(payload).await()
                try {
                    channelUserDoc.update("subscribersCount", FieldValue.increment(1)).await()
                } catch (_: Exception) {}
            } else {
                subDoc.delete().await()
                try {
                    channelUserDoc.update("subscribersCount", FieldValue.increment(-1)).await()
                } catch (_: Exception) {}
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, subDoc.path)
        }
    }

    fun isSubscribed(channelId: String, userId: String): Flow<Boolean> = callbackFlow {
        val doc = db.collection("users").document(userId).collection("subscriptions").document(channelId)
        val registration = doc.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(false)
                return@addSnapshotListener
            }
            trySend(snapshot != null && snapshot.exists())
        }
        awaitClose { registration.remove() }
    }

    fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>> = flow {
        val path = "users/$userId/subscriptions"
        emitAll(
            db.collection("users").document(userId).collection("subscriptions")
                .snapshots()
                .map { snapshot -> snapshot.toObjects(SubscriptionItem::class.java) }
                .catch { error ->
                    if (error is CancellationException) throw error
                    handleFirestoreError(error, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    /**
     * Seeds initial real YouTube videos and Shorts so the app is immediately alive and playable!
     */
    suspend fun seedInitialVideosIfEmpty() {
        val uid = auth.currentUser?.uid ?: return
        try {
            val existing = db.collection("videos").limit(1).get().await()
            if (!existing.isEmpty) return

            val starterVideos = listOf(
                VideoItem(
                    userId = uid,
                    channelName = "T-Series Music",
                    channelAvatar = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=150",
                    title = "Lofi Hip Hop Radio - Beats to Relax/Study to",
                    description = "Relaxing lofi chill beats for coding, studying, and relaxing 24/7.",
                    videoUrl = "https://www.youtube.com/watch?v=jfKfPfyJRdk",
                    youtubeVideoId = "jfKfPfyJRdk",
                    thumbnailUrl = "https://img.youtube.com/vi/jfKfPfyJRdk/hqdefault.jpg",
                    isShort = false,
                    category = "Music",
                    viewsCount = 1420500L,
                    likesCount = 89000L,
                    commentsCount = 2300L,
                    durationSeconds = 3600L
                ),
                VideoItem(
                    userId = uid,
                    channelName = "Android Developers",
                    channelAvatar = "https://images.unsplash.com/photo-1555774698-0b77e0d5fac6?w=150",
                    title = "What's new in Jetpack Compose & Android 16",
                    description = "Explore modern Android UI development, Material Design 3, and performance tips.",
                    videoUrl = "https://www.youtube.com/watch?v=D3h6tF2Gv90",
                    youtubeVideoId = "D3h6tF2Gv90",
                    thumbnailUrl = "https://img.youtube.com/vi/D3h6tF2Gv90/hqdefault.jpg",
                    isShort = false,
                    category = "Tech",
                    viewsCount = 520000L,
                    likesCount = 41200L,
                    commentsCount = 850L,
                    durationSeconds = 940L
                ),
                VideoItem(
                    userId = uid,
                    channelName = "MrBeast Tech",
                    channelAvatar = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                    title = "I Tested Every Smartphone on Earth!",
                    description = "From $50 budget phones to $5000 futuristic folding phones. Which one wins?",
                    videoUrl = "https://www.youtube.com/watch?v=0e3GPea1Tyg",
                    youtubeVideoId = "0e3GPea1Tyg",
                    thumbnailUrl = "https://img.youtube.com/vi/0e3GPea1Tyg/hqdefault.jpg",
                    isShort = false,
                    category = "Entertainment",
                    viewsCount = 8900000L,
                    likesCount = 740000L,
                    commentsCount = 19500L,
                    durationSeconds = 812L
                ),
                // Shorts / TikTok style vertical items
                VideoItem(
                    userId = uid,
                    channelName = "Shorts Creator Hub",
                    channelAvatar = "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150",
                    title = "Mind-blowing Magic Trick Exposed! ⚡️ #shorts",
                    description = "Wait for the ending! How did he do that card transition? Like and share!",
                    videoUrl = "https://www.youtube.com/shorts/kJQP7kiw5Fk",
                    youtubeVideoId = "kJQP7kiw5Fk",
                    thumbnailUrl = "https://img.youtube.com/vi/kJQP7kiw5Fk/hqdefault.jpg",
                    isShort = true,
                    category = "Entertainment",
                    viewsCount = 3200400L,
                    likesCount = 210000L,
                    commentsCount = 4500L,
                    durationSeconds = 45L
                ),
                VideoItem(
                    userId = uid,
                    channelName = "Speed Cooking",
                    channelAvatar = "https://images.unsplash.com/photo-1570295999919-56ceb5ecca61?w=150",
                    title = "30-Second Crispy Cheese Toast Recipe 🧀 #shorts",
                    description = "The ultimate late night snack. Try this right now!",
                    videoUrl = "https://www.youtube.com/shorts/9bZkp7q19f0",
                    youtubeVideoId = "9bZkp7q19f0",
                    thumbnailUrl = "https://img.youtube.com/vi/9bZkp7q19f0/hqdefault.jpg",
                    isShort = true,
                    category = "Shorts",
                    viewsCount = 1850000L,
                    likesCount = 135000L,
                    commentsCount = 2800L,
                    durationSeconds = 30L
                ),
                VideoItem(
                    userId = uid,
                    channelName = "Gaming Pulse",
                    channelAvatar = "https://images.unsplash.com/photo-1566492031773-4f4e44671857?w=150",
                    title = "Insane 1v4 Clutch in GTA 6 Online! 🔥 #shorts",
                    description = "Never give up until the final round. Rate this clutch 1-10!",
                    videoUrl = "https://www.youtube.com/shorts/fJ9rUzIMcZQ",
                    youtubeVideoId = "fJ9rUzIMcZQ",
                    thumbnailUrl = "https://img.youtube.com/vi/fJ9rUzIMcZQ/hqdefault.jpg",
                    isShort = true,
                    category = "Gaming",
                    viewsCount = 4100000L,
                    likesCount = 380000L,
                    commentsCount = 8900L,
                    durationSeconds = 58L
                )
            )

            for (v in starterVideos) {
                publishVideo(v)
            }
        } catch (_: Exception) {}
    }
}
