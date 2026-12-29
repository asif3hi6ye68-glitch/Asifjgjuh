package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val channelHandle: String = "",
    val bio: String = "",
    val subscribersCount: Long = 0L,
    val walletBalance: Double = 0.0,
    val totalEarnings: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class VideoItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelName: String = "",
    val channelAvatar: String = "",
    val title: String = "",
    val description: String = "",
    val videoUrl: String = "",
    val youtubeVideoId: String = "",
    val thumbnailUrl: String = "",
    val isShort: Boolean = false,
    val category: String = "All",
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@IgnoreExtraProperties
data class CommentItem(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val userId: String = "",
    val userName: String = "",
    val userAvatar: String = "",
    val text: String = "",
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class UserLike(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val userId: String = "",
    val videoTitle: String = "",
    val thumbnailUrl: String = "",
    val channelName: String = "",
    val isShort: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class SubscriptionItem(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val channelAvatar: String = "",
    val userId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "ad_revenue", // ad_revenue, super_chat, payout, bonus
    val amount: Double = 0.0,
    val status: String = "completed", // completed, pending
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
