package com.greenstage.data.repository

import com.greenstage.data.model.EventTeam

interface TeamRepository {
    suspend fun createTeam(
        eventId: String,
        name: String,
        description: String,
        requiredSkills: List<String>,
        preferredRoles: List<String>,
        maxSize: Int
    ): Result<EventTeam>

    suspend fun getTeamsForEvent(eventId: String): Result<List<EventTeam>>

    suspend fun requestToJoinTeam(teamId: String): Result<Unit>

    suspend fun acceptJoinRequest(teamId: String, studentId: String): Result<Unit>

    suspend fun rejectJoinRequest(teamId: String, studentId: String): Result<Unit>

    suspend fun leaveTeam(teamId: String): Result<Unit>
}
