package com.greenstage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.greenstage.app.ui.theme.GreenStageTheme
import com.greenstage.navigation.AppNavigation

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val app = application as GreenStageApplication

        setContent {
            GreenStageTheme {
                AppNavigation(
                    authRepository = app.authRepository,
                    userRepository = app.userRepository,
                    communityRepository = app.communityRepository,
                    eventRepository = app.eventRepository,
                    registrationRepository = app.registrationRepository,
                    bookmarkRepository = app.bookmarkRepository,
                    verificationRepository = app.verificationRepository,
                    moderationRepository = app.moderationRepository,
                    feedbackRepository = app.feedbackRepository,
                    certificateRepository = app.certificateRepository,
                    teamRepository = app.teamRepository,
                    announcementRepository = app.announcementRepository,
                    notificationRepository = app.notificationRepository,
                    eventAiService = app.eventAiService,
                    recommendationEngine = app.recommendationEngine
                )
            }
        }
    }
}
