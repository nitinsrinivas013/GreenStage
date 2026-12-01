package com.greenstage.ui.profile

import com.greenstage.data.model.Event
import com.greenstage.data.model.Registration
import com.greenstage.data.model.User

data class RegisteredEventTicket(
    val event: Event,
    val registration: Registration
)

sealed interface ProfileUiState {
    object Loading : ProfileUiState
    data class Success(
        val user: User,
        val registeredTickets: List<RegisteredEventTicket> = emptyList()
    ) : ProfileUiState
    data class Error(val message: String) : ProfileUiState
}
