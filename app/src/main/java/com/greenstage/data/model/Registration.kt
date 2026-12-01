package com.greenstage.data.model

enum class RegistrationStatus {
    CONFIRMED,
    WAITLISTED,
    CANCELLED
}

data class Registration(
    val eventId: String,
    val registeredAt: Long,
    val status: RegistrationStatus = RegistrationStatus.CONFIRMED,
    val ticketToken: String = "",
    val attended: Boolean = false,
    val attendedAt: Long? = null,
    val checkedInBy: String? = null,
    val waitlistPosition: Int? = null
)
