package com.greenstage.data.model

data class EventTeam(
    val id: String,
    val eventId: String,
    val name: String,
    val description: String,
    val leaderId: String,
    val leaderName: String,
    val requiredSkills: List<String> = emptyList(),
    val preferredRoles: List<String> = emptyList(),
    val memberIds: List<String> = listOf(leaderId),
    val memberNames: Map<String, String> = mapOf(leaderId to leaderName),
    val maxSize: Int = 4,
    val pendingRequestUserIds: List<String> = emptyList(),
    val pendingRequestUserNames: Map<String, String> = emptyMap(),
    val createdAt: Long
)
