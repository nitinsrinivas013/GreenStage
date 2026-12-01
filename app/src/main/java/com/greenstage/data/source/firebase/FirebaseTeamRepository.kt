package com.greenstage.data.source.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventTeam
import com.greenstage.data.repository.TeamRepository
import com.greenstage.data.source.firebase.FirestoreMapper.toEvent
import com.greenstage.data.source.firebase.FirestoreMapper.toTeam
import com.greenstage.data.source.firebase.FirestoreMapper.toTimestamp
import com.greenstage.data.source.firebase.FirestoreMapper.toUser
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseTeamRepository(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : TeamRepository {

    private fun currentUid(): String =
        firebaseAuth.currentUser?.uid ?: error("No authenticated user.")

    override suspend fun createTeam(
        eventId: String,
        name: String,
        description: String,
        requiredSkills: List<String>,
        preferredRoles: List<String>,
        maxSize: Int
    ): Result<EventTeam> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
            ?: error("User profile not found.")
        check(user.accountType == AccountType.STUDENT) { "Only students can form teams." }

        val event = firestore.collection("events").document(eventId).get().await().toEvent(eventId)
            ?: error("Event not found.")
        check(event.isTeamEvent) { "Team formation is not enabled for this event." }
        require(name.isNotBlank()) { "Team name cannot be empty." }

        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val teamSize = maxSize.coerceIn(2, event.maxTeamSize.coerceAtLeast(2))
        val data = mapOf(
            "eventId" to eventId,
            "name" to name.trim(),
            "description" to description.trim(),
            "leaderId" to uid,
            "leaderName" to user.name,
            "requiredSkills" to requiredSkills,
            "preferredRoles" to preferredRoles,
            "memberIds" to listOf(uid),
            "memberNames" to mapOf(uid to user.name),
            "maxSize" to teamSize,
            "pendingRequestUserIds" to emptyList<String>(),
            "pendingRequestUserNames" to emptyMap<String, String>(),
            "createdAt" to now.toTimestamp()
        )
        firestore.collection("event_teams").document(id).set(data).await()
        EventTeam(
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
            maxSize = teamSize,
            createdAt = now
        )
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun getTeamsForEvent(eventId: String): Result<List<EventTeam>> = runCatching {
        currentUid()
        val snapshot = firestore.collection("event_teams")
            .whereEqualTo("eventId", eventId)
            .get()
            .await()
        snapshot.documents.mapNotNull { it.toTeam(it.id) }.sortedByDescending { it.createdAt }
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun requestToJoinTeam(teamId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val user = firestore.collection("users").document(uid).get().await().toUser(uid)
            ?: error("User profile not found.")
        val teamRef = firestore.collection("event_teams").document(teamId)
        firestore.runTransaction { tx ->
            val team = tx.get(teamRef).toTeam(teamId) ?: error("Team not found.")
            check(uid !in team.memberIds) { "You are already in this team." }
            check(team.memberIds.size < team.maxSize) { "Team is already full." }
            check(uid !in team.pendingRequestUserIds) { "Join request already sent." }

            tx.update(
                teamRef,
                mapOf(
                    "pendingRequestUserIds" to (team.pendingRequestUserIds + uid),
                    "pendingRequestUserNames" to (team.pendingRequestUserNames + (uid to user.name))
                )
            )
        }.await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun acceptJoinRequest(teamId: String, studentId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val teamRef = firestore.collection("event_teams").document(teamId)
        firestore.runTransaction { tx ->
            val team = tx.get(teamRef).toTeam(teamId) ?: error("Team not found.")
            check(team.leaderId == uid) { "Only the team leader can accept requests." }
            check(team.memberIds.size < team.maxSize) { "Team is already full." }
            val name = team.pendingRequestUserNames[studentId] ?: "Student"
            tx.update(
                teamRef,
                mapOf(
                    "memberIds" to (team.memberIds + studentId).distinct(),
                    "memberNames" to (team.memberNames + (studentId to name)),
                    "pendingRequestUserIds" to team.pendingRequestUserIds.filterNot { it == studentId },
                    "pendingRequestUserNames" to (team.pendingRequestUserNames - studentId)
                )
            )
        }.await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun rejectJoinRequest(teamId: String, studentId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val teamRef = firestore.collection("event_teams").document(teamId)
        firestore.runTransaction { tx ->
            val team = tx.get(teamRef).toTeam(teamId) ?: error("Team not found.")
            check(team.leaderId == uid) { "Only the team leader can reject requests." }
            tx.update(
                teamRef,
                mapOf(
                    "pendingRequestUserIds" to team.pendingRequestUserIds.filterNot { it == studentId },
                    "pendingRequestUserNames" to (team.pendingRequestUserNames - studentId)
                )
            )
        }.await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }

    override suspend fun leaveTeam(teamId: String): Result<Unit> = runCatching {
        val uid = currentUid()
        val teamRef = firestore.collection("event_teams").document(teamId)
        firestore.runTransaction { tx ->
            val team = tx.get(teamRef).toTeam(teamId) ?: error("Team not found.")
            check(uid in team.memberIds) { "You are not a member of this team." }
            if (team.leaderId == uid && team.memberIds.size <= 1) {
                tx.delete(teamRef)
            } else {
                val remaining = team.memberIds.filterNot { it == uid }
                val newLeader = if (team.leaderId == uid) remaining.first() else team.leaderId
                tx.update(
                    teamRef,
                    mapOf(
                        "leaderId" to newLeader,
                        "leaderName" to (team.memberNames[newLeader] ?: team.leaderName),
                        "memberIds" to remaining,
                        "memberNames" to (team.memberNames - uid)
                    )
                )
            }
        }.await()
        Unit
    }.recoverCatching { throwable ->
        throw Exception(FirebaseErrorMapper.map(throwable))
    }
}
