package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.UserProfile
import com.example.data.model.UserLike
import com.example.data.model.VideoItem
import com.example.data.model.WalletTransaction
import com.example.data.repository.UserRepository
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val videoRepository: VideoRepository,
    val currentUserId: String
) : ViewModel() {

    val profile: StateFlow<UserProfile?> = userRepository.observeProfile(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val myVideos: StateFlow<List<VideoItem>> = videoRepository.observeUserVideos(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val likedVideos: StateFlow<List<UserLike>> = videoRepository.observeLikedVideos(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val walletTransactions: StateFlow<List<WalletTransaction>> = userRepository.observeWalletTransactions(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _payoutMessage = MutableStateFlow<String?>(null)
    val payoutMessage: StateFlow<String?> = _payoutMessage.asStateFlow()

    fun updateProfile(displayName: String, bio: String, channelHandle: String, avatarUrl: String) {
        viewModelScope.launch {
            val current = profile.value ?: UserProfile(userId = currentUserId)
            val updated = current.copy(
                displayName = displayName,
                bio = bio,
                channelHandle = channelHandle,
                avatarUrl = avatarUrl
            )
            userRepository.createOrUpdateProfile(updated)
        }
    }

    fun requestPayout(amount: Double, method: String, accountDetails: String, onSuccess: () -> Unit) {
        val currentBalance = profile.value?.walletBalance ?: 0.0
        if (amount <= 0 || amount > currentBalance) {
            _payoutMessage.value = "Invalid payout amount or insufficient balance"
            return
        }

        viewModelScope.launch {
            val result = userRepository.requestPayout(currentUserId, amount, method, accountDetails)
            if (result.isSuccess) {
                _payoutMessage.value = "Payout request submitted successfully!"
                onSuccess()
            } else {
                _payoutMessage.value = "Payout failed: ${result.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun clearPayoutMessage() {
        _payoutMessage.value = null
    }

    fun claimDailyCreatorBonus() {
        viewModelScope.launch {
            userRepository.creditAdRevenue(currentUserId, 250.0)
        }
    }
}
