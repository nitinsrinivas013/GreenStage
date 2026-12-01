package com.greenstage.data.source.mock

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventTeam
import com.greenstage.data.repository.TeamRepository
import java.util.UUID

internal class MockTeamRepository(
    private val dataSource: MockDataSource
) : TeamRepository {

    override suspend fun createTeam(
        eventId: String,
        name: String,
        description: String,
        requiredSkills: List<String>,
        preferredRoles: List<String>,
        maxSize: Int
    ): Result<EventTeam> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
            check(user.accountType == AccountType.STUDENT) { "Only students can form teams." }

            val event = dataSource.events[eventId] ?: error("Event not found.")
            check(event.isTeamEvent) { "Team formation is not enabled for this event." }
            require(name.isNotBlank()) { "Team name cannot be empty." }

            val alreadyInTeam = dataSource.teams.values.any {
                it.eventId == eventId && uid in it.memberIds
            }
            check(!alreadyInTeam) { "You are already a member of a team for this event." }

            val id = UUID.randomUUID().toString()
            val team = EventTeam(
                id = id,
                eventId = eventId,
                name = name.trim(),
                description = description.trim(),
                leaderId = uid,
                leaderName = user.name,
                requiredSkills = requiredSkills,
                preferredRoles = preferredRoles,
                memberIds = listOf(uid),
                memberNames = mapOf(uid to user.name),
                maxSize = maxSize.coerceIn(2, event.maxTeamSize.coerceAtLeast(2)),
                createdAt = System.currentTimeMillis()
            )
            dataSource.teams[id] = team
            team
        }
    }

    override suspend fun getTeamsForEvent(eventId: String): Result<List<EventTeam>> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.currentUserId ?: error("No authenticated user.")
            val event = dataSource.events[eventId] ?: error("Event not found.")
            check(event.isTeamEvent) { "Team formation is not enabled for this event." }
            dataSource.teams.values.filter { it.eventId == eventId }.sortedByDescending { it.createdAt }
        }
    }

    override suspend fun requestToJoinTeam(teamId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val user = dataSource.users[uid] ?: error("User profile not found.")
            val team = dataSource.teams[teamId] ?: error("Team not found.")
            check(uid !in team.memberIds) { "You are already in this team." }
            check(team.memberIds.size < team.maxSize) { "This team is already full." }
            check(uid !in team.pendingRequestUserIds) { "Join request already sent." }

            dataSource.teams[teamId] = team.copy(
                pendingRequestUserIds = team.pendingRequestUserIds + uid,
                pendingRequestUserNames = team.pendingRequestUserNames + (uid to user.name)
            )
        }
    }

    override suspend fun acceptJoinRequest(teamId: String, studentId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val team = dataSource.teams[teamId] ?: error("Team not found.")
            check(team.leaderId == uid) { "Only the team leader can accept requests." }
            check(team.memberIds.size < team.maxSize) { "Team is already at max capacity." }

            val studentName = team.pendingRequestUserNames[studentId]
                ?: dataSource.users[studentId]?.name
                ?: "Student"

            dataSource.teams[teamId] = team.copy(
                memberIds = (team.memberIds + studentId).distinct(),
                memberNames = team.memberNames + (studentId to studentName),
                pendingRequestUserIds = team.pendingRequestUserIds.filterNot { it == studentId },
                pendingRequestUserNames = team.pendingRequestUserNames - studentId
            )
        }
    }

    override suspend fun rejectJoinRequest(teamId: String, studentId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val team = dataSource.teams[teamId] ?: error("Team not found.")
            check(team.leaderId == uid) { "Only the team leader can reject requests." }

            dataSource.teams[teamId] = team.copy(
                pendingRequestUserIds = team.pendingRequestUserIds.filterNot { it == studentId },
                pendingRequestUserNames = team.pendingRequestUserNames - studentId
            )
        }
    }

    override suspend fun leaveTeam(teamId: String): Result<Unit> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            val team = dataSource.teams[teamId] ?: error("Team not found.")
            check(uid in team.memberIds) { "You are not a member of this team." }
            if (team.leaderId == uid && team.memberIds.size <= 1) {
                dataSource.teams.remove(teamId)
            } else {
                val remaining = team.memberIds.filterNot { it == uid }
                val newLeader = if (team.leaderId == uid) remaining.first() else team.leaderId
                dataSource.teams[teamId] = team.copy(
                    leaderId = newLeader,
                    leaderName = team.memberNames[newLeader] ?: team.leaderName,
                    memberIds = remaining,
                    memberNames = team.memberNames - uid
                )
            }
        }
    }
}
