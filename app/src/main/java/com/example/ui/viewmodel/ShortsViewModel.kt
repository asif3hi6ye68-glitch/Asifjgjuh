package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CommentItem
import com.example.data.model.VideoItem
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ShortsViewModel(
    private val videoRepository: VideoRepository,
    private val currentUserId: String
) : ViewModel() {

    val shorts: StateFlow<List<VideoItem>> = videoRepository.observeVideos(isShortsOnly = true)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _likedShortIds = MutableStateFlow<Set<String>>(emptySet())
    val likedShortIds: StateFlow<Set<String>> = _likedShortIds.asStateFlow()

    private val _subscribedChannelIds = MutableStateFlow<Set<String>>(emptySet())
    val subscribedChannelIds: StateFlow<Set<String>> = _subscribedChannelIds.asStateFlow()

    private val _activeCommentsVideoId = MutableStateFlow<String?>(null)
    val activeCommentsVideoId: StateFlow<String?> = _activeCommentsVideoId.asStateFlow()

    private val _comments = MutableStateFlow<List<CommentItem>>(emptyList())
    val comments: StateFlow<List<CommentItem>> = _comments.asStateFlow()

    init {
        viewModelScope.launch {
            videoRepository.observeLikedVideos(currentUserId).collect { likes ->
                _likedShortIds.value = likes.map { it.videoId }.toSet()
            }
        }
        viewModelScope.launch {
            videoRepository.observeSubscriptions(currentUserId).collect { subs ->
                _subscribedChannelIds.value = subs.map { it.channelId }.toSet()
            }
        }
    }

    fun toggleLike(video: VideoItem) {
        val isCurrentlyLiked = _likedShortIds.value.contains(video.id)
        val newSet = if (isCurrentlyLiked) {
            _likedShortIds.value - video.id
        } else {
            _likedShortIds.value + video.id
        }
        _likedShortIds.value = newSet

        viewModelScope.launch {
            videoRepository.toggleLikeVideo(video, currentUserId, !isCurrentlyLiked)
        }
    }

    fun toggleSubscribe(channelId: String, channelName: String, channelAvatar: String) {
        val isSubscribed = _subscribedChannelIds.value.contains(channelId)
        val newSet = if (isSubscribed) {
            _subscribedChannelIds.value - channelId
        } else {
            _subscribedChannelIds.value + channelId
        }
        _subscribedChannelIds.value = newSet

        viewModelScope.launch {
            videoRepository.toggleSubscription(channelId, channelName, channelAvatar, currentUserId, !isSubscribed)
        }
    }

    fun openComments(videoId: String) {
        _activeCommentsVideoId.value = videoId
        viewModelScope.launch {
            videoRepository.observeComments(videoId).collect {
                _comments.value = it
            }
        }
    }

    fun closeComments() {
        _activeCommentsVideoId.value = null
        _comments.value = emptyList()
    }

    fun addComment(text: String, userName: String, userAvatar: String) {
        val vidId = _activeCommentsVideoId.value ?: return
        if (text.isBlank()) return

        val comment = CommentItem(
            videoId = vidId,
            userId = currentUserId,
            userName = userName,
            userAvatar = userAvatar,
            text = text.trim()
        )

        viewModelScope.launch {
            videoRepository.addComment(vidId, comment)
        }
    }

    fun markViewed(videoId: String) {
        viewModelScope.launch {
            videoRepository.incrementViews(videoId)
        }
    }
}
