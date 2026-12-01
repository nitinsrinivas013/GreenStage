package com.greenstage.ui.teams

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.greenstage.app.ui.theme.OnSoftCoral
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.OutlineVariant
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.SoftCoral
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.Event
import com.greenstage.data.model.EventTeam
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.TeamRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.ui.components.EmptyState
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LabeledInput
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.SearchBar
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.home.ScreenHeading
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamFormationScreen(
    eventId: String,
    eventRepository: EventRepository,
    teamRepository: TeamRepository,
    userRepository: UserRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var event by remember { mutableStateOf<Event?>(null) }
    var teams by remember { mutableStateOf<List<EventTeam>>(emptyList()) }
    var currentUserId by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun reload() {
        scope.launch {
            isLoading = true
            errorMessage = null
            val evRes = eventRepository.getEvent(eventId)
            val userRes = userRepository.getCurrentUser()
            val teamRes = teamRepository.getTeamsForEvent(eventId)
            isLoading = false
            if (evRes.isFailure) {
                errorMessage = evRes.exceptionOrNull()?.message
                return@launch
            }
            event = evRes.getOrThrow()
            currentUserId = userRes.getOrNull()?.id ?: ""
            teams = teamRes.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(eventId) { reload() }

    val filteredTeams = teams.filter { team ->
        searchQuery.isBlank() ||
            team.name.contains(searchQuery, ignoreCase = true) ||
            team.requiredSkills.any { it.contains(searchQuery, ignoreCase = true) } ||
            team.preferredRoles.any { it.contains(searchQuery, ignoreCase = true) }
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Hackathon Teams", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when {
            isLoading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            errorMessage != null -> ErrorState(errorMessage!!, { reload() }, Modifier.fillMaxSize().padding(paddingValues))
            event?.isTeamEvent != true -> EmptyState("Team formation is not enabled for this event.", Modifier.fillMaxSize().padding(paddingValues))
            else -> {
                val shape = RoundedCornerShape(8.dp)
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            ScreenHeading(
                                title = "Team Finder",
                                subtitle = event?.title ?: "",
                                modifier = Modifier.weight(1f)
                            )
                            GreenStageButton(
                                text = "+ Create Team",
                                onClick = { showCreateDialog = true }
                            )
                        }
                    }

                    item {
                        SearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "Search by team, skill, or role (e.g. Kotlin, UI/UX)..."
                        )
                    }

                    actionFeedback?.let { msg ->
                        item {
                            Text(msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Primary)
                        }
                    }

                    if (filteredTeams.isEmpty()) {
                        item {
                            EmptyState("No teams match your search yet. Create one to recruit teammates!", Modifier.fillMaxWidth().height(200.dp))
                        }
                    } else {
                        items(filteredTeams, key = { it.id }) { team ->
                            val isMember = currentUserId in team.memberIds
                            val isLeader = team.leaderId == currentUserId
                            val hasRequested = currentUserId in team.pendingRequestUserIds
                            val isFull = team.memberIds.size >= team.maxSize

                            OffsetShadowCard(
                                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                                shape = shape,
                                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(team.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        StatusPill("${team.memberIds.size}/${team.maxSize} Members", PowderBlue)
                                    }
                                    Text(team.description.ifBlank { "Looking for motivated builders." }, style = MaterialTheme.typography.bodySmall)
                                    Text("Members: ${team.memberNames.values.joinToString(", ")}", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)

                                    if (team.requiredSkills.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            team.requiredSkills.forEach { skill ->
                                                StatusPill(skill, SoftYellow)
                                            }
                                        }
                                    }
                                    if (team.preferredRoles.isNotEmpty()) {
                                        Text("Roles needed: ${team.preferredRoles.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
                                    }

                                    if (isLeader && team.pendingRequestUserIds.isNotEmpty()) {
                                        HorizontalDivider(thickness = 1.dp, color = OutlineVariant)
                                        Text("Join Requests", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        team.pendingRequestUserIds.forEach { reqUid ->
                                            val reqName = team.pendingRequestUserNames[reqUid] ?: "Student"
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text(reqName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    GreenStageButton("Accept", {
                                                        scope.launch {
                                                            teamRepository.acceptJoinRequest(team.id, reqUid)
                                                            reload()
                                                        }
                                                    })
                                                    GreenStageButton("Decline", {
                                                        scope.launch {
                                                            teamRepository.rejectJoinRequest(team.id, reqUid)
                                                            reload()
                                                        }
                                                    }, containerColor = SoftCoral, contentColor = OnSoftCoral)
                                                }
                                            }
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        when {
                                            isMember -> GreenStageButton(
                                                text = "Leave Team",
                                                containerColor = SoftCoral,
                                                contentColor = OnSoftCoral,
                                                onClick = {
                                                    scope.launch {
                                                        teamRepository.leaveTeam(team.id)
                                                        reload()
                                                    }
                                                }
                                            )
                                            hasRequested -> StatusPill("Request Sent", SoftYellow)
                                            !isFull -> GreenStageButton(
                                                text = "Request to Join",
                                                onClick = {
                                                    scope.launch {
                                                        teamRepository.requestToJoinTeam(team.id).fold(
                                                            onSuccess = {
                                                                actionFeedback = "Join request sent to ${team.name}!"
                                                                reload()
                                                            },
                                                            onFailure = { actionFeedback = it.message }
                                                        )
                                                    }
                                                }
                                            )
                                            else -> StatusPill("Team Full", SoftCoral)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var skills by remember { mutableStateOf("") }
        var roles by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = SurfaceCard,
            title = { Text("Create Hackathon Team", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledInput("Team Name *", name, { name = it }, "e.g. Compose Builders")
                    LabeledInput("Pitch / Goal", desc, { desc = it }, "What are you building?", singleLine = false, minLines = 2)
                    LabeledInput("Required Skills (comma-separated)", skills, { skills = it }, "Kotlin, Firebase, ML")
                    LabeledInput("Preferred Roles (comma-separated)", roles, { roles = it }, "Android Dev, UI Designer")
                }
            },
            confirmButton = {
                GreenStageButton("Create", onClick = {
                    scope.launch {
                        teamRepository.createTeam(
                            eventId = eventId,
                            name = name,
                            description = desc,
                            requiredSkills = skills.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            preferredRoles = roles.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            maxSize = event?.maxTeamSize ?: 4
                        ).fold(
                            onSuccess = {
                                showCreateDialog = false
                                reload()
                            },
                            onFailure = { actionFeedback = it.message }
                        )
                    }
                })
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}
