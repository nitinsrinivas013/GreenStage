package com.greenstage.ui.organisations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.data.model.Community
import com.greenstage.data.model.Event
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface OrganisationsUiState {
    data object Loading : OrganisationsUiState
    data class Directory(
        val organisations: List<Community>,
        val followedIds: Set<String>
    ) : OrganisationsUiState
    data class Profile(
        val organisation: Community,
        val isFollowing: Boolean,
        val upcomingEvents: List<Event>,
        val pastEvents: List<Event>
    ) : OrganisationsUiState
    data class Error(val message: String) : OrganisationsUiState
}

class OrganisationsViewModel(
    private val communityRepository: CommunityRepository,
    private val eventRepository: EventRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<OrganisationsUiState>(OrganisationsUiState.Loading)
    val uiState: StateFlow<OrganisationsUiState> = _uiState.asStateFlow()

    fun loadDirectory() {
        _uiState.value = OrganisationsUiState.Loading
        viewModelScope.launch {
            val commRes = communityRepository.getAllCommunities()
            val followedRes = communityRepository.getFollowedOrganisationIds()
            if (commRes.isFailure) {
                _uiState.value = OrganisationsUiState.Error(
                    commRes.exceptionOrNull()?.message ?: "Failed to load organisations."
                )
                return@launch
            }
            _uiState.value = OrganisationsUiState.Directory(
                organisations = commRes.getOrThrow(),
                followedIds = followedRes.getOrDefault(emptyList()).toSet()
            )
        }
    }

    fun loadOrganisationProfile(communityId: String) {
        _uiState.value = OrganisationsUiState.Loading
        viewModelScope.launch {
            val commRes = communityRepository.getCommunityById(communityId)
            if (commRes.isFailure) {
                _uiState.value = OrganisationsUiState.Error(
                    commRes.exceptionOrNull()?.message ?: "Organisation not found."
                )
                return@launch
            }
            val org = commRes.getOrThrow()
            val followed = communityRepository.getFollowedOrganisationIds().getOrDefault(emptyList())
            val events = eventRepository.getEventsByCommunity(communityId).getOrDefault(emptyList())
            val now = System.currentTimeMillis()
            _uiState.value = OrganisationsUiState.Profile(
                organisation = org,
                isFollowing = communityId in followed,
                upcomingEvents = events.filter { it.endAt > now },
                pastEvents = events.filter { it.endAt <= now }
            )
        }
    }

    fun toggleFollow(communityId: String, currentlyFollowing: Boolean, isProfileView: Boolean) {
        viewModelScope.launch {
            if (currentlyFollowing) {
                communityRepository.unfollowOrganisation(communityId)
            } else {
                communityRepository.followOrganisation(communityId)
            }
            if (isProfileView) {
                loadOrganisationProfile(communityId)
            } else {
                loadDirectory()
            }
        }
    }

    class Factory(
        private val communityRepository: CommunityRepository,
        private val eventRepository: EventRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OrganisationsViewModel(communityRepository, eventRepository) as T
        }
    }
}
