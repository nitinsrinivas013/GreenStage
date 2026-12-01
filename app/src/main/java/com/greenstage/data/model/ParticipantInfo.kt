package com.greenstage.data.model

data class ParticipantInfo(
    val userId: String,
    val name: String,
    val email: String,
    val registeredAt: Long,
    val status: RegistrationStatus = RegistrationStatus.CONFIRMED,
    val ticketToken: String = "",
    val attended: Boolean = false,
    val attendedAt: Long? = null
)
