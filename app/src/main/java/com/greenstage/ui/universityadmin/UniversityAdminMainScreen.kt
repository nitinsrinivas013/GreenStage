package com.greenstage.ui.universityadmin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenstage.app.R
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSoftCoral
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.OutlineVariant
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftCoral
import com.greenstage.app.ui.theme.SoftLavender
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.AnnouncementPriority
import com.greenstage.data.model.AnnouncementTarget
import com.greenstage.data.model.CampusConstants
import com.greenstage.data.model.OrganiserVerificationRequest
import com.greenstage.data.model.ReportStatus
import com.greenstage.data.model.VerificationStatus
import com.greenstage.ui.components.EmptyState
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LabeledInput
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.components.approvalColor
import com.greenstage.ui.components.verificationColor
import com.greenstage.ui.home.ScreenHeading

@Composable
fun UniversityAdminMainScreen(
    viewModel: UniversityAdminViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Green Stage • University Admin") },
        bottomBar = {
            UniversityAdminBottomBar(selectedTab = selectedTab, onSelect = { selectedTab = it })
        },
        modifier = modifier
    ) { paddingValues ->
        when (val state = uiState) {
            is UniversityAdminUiState.Loading -> LoadingIndicator(
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            )
            is UniversityAdminUiState.Error -> ErrorState(
                message = state.message,
                onRetry = { viewModel.loadAll() },
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            )
            is UniversityAdminUiState.Success -> {
                Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                    state.actionMessage?.let { msg ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Secondary.copy(alpha = 0.25f))
                                .border(1.dp, Outline)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    state.actionError?.let { err ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SoftCoral)
                                .border(1.dp, Outline)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(err, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        }
                    }

                    when (selectedTab) {
                        0 -> OverviewTab(
                            state = state,
                            onNavigateTab = { selectedTab = it },
                            onSeedDemoEvents = { viewModel.seedDemoEvents() }
                        )
                        1 -> VerificationsTab(state = state, viewModel = viewModel)
                        2 -> ModerationTab(state = state, viewModel = viewModel)
                        3 -> AnnouncementsAndProfileTab(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun UniversityAdminBottomBar(selectedTab: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Triple(0, "Overview", R.drawable.home),
        Triple(1, "Verify", R.drawable.check_solid_full),
        Triple(2, "Moderate", R.drawable.explore),
        Triple(3, "Campus", R.drawable.person)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceCard)
            .border(width = 2.dp, color = Outline)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { (idx, label, icon) ->
            val selected = selectedTab == idx
            val shape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier.weight(1f).height(48.dp).padding(1.dp)
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .offset(x = 2.dp, y = 2.dp)
                            .background(Outline, shape)
                    )
                }
                Column(
                    modifier = Modifier
                        .matchParentSize()
                        .background(if (selected) Primary else Color.Transparent, shape)
                        .border(if (selected) 2.dp else 0.dp, if (selected) Outline else Color.Transparent, shape)
                        .clickable { onSelect(idx) }
                        .padding(vertical = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = label,
                        modifier = Modifier.size(18.dp),
                        tint = if (selected) OnPrimary else OnSurfaceCard
                    )
                    Text(
                        text = label,
                        color = if (selected) OnPrimary else OnSurfaceCard,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun OverviewTab(
    state: UniversityAdminUiState.Success,
    onNavigateTab: (Int) -> Unit,
    onSeedDemoEvents: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenHeading(
                title = "University Governance",
                subtitle = "Monitor campus events, organiser trust, and moderation queues."
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Pending Verify", state.stats.pendingOrganiserVerifications.toString(), SoftYellow, Modifier.weight(1f)) { onNavigateTab(1) }
                StatTile("Pending Events", state.stats.pendingEventApprovals.toString(), PowderBlue, Modifier.weight(1f)) { onNavigateTab(2) }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("Open Reports", state.stats.openModerationReports.toString(), SoftCoral, Modifier.weight(1f)) { onNavigateTab(2) }
                StatTile("Published", state.stats.publishedEvents.toString(), SoftLavender, Modifier.weight(1f)) { onNavigateTab(2) }
            }
        }
        item {
            OffsetShadowCard(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("University-Wide Totals", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    HorizontalDivider(thickness = 2.dp, color = OutlineVariant)
                    Text("Total Events: ${state.stats.totalEvents}", style = MaterialTheme.typography.bodyMedium)
                    Text("Verified Organisations: ${state.stats.verifiedOrganisers}", style = MaterialTheme.typography.bodyMedium)
                    Text("Total Student Registrations: ${state.stats.totalRegistrations}", style = MaterialTheme.typography.bodyMedium)
                    Text("Active Announcements: ${state.announcements.size}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (com.greenstage.app.BuildConfig.DEBUG || com.greenstage.app.BuildConfig.DEMO_MODE) {
            item {
                GreenStageButton(
                    text = "Seed Demo Events (16 Upcoming Campus Events)",
                    onClick = onSeedDemoEvents,
                    containerColor = SoftYellow,
                    contentColor = OnSurfaceCard,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    OffsetShadowCard(
        modifier = modifier.border(2.dp, Outline, shape).clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun VerificationsTab(state: UniversityAdminUiState.Success, viewModel: UniversityAdminViewModel) {
    var filter by remember { mutableStateOf<VerificationStatus?>(null) }
    var actionDialog by remember { mutableStateOf<Pair<OrganiserVerificationRequest, String>?>(null) }
    var noteInput by remember { mutableStateOf("") }

    val filtered = state.verifications.filter { filter == null || it.status == filter }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeading("Organiser Verifications", "Review credentials before granting publishing access.")
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options: List<VerificationStatus?> = listOf(null) + VerificationStatus.entries
                options.forEach { st ->
                    val selected = filter == st
                    Box(
                        modifier = Modifier
                            .background(if (selected) Primary else SurfaceCard, RoundedCornerShape(50))
                            .border(2.dp, Outline, RoundedCornerShape(50))
                            .clickable { filter = st }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            st?.name ?: "ALL (${state.verifications.size})",
                            color = if (selected) OnPrimary else OnSurfaceCard,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyState("No organiser verification requests in this filter.", modifier = Modifier.fillMaxWidth().height(240.dp)) }
        } else {
            items(filtered, key = { it.id }) { req ->
                val shape = RoundedCornerShape(8.dp)
                OffsetShadowCard(
                    modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(req.organisationName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(req.status.name, verificationColor(req.status.name))
                        }
                        Text("${req.fullName} • ${req.designation}", style = MaterialTheme.typography.bodyMedium)
                        Text("Email: ${req.universityEmail} | ID: ${req.universityIdNumber}", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                        Text("Dept: ${req.department} (${req.organisationType.displayName})", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                        if (req.facultyCoordinatorName.isNotBlank()) {
                            Text("Coordinator: ${req.facultyCoordinatorName} (${req.facultyCoordinatorEmail})", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                        }
                        req.supportingDocumentName?.let {
                            Text("Document: $it", style = MaterialTheme.typography.labelMedium, color = Primary)
                        }
                        HorizontalDivider(thickness = 1.dp, color = OutlineVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (req.status == VerificationStatus.PENDING || req.status == VerificationStatus.REJECTED) {
                                GreenStageButton(
                                    text = "Approve",
                                    onClick = { viewModel.approveOrganiser(req.organiserUid, "Verified by University Admin") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (req.status == VerificationStatus.PENDING) {
                                GreenStageButton(
                                    text = "Reject",
                                    onClick = {
                                        noteInput = ""
                                        actionDialog = req to "REJECT"
                                    },
                                    containerColor = SoftCoral,
                                    contentColor = OnSoftCoral,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (req.status == VerificationStatus.VERIFIED) {
                                GreenStageButton(
                                    text = "Suspend",
                                    onClick = {
                                        noteInput = ""
                                        actionDialog = req to "SUSPEND"
                                    },
                                    containerColor = SoftCoral,
                                    contentColor = OnSoftCoral,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (req.status == VerificationStatus.SUSPENDED) {
                                GreenStageButton(
                                    text = "Reinstate",
                                    onClick = { viewModel.reinstateOrganiser(req.organiserUid) },
                                    containerColor = PowderBlue,
                                    contentColor = OnSurfaceCard,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    actionDialog?.let { (req, action) ->
        AlertDialog(
            onDismissRequest = { actionDialog = null },
            containerColor = SurfaceCard,
            title = { Text("${action.lowercase().replaceFirstChar { it.uppercase() }} Organiser", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Provide a reason for ${req.organisationName}:")
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        placeholder = { Text("Enter reason...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                GreenStageButton(
                    text = "Confirm",
                    onClick = {
                        val reason = noteInput.ifBlank { "Policy review required." }
                        if (action == "REJECT") viewModel.rejectOrganiser(req.organiserUid, reason)
                        else viewModel.suspendOrganiser(req.organiserUid, reason)
                        actionDialog = null
                    },
                    containerColor = SoftCoral,
                    contentColor = OnSoftCoral
                )
            },
            dismissButton = {
                TextButton(onClick = { actionDialog = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ModerationTab(state: UniversityAdminUiState.Success, viewModel: UniversityAdminViewModel) {
    var subTab by remember { mutableIntStateOf(0) }
    var eventNoteTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var noteText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeading("Event Moderation", "Approve campus events and resolve community reports.")
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, RoundedCornerShape(8.dp)).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Approvals (${state.moderationEvents.size})", "Reports (${state.reports.size})", "Feedback (${state.reportedFeedback.size})").forEachIndexed { idx, label ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (subTab == idx) Primary else SurfaceCard, RoundedCornerShape(6.dp))
                            .clickable { subTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (subTab == idx) OnPrimary else OnSurfaceCard,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        when (subTab) {
            0 -> {
                if (state.moderationEvents.isEmpty()) {
                    item { EmptyState("No events awaiting moderation.", modifier = Modifier.fillMaxWidth().height(240.dp)) }
                } else {
                    items(state.moderationEvents, key = { it.event.id }) { item ->
                        val ev = item.event
                        val shape = RoundedCornerShape(8.dp)
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(ev.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    StatusPill(ev.approvalStatus.label, approvalColor(ev.approvalStatus.name))
                                }
                                Text("${ev.category} • ${ev.venue}", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                                Text(
                                    com.greenstage.data.model.EventScheduleHelper.formatScheduleLine(ev),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = OnSurfaceCard
                                )
                                Text(ev.description, style = MaterialTheme.typography.bodySmall)

                                // Deterministic & AI Credibility Signals
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SoftYellow.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                        .border(1.dp, Outline, RoundedCornerShape(6.dp))
                                        .padding(10.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            "Legitimacy Risk: ${item.legitimacy.riskScore}/100 | AI Spam Risk: ${item.aiAssessment.spamRiskScore}/100",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val allWarnings = item.legitimacy.allFlags + item.aiAssessment.flaggedReasons.map { "AI ASSIST: $it" }
                                        if (allWarnings.isEmpty()) {
                                            Text("All deterministic and assistive checks passed.", style = MaterialTheme.typography.bodySmall)
                                        } else {
                                            allWarnings.forEach { flag ->
                                                Text("• $flag", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GreenStageButton(
                                        text = "Approve & Publish",
                                        onClick = { viewModel.approveAndPublishEvent(ev.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    GreenStageButton(
                                        text = "Changes",
                                        onClick = {
                                            noteText = ""
                                            eventNoteTarget = ev.id to "CHANGES"
                                        },
                                        containerColor = SoftYellow,
                                        contentColor = OnSurfaceCard,
                                        modifier = Modifier.weight(1f)
                                    )
                                    GreenStageButton(
                                        text = "Reject",
                                        onClick = {
                                            noteText = ""
                                            eventNoteTarget = ev.id to "REJECT"
                                        },
                                        containerColor = SoftCoral,
                                        contentColor = OnSoftCoral,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (state.reports.isEmpty()) {
                    item { EmptyState("No student moderation reports.", modifier = Modifier.fillMaxWidth().height(240.dp)) }
                } else {
                    items(state.reports, key = { it.id }) { report ->
                        val shape = RoundedCornerShape(8.dp)
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(report.eventTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    StatusPill(report.status.label, if (report.status == ReportStatus.OPEN) SoftCoral else SoftYellow)
                                }
                                Text("Reason: ${report.reason.label} • By ${report.reporterName}", style = MaterialTheme.typography.labelMedium)
                                Text(report.details, style = MaterialTheme.typography.bodySmall)
                                if (report.status == ReportStatus.OPEN || report.status == ReportStatus.UNDER_REVIEW) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        GreenStageButton(
                                            text = "Cancel Event & Resolve",
                                            onClick = { viewModel.resolveReport(report.id, ReportStatus.RESOLVED, "Event cancelled after report.", report.eventId) },
                                            containerColor = SoftCoral,
                                            contentColor = OnSoftCoral,
                                            modifier = Modifier.weight(1f)
                                        )
                                        GreenStageButton(
                                            text = "Dismiss",
                                            onClick = { viewModel.resolveReport(report.id, ReportStatus.DISMISSED, "Reviewed and dismissed.") },
                                            containerColor = PowderBlue,
                                            contentColor = OnSurfaceCard,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                if (state.reportedFeedback.isEmpty()) {
                    item { EmptyState("No reported feedback.", modifier = Modifier.fillMaxWidth().height(240.dp)) }
                } else {
                    items(state.reportedFeedback, key = { it.id }) { fb ->
                        val shape = RoundedCornerShape(8.dp)
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${fb.studentName} • Rating ${fb.overallRating}/5", fontWeight = FontWeight.Bold)
                                Text(fb.comment.ifBlank { "(No comment)" }, style = MaterialTheme.typography.bodySmall)
                                fb.reportReason?.let { Text("Report: $it", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant) }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GreenStageButton("Hide Comment", { viewModel.moderateFeedback(fb.id, true) }, Modifier.weight(1f), SoftCoral, OnSoftCoral)
                                    GreenStageButton("Keep", { viewModel.moderateFeedback(fb.id, false) }, Modifier.weight(1f), PowderBlue, OnSurfaceCard)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    eventNoteTarget?.let { (eventId, mode) ->
        AlertDialog(
            onDismissRequest = { eventNoteTarget = null },
            containerColor = SurfaceCard,
            title = { Text(if (mode == "CHANGES") "Request Corrections" else "Reject Event", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text("Explain required changes or rejection reason...") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                GreenStageButton(
                    text = "Submit",
                    onClick = {
                        val finalNote = noteText.ifBlank { "Please update event details." }
                        if (mode == "CHANGES") viewModel.requestEventChanges(eventId, finalNote)
                        else viewModel.rejectEvent(eventId, finalNote)
                        eventNoteTarget = null
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { eventNoteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AnnouncementsAndProfileTab(state: UniversityAdminUiState.Success, viewModel: UniversityAdminViewModel) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Campus Notice") }
    var priority by remember { mutableStateOf(AnnouncementPriority.IMPORTANT) }
    var target by remember { mutableStateOf(AnnouncementTarget.ENTIRE_UNIVERSITY) }
    var targetValue by remember { mutableStateOf("") }

    val shape = RoundedCornerShape(8.dp)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ScreenHeading("Campus Announcements", "Publish official notices targeted to students.")
        }
        item {
            OffsetShadowCard(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledInput("Title", title, { title = it }, "e.g. Exam Schedule Update")
                    LabeledInput("Description", description, { description = it }, "Details...", singleLine = false, minLines = 3)
                    LabeledInput("Category", category, { category = it }, "e.g. Academic / Campus Notice")

                    Text("Priority", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnnouncementPriority.entries.forEach { p ->
                            val sel = priority == p
                            Box(
                                modifier = Modifier
                                    .background(if (sel) Primary else Surface, RoundedCornerShape(50))
                                    .border(2.dp, Outline, RoundedCornerShape(50))
                                    .clickable { priority = p }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(p.label, color = if (sel) OnPrimary else OnSurfaceCard, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Text("Target Audience", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnnouncementTarget.entries.forEach { t ->
                            val sel = target == t
                            Box(
                                modifier = Modifier
                                    .background(if (sel) Primary else Surface, RoundedCornerShape(50))
                                    .border(2.dp, Outline, RoundedCornerShape(50))
                                    .clickable { target = t }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(t.label, color = if (sel) OnPrimary else OnSurfaceCard, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (target != AnnouncementTarget.ENTIRE_UNIVERSITY) {
                        LabeledInput(
                            label = "Target (${target.label})",
                            value = targetValue,
                            onValueChange = { targetValue = it },
                            placeholder = if (target == AnnouncementTarget.DEPARTMENT) CampusConstants.DEPARTMENTS.first() else "e.g. 3rd Year"
                        )
                    }

                    GreenStageButton(
                        text = "Publish Announcement",
                        onClick = {
                            viewModel.createAnnouncement(title, description, category, priority, 7, target, targetValue)
                            title = ""
                            description = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        items(state.announcements, key = { it.id }) { ann ->
            OffsetShadowCard(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ann.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusPill(ann.priority.label, if (ann.priority == AnnouncementPriority.URGENT) SoftCoral else SoftYellow)
                    }
                    Text(ann.description, style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${ann.targetAudience.label} ${ann.targetValue}", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                        TextButton(onClick = { viewModel.deleteAnnouncement(ann.id) }) {
                            Text("Remove", color = OnSoftCoral, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            OffsetShadowCard(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.adminUser.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(state.adminUser.email, style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                    GreenStageButton(
                        text = "Sign Out",
                        onClick = { viewModel.logout() },
                        containerColor = SoftCoral,
                        contentColor = OnSoftCoral,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
