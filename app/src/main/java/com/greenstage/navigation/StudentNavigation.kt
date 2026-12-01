package com.greenstage.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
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

fun NavGraphBuilder.studentNavigation(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    eventRepository: EventRepository,
    registrationRepository: RegistrationRepository,
    bookmarkRepository: BookmarkRepository,
    navController: NavHostController,
    communityRepository: CommunityRepository? = null,
    moderationRepository: ModerationRepository? = null,
    feedbackRepository: FeedbackRepository? = null,
    certificateRepository: CertificateRepository? = null,
    teamRepository: TeamRepository? = null,
    announcementRepository: AnnouncementRepository? = null,
    notificationRepository: NotificationRepository? = null,
    recommendationEngine: EventRecommendationEngine = EventRecommendationEngine()
) {
    composable(Routes.STUDENT_GRAPH) {
        StudentMainScreen(
            authRepository = authRepository,
            userRepository = userRepository,
            eventRepository = eventRepository,
            registrationRepository = registrationRepository,
            bookmarkRepository = bookmarkRepository,
            rootNavController = navController,
            communityRepository = communityRepository,
            moderationRepository = moderationRepository,
            feedbackRepository = feedbackRepository,
            certificateRepository = certificateRepository,
            teamRepository = teamRepository,
            announcementRepository = announcementRepository,
            notificationRepository = notificationRepository,
            recommendationEngine = recommendationEngine
        )
    }
}
