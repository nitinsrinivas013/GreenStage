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
import androidx.compose.runtime.getValue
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
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.greenstage.ai.EventAiService
import com.greenstage.ai.LocalSemanticAiService
import com.greenstage.app.R
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.repository.AuthRepository
import com.greenstage.data.repository.BookmarkRepository
import com.greenstage.data.repository.CertificateRepository
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.FeedbackRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.data.repository.VerificationRepository
import com.greenstage.ui.admin.createevent.CreateEventScreen
import com.greenstage.ui.admin.createevent.CreateEventViewModel
import com.greenstage.ui.admin.dashboard.DashboardScreen
import com.greenstage.ui.admin.dashboard.DashboardViewModel
import com.greenstage.ui.admin.myevents.MyEventsScreen
import com.greenstage.ui.admin.myevents.MyEventsViewModel
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.events.EditEventScreen
import com.greenstage.ui.events.EventDetailsScreen
import com.greenstage.ui.events.EventViewModel
import com.greenstage.ui.organiser.analytics.OrganiserAnalyticsScreen
import com.greenstage.ui.organiser.verification.OrganiserVerificationScreen
import com.greenstage.ui.organiser.verification.OrganiserVerificationViewModel
import com.greenstage.ui.profile.ProfileScreen
import com.greenstage.ui.profile.ProfileViewModel
import com.greenstage.ui.qr.QrCheckInScreen

