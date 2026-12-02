package com.greenstage.data.repository

import com.greenstage.data.model.CheckInResult
import com.greenstage.data.model.ParticipantInfo
import com.greenstage.data.model.Registration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

interface RegistrationRepository {

    suspend fun registerForEvent(
        eventId: String
    ): Result<Unit>

    suspend fun cancelRegistration(
        eventId: String
    ): Result<Unit>

    suspend fun isRegistered(
        eventId: String
    ): Result<Boolean>

    suspend fun getCurrentUserRegistrations():
            Result<List<Registration>>

    suspend fun getRegistrationCount(
        eventId: String
    ): Result<Long>

    suspend fun getEventParticipants(
        eventId: String
    ): Result<List<ParticipantInfo>>

    suspend fun getRegistrationForEvent(
        eventId: String
    ): Result<Registration?>

    suspend fun checkInWithTicket(
        eventId: String,
        ticketTokenOrPayload: String
    ): Result<CheckInResult>

    suspend fun getConfirmedRegistrationCountPublic(
        eventId: String
    ): Result<Long>

    fun observeRegistrationForEvent(eventId: String): Flow<Registration?> = flow {
        emit(getRegistrationForEvent(eventId).getOrNull())
    }

    fun observeCurrentUserRegistrations(): Flow<List<Registration>> = flow {
        emit(getCurrentUserRegistrations().getOrDefault(emptyList()))
    }
}
