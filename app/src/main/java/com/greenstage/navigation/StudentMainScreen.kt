package com.greenstage.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.greenstage.app.R
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.User
import com.greenstage.data.repository.AnnouncementRepository
import com.greenstage.data.repository.AuthRepository
import com.greenstage.data.repository.BookmarkRepository
import com.greenstage.data.repository.CertificateRepository
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.FeedbackRepository
import com.greenstage.data.repository.ModerationRepository
import com.greenstage.data.repository.NotificationRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.data.repository.TeamRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.recommendation.EventRecommendationEngine
import com.greenstage.ui.announcements.CampusAnnouncementsScreen
import com.greenstage.ui.announcements.NotificationsInboxScreen
import com.greenstage.ui.announcements.StudentCertificatesScreen
import com.greenstage.ui.calendar.EventCalendarScreen
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.events.EventDetailsDialog
import com.greenstage.ui.events.EventViewModel
import com.greenstage.ui.events.ExploreEventsScreen
import com.greenstage.ui.events.ExploreEventsViewModel
import com.greenstage.ui.home.HomeScreen
import com.greenstage.ui.home.HomeViewModel
import com.greenstage.ui.onboarding.InterestOnboardingScreen
import com.greenstage.ui.organisations.OrganisationProfileScreen
import com.greenstage.ui.organisations.OrganisationsDirectoryScreen
import com.greenstage.ui.organisations.OrganisationsViewModel
import com.greenstage.ui.profile.ProfileScreen
import com.greenstage.ui.profile.ProfileViewModel
import com.greenstage.ui.saved.SavedEventsScreen
import com.greenstage.ui.saved.SavedEventsViewModel
import com.greenstage.ui.settings.StudentSettingsScreen
import com.greenstage.ui.teams.TeamFormationScreen

