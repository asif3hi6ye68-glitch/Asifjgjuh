package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.data.repository.UserRepository
import com.example.data.repository.VideoRepository
import com.example.ui.auth.AuthManager
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublishScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.VideoDetailScreen
import com.example.ui.theme.YouTubeRed
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.ProfileViewModel
import com.example.ui.viewmodel.PublishViewModel
import com.example.ui.viewmodel.ShortsViewModel
import com.google.firebase.auth.FirebaseUser

enum class AppTab(val title: String) {
    HOME("Home"),
    SHORTS("Shorts"),
    SUBSCRIPTIONS("Subscriptions"),
    YOU("You")
}

@Composable
fun MainAppScaffold(
    currentUserId: String,
    currentUser: FirebaseUser
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val videoRepository = remember { VideoRepository(context) }
    val userRepository = remember { UserRepository(context) }

    val homeViewModel = remember { HomeViewModel(videoRepository) }
    val shortsViewModel = remember { ShortsViewModel(videoRepository, currentUserId) }
    val profileViewModel = remember { ProfileViewModel(userRepository, videoRepository, currentUserId) }

    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var activeDetailVideo by remember { mutableStateOf<VideoItem?>(null) }
    var isPublishScreenOpen by remember { mutableStateOf(false) }

    // Ensure user profile document exists in Firestore
    LaunchedEffect(currentUserId) {
        val initialProfile = UserProfile(
            userId = currentUserId,
            displayName = currentUser.displayName ?: "Creator",
            email = currentUser.email ?: "",
            avatarUrl = currentUser.photoUrl?.toString() ?: "",
            channelHandle = "@${(currentUser.displayName ?: "creator").replace(" ", "").lowercase()}"
        )
        userRepository.createOrUpdateProfile(initialProfile)
    }

    val publishViewModel = remember(currentUserId, currentUser) {
        PublishViewModel(
            videoRepository = videoRepository,
            currentUserId = currentUserId,
            channelName = currentUser.displayName ?: "My Channel",
            channelAvatar = currentUser.photoUrl?.toString() ?: ""
        )
    }

    if (activeDetailVideo != null) {
        VideoDetailScreen(
            video = activeDetailVideo!!,
            videoRepository = videoRepository,
            currentUserId = currentUserId,
            currentUserName = currentUser.displayName ?: "User",
            currentUserAvatar = currentUser.photoUrl?.toString() ?: "",
            onBackClick = { activeDetailVideo = null },
            onSelectRelatedVideo = { newVid ->
                activeDetailVideo = newVid
            }
        )
        return
    }

    if (isPublishScreenOpen) {
        PublishScreen(
            viewModel = publishViewModel,
            onBackClick = { isPublishScreenOpen = false },
            onPublished = {
                isPublishScreenOpen = false
                selectedTab = AppTab.HOME
            }
        )
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                // Home
                NavigationBarItem(
                    selected = selectedTab == AppTab.HOME,
                    onClick = { selectedTab = AppTab.HOME },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == AppTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                            contentDescription = "Home"
                        )
                    },
                    label = { Text("Home", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = YouTubeRed,
                        selectedTextColor = YouTubeRed,
                        indicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("nav_home")
                )

                // Shorts
                NavigationBarItem(
                    selected = selectedTab == AppTab.SHORTS,
                    onClick = { selectedTab = AppTab.SHORTS },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == AppTab.SHORTS) Icons.Filled.SlowMotionVideo else Icons.Outlined.SlowMotionVideo,
                            contentDescription = "Shorts"
                        )
                    },
                    label = { Text("Shorts", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = YouTubeRed,
                        selectedTextColor = YouTubeRed,
                        indicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("nav_shorts")
                )

                // Subscriptions
                NavigationBarItem(
                    selected = selectedTab == AppTab.SUBSCRIPTIONS,
                    onClick = { selectedTab = AppTab.SUBSCRIPTIONS },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == AppTab.SUBSCRIPTIONS) Icons.Filled.Subscriptions else Icons.Outlined.Subscriptions,
                            contentDescription = "Subscriptions"
                        )
                    },
                    label = { Text("Subscriptions", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = YouTubeRed,
                        selectedTextColor = YouTubeRed,
                        indicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("nav_subscriptions")
                )

                // You / Profile
                NavigationBarItem(
                    selected = selectedTab == AppTab.YOU,
                    onClick = { selectedTab = AppTab.YOU },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == AppTab.YOU) Icons.Filled.Person else Icons.Outlined.Person,
                            contentDescription = "You"
                        )
                    },
                    label = { Text("You", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = YouTubeRed,
                        selectedTextColor = YouTubeRed,
                        indicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.testTag("nav_you")
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                AppTab.HOME -> {
                    HomeScreen(
                        viewModel = homeViewModel,
                        userAvatarUrl = currentUser.photoUrl?.toString() ?: "",
                        onVideoClick = { vid -> activeDetailVideo = vid },
                        onNavigateToAdd = { isPublishScreenOpen = true },
                        onNavigateToShorts = { selectedTab = AppTab.SHORTS },
                        onProfileClick = { selectedTab = AppTab.YOU }
                    )
                }
                AppTab.SHORTS -> {
                    ShortsScreen(
                        viewModel = shortsViewModel,
                        userName = currentUser.displayName ?: "Creator",
                        userAvatar = currentUser.photoUrl?.toString() ?: ""
                    )
                }
                AppTab.SUBSCRIPTIONS -> {
                    SubscriptionsScreen(
                        videoRepository = videoRepository,
                        currentUserId = currentUserId,
                        onVideoClick = { vid -> activeDetailVideo = vid }
                    )
                }
                AppTab.YOU -> {
                    ProfileScreen(
                        viewModel = profileViewModel,
                        onSignOutClick = {
                            AuthManager.signOut(credentialManager, coroutineScope)
                        },
                        onVideoClick = { vid -> activeDetailVideo = vid }
                    )
                }
            }
        }
    }
}
