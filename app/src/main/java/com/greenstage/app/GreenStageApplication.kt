package com.greenstage.app

import android.app.Application
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.greenstage.ai.EventAiService
import com.greenstage.ai.HybridEventAiService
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
import com.greenstage.data.repository.VerificationRepository
import com.greenstage.data.source.firebase.FirebaseAnnouncementRepository
import com.greenstage.data.source.firebase.FirebaseAuthRepository
import com.greenstage.data.source.firebase.FirebaseBookmarkRepository
import com.greenstage.data.source.firebase.FirebaseCertificateRepository
import com.greenstage.data.source.firebase.FirebaseCommunityRepository
import com.greenstage.data.source.firebase.FirebaseEventRepository
import com.greenstage.data.source.firebase.FirebaseFeedbackRepository
import com.greenstage.data.source.firebase.FirebaseModerationRepository
import com.greenstage.data.source.firebase.FirebaseNotificationRepository
import com.greenstage.data.source.firebase.FirebaseRegistrationRepository
import com.greenstage.data.source.firebase.FirebaseTeamRepository
import com.greenstage.data.source.firebase.FirebaseUserRepository
import com.greenstage.data.source.firebase.FirebaseVerificationRepository
import com.greenstage.data.source.mock.MockAnnouncementRepository
import com.greenstage.data.source.mock.MockAuthRepository
import com.greenstage.data.source.mock.MockBookmarkRepository
import com.greenstage.data.source.mock.MockCertificateRepository
import com.greenstage.data.source.mock.MockCommunityRepository
import com.greenstage.data.source.mock.MockDataSource
import com.greenstage.data.source.mock.MockEventRepository
import com.greenstage.data.source.mock.MockFeedbackRepository
import com.greenstage.data.source.mock.MockModerationRepository
import com.greenstage.data.source.mock.MockNotificationRepository
import com.greenstage.data.source.mock.MockRegistrationRepository
import com.greenstage.data.source.mock.MockTeamRepository
import com.greenstage.data.source.mock.MockUserRepository
import com.greenstage.data.source.mock.MockVerificationRepository
import com.greenstage.notifications.EventReminderManager
import com.greenstage.recommendation.EventRecommendationEngine

class GreenStageApplication : Application() {

    companion object {
        // Toggle flag for environment selection. Default is false (Firebase mode).
        const val USE_MOCK_REPOSITORIES = false
    }

    private val mockDataSource by lazy { MockDataSource() }

    val firebaseAuth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val firebaseFirestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    val eventAiService: EventAiService by lazy {
        HybridEventAiService(aiBackendUrl = BuildConfig.AI_BACKEND_URL)
    }

    val recommendationEngine: EventRecommendationEngine by lazy {
        EventRecommendationEngine(eventAiService)
    }

    val idCardImageRepository: com.greenstage.data.repository.IdCardImageRepository by lazy {
        com.greenstage.data.source.local.LocalIdCardImageRepository(applicationContext)
    }

    val authRepository: AuthRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockAuthRepository(mockDataSource)
        else FirebaseAuthRepository(firebaseAuth, firebaseFirestore)
    }

    val userRepository: UserRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockUserRepository(mockDataSource)
        else FirebaseUserRepository(firebaseAuth, firebaseFirestore, applicationContext)
    }

    val communityRepository: CommunityRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockCommunityRepository(mockDataSource)
        else FirebaseCommunityRepository(firebaseAuth, firebaseFirestore)
    }

    val eventRepository: EventRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockEventRepository(mockDataSource)
        else FirebaseEventRepository(firebaseAuth, firebaseFirestore)
    }

    val registrationRepository: RegistrationRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockRegistrationRepository(mockDataSource)
        else FirebaseRegistrationRepository(firebaseAuth, firebaseFirestore)
    }

    val bookmarkRepository: BookmarkRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockBookmarkRepository(mockDataSource)
        else FirebaseBookmarkRepository(firebaseAuth, firebaseFirestore)
    }

    val verificationRepository: VerificationRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockVerificationRepository(mockDataSource)
        else FirebaseVerificationRepository(firebaseAuth, firebaseFirestore)
    }

    val moderationRepository: ModerationRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockModerationRepository(mockDataSource)
        else FirebaseModerationRepository(firebaseAuth, firebaseFirestore)
    }

    val feedbackRepository: FeedbackRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockFeedbackRepository(mockDataSource)
        else FirebaseFeedbackRepository(firebaseAuth, firebaseFirestore)
    }

    val certificateRepository: CertificateRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockCertificateRepository(mockDataSource)
        else FirebaseCertificateRepository(firebaseAuth, firebaseFirestore)
    }

    val teamRepository: TeamRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockTeamRepository(mockDataSource)
        else FirebaseTeamRepository(firebaseAuth, firebaseFirestore)
    }

    val announcementRepository: AnnouncementRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockAnnouncementRepository(mockDataSource)
        else FirebaseAnnouncementRepository(firebaseAuth, firebaseFirestore)
    }

    val notificationRepository: NotificationRepository by lazy {
        if (USE_MOCK_REPOSITORIES) MockNotificationRepository(mockDataSource)
        else FirebaseNotificationRepository(firebaseAuth, firebaseFirestore)
    }

    override fun onCreate() {
        super.onCreate()
        EventReminderManager.ensureNotificationChannels(this)
        if (!USE_MOCK_REPOSITORIES) {
            runCatching {
                FirebaseMessaging.getInstance().subscribeToTopic("campus_announcements")
            }
        }
    }
}
