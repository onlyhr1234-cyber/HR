package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.authStateFlow
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.repository.HrRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CreateVideoScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object HrRoutes {
    const val FEED = "feed"
    const val CREATE = "create"
    const val MESSAGES = "messages"
    const val PROFILE = "profile"
    const val CHAT = "chat/{conversationId}"
    const val CREATOR = "creator/{userId}"

    fun chat(conversationId: String) = "chat/$conversationId"
    fun creator(userId: String) = "creator/$userId"
}

private data class HrNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val hrTabs = listOf(
    HrNavTab(
        route = HrRoutes.FEED,
        labelRes = R.string.nav_feed,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_tab_feed"
    ),
    HrNavTab(
        route = HrRoutes.CREATE,
        labelRes = R.string.nav_create,
        selectedIcon = Icons.Filled.AddBox,
        unselectedIcon = Icons.Outlined.AddBox,
        testTag = "nav_tab_create"
    ),
    HrNavTab(
        route = HrRoutes.MESSAGES,
        labelRes = R.string.nav_messages,
        selectedIcon = Icons.Filled.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
        testTag = "nav_tab_messages"
    ),
    HrNavTab(
        route = HrRoutes.PROFILE,
        labelRes = R.string.nav_profile,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        testTag = "nav_tab_profile"
    )
)

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            HrAuthenticatedShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun HrAuthenticatedShell(currentUserId: String) {
    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(HrRepository(db), currentUserId)
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val myProfileState by mainViewModel.myProfileState.collectAsStateWithLifecycle()
    val allProfilesState by mainViewModel.allProfilesState.collectAsStateWithLifecycle()
    val videosState by mainViewModel.videosState.collectAsStateWithLifecycle()
    val likedVideoIds by mainViewModel.likedVideoIds.collectAsStateWithLifecycle()
    val conversationsState by mainViewModel.conversationsState.collectAsStateWithLifecycle()
    val statusMessage by mainViewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by mainViewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearStatusMessage()
        }
    }

    val myProfile = (myProfileState as? UiState.Success)?.data
    val allProfiles = (allProfilesState as? UiState.Success)?.data ?: emptyList()
    val allVideos = (videosState as? UiState.Success)?.data ?: emptyList()
    val conversations = (conversationsState as? UiState.Success)?.data ?: emptyList()

    val showTopLevelNav = currentRoute in setOf(
        HrRoutes.FEED,
        HrRoutes.CREATE,
        HrRoutes.MESSAGES,
        HrRoutes.PROFILE
    )

    val isFullBleedFeed = currentRoute == HrRoutes.FEED ||
        currentRoute?.startsWith("chat/") == true ||
        currentRoute?.startsWith("creator/") == true

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = if (isFullBleedFeed) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 6.dp
                    ) {
                        hrTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = CrimsonPrimary,
                                    indicatorColor = CrimsonPrimary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        hrTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = CrimsonPrimary,
                                    indicatorColor = CrimsonPrimary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = HrRoutes.FEED,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    composable(HrRoutes.FEED) {
                        FeedScreen(
                            currentUserId = currentUserId,
                            videosState = videosState,
                            likedVideoIds = likedVideoIds,
                            myProfile = myProfile,
                            allProfiles = allProfiles,
                            onToggleLike = { video -> mainViewModel.toggleLike(video) },
                            onDoubleTapLike = { video -> mainViewModel.likeIfUnliked(video) },
                            onAddComment = { video, text ->
                                val profile = myProfile ?: return@FeedScreen
                                mainViewModel.addComment(profile, video.id, text)
                            },
                            onShareToDm = { target, video, note ->
                                val profile = myProfile ?: return@FeedScreen
                                mainViewModel.shareVideoToUser(profile, target, video, note) { convoId ->
                                    navController.navigate(HrRoutes.chat(convoId))
                                }
                            },
                            onOpenCreatorProfile = { creatorId ->
                                if (creatorId == currentUserId) {
                                    navigateTopLevel(HrRoutes.PROFILE)
                                } else {
                                    navController.navigate(HrRoutes.creator(creatorId))
                                }
                            },
                            onNavigateToCreate = { navigateTopLevel(HrRoutes.CREATE) }
                        )
                    }

                    composable(HrRoutes.CREATE) {
                        CreateVideoScreen(
                            myProfile = myProfile,
                            isBusy = isBusy,
                            onPublishVideo = { profile, caption, headline, template, soundtrack, duration, localPath, url ->
                                mainViewModel.publishVideo(
                                    profile = profile,
                                    caption = caption,
                                    headlineOverlay = headline,
                                    template = template,
                                    soundtrackTitle = soundtrack,
                                    durationSec = duration,
                                    localVideoPath = localPath,
                                    videoUrl = url,
                                    onPublished = { navigateTopLevel(HrRoutes.FEED) }
                                )
                            }
                        )
                    }

                    composable(HrRoutes.MESSAGES) {
                        MessagesScreen(
                            currentUserId = currentUserId,
                            myProfile = myProfile,
                            conversationsState = conversationsState,
                            allProfilesState = allProfilesState,
                            onOpenConversation = { convo ->
                                navController.navigate(HrRoutes.chat(convo.id))
                            },
                            onStartChatWithProfile = { target ->
                                val profile = myProfile ?: return@MessagesScreen
                                mainViewModel.startOrOpenConversation(profile, target) { convoId ->
                                    navController.navigate(HrRoutes.chat(convoId))
                                }
                            }
                        )
                    }

                    composable(HrRoutes.PROFILE) {
                        val myVideos = remember(allVideos, currentUserId) {
                            allVideos.filter { it.authorId == currentUserId }
                        }
                        ProfileScreen(
                            profile = myProfile,
                            userVideos = myVideos,
                            isOwnProfile = true,
                            isBusy = isBusy,
                            onUpdateProfile = { username, displayName, bio, preset, avatarData, onDone ->
                                mainViewModel.updateProfile(username, displayName, bio, preset, avatarData, onDone)
                            },
                            onDeleteVideo = { videoId -> mainViewModel.deleteVideo(videoId) },
                            onMessageCreator = {}
                        )
                    }

                    composable(
                        route = HrRoutes.CHAT,
                        arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
                    ) { entry ->
                        val convoId = entry.arguments?.getString("conversationId") ?: ""
                        val conversation = conversations.firstOrNull { it.id == convoId }
                            ?: Conversation(
                                id = convoId,
                                participantIds = convoId.split("_").distinct().ifEmpty { listOf(currentUserId) }
                            )
                        val otherUid = conversation.participantIds.firstOrNull { it != currentUserId } ?: currentUserId
                        val otherProfile = allProfiles.firstOrNull { it.userId == otherUid }
                        ChatScreen(
                            currentUserId = currentUserId,
                            conversation = conversation,
                            otherProfile = otherProfile,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = HrRoutes.CREATOR,
                        arguments = listOf(navArgument("userId") { type = NavType.StringType })
                    ) { entry ->
                        val targetUserId = entry.arguments?.getString("userId") ?: ""
                        val targetProfile = allProfiles.firstOrNull { it.userId == targetUserId }
                        val targetVideos = remember(allVideos, targetUserId) {
                            allVideos.filter { it.authorId == targetUserId }
                        }
                        ProfileScreen(
                            profile = targetProfile,
                            userVideos = targetVideos,
                            isOwnProfile = false,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onUpdateProfile = { _, _, _, _, _, _ -> },
                            onDeleteVideo = {},
                            onMessageCreator = { target ->
                                val profile = myProfile ?: return@ProfileScreen
                                mainViewModel.startOrOpenConversation(profile, target) { convoId ->
                                    navController.navigate(HrRoutes.chat(convoId))
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
