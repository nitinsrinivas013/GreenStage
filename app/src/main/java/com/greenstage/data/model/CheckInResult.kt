package com.greenstage.data.model

sealed interface CheckInResult {
    data class Success(val participantName: String, val checkedInAt: Long) : CheckInResult
    data class AlreadyCheckedIn(val participantName: String, val checkedInAt: Long) : CheckInResult
    data object CancelledTicket : CheckInResult
    data class InvalidTicket(val reason: String) : CheckInResult
}