@Composable
fun StudentMainScreen(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    eventRepository: EventRepository,
    registrationRepository: RegistrationRepository,
    bookmarkRepository: BookmarkRepository,
    rootNavController: NavHostController,
    communityRepository: CommunityRepository? = null,
    moderationRepository: ModerationRepository? = null,
    feedbackRepository: FeedbackRepository? = null,
    certificateRepository: CertificateRepository? = null,
    teamRepository: TeamRepository? = null,
    announcementRepository: AnnouncementRepository? = null,
    notificationRepository: NotificationRepository? = null,
    recommendationEngine: EventRecommendationEngine = EventRecommendationEngine()
) {
    val studentNavController = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    val resolvedIdCardRepo = remember(context) {
        (context.applicationContext as? com.greenstage.app.GreenStageApplication)?.idCardImageRepository
            ?: com.greenstage.data.source.local.LocalIdCardImageRepository(context.applicationContext)
    }
    val navBackStackEntry by studentNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var onboardingUser by remember { mutableStateOf<User?>(null) }
    var checkedOnboarding by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!checkedOnboarding) {
            val u = userRepository.getCurrentUser().getOrNull()
            if (u != null && u.accountType == AccountType.STUDENT && !u.onboardingCompleted) {
                onboardingUser = u
            }
            checkedOnboarding = true
        }
    }

    if (onboardingUser != null) {
        InterestOnboardingScreen(
            user = onboardingUser!!,
            userRepository = userRepository,
            onFinished = { onboardingUser = null }
        )
        return
    }

    val topLevelRoutes = setOf(
        Routes.STUDENT_HOME,
        Routes.STUDENT_EXPLORE,
        Routes.STUDENT_SAVED,
        Routes.STUDENT_PROFILE,
        Routes.STUDENT_EVENT_DETAILS
    )
    val showChrome = currentRoute == null || currentRoute in topLevelRoutes

    Scaffold(
        containerColor = Surface,
        topBar = {
            if (showChrome) {
                StudentHeader(title = "Green Stage")
            }
        },
        bottomBar = {
            if (showChrome) {
                StudentBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        if (currentRoute != route) {
                            studentNavController.navigate(route) {
                                popUpTo(Routes.STUDENT_HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        NavHost(
            navController = studentNavController,
            startDestination = Routes.STUDENT_HOME,
            modifier = Modifier.padding(paddingValues)
        ) {
            composable(Routes.STUDENT_HOME) {
                val viewModel: HomeViewModel = viewModel(
                    factory = HomeViewModel.Factory(
                        eventRepository = eventRepository,
                        authRepository = authRepository,
                        userRepository = userRepository,
                        communityRepository = communityRepository,
                        registrationRepository = registrationRepository,
                        bookmarkRepository = bookmarkRepository,
                        announcementRepository = announcementRepository,
                        notificationRepository = notificationRepository,
                        recommendationEngine = recommendationEngine
                    )
                )
                HomeScreen(
                    viewModel = viewModel,
                    onEventClick = { eventId ->
                        studentNavController.navigate(String.format(Routes.STUDENT_EVENT_DETAILS_ROUTE, eventId))
                    },
                    onOpenCalendar = { studentNavController.navigate(Routes.STUDENT_CALENDAR) },
                    onOpenOrganisations = { studentNavController.navigate(Routes.STUDENT_ORGANISATIONS) },
                    onOpenAnnouncements = { studentNavController.navigate(Routes.STUDENT_ANNOUNCEMENTS) },
                    onOpenNotifications = { studentNavController.navigate(Routes.STUDENT_NOTIFICATIONS) }
                )
            }

            composable(Routes.STUDENT_EXPLORE) {
                val viewModel: ExploreEventsViewModel = viewModel(
                    factory = ExploreEventsViewModel.Factory(eventRepository)
                )
                ExploreEventsScreen(
                    viewModel = viewModel,
                    onEventClick = { eventId ->
                        studentNavController.navigate(String.format(Routes.STUDENT_EVENT_DETAILS_ROUTE, eventId))
                    }
                )
            }

            composable(Routes.STUDENT_SAVED) {
                val viewModel: SavedEventsViewModel = viewModel(
                    factory = SavedEventsViewModel.Factory(bookmarkRepository, registrationRepository, eventRepository)
                )
                SavedEventsScreen(
                    viewModel = viewModel,
                    onEventClick = { eventId ->
                        studentNavController.navigate(String.format(Routes.STUDENT_EVENT_DETAILS_ROUTE, eventId))
                    }
                )
            }

            composable(Routes.STUDENT_PROFILE) {
                val viewModel: ProfileViewModel = viewModel(
                    factory = ProfileViewModel.Factory(
                        userRepository = userRepository,
                        authRepository = authRepository,
                        registrationRepository = registrationRepository,
                        eventRepository = eventRepository
                    )
                )
                ProfileScreen(
                    viewModel = viewModel,
                    onOpenSettings = { studentNavController.navigate(Routes.STUDENT_SETTINGS) },
                    onOpenCertificates = { studentNavController.navigate(Routes.STUDENT_CERTIFICATES) },
                    onOpenOrganisations = { studentNavController.navigate(Routes.STUDENT_ORGANISATIONS) },
                    onOpenCalendar = { studentNavController.navigate(Routes.STUDENT_CALENDAR) },
                    onOpenIdCard = { studentNavController.navigate(Routes.STUDENT_ID_CARD) },
                    onOpenQrTicket = { evId ->
                        studentNavController.navigate(String.format(Routes.STUDENT_QR_TICKET_ROUTE, evId))
                    }
                )
            }

            composable(Routes.STUDENT_ID_CARD) {
                com.greenstage.ui.idcard.UniversityIdCardScreen(
                    userRepository = userRepository,
                    idCardImageRepository = resolvedIdCardRepo,
                    onBack = { studentNavController.popBackStack() }
                )
            }

            composable(
                route = Routes.STUDENT_QR_TICKET,
                arguments = listOf(navArgument(Routes.ARG_EVENT_ID) { type = NavType.StringType })
            ) { backStackEntry ->
                val eventId = backStackEntry.arguments?.getString(Routes.ARG_EVENT_ID) ?: ""
                com.greenstage.ui.qr.QrTicketDetailsScreen(
                    eventId = eventId,
                    eventRepository = eventRepository,
                    registrationRepository = registrationRepository,
                    userRepository = userRepository,
                    onBack = { studentNavController.popBackStack() }
                )
            }

            composable(Routes.STUDENT_SETTINGS) {
                StudentSettingsScreen(
                    userRepository = userRepository,
                    onBack = { studentNavController.popBackStack() }
                )
            }

            composable(Routes.STUDENT_CALENDAR) {
                if (communityRepository != null) {
                    EventCalendarScreen(
                        eventRepository = eventRepository,
                        registrationRepository = registrationRepository,
                        bookmarkRepository = bookmarkRepository,
                        communityRepository = communityRepository,
                        onEventClick = { eventId ->
                            studentNavController.navigate(String.format(Routes.STUDENT_EVENT_DETAILS_ROUTE, eventId))
                        },
                        onBack = { studentNavController.popBackStack() }
                    )
                }
            }

            composable(Routes.STUDENT_ORGANISATIONS) {
                if (communityRepository != null) {
                    val vm: OrganisationsViewModel = viewModel(
                        factory = OrganisationsViewModel.Factory(communityRepository, eventRepository)
                    )
                    OrganisationsDirectoryScreen(
                        viewModel = vm,
                        onOrganisationClick = { commId ->
                            studentNavController.navigate(String.format(Routes.STUDENT_ORGANISATION_PROFILE_ROUTE, commId))
                        },
                        onBack = { studentNavController.popBackStack() }
                    )
                }
            }

            composable(
                route = Routes.STUDENT_ORGANISATION_PROFILE,
                arguments = listOf(navArgument(Routes.ARG_COMMUNITY_ID) { type = NavType.StringType })
            ) { backStackEntry ->
                val commId = backStackEntry.arguments?.getString(Routes.ARG_COMMUNITY_ID) ?: ""
                if (communityRepository != null) {
                    val vm: OrganisationsViewModel = viewModel(
                        factory = OrganisationsViewModel.Factory(communityRepository, eventRepository)
                    )
                    OrganisationProfileScreen(
                        communityId = commId,
                        viewModel = vm,
                        onEventClick = { eventId ->
                            studentNavController.navigate(String.format(Routes.STUDENT_EVENT_DETAILS_ROUTE, eventId))
                        },
                        onBack = { studentNavController.popBackStack() }
                    )
                }
            }

            composable(Routes.STUDENT_ANNOUNCEMENTS) {
                if (announcementRepository != null) {
                    CampusAnnouncementsScreen(
                        announcementRepository = announcementRepository,
                        userRepository = userRepository,
                        onBack = { studentNavController.popBackStack() }
                    )
                }
            }

            composable(Routes.STUDENT_CERTIFICATES) {
                if (certificateRepository != null) {
                    StudentCertificatesScreen(
                        certificateRepository = certificateRepository,
                        onBack = { studentNavController.popBackStack() }
                    )
                }
            }

            composable(Routes.STUDENT_NOTIFICATIONS) {
                if (notificationRepository != null) {
                    NotificationsInboxScreen(
                        notificationRepository = notificationRepository,
                        onEventClick = { eventId ->
                            studentNavController.navigate(String.format(Routes.STUDENT_EVENT_DETAILS_ROUTE, eventId))
                        },
                        onBack = { studentNavController.popBackStack() }
                    )
                }
            }

            composable(
                route = Routes.STUDENT_TEAMS,
                arguments = listOf(navArgument(Routes.ARG_EVENT_ID) { type = NavType.StringType })
            ) { backStackEntry ->
                val eventId = backStackEntry.arguments?.getString(Routes.ARG_EVENT_ID) ?: ""
                if (teamRepository != null) {
                    TeamFormationScreen(
                        eventId = eventId,
                        eventRepository = eventRepository,
                        teamRepository = teamRepository,
                        userRepository = userRepository,
                        onBack = { studentNavController.popBackStack() }
                    )
                }
            }

            dialog(
                route = Routes.STUDENT_EVENT_DETAILS,
                arguments = listOf(navArgument(Routes.ARG_EVENT_ID) { type = NavType.StringType })
            ) { backStackEntry ->
                val eventId = backStackEntry.arguments?.getString(Routes.ARG_EVENT_ID) ?: ""
                val viewModel: EventViewModel = viewModel(
                    factory = EventViewModel.Factory(
                        eventRepository = eventRepository,
                        registrationRepository = registrationRepository,
                        bookmarkRepository = bookmarkRepository,
                        userRepository = userRepository,
                        communityRepository = communityRepository,
                        feedbackRepository = feedbackRepository,
                        certificateRepository = certificateRepository,
                        moderationRepository = moderationRepository,
                        idCardImageRepository = resolvedIdCardRepo
                    )
                )
                EventDetailsDialog(
                    eventId = eventId,
                    viewModel = viewModel,
                    onDismissRequest = { studentNavController.popBackStack() },
                    onOpenOrganisation = { commId ->
                        studentNavController.popBackStack()
                        studentNavController.navigate(String.format(Routes.STUDENT_ORGANISATION_PROFILE_ROUTE, commId))
                    },
                    onOpenTeams = { evId ->
                        studentNavController.popBackStack()
                        studentNavController.navigate(String.format(Routes.STUDENT_TEAMS_ROUTE, evId))
                    }
                )
            }
        }
    }
}

@Composable
private fun StudentBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    val items = listOf(
        Triple(Routes.STUDENT_HOME, "Home", R.drawable.home),
        Triple(Routes.STUDENT_EXPLORE, "Explore", R.drawable.explore),
        Triple(Routes.STUDENT_SAVED, "Saved", R.drawable.bookmark),
        Triple(Routes.STUDENT_PROFILE, "Profile", R.drawable.person)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard)
            .border(width = 2.dp, color = Outline)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (route, label, icon) ->
            val selected = currentRoute == route
            val shape = RoundedCornerShape(6.dp)
            Box(modifier = Modifier.weight(1f).height(48.dp).padding(1.dp)) {
                if (selected) {
                    Box(modifier = Modifier.matchParentSize().offset(x = 2.dp, y = 2.dp).background(Outline, shape))
                }
                Column(
                    modifier = Modifier
                        .matchParentSize()
                        .background(if (selected) Primary else Color.Transparent, shape)
                        .border(if (selected) 2.dp else 0.dp, if (selected) Outline else Color.Transparent, shape)
                        .clickable { onNavigate(route) }
                        .padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = label,
                        modifier = Modifier.size(20.dp),
                        tint = if (selected) OnPrimary else OnSurfaceCard
                    )
                    Text(
                        text = label,
                        color = if (selected) OnPrimary else OnSurfaceCard,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}
