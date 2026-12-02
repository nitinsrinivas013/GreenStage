package com.greenstage.ui.events

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.CampusConstants
import com.greenstage.data.model.Event
import com.greenstage.data.repository.EventRepository
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LabeledInput
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StudentHeader
import kotlinx.coroutines.launch

@Composable
fun EditEventScreen(
    eventId: String,
    eventRepository: EventRepository,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var event by remember { mutableStateOf<Event?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(eventId) {
        eventRepository.getEvent(eventId).fold(
            onSuccess = {
                event = it
                isLoading = false
            },
            onFailure = {
                errorMsg = it.message
                isLoading = false
            }
        )
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Edit Event", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when {
            isLoading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            event == null -> ErrorState(errorMsg ?: "Event not found.", onBack, Modifier.fillMaxSize().padding(paddingValues))
            else -> {
                val loaded = event!!
                var title by remember(loaded) { mutableStateOf(loaded.title) }
                var description by remember(loaded) { mutableStateOf(loaded.description) }
                var category by remember(loaded) { mutableStateOf(loaded.category) }
                var venue by remember(loaded) { mutableStateOf(loaded.venue) }
                var buildingName by remember(loaded) { mutableStateOf(loaded.buildingName ?: "") }
                var campusLocation by remember(loaded) { mutableStateOf(loaded.campusLocation ?: "") }
                var accessibilityInfo by remember(loaded) { mutableStateOf(loaded.accessibilityInfo ?: "") }
                var tagsText by remember(loaded) { mutableStateOf(loaded.tags.joinToString(", ")) }
                var capacityText by remember(loaded) { mutableStateOf(loaded.capacity?.toString() ?: "") }
                var imageUrlText by remember(loaded) { mutableStateOf(loaded.imageUrl ?: "") }
                var selectedDate by remember(loaded) {
                    mutableStateOf(com.greenstage.data.model.EventScheduleHelper.extractLocalDate(loaded))
                }
                var startTime by remember(loaded) {
                    mutableStateOf(com.greenstage.data.model.EventScheduleHelper.extractStartTime(loaded))
                }
                var endTime by remember(loaded) {
                    mutableStateOf(com.greenstage.data.model.EventScheduleHelper.extractEndTime(loaded))
                }
                val scheduleValidation = remember(selectedDate, startTime, endTime) {
                    com.greenstage.data.model.EventScheduleHelper.validateSchedule(selectedDate, startTime, endTime)
                }
                var isTeamEvent by remember(loaded) { mutableStateOf(loaded.isTeamEvent) }
                var certsEnabled by remember(loaded) { mutableStateOf(loaded.certificatesEnabled) }
                var saveError by remember { mutableStateOf<String?>(null) }

                val shape = RoundedCornerShape(8.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OffsetShadowCard(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            LabeledInput("Title", title, { title = it }, "Event Title")
                            Text("Primary Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CampusConstants.EVENT_CATEGORIES.forEach { cat ->
                                    val sel = category.equals(cat, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .background(if (sel) Primary else Surface, RoundedCornerShape(50))
                                            .border(2.dp, Outline, RoundedCornerShape(50))
                                            .clickable { category = cat }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(cat, color = if (sel) OnPrimary else OnSurfaceCard, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            LabeledInput("Venue", venue, { venue = it }, "Main Auditorium")
                            com.greenstage.ui.components.EventScheduleSection(
                                selectedDate = selectedDate,
                                startTime = startTime,
                                endTime = endTime,
                                validation = scheduleValidation,
                                onDateSelected = { selectedDate = it; saveError = null },
                                onStartTimeSelected = { startTime = it; saveError = null },
                                onEndTimeSelected = { endTime = it; saveError = null }
                            )
                            LabeledInput("Building Name", buildingName, { buildingName = it }, "Academic Block A")
                            LabeledInput("Campus Location", campusLocation, { campusLocation = it }, "Central Courtyard")
                            LabeledInput("Accessibility Info", accessibilityInfo, { accessibilityInfo = it }, "Wheelchair ramp, captions...")
                            LabeledInput("Capacity (optional)", capacityText, { capacityText = it.filter { ch -> ch.isDigit() } }, "e.g. 100")
                            LabeledInput("Tags (comma-separated)", tagsText, { tagsText = it }, "Kotlin, Compose, AI")
                            LabeledInput("Event Image URL (optional)", imageUrlText, { imageUrlText = it }, "https://example.com/event-banner.jpg")
                            LabeledInput("Description", description, { description = it }, "Event details...", singleLine = false, minLines = 4)

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = isTeamEvent, onCheckedChange = { isTeamEvent = it })
                                Text("Enable Hackathon Team Formation", style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = certsEnabled, onCheckedChange = { certsEnabled = it })
                                Text("Enable Attendance Certificates", style = MaterialTheme.typography.bodyMedium)
                            }

                            saveError?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GreenStageButton(
                                    text = "Save Changes",
                                    enabled = scheduleValidation.isValid,
                                    onClick = {
                                        val resolvedStart = scheduleValidation.startMillis ?: loaded.startAt
                                        val resolvedEnd = scheduleValidation.endMillis ?: loaded.endAt
                                        val resolvedDate = selectedDate?.let { com.greenstage.data.model.EventScheduleHelper.toEventDateString(it) }
                                        val resolvedStartStr = startTime?.let { com.greenstage.data.model.EventScheduleHelper.toTime24String(it) }
                                        val resolvedEndStr = endTime?.let { com.greenstage.data.model.EventScheduleHelper.toTime24String(it) }
                                        scope.launch {
                                            val updated = loaded.copy(
                                                title = title.trim(),
                                                description = description.trim(),
                                                category = category.trim(),
                                                venue = venue.trim(),
                                                startAt = resolvedStart,
                                                endAt = resolvedEnd,
                                                eventDate = resolvedDate,
                                                startTime = resolvedStartStr,
                                                endTime = resolvedEndStr,
                                                buildingName = buildingName.trim().ifBlank { null },
                                                campusLocation = campusLocation.trim().ifBlank { null },
                                                accessibilityInfo = accessibilityInfo.trim().ifBlank { null },
                                                capacity = capacityText.toIntOrNull(),
                                                imageUrl = com.greenstage.ui.admin.createevent.CreateEventViewModel.sanitizeEventImageUrl(imageUrlText),
                                                tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                                isTeamEvent = isTeamEvent,
                                                certificatesEnabled = certsEnabled
                                            )
                                            eventRepository.updateEvent(updated).fold(
                                                onSuccess = { onSaved() },
                                                onFailure = { saveError = it.message }
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                GreenStageButton(
                                    text = "Submit for Review",
                                    containerColor = SoftYellow,
                                    contentColor = OnSurfaceCard,
                                    onClick = {
                                        scope.launch {
                                            eventRepository.submitForApproval(loaded.id).fold(
                                                onSuccess = { onSaved() },
                                                onFailure = { saveError = it.message }
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
