package com.greenstage.ui.home

import com.greenstage.data.model.CampusAnnouncement
import com.greenstage.data.model.Community
import com.greenstage.data.model.Event
import com.greenstage.data.model.User
import com.greenstage.recommendation.DiscoveryFeed

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Empty : HomeUiState
    data class Success(
        val events: List<Event>,
        val feed: DiscoveryFeed = DiscoveryFeed(allCampusEvents = events),
        val announcements: List<CampusAnnouncement> = emptyList(),
        val currentUser: User? = null,
        val communities: Map<String, Community> = emptyMap(),
        val unreadNotificationsCount: Int = 0,
        val feedbackMessage: String? = null
    ) : HomeUiState
    data class Error(val message: String) : HomeUiState
}
