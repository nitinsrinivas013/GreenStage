package com.greenstage.ui.events

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.greenstage.app.R
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSecondary
import com.greenstage.app.ui.theme.OnSoftCoral
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.OutlineVariant
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftCoral
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.EventApprovalStatus
import com.greenstage.data.model.ParticipantInfo
import com.greenstage.ui.components.CategoryChip
import com.greenstage.ui.components.DestructiveConfirmDialog
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.SearchBar
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.components.approvalColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EventDetailsScreen(
    eventId: String,
    viewModel: EventViewModel,
    onBack: () -> Unit,
    isAdmin: Boolean = false,
    onEditEvent: (String) -> Unit = {},
    onOpenCheckIn: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    var showCancelConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(eventId) {
        viewModel.loadEvent(eventId, recordView = !isAdmin)
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Event Details", onBack = onBack) },
        bottomBar = {
            if (!isAdmin) {
                val state = uiState as? EventUiState.Success
                if (state != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceCard)
                            .border(width = 2.dp, color = Outline)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                if (state.isBookmarked) viewModel.removeBookmark(eventId)
                                else viewModel.addBookmark(eventId)
                            },
                            enabled = !state.isActionLoading,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(2.dp, Outline),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isBookmarked) SoftYellow else SurfaceCard,
                                contentColor = OnSurfaceCard
                            )
                        ) {
                            Text(if (state.isBookmarked) "▮  Bookmarked" else "▯  Bookmark", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                if (state.isRegistered) viewModel.cancelRegistration(eventId)
                                else viewModel.registerForEvent(eventId)
                            },
                            enabled = !state.isActionLoading,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(2.dp, Outline),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isRegistered) Secondary else Primary,
                                contentColor = if (state.isRegistered) OnSecondary else OnPrimary
                            )
                        ) {
                            Text(if (state.isRegistered) "✓  Registered" else "Register", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        modifier = modifier
    ) { paddingValues ->
        when (val state = uiState) {
            is EventUiState.Loading -> LoadingIndicator(modifier = Modifier.padding(paddingValues))
            is EventUiState.Error -> ErrorState(
                message = state.message,
                onRetry = { viewModel.loadEvent(eventId) },
                modifier = Modifier.padding(paddingValues)
            )
            is EventUiState.Success -> {
                val event = state.event
                val shape = RoundedCornerShape(8.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    OffsetShadowCard(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        if (event.imageUrl.isNullOrBlank()) {
                            Image(
                                painter = painterResource(R.drawable.green_stage_logo),
                                contentDescription = event.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(190.dp).background(SurfaceCard).padding(28.dp)
                            )
                        } else {
                            AsyncImage(
                                model = event.imageUrl,
                                contentDescription = event.title,
                                contentScale = ContentScale.Crop,
                                placeholder = painterResource(R.drawable.green_stage_logo),
                                error = painterResource(R.drawable.green_stage_logo),
                                modifier = Modifier.fillMaxWidth().height(190.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CategoryChip(category = event.category)
                            StatusPill(event.approvalStatus.label, approvalColor(event.approvalStatus.name))
                            com.greenstage.data.model.EventScheduleHelper.resolveTimingStatus(event)?.let { timing ->
                                StatusPill(timing.label, SoftYellow)
                            }
                        }
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        event.moderationNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                            Text("Moderation Note: $notes", style = MaterialTheme.typography.bodySmall, color = Primary, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (isAdmin) {
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Organiser Controls", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GreenStageButton("Edit Event", { onEditEvent(event.id) }, Modifier.weight(1f), SoftYellow, OnSurfaceCard)
                                    GreenStageButton("Scan QR Check-In", { onOpenCheckIn(event.id) }, Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (event.approvalStatus == EventApprovalStatus.DRAFT || event.approvalStatus == EventApprovalStatus.NEEDS_CHANGES) {
                                        GreenStageButton("Submit for Approval", { viewModel.submitEventForApproval(event.id) }, Modifier.weight(1f), PowderBlue, OnSurfaceCard)
                                    }
                                    if (event.certificatesEnabled) {
                                        GreenStageButton("Issue Certificates", { viewModel.issueAllCertificates(event.id) }, Modifier.weight(1f), PowderBlue, OnSurfaceCard)
                                    }
                                }
                                if (!event.isCancelled) {
                                    GreenStageButton(
                                        text = "Cancel Event",
                                        onClick = { showCancelConfirm = true },
                                        containerColor = SoftCoral,
                                        contentColor = OnSoftCoral,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    OffsetShadowCard(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("⌖  Venue", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                Text(event.venue, style = MaterialTheme.typography.bodyLarge, color = OnSurfaceCard)
                            }
                            HorizontalDivider(thickness = 2.dp, color = OutlineVariant)
                            if (!com.greenstage.data.model.EventScheduleHelper.hasValidSchedule(event)) {
                                Text("Schedule not available", style = MaterialTheme.typography.bodyMedium, color = OnSurfaceVariant)
                            } else {
                                Text(
                                    com.greenstage.data.model.EventScheduleHelper.formatScheduleLine(event),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OnSurfaceCard
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("About This Event", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(text = event.description, style = MaterialTheme.typography.bodyLarge)
                    }

                    if (isAdmin) {
                        var searchQuery by remember { mutableStateOf("") }
                        val filteredParticipants = remember(state.participants, searchQuery) {
                            if (searchQuery.isBlank()) state.participants
                            else state.participants.filter {
                                it.name.contains(searchQuery, ignoreCase = true) ||
                                    it.email.contains(searchQuery, ignoreCase = true)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Event Participants", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Surface(
                                    color = PowderBlue,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.border(2.dp, Outline, RoundedCornerShape(50))
                                ) {
                                    Text(
                                        text = "${state.participants.count { it.attended }} Attended / ${state.participants.size}",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnSurfaceCard,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (state.participants.isEmpty()) {
                                OffsetShadowCard(
                                    modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                                    shape = shape,
                                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                                ) {
                                    Text(
                                        text = "No participants registered yet for this event.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = OnSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                SearchBar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = "Search by name or email...",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                ParticipantsTable(participants = filteredParticipants)
                            }
                        }

                        // Aggregated Feedback Summary for Organisers
                        if (state.feedbackSummary.totalResponses > 0) {
                            OffsetShadowCard(
                                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                                shape = shape,
                                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Attendee Feedback (${state.feedbackSummary.totalResponses})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Overall: ★ ${String.format(Locale.US, "%.1f", state.feedbackSummary.averageOverall)} | Org: ★ ${String.format(Locale.US, "%.1f", state.feedbackSummary.averageOrganisation)} | Relevance: ★ ${String.format(Locale.US, "%.1f", state.feedbackSummary.averageRelevance)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary
                                    )
                                    state.feedbackList.forEach { fb ->
                                        HorizontalDivider(thickness = 1.dp, color = OutlineVariant)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${fb.studentName} • ${fb.overallRating}★", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                                if (fb.comment.isNotBlank()) Text(fb.comment, style = MaterialTheme.typography.bodySmall)
                                            }
                                            TextButton(onClick = { viewModel.reportFeedback(event.id, fb.id, "Reported by organiser") }) {
                                                Text("Report", fontSize = 11.sp, color = OnSoftCoral)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    state.actionSuccess?.let {
                        Text(it, color = Primary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    state.actionError?.let { errorMsg ->
                        Text(errorMsg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (showCancelConfirm) {
        DestructiveConfirmDialog(
            title = "Cancel Event?",
            message = "Cancelling will unpublish this event and notify all registered students.",
            confirmText = "Cancel Event",
            onConfirm = {
                viewModel.cancelEvent(eventId, "Cancelled by organiser.")
                showCancelConfirm = false
            },
            onDismiss = { showCancelConfirm = false }
        )
    }
}

@Composable
private fun ParticipantsTable(
    participants: List<ParticipantInfo>,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    val dateFormat = SimpleDateFormat("MMM d, yyyy • h:mm a", LocalConfiguration.current.locales[0])

    OffsetShadowCard(
        modifier = modifier.fillMaxWidth().border(2.dp, Outline, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Attendee", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = OnSurfaceVariant)
                Text("Status", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = OnSurfaceVariant)
            }
            HorizontalDivider(thickness = 2.dp, color = OutlineVariant)

            participants.forEachIndexed { index, participant ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(participant.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text(participant.email, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(dateFormat.format(Date(participant.registeredAt)), style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                        StatusPill(
                            text = if (participant.attended) "ATTENDED" else participant.status.name,
                            backgroundColor = if (participant.attended) Secondary.copy(alpha = 0.35f) else SoftYellow
                        )
                    }
                }
                if (index < participants.size - 1) {
                    HorizontalDivider(thickness = 1.dp, color = OutlineVariant)
                }
            }
        }
    }
}

@Composable
private fun ScheduleColumn(label: String, date: String, time: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
        Text(date, style = MaterialTheme.typography.bodyMedium, color = OnSurfaceCard)
        Text(time, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
    }
}
