package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.signOut
import com.example.data.model.UiState
import com.example.data.repository.MessagingRepository
import com.example.data.repository.SocialRepository
import com.example.data.repository.UserAndProfileRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingFlowScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.ProviaTheme
import com.example.ui.viewmodel.ProviaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProviaTheme {
                ProviaAppRoot()
            }
        }
    }
}

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    EXPLORE("Explore", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_explore"),
    CREATE("Create", Icons.Rounded.AddBox, Icons.Outlined.AddBox, "nav_create"),
    MESSAGES("Messages", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_messages"),
    PROFILE("Profile", Icons.Rounded.Person, Icons.Outlined.PersonOutline, "nav_profile"),
}

@Composable
private fun ProviaAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    displayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ProviaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val userRepo = UserAndProfileRepository(db)
                val socialRepo = SocialRepository(db, userRepo)
                val messagingRepo = MessagingRepository(db, userRepo)
                ProviaViewModel(
                    userRepo = userRepo,
                    socialRepo = socialRepo,
                    messagingRepo = messagingRepo,
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                )
            }
        },
    )

    val handleSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    ProviaAuthenticatedContent(
        viewModel = viewModel,
        displayName = displayName,
        onSignOut = handleSignOut,
    )
}

@Composable
internal fun ProviaAuthenticatedContent(
    viewModel: ProviaViewModel,
    displayName: String,
    onSignOut: () -> Unit,
) {
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val notifState by viewModel.notificationsState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    when (val acc = accountState) {
        UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(acc.message, color = MaterialTheme.colorScheme.error)
                    Button(onClick = { viewModel.retrySync() }, modifier = Modifier.height(48.dp)) {
                        Text("Retry")
                    }
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.height(48.dp)) {
                        Text("Sign out")
                    }
                }
            }
        }

        is UiState.Success -> {
            val account = acc.data
            val profession = account?.professionEnum
            if (account == null || !account.onboardingCompleted || profession == null) {
                OnboardingFlowScreen(
                    initialName = displayName,
                    isBusy = isBusy,
                    onComplete = { fullName, mobile, prof, sub, bio, loc, skills, interests, ach, verified ->
                        viewModel.completeOnboarding(
                            fullName = fullName,
                            mobileNumber = mobile,
                            profession = prof,
                            subcategory = sub,
                            bio = bio,
                            location = loc,
                            skills = skills,
                            interests = interests,
                            achievements = ach,
                            phoneVerified = verified,
                        )
                    },
                    onSignOut = onSignOut,
                )
            } else {
                var activeTab by remember { mutableStateOf(MainTab.HOME) }
                var showNotifications by remember { mutableStateOf(false) }
                var viewingProfileUserId by remember { mutableStateOf<String?>(null) }
                var activeChatId by remember { mutableStateOf<String?>(null) }
                var switchToLatestTrigger by remember { mutableIntStateOf(0) }

                val selectTab: (MainTab) -> Unit = { tab ->
                    showNotifications = false
                    viewingProfileUserId = null
                    activeChatId = null
                    activeTab = tab
                }

                val unreadCount = (notifState as? UiState.Success)?.data?.count { !it.read } ?: 0

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideScreen = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!isWideScreen && !showNotifications && viewingProfileUserId == null && activeChatId == null) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp,
                                ) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { selectTab(tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            ),
                                            modifier = Modifier.testTag(tab.testTag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            if (isWideScreen && !showNotifications && viewingProfileUserId == null && activeChatId == null) {
                                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                    MainTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { selectTab(tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("${tab.testTag}_rail"),
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                when {
                                    showNotifications -> {
                                        NotificationsScreen(
                                            viewModel = viewModel,
                                            profession = profession,
                                            onBack = { showNotifications = false },
                                        )
                                    }

                                    viewingProfileUserId != null -> {
                                        ProfileScreen(
                                            viewModel = viewModel,
                                            profession = profession,
                                            viewingUserId = viewingProfileUserId!!,
                                            isSecondaryRoute = true,
                                            onBack = { viewingProfileUserId = null },
                                            onOpenChat = { convId ->
                                                viewingProfileUserId = null
                                                activeChatId = convId
                                                activeTab = MainTab.MESSAGES
                                            },
                                            onSignOut = onSignOut,
                                        )
                                    }

                                    else -> {
                                        when (activeTab) {
                                            MainTab.HOME -> HomeFeedScreen(
                                                viewModel = viewModel,
                                                profession = profession,
                                                unreadNotifications = unreadCount,
                                                onOpenNotifications = { showNotifications = true },
                                                onOpenCreate = { activeTab = MainTab.CREATE },
                                                onOpenProfile = { uid -> viewingProfileUserId = uid },
                                                switchToLatestTrigger = switchToLatestTrigger,
                                            )

                                            MainTab.EXPLORE -> ExploreScreen(
                                                viewModel = viewModel,
                                                profession = profession,
                                                onOpenProfile = { uid -> viewingProfileUserId = uid },
                                                onOpenChat = { convId ->
                                                    activeChatId = convId
                                                    activeTab = MainTab.MESSAGES
                                                },
                                            )

                                            MainTab.CREATE -> CreatePostScreen(
                                                viewModel = viewModel,
                                                profession = profession,
                                                onPostCreated = {
                                                    switchToLatestTrigger++
                                                    activeTab = MainTab.HOME
                                                },
                                                onBack = { activeTab = MainTab.HOME },
                                            )

                                            MainTab.MESSAGES -> MessagesScreen(
                                                viewModel = viewModel,
                                                profession = profession,
                                                activeConversationId = activeChatId,
                                                onSelectConversation = { activeChatId = it },
                                                onOpenExplore = { activeTab = MainTab.EXPLORE },
                                            )

                                            MainTab.PROFILE -> ProfileScreen(
                                                viewModel = viewModel,
                                                profession = profession,
                                                viewingUserId = viewModel.currentUserId,
                                                isSecondaryRoute = false,
                                                onBack = {},
                                                onOpenChat = { convId ->
                                                    activeChatId = convId
                                                    activeTab = MainTab.MESSAGES
                                                },
                                                onSignOut = onSignOut,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
