package com.greenstage.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenstage.data.model.AccountType
import com.greenstage.data.repository.AuthRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val registrationRepository: RegistrationRepository? = null,
    private val eventRepository: EventRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var registrationsObserverJob: kotlinx.coroutines.Job? = null

    init {
        loadProfile()
    }

    fun loadProfile() {
        _uiState.value = ProfileUiState.Loading
        viewModelScope.launch {
            val result = userRepository.getCurrentUser()
            result.fold(
                onSuccess = { user ->
                    val tickets = if (
                        user.accountType == AccountType.STUDENT &&
                        registrationRepository != null &&
                        eventRepository != null
                    ) {
                        val regs = registrationRepository.getCurrentUserRegistrations().getOrDefault(emptyList())
                        regs.mapNotNull { reg ->
                            eventRepository.getEvent(reg.eventId).getOrNull()?.let { event ->
                                RegisteredEventTicket(event = event, registration = reg)
                            }
                        }.sortedBy { it.event.startAt }
                    } else {
                        emptyList()
                    }
                    _uiState.value = ProfileUiState.Success(user, tickets)

                    if (
                        user.accountType == AccountType.STUDENT &&
                        registrationRepository != null &&
                        eventRepository != null
                    ) {
                        registrationsObserverJob?.cancel()
                        registrationsObserverJob = viewModelScope.launch {
                            registrationRepository.observeCurrentUserRegistrations().collect { liveRegs ->
                                val current = _uiState.value as? ProfileUiState.Success ?: return@collect
                                val liveTickets = liveRegs.mapNotNull { reg ->
                                    val cachedEvent = current.registeredTickets
                                        .firstOrNull { it.event.id == reg.eventId }?.event
                                        ?: eventRepository.getEvent(reg.eventId).getOrNull()
                                    cachedEvent?.let { ev -> RegisteredEventTicket(event = ev, registration = reg) }
                                }.sortedBy { it.event.startAt }
                                _uiState.value = current.copy(registeredTickets = liveTickets)
                            }
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.value = ProfileUiState.Error(
                        error.message ?: "Failed to load user profile."
                    )
                }
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }

    class Factory(
        private val userRepository: UserRepository,
        private val authRepository: AuthRepository,
        private val registrationRepository: RegistrationRepository? = null,
        private val eventRepository: EventRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
                return ProfileViewModel(
                    userRepository = userRepository,
                    authRepository = authRepository,
                    registrationRepository = registrationRepository,
                    eventRepository = eventRepository
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
