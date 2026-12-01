package com.greenstage.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.data.repository.AnnouncementRepository
import com.greenstage.data.repository.AuthRepository
import com.greenstage.data.repository.BookmarkRepository
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.NotificationRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.recommendation.EventRecommendationEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val eventRepository: EventRepository,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository? = null,
    private val communityRepository: CommunityRepository? = null,
    private val registrationRepository: RegistrationRepository? = null,
    private val bookmarkRepository: BookmarkRepository? = null,
    private val announcementRepository: AnnouncementRepository? = null,
    private val notificationRepository: NotificationRepository? = null,
    private val recommendationEngine: EventRecommendationEngine = EventRecommendationEngine()
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadEvents()
    }

    fun loadEvents(feedbackMessage: String? = null) {
        if (_uiState.value !is HomeUiState.Success) {
            _uiState.value = HomeUiState.Loading
        }
        viewModelScope.launch {
            val result = eventRepository.getPublishedEvents()
            result.fold(
                onSuccess = { events ->
                    if (events.isEmpty()) {
                        _uiState.value = HomeUiState.Empty
                        return@fold
                    }
                    val user = userRepository?.getCurrentUser()?.getOrNull()
                    val communities = communityRepository?.getAllCommunities()
                        ?.getOrDefault(emptyList())
                        ?.associateBy { it.id }
                        ?: emptyMap()
                    val registrations = registrationRepository?.getCurrentUserRegistrations()
                        ?.getOrDefault(emptyList()) ?: emptyList()
                    val registeredIds = registrations.map { it.eventId }.toSet()
                    val attendedIds = registrations.filter { it.attended }.map { it.eventId }.toSet()
                    val bookmarkedIds = bookmarkRepository?.getCurrentUserBookmarks()
                        ?.getOrDefault(emptyList())?.map { it.eventId }?.toSet() ?: emptySet()
                    val announcements = announcementRepository?.getActiveAnnouncements(
                        department = user?.department ?: "",
                        academicYear = user?.academicYear ?: ""
                    )?.getOrDefault(emptyList()) ?: emptyList()
                    val unreadCount = notificationRepository?.getMyNotifications()
                        ?.getOrDefault(emptyList())?.count { !it.isRead } ?: 0

                    val feed = recommendationEngine.buildDiscoveryFeed(
                        events = events,
                        student = user,
                        registeredEventIds = registeredIds,
                        attendedEventIds = attendedIds,
                        bookmarkedEventIds = bookmarkedIds
                    )

                    _uiState.value = HomeUiState.Success(
                        events = events,
                        feed = feed,
                        announcements = announcements,
                        currentUser = user,
                        communities = communities,
                        unreadNotificationsCount = unreadCount,
                        feedbackMessage = feedbackMessage
                    )
                },
                onFailure = { error ->
                    _uiState.value = HomeUiState.Error(
                        error.message ?: "Failed to load published events."
                    )
                }
            )
        }
    }

    fun markInterested(eventId: String) {
        viewModelScope.launch {
            userRepository?.recordRecommendationSignal(eventId, isInterested = true)
            loadEvents(feedbackMessage = "Got it! We'll recommend more events like this.")
        }
    }

    fun markNotInterested(eventId: String) {
        viewModelScope.launch {
            userRepository?.recordRecommendationSignal(eventId, isInterested = false)
            loadEvents(feedbackMessage = "Event hidden from recommendations.")
        }
    }

    fun saveEvent(eventId: String) {
        viewModelScope.launch {
            bookmarkRepository?.addBookmark(eventId)
            loadEvents(feedbackMessage = "Saved to Bookmarked Events.")
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }

    class Factory(
        private val eventRepository: EventRepository,
        private val authRepository: AuthRepository,
        private val userRepository: UserRepository? = null,
        private val communityRepository: CommunityRepository? = null,
        private val registrationRepository: RegistrationRepository? = null,
        private val bookmarkRepository: BookmarkRepository? = null,
        private val announcementRepository: AnnouncementRepository? = null,
        private val notificationRepository: NotificationRepository? = null,
        private val recommendationEngine: EventRecommendationEngine = EventRecommendationEngine()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                return HomeViewModel(
                    eventRepository,
                    authRepository,
                    userRepository,
                    communityRepository,
                    registrationRepository,
                    bookmarkRepository,
                    announcementRepository,
                    notificationRepository,
                    recommendationEngine
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
