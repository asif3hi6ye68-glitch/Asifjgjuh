package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VidTubeRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun publishVideo_authenticatedUser_createsVideoDocument() = runBlocking {
        val uid = signInTestUser("creator@vidtube.com")
        val videoRepo = VideoRepository(firestore)

        val newVideo = VideoItem(
            userId = uid,
            channelName = "Test Channel",
            title = "Awesome Test Video",
            videoUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            youtubeVideoId = "dQw4w9WgXcQ",
            isShort = false,
            category = "Tech"
        )

        val result = withTimeout(5000L) {
            videoRepo.publishVideo(newVideo)
        }

        assertTrue(result.isSuccess)
        val videoId = result.getOrThrow()
        assertTrue(videoId.isNotEmpty())
    }

    @Test
    fun createOrUpdateProfile_authenticatedUser_createsProfile() = runBlocking {
        val uid = signInTestUser("user1@vidtube.com")
        val userRepo = UserRepository(firestore)

        val profile = UserProfile(
            userId = uid,
            displayName = "VidTube Pioneer",
            email = "user1@vidtube.com",
            channelHandle = "@pioneer"
        )

        val result = withTimeout(5000L) {
            userRepo.createOrUpdateProfile(profile)
        }

        assertTrue(result.isSuccess)
        val saved = withTimeout(5000L) {
            userRepo.observeProfile(uid).first()
        }
        assertNotNull(saved)
    }
}
