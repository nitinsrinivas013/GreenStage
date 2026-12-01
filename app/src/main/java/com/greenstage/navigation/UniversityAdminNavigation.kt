package com.greenstage.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.greenstage.ai.EventAiService
import com.greenstage.data.repository.AnnouncementRepository
import com.greenstage.data.repository.AuthRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.FeedbackRepository
import com.greenstage.data.repository.ModerationRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.data.repository.VerificationRepository
import com.greenstage.ui.universityadmin.UniversityAdminMainScreen
import com.greenstage.ui.universityadmin.UniversityAdminViewModel

fun NavGraphBuilder.universityAdminNavigation(
    authRepository: AuthRepository,
    userRepository: UserRepository,
    verificationRepository: VerificationRepository,
    eventRepository: EventRepository,
    moderationRepository: ModerationRepository,
    feedbackRepository: FeedbackRepository,
    announcementRepository: AnnouncementRepository,
    eventAiService: EventAiService
) {
    composable(Routes.UNIVERSITY_ADMIN_GRAPH) {
        val viewModel: UniversityAdminViewModel = viewModel(
            factory = UniversityAdminViewModel.Factory(
                authRepository = authRepository,
                userRepository = userRepository,
                verificationRepository = verificationRepository,
                eventRepository = eventRepository,
                moderationRepository = moderationRepository,
                feedbackRepository = feedbackRepository,
                announcementRepository = announcementRepository,
                aiService = eventAiService
            )
        )
        UniversityAdminMainScreen(viewModel = viewModel)
    }
}
