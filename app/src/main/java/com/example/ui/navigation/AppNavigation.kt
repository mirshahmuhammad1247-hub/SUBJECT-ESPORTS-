package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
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
import com.example.data.model.UiState
import com.example.ui.components.ErrorStateBox
import com.example.ui.components.FloatingAiBubbleOverlay
import com.example.ui.screens.admin.AdminAnnouncementsScreen
import com.example.ui.screens.admin.AdminDashboardScreen
import com.example.ui.screens.admin.AdminModerationScreen
import com.example.ui.screens.admin.AdminPaymentSettingsScreen
import com.example.ui.screens.admin.AdminRegistrationsScreen
import com.example.ui.screens.admin.AdminSchedulerScreen
import com.example.ui.screens.admin.AdminSponsorsScreen
import com.example.ui.screens.admin.AdminSupportInboxScreen
import com.example.ui.screens.admin.AdminTeamChatRoomScreen
import com.example.ui.screens.admin.AdminTeamChatsListScreen
import com.example.ui.screens.admin.AdminTournamentEditorScreen
import com.example.ui.screens.player.AuthScreen
import com.example.ui.screens.player.HomeScreen
import com.example.ui.screens.player.MainGcScreen
import com.example.ui.screens.player.NotificationsScreen
import com.example.ui.screens.player.ProfileScreen
import com.example.ui.screens.player.SupportChatScreen
import com.example.ui.screens.player.SupportThreadListScreen
import com.example.ui.screens.player.TeamChatHubScreen
import com.example.ui.screens.player.TeamRoomChatScreen
import com.example.ui.screens.player.TournamentDetailScreen
import com.example.ui.screens.player.TournamentsListScreen
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.NeonEmber
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object Routes {
    const val HOME = "home"
    const val TOURNAMENTS = "tournaments"
    const val TOURNAMENT_DETAIL = "tournament/{id}"
    const val TEAM_CHATS = "team_chats"
    const val TEAM_CHAT_ROOM = "team_chat/{id}"
    const val MAIN_GC = "main_gc"
    const val SUPPORT = "support"
    const val SUPPORT_THREAD = "support/{id}"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"

    const val ADMIN_DASH = "admin_dash"
    const val ADMIN_TOURNAMENTS = "admin_tournaments"
    const val ADMIN_REGISTRATIONS = "admin_registrations"
    const val ADMIN_PAYMENT = "admin_payment"
    const val ADMIN_SPONSORS = "admin_sponsors"
    const val ADMIN_TEAM_CHATS = "admin_team_chats"
    const val ADMIN_TEAM_CHAT_ROOM = "admin_team_chat/{id}"
    const val ADMIN_SUPPORT = "admin_support"
    const val ADMIN_ANNOUNCEMENTS = "admin_announcements"
    const val ADMIN_SCHEDULER = "admin_scheduler"
    const val ADMIN_MODERATION = "admin_moderation"

    fun tournamentDetail(id: String) = "tournament/$id"
    fun teamChatRoom(id: String) = "team_chat/$id"
    fun adminTeamChatRoom(id: String) = "admin_team_chat/$id"
    fun supportThread(id: String) = "support/$id"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val PLAYER_TABS = listOf(
    BottomNavTab(Routes.HOME, "Home", Icons.Default.Home, "nav_home"),
    BottomNavTab(Routes.TOURNAMENTS, "Events", Icons.Default.EmojiEvents, "nav_tournaments"),
    BottomNavTab(Routes.MAIN_GC, "Main GC", Icons.Default.Campaign, "nav_main_gc"),
    BottomNavTab(Routes.TEAM_CHATS, "Tour Chat", Icons.Default.Groups, "nav_team_chats"),
    BottomNavTab(Routes.SUPPORT, "Support", Icons.Default.SupportAgent, "nav_support"),
    BottomNavTab(Routes.PROFILE, "Profile", Icons.Default.Person, "nav_profile")
)

private fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val auth = Firebase.auth
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    auth.addAuthStateListener(listener)
    awaitClose { auth.removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation() {
    val currentUser by remember { authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    val context = LocalContext.current
    val databaseId = remember(context) { context.getString(R.string.firestore_database_id) }

    LaunchedEffect(user.uid) {
        runCatching { FirebaseMessaging.getInstance().subscribeToTopic("main_gc").await() }
        runCatching { FirebaseMessaging.getInstance().subscribeToTopic("daily_scrims").await() }
    }

    key(user.uid) {
        val mainViewModel: MainViewModel = viewModel(
            key = "main_${user.uid}",
            factory = viewModelFactory {
                initializer { MainViewModel(databaseId = databaseId, currentUserId = user.uid) }
            }
        )
        val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
        val profile = (profileState as? UiState.Success)?.data
        val isAdmin = profile?.effectiveAdmin == true

        val adminViewModel: AdminViewModel? = if (isAdmin) {
            viewModel(
                key = "admin_${user.uid}",
                factory = viewModelFactory {
                    initializer { AdminViewModel(databaseId = databaseId, currentUserId = user.uid) }
                }
            )
        } else {
            null
        }

        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val showBottomBar = PLAYER_TABS.any { it.route == currentRoute }

        Scaffold(
            containerColor = BgObsidian,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = SurfaceDark) {
                        PLAYER_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = NeonEmber,
                                    selectedTextColor = NeonEmber,
                                    indicatorColor = SurfaceElevated,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { outerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(outerPadding)
                    .consumeWindowInsets(outerPadding)
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    enterTransition = {
                        fadeIn(tween(240)) +
                            slideInVertically(tween(260)) { it / 16 } +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(260))
                    },
                    exitTransition = { fadeOut(tween(180)) },
                    popEnterTransition = {
                        fadeIn(tween(220)) + scaleIn(initialScale = 0.97f, animationSpec = tween(220))
                    },
                    popExitTransition = { fadeOut(tween(180)) }
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            viewModel = mainViewModel,
                            profile = profile,
                            onOpenTournament = { id -> navController.navigate(Routes.tournamentDetail(id)) },
                            onOpenTeamChats = {
                                navController.navigate(Routes.TEAM_CHATS) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenMainGc = {
                                navController.navigate(Routes.MAIN_GC) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                            onOpenAdmin = { navController.navigate(Routes.ADMIN_DASH) }
                        )
                    }

                    composable(Routes.TOURNAMENTS) {
                        TournamentsListScreen(
                            viewModel = mainViewModel,
                            onOpenTournament = { id -> navController.navigate(Routes.tournamentDetail(id)) }
                        )
                    }

                    composable(
                        route = Routes.TOURNAMENT_DETAIL,
                        arguments = listOf(navArgument("id") { type = NavType.StringType })
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        TournamentDetailScreen(
                            tournamentId = id,
                            viewModel = mainViewModel,
                            profile = profile,
                            onOpenTeamChat = { tId -> navController.navigate(Routes.teamChatRoom(tId)) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.TEAM_CHATS) {
                        TeamChatHubScreen(
                            viewModel = mainViewModel,
                            profile = profile,
                            onOpenTeamChat = { tId ->
                                if (isAdmin) {
                                    navController.navigate(Routes.adminTeamChatRoom(tId))
                                } else {
                                    navController.navigate(Routes.teamChatRoom(tId))
                                }
                            },
                            onOpenTournament = { tId -> navController.navigate(Routes.tournamentDetail(tId)) },
                            onBrowseTournaments = {
                                navController.navigate(Routes.TOURNAMENTS) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(
                        route = Routes.TEAM_CHAT_ROOM,
                        arguments = listOf(navArgument("id") { type = NavType.StringType })
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        TeamRoomChatScreen(
                            tournamentId = id,
                            viewModel = mainViewModel,
                            profile = profile,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.MAIN_GC) {
                        MainGcScreen(
                            viewModel = mainViewModel,
                            onOpenTeamChats = {
                                navController.navigate(Routes.TEAM_CHATS) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    composable(Routes.SUPPORT) {
                        SupportThreadListScreen(
                            viewModel = mainViewModel,
                            profile = profile,
                            onOpenThread = { id -> navController.navigate(Routes.supportThread(id)) }
                        )
                    }

                    composable(
                        route = Routes.SUPPORT_THREAD,
                        arguments = listOf(navArgument("id") { type = NavType.StringType })
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        SupportChatScreen(
                            threadId = id,
                            viewModel = mainViewModel,
                            profile = profile,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.NOTIFICATIONS) {
                        NotificationsScreen(
                            viewModel = mainViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.PROFILE) {
                        ProfileScreen(
                            viewModel = mainViewModel,
                            profile = profile,
                            onOpenAdmin = { navController.navigate(Routes.ADMIN_DASH) }
                        )
                    }

                    composable(Routes.ADMIN_DASH) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminDashboardScreen(
                                adminViewModel = vm,
                                profile = profile,
                                onBack = { navController.popBackStack() },
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }
                    }

                    composable(Routes.ADMIN_TOURNAMENTS) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminTournamentEditorScreen(
                                mainViewModel = mainViewModel,
                                adminViewModel = vm,
                                onOpenTeamChat = { tId -> navController.navigate(Routes.adminTeamChatRoom(tId)) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_REGISTRATIONS) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminRegistrationsScreen(
                                adminViewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_TEAM_CHATS) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { _ ->
                            AdminTeamChatsListScreen(
                                mainViewModel = mainViewModel,
                                onOpenRoom = { tId -> navController.navigate(Routes.adminTeamChatRoom(tId)) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(
                        route = Routes.ADMIN_TEAM_CHAT_ROOM,
                        arguments = listOf(navArgument("id") { type = NavType.StringType })
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminTeamChatRoomScreen(
                                tournamentId = id,
                                mainViewModel = mainViewModel,
                                adminViewModel = vm,
                                profile = profile,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_SUPPORT) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminSupportInboxScreen(
                                adminViewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_ANNOUNCEMENTS) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminAnnouncementsScreen(
                                mainViewModel = mainViewModel,
                                adminViewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_SCHEDULER) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminSchedulerScreen(
                                mainViewModel = mainViewModel,
                                adminViewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_MODERATION) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminModerationScreen(
                                adminViewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_PAYMENT) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminPaymentSettingsScreen(
                                adminViewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    composable(Routes.ADMIN_SPONSORS) {
                        AdminGate(profileState = profileState, adminViewModel = adminViewModel) { vm ->
                            AdminSponsorsScreen(
                                adminViewModel = vm,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }

                // Free Floating AI Bubble (Always accessible across all screens)
                FloatingAiBubbleOverlay(viewModel = mainViewModel)
            }
        }
    }
}

@Composable
private fun AdminGate(
    profileState: UiState<com.example.data.model.UserProfile?>,
    adminViewModel: AdminViewModel?,
    content: @Composable (AdminViewModel) -> Unit
) {
    when {
        profileState is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = NeonEmber)
        }
        adminViewModel != null -> content(adminViewModel)
        else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ErrorStateBox("Admin privileges required to access this console.")
        }
    }
}
