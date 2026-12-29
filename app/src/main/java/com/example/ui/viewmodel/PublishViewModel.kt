package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.VideoItem
import com.example.data.repository.VideoRepository
import com.example.util.YouTubeHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PublishViewModel(
    private val videoRepository: VideoRepository,
    private val currentUserId: String,
    private val channelName: String,
    private val channelAvatar: String
) : ViewModel() {

    private val _videoUrl = MutableStateFlow("")
    val videoUrl: StateFlow<String> = _videoUrl.asStateFlow()

    private val _extractedYtId = MutableStateFlow<String?>(null)
    val extractedYtId: StateFlow<String?> = _extractedYtId.asStateFlow()

    private val _thumbnailUrl = MutableStateFlow("")
    val thumbnailUrl: StateFlow<String> = _thumbnailUrl.asStateFlow()

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title.asStateFlow()

    private val _description = MutableStateFlow("")
    val description: StateFlow<String> = _description.asStateFlow()

    private val _category = MutableStateFlow("Entertainment")
    val category: StateFlow<String> = _category.asStateFlow()

    private val _isShort = MutableStateFlow(false)
    val isShort: StateFlow<Boolean> = _isShort.asStateFlow()

    private val _durationSeconds = MutableStateFlow(180L)
    val durationSeconds: StateFlow<Long> = _durationSeconds.asStateFlow()

    private val _isPublishing = MutableStateFlow(false)
    val isPublishing: StateFlow<Boolean> = _isPublishing.asStateFlow()

    private val _publishSuccess = MutableStateFlow(false)
    val publishSuccess: StateFlow<Boolean> = _publishSuccess.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun onUrlChanged(url: String) {
        _videoUrl.value = url
        val id = YouTubeHelper.extractVideoId(url)
        _extractedYtId.value = id
        if (id != null) {
            val thumb = YouTubeHelper.getThumbnailUrl(id)
            _thumbnailUrl.value = thumb
            if (YouTubeHelper.isShortsUrl(url)) {
                _isShort.value = true
                _durationSeconds.value = 45L
            }
            if (_title.value.isBlank()) {
                _title.value = "Video #$id"
            }
        }
    }

    fun onTitleChanged(newTitle: String) {
        _title.value = newTitle
    }

    fun onDescriptionChanged(newDesc: String) {
        _description.value = newDesc
    }

    fun onCategoryChanged(newCat: String) {
        _category.value = newCat
    }

    fun onIsShortChanged(isShortVal: Boolean) {
        _isShort.value = isShortVal
        if (isShortVal && _durationSeconds.value > 60L) {
            _durationSeconds.value = 45L
        }
    }

    fun onDurationChanged(seconds: Long) {
        _durationSeconds.value = seconds
    }

    fun publish(onComplete: () -> Unit) {
        if (_videoUrl.value.isBlank()) {
            _errorMessage.value = "Please enter a valid YouTube or video link"
            return
        }
        if (_title.value.isBlank()) {
            _errorMessage.value = "Please provide a video title"
            return
        }

        _isPublishing.value = true
        _errorMessage.value = null

        val ytId = _extractedYtId.value ?: YouTubeHelper.extractVideoId(_videoUrl.value) ?: ""
        val thumb = if (_thumbnailUrl.value.isNotBlank()) _thumbnailUrl.value else YouTubeHelper.getThumbnailUrl(ytId)

        val newVideo = VideoItem(
            userId = currentUserId,
            channelName = channelName.ifBlank { "My Channel" },
            channelAvatar = channelAvatar,
            title = _title.value.trim(),
            description = _description.value.trim(),
            videoUrl = _videoUrl.value.trim(),
            youtubeVideoId = ytId,
            thumbnailUrl = thumb,
            isShort = _isShort.value,
            category = _category.value,
            durationSeconds = _durationSeconds.value
        )

        viewModelScope.launch {
            val result = videoRepository.publishVideo(newVideo)
            _isPublishing.value = false
            if (result.isSuccess) {
                _publishSuccess.value = true
                reset()
                onComplete()
            } else {
                _errorMessage.value = result.exceptionOrNull()?.localizedMessage ?: "Failed to publish video"
            }
        }
    }

    fun reset() {
        _videoUrl.value = ""
        _extractedYtId.value = null
        _thumbnailUrl.value = ""
        _title.value = ""
        _description.value = ""
        _isShort.value = false
        _publishSuccess.value = false
        _errorMessage.value = null
    }
}
