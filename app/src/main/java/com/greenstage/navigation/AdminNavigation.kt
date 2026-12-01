package com.greenstage.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.greenstage.ai.EventAiService
import com.greenstage.ai.LocalSemanticAiService
import com.greenstage.data.repository.AuthRepository
import com.greenstage.data.repository.BookmarkRepository
import com.greenstage.data.repository.CertificateRepository
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.FeedbackRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.data.repository.VerificationRepository

fun NavGraphBuilder.adminNavigation(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    communityRepository: CommunityRepository,
    eventRepository: EventRepository,
    registrationRepository: RegistrationRepository,
    bookmarkRepository: BookmarkRepository,
    navController: NavHostController,
    verificationRepository: VerificationRepository? = null,
    feedbackRepository: FeedbackRepository? = null,
    certificateRepository: CertificateRepository? = null,
    eventAiService: EventAiService = LocalSemanticAiService()
) {
    composable(Routes.ADMIN_GRAPH) {
        AdminMainScreen(
            authRepository = authRepository,
            userRepository = userRepository,
            communityRepository = communityRepository,
            eventRepository = eventRepository,
            registrationRepository = registrationRepository,
            bookmarkRepository = bookmarkRepository,
            rootNavController = navController,
            verificationRepository = verificationRepository,
            feedbackRepository = feedbackRepository,
            certificateRepository = certificateRepository,
            eventAiService = eventAiService
        )
    }
}