@Composable
fun AdminMainScreen(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    communityRepository: CommunityRepository,
    eventRepository: EventRepository,
    registrationRepository: RegistrationRepository,
    bookmarkRepository: BookmarkRepository,
    rootNavController: NavHostController,
    verificationRepository: VerificationRepository? = null,
    feedbackRepository: FeedbackRepository? = null,
    certificateRepository: CertificateRepository? = null,
    eventAiService: EventAiService = LocalSemanticAiService()
) {
    val adminNavController = rememberNavController()
    val context = androidx.compose.ui.platform.LocalContext.current
    val resolvedIdCardRepo = androidx.compose.runtime.remember(context) {
        (context.applicationContext as? com.greenstage.app.GreenStageApplication)?.idCardImageRepository
            ?: com.greenstage.data.source.local.LocalIdCardImageRepository(context.applicationContext)
    }
    val navBackStackEntry by adminNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val topLevelRoutes = setOf(
        Routes.ADMIN_DASHBOARD,
        Routes.ADMIN_MY_EVENTS,
        Routes.ADMIN_CREATE_EVENT,
        Routes.ADMIN_PROFILE
    )
    val showChrome = currentRoute == null || currentRoute in topLevelRoutes

    Scaffold(
        containerColor = Surface,
        topBar = {
            if (showChrome) {
                StudentHeader(title = "Green Stage - Organiser")
            }
        },
        bottomBar = {
            if (showChrome) {
                AdminBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        if (currentRoute != route) {
                            adminNavController.navigate(route) {
                                popUpTo(Routes.ADMIN_DASHBOARD) { saveState = true }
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
            navController = adminNavController,
            startDestination = Routes.ADMIN_DASHBOARD,
            modifier = Modifier.padding(paddingValues)
        ) {
            composable(Routes.ADMIN_DASHBOARD) {
                val viewModel: DashboardViewModel = viewModel(
                    factory = DashboardViewModel.Factory(communityRepository, eventRepository, authRepository)
                )
                DashboardScreen(
                    viewModel = viewModel,
                    onCreateEventClick = {
                        adminNavController.navigate(Routes.ADMIN_CREATE_EVENT) {
                            popUpTo(Routes.ADMIN_DASHBOARD) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onEventClick = { eventId ->
                        adminNavController.navigate(String.format(Routes.ADMIN_EVENT_DETAILS_ROUTE, eventId))
                    },
                    onOpenVerification = { adminNavController.navigate(Routes.ADMIN_VERIFICATION) },
                    onOpenAnalytics = { adminNavController.navigate(Routes.ADMIN_ANALYTICS) }
                )
            }

            composable(Routes.ADMIN_MY_EVENTS) {
                val viewModel: MyEventsViewModel = viewModel(
                    factory = MyEventsViewModel.Factory(communityRepository, eventRepository)
                )
                MyEventsScreen(
                    viewModel = viewModel,
                    onCreateEventClick = { adminNavController.navigate(Routes.ADMIN_CREATE_EVENT) },
                    onEventClick = { eventId ->
                        adminNavController.navigate(String.format(Routes.ADMIN_EVENT_DETAILS_ROUTE, eventId))
                    },
                    onEditEventClick = { eventId ->
                        adminNavController.navigate(String.format(Routes.ADMIN_EDIT_EVENT_ROUTE, eventId))
                    }
                )
            }

            composable(Routes.ADMIN_CREATE_EVENT) {
                val viewModel: CreateEventViewModel = viewModel(
                    factory = CreateEventViewModel.Factory(
                        eventRepository = eventRepository,
                        communityRepository = communityRepository,
                        aiService = eventAiService,
                        userRepository = userRepository,
                        idCardImageRepository = resolvedIdCardRepo
                    )
                )
                CreateEventScreen(
                    viewModel = viewModel,
                    onEventCreated = {
                        adminNavController.navigate(Routes.ADMIN_MY_EVENTS) {
                            popUpTo(Routes.ADMIN_DASHBOARD) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                    onBackClick = { adminNavController.popBackStack() }
                )
            }

            composable(Routes.ADMIN_PROFILE) {
                val viewModel: ProfileViewModel = viewModel(
                    factory = ProfileViewModel.Factory(userRepository, authRepository)
                )
                ProfileScreen(
                    viewModel = viewModel,
                    onOpenVerification = { adminNavController.navigate(Routes.ADMIN_VERIFICATION) },
                    onOpenAnalytics = { adminNavController.navigate(Routes.ADMIN_ANALYTICS) },
                    onOpenIdCard = { adminNavController.navigate(Routes.ADMIN_ID_CARD) }
                )
            }

            composable(Routes.ADMIN_ID_CARD) {
                com.greenstage.ui.idcard.UniversityIdCardScreen(
                    userRepository = userRepository,
                    idCardImageRepository = resolvedIdCardRepo,
                    onBack = { adminNavController.popBackStack() }
                )
            }

            composable(Routes.ADMIN_VERIFICATION) {
                if (verificationRepository != null) {
                    val vm: OrganiserVerificationViewModel = viewModel(
                        factory = OrganiserVerificationViewModel.Factory(
                            userRepository,
                            communityRepository,
                            verificationRepository
                        )
                    )
                    OrganiserVerificationScreen(
                        viewModel = vm,
                        onBack = { adminNavController.popBackStack() }
                    )
                }
            }

            composable(Routes.ADMIN_ANALYTICS) {
                if (feedbackRepository != null) {
                    OrganiserAnalyticsScreen(
                        eventRepository = eventRepository,
                        registrationRepository = registrationRepository,
                        feedbackRepository = feedbackRepository,
                        onBack = { adminNavController.popBackStack() }
                    )
                }
            }

            composable(
                route = Routes.ADMIN_EVENT_DETAILS,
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
                        certificateRepository = certificateRepository
                    )
                )
                EventDetailsScreen(
                    eventId = eventId,
                    viewModel = viewModel,
                    isAdmin = true,
                    onBack = { adminNavController.popBackStack() },
                    onEditEvent = { evId ->
                        adminNavController.navigate(String.format(Routes.ADMIN_EDIT_EVENT_ROUTE, evId))
                    },
                    onOpenCheckIn = { evId ->
                        adminNavController.navigate(String.format(Routes.ADMIN_CHECK_IN_ROUTE, evId))
                    }
                )
            }

            composable(
                route = Routes.ADMIN_EDIT_EVENT,
                arguments = listOf(navArgument(Routes.ARG_EVENT_ID) { type = NavType.StringType })
            ) { backStackEntry ->
                val eventId = backStackEntry.arguments?.getString(Routes.ARG_EVENT_ID) ?: ""
                EditEventScreen(
                    eventId = eventId,
                    eventRepository = eventRepository,
                    onSaved = { adminNavController.popBackStack() },
                    onBack = { adminNavController.popBackStack() }
                )
            }

            composable(
                route = Routes.ADMIN_CHECK_IN,
                arguments = listOf(navArgument(Routes.ARG_EVENT_ID) { type = NavType.StringType })
            ) { backStackEntry ->
                val eventId = backStackEntry.arguments?.getString(Routes.ARG_EVENT_ID) ?: ""
                QrCheckInScreen(
                    eventId = eventId,
                    registrationRepository = registrationRepository,
                    onBack = { adminNavController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun AdminBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    val items = listOf(
        Triple(Routes.ADMIN_DASHBOARD, "Dashboard", R.drawable.home),
        Triple(Routes.ADMIN_MY_EVENTS, "My Events", R.drawable.bookmark),
        Triple(Routes.ADMIN_CREATE_EVENT, "Create", R.drawable.explore),
        Triple(Routes.ADMIN_PROFILE, "Profile", R.drawable.person)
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
