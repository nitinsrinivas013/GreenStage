package com.greenstage.ui.events

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.greenstage.app.ui.theme.SoftLavender
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.certificates.CertificatePdfExporter
import com.greenstage.data.model.RegistrationStatus
import com.greenstage.data.model.ReportReason
import com.greenstage.notifications.EventReminderManager
import com.greenstage.qr.QrTicketGenerator
import com.greenstage.ui.components.CategoryChip
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import java.text.SimpleDateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventDetailsDialog(
    eventId: String,
    viewModel: EventViewModel,
    onDismissRequest: () -> Unit,
    onOpenOrganisation: (String) -> Unit = {},
    onOpenTeams: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var showTicketDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(eventId) {
        viewModel.loadEvent(eventId)
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = RoundedCornerShape(12.dp)
        Surface(
            modifier = modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .shadow(8.dp, shape)
                .border(2.dp, Outline, shape),
            shape = shape,
            color = Surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceCard)
                        .border(width = 2.dp, color = Outline)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Event Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = OnSurfaceCard
                    )
                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.xmark_solid_full),
                            contentDescription = "Close",
                            modifier = Modifier.size(16.dp),
                            tint = OnSurfaceCard
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (val state = uiState) {
                        is EventUiState.Loading -> LoadingIndicator(
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                        is EventUiState.Error -> ErrorState(
                            message = state.message,
                            onRetry = { viewModel.loadEvent(eventId) },
                            modifier = Modifier.fillMaxWidth().height(200.dp)
                        )
                        is EventUiState.Success -> {
                            val event = state.event
                            val cardShape = RoundedCornerShape(8.dp)

                            OffsetShadowCard(
                                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, cardShape),
                                shape = cardShape,
                                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                            ) {
                                if (event.imageUrl.isNullOrBlank()) {
                                    Image(
                                        painter = painterResource(R.drawable.green_stage_logo),
                                        contentDescription = event.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().height(160.dp).background(SurfaceCard).padding(20.dp)
                                    )
                                } else {
                                    AsyncImage(
                                        model = event.imageUrl,
                                        contentDescription = event.title,
                                        contentScale = ContentScale.Crop,
                                        placeholder = painterResource(R.drawable.green_stage_logo),
                                        error = painterResource(R.drawable.green_stage_logo),
                                        modifier = Modifier.fillMaxWidth().height(160.dp)
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CategoryChip(category = event.category)
                                    StatusPill(event.eventType, PowderBlue)
                                    if (event.isCancelled) {
                                        StatusPill("CANCELLED", SoftCoral)
                                    }
                                    state.studentRegistration?.let { reg ->
                                        when {
                                            reg.attended -> StatusPill("ATTENDED ✓", Secondary.copy(alpha = 0.35f))
                                            reg.status == RegistrationStatus.WAITLISTED -> StatusPill("WAITLIST #${reg.waitlistPosition ?: 1}", SoftYellow)
                                            reg.status == RegistrationStatus.CONFIRMED -> StatusPill("TICKET READY", Secondary.copy(alpha = 0.35f))
                                            else -> Unit
                                        }
                                    }
                                }
                                Text(
                                    text = event.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )

                                // Verified Organisation Pill
                                state.community?.let { org ->
                                    Row(
                                        modifier = Modifier
                                            .background(SoftYellow.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                            .border(1.5.dp, Outline, RoundedCornerShape(6.dp))
                                            .clickable { onOpenOrganisation(org.id) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "By ${org.name}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (org.isVerified) {
                                            StatusPill("VERIFIED ORG", Secondary.copy(alpha = 0.35f))
                                        }
                                    }
                                }
                            }

                            // Schedule & Campus Map / Venue Card
                            OffsetShadowCard(
                                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, cardShape),
                                shape = cardShape,
                                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                painter = painterResource(R.drawable.location_dot_solid_full),
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = OnSurfaceVariant
                                            )
                                            Text("Campus Venue & Directions", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                        }
                                        Text(event.venue, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = OnSurfaceCard)
                                        if (!event.buildingName.isNullOrBlank() || !event.campusLocation.isNullOrBlank()) {
                                            Text(
                                                listOfNotNull(event.buildingName, event.campusLocation).joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = OnSurfaceVariant
                                            )
                                        }
                                        event.accessibilityInfo?.takeIf { it.isNotBlank() }?.let { acc ->
                                            Text("Accessibility: $acc", style = MaterialTheme.typography.labelSmall, color = Primary)
                                        }
                                        TextButton(onClick = {
                                            val query = Uri.encode("${event.venue} ${event.buildingName ?: ""} ${event.campusLocation ?: ""}")
                                            val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$query"))
                                            runCatching { context.startActivity(mapIntent) }
                                        }) {
                                            Text("Open Directions in Maps →", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                    HorizontalDivider(thickness = 2.dp, color = OutlineVariant)
                                    val locale = LocalConfiguration.current.locales[0]
                                    val dateFormat = SimpleDateFormat("MMM d, yyyy", locale)
                                    val timeFormat = SimpleDateFormat("h:mm a", locale)
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("Starts", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                            Text(dateFormat.format(Date(event.startAt)), style = MaterialTheme.typography.bodyMedium)
                                            Text(timeFormat.format(Date(event.startAt)), style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("Ends", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                            Text(dateFormat.format(Date(event.endAt)), style = MaterialTheme.typography.bodyMedium)
                                            Text(timeFormat.format(Date(event.endAt)), style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                                        }
                                    }
                                    event.capacity?.let { cap ->
                                        HorizontalDivider(thickness = 1.dp, color = OutlineVariant)
                                        Text(
                                            "Capacity: ${state.confirmedCount} / $cap registered" +
                                                if (state.confirmedCount >= cap) " (Waitlist open)" else "",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    event.registrationDeadline?.let { dl ->
                                        Text(
                                            "Registration Deadline: ${dateFormat.format(Date(dl))} • ${timeFormat.format(Date(dl))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OnSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Description & AI Summary / Skills
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("About This Event", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                event.aiSummary?.takeIf { it.isNotBlank() }?.let { summary ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(SoftLavender.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                            .border(1.dp, Outline, RoundedCornerShape(6.dp))
                                            .padding(10.dp)
                                    ) {
                                        Text("Summary: $summary", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Text(text = event.description, style = MaterialTheme.typography.bodyMedium)
                                if (event.tags.isNotEmpty() || event.aiExtractedSkills.isNotEmpty()) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        (event.tags + event.aiExtractedSkills).distinct().take(8).forEach { tag ->
                                            StatusPill(tag, PowderBlue)
                                        }
                                    }
                                }
                            }

                            // Action utilities: QR Ticket, Hackathon Teams, Share, Report
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.studentRegistration?.status == RegistrationStatus.CONFIRMED &&
                                    state.studentRegistration.ticketToken.isNotBlank()
                                ) {
                                    GreenStageButton(
                                        text = "Show QR Ticket",
                                        onClick = { showTicketDialog = true },
                                        containerColor = SoftYellow,
                                        contentColor = OnSurfaceCard
                                    )
                                }
                                if (event.isTeamEvent) {
                                    GreenStageButton(
                                        text = "Find / Form Team",
                                        onClick = { onOpenTeams(event.id) },
                                        containerColor = PowderBlue,
                                        contentColor = OnSurfaceCard
                                    )
                                }
                                GreenStageButton(
                                    text = "Share",
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, event.title)
                                            putExtra(Intent.EXTRA_TEXT, "Join ${event.title} at ${event.venue}! ${event.description}")
                                        }
                                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Event")) }
                                    },
                                    containerColor = SurfaceCard,
                                    contentColor = OnSurfaceCard
                                )
                                GreenStageButton(
                                    text = "Report",
                                    onClick = { showReportDialog = true },
                                    containerColor = SoftCoral,
                                    contentColor = OnSoftCoral
                                )
                            }

                            // Certificate card if earned
                            state.studentCertificate?.let { cert ->
                                OffsetShadowCard(
                                    modifier = Modifier.fillMaxWidth().border(2.dp, Outline, cardShape),
                                    shape = cardShape,
                                    colors = CardDefaults.cardColors(containerColor = Secondary.copy(alpha = 0.25f))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Certificate Earned ✓", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("Code: ${cert.certificateCode}", style = MaterialTheme.typography.bodySmall)
                                        GreenStageButton(
                                            text = "Download PDF Certificate",
                                            onClick = {
                                                CertificatePdfExporter.createAndShareCertificate(context, cert).onSuccess { intent ->
                                                    runCatching { context.startActivity(Intent.createChooser(intent, "Share Certificate")) }
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            // Post-Event Feedback (only for verified attendees after event completes)
                            val eventEnded = event.endAt <= System.currentTimeMillis()
                            if (eventEnded && state.studentRegistration?.attended == true && !state.hasSubmittedFeedback) {
                                AttendeeFeedbackForm(
                                    onSubmit = { overall, org, rel, comment ->
                                        viewModel.submitFeedback(event.id, overall, org, rel, comment)
                                    }
                                )
                            } else if (state.hasSubmittedFeedback) {
                                Text("Thank you! Your post-event feedback has been recorded.", style = MaterialTheme.typography.bodySmall, color = Primary, fontWeight = FontWeight.Bold)
                            }

                            state.actionSuccess?.let { msg ->
                                Text(msg, color = Primary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            state.actionError?.let { errorMsg ->
                                Text(errorMsg, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                // Static Bottom Action Buttons
                val state = (uiState as? EventUiState.Success)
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
                                if (state.isBookmarked) {
                                    viewModel.removeBookmark(eventId)
                                } else {
                                    viewModel.addBookmark(eventId)
                                    EventReminderManager.scheduleEventReminder(context, state.event)
                                }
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
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painter = painterResource(
                                        if (state.isBookmarked) R.drawable.bookmark_solid_full
                                        else R.drawable.bookmark_regular_full
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = OnSurfaceCard
                                )
                                Text(if (state.isBookmarked) "Bookmarked" else "Bookmark", fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = {
                                if (state.isRegistered) {
                                    viewModel.cancelRegistration(eventId)
                                    EventReminderManager.cancelEventReminder(context, eventId)
                                } else {
                                    viewModel.registerForEvent(eventId)
                                    EventReminderManager.scheduleEventReminder(context, state.event)
                                }
                            },
                            enabled = !state.isActionLoading && !state.event.isCancelled,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(2.dp, Outline),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (state.isRegistered) Secondary else Primary,
                                contentColor = if (state.isRegistered) OnSecondary else OnPrimary
                            )
                        ) {
                            Text(
                                when {
                                    state.event.isCancelled -> "Cancelled"
                                    state.studentRegistration?.status == RegistrationStatus.WAITLISTED -> "Waitlisted"
                                    state.isRegistered -> "Registered ✓"
                                    else -> "Register"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    val successState = uiState as? EventUiState.Success
    if (showTicketDialog && successState?.studentRegistration != null) {
        val reg = successState.studentRegistration
        val payload = QrTicketGenerator.buildPayload(eventId, reg.ticketToken, successState.currentUserId)
        val bitmap = remember(payload) { QrTicketGenerator.generateQrBitmap(payload, 520) }
        AlertDialog(
            onDismissRequest = { showTicketDialog = false },
            containerColor = SurfaceCard,
            title = { Text("Event Check-In Ticket", fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(successState.event.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    bitmap?.let {
                        Image(bitmap = it.asImageBitmap(), contentDescription = "QR Ticket", modifier = Modifier.size(220.dp).border(2.dp, Outline))
                    }
                    Text("Ticket Code: ${reg.ticketToken}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text("Present this QR at the venue entrance. Do not share with others.", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                }
            },
            confirmButton = {
                GreenStageButton("Done", onClick = { showTicketDialog = false })
            }
        )
    }

    if (showReportDialog && successState != null) {
        var selectedReason by remember { mutableStateOf(ReportReason.INCORRECT_INFORMATION) }
        var details by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = SurfaceCard,
            title = { Text("Report Event", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportReason.entries.forEach { reason ->
                            val sel = selectedReason == reason
                            Box(
                                modifier = Modifier
                                    .background(if (sel) SoftCoral else Surface, RoundedCornerShape(50))
                                    .border(1.5.dp, Outline, RoundedCornerShape(50))
                                    .clickable { selectedReason = reason }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(reason.label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        placeholder = { Text("Describe the issue...") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                GreenStageButton("Submit Report", containerColor = SoftCoral, contentColor = OnSoftCoral, onClick = {
                    viewModel.reportEvent(eventId, selectedReason, details.ifBlank { selectedReason.label })
                    showReportDialog = false
                })
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AttendeeFeedbackForm(
    onSubmit: (Int, Int, Int, String) -> Unit
) {
    var overall by remember { mutableIntStateOf(5) }
    var orgRating by remember { mutableIntStateOf(5) }
    var relevance by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    val shape = RoundedCornerShape(8.dp)

    OffsetShadowCard(
        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Rate This Event", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            RatingRow("Overall", overall) { overall = it }
            RatingRow("Organisation", orgRating) { orgRating = it }
            RatingRow("Relevance", relevance) { relevance = it }
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                placeholder = { Text("Optional written feedback...") },
                modifier = Modifier.fillMaxWidth()
            )
            GreenStageButton("Submit Feedback", onClick = { onSubmit(overall, orgRating, relevance, comment) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RatingRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (1..5).forEach { star ->
                Box(
                    modifier = Modifier
                        .background(if (star <= value) SoftYellow else Surface, RoundedCornerShape(4.dp))
                        .border(1.dp, Outline, RoundedCornerShape(4.dp))
                        .clickable { onChange(star) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("$star★", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
