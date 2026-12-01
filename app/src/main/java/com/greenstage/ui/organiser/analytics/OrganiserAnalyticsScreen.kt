package com.greenstage.ui.organiser.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.OutlineVariant
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.EventAnalytics
import com.greenstage.data.model.RegistrationStatus
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.FeedbackRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.ui.components.EmptyState
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.home.ScreenHeading
import java.util.Locale

@Composable
fun OrganiserAnalyticsScreen(
    eventRepository: EventRepository,
    registrationRepository: RegistrationRepository,
    feedbackRepository: FeedbackRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var analyticsList by remember { mutableStateOf<List<EventAnalytics>>(emptyList()) }
    var categoryDist by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    LaunchedEffect(Unit) {
        val eventsRes = eventRepository.getOwnedCommunityEvents()
        if (eventsRes.isFailure) {
            error = eventsRes.exceptionOrNull()?.message
            isLoading = false
            return@LaunchedEffect
        }
        val ownedEvents = eventsRes.getOrThrow()
        val catCounts = mutableMapOf<String, Int>()
        val items = ownedEvents.map { ev ->
            val participants = registrationRepository.getEventParticipants(ev.id).getOrDefault(emptyList())
            val confirmed = participants.count { it.status == RegistrationStatus.CONFIRMED }
            val waitlisted = participants.count { it.status == RegistrationStatus.WAITLISTED }
            val attended = participants.count { it.attended }
            val attendancePct = if (confirmed > 0) (attended * 100.0) / confirmed else 0.0
            val views = maxOf(ev.viewCount, participants.size.toLong())
            val convPct = if (views > 0) (participants.size * 100.0) / views else 0.0
            val fbSummary = feedbackRepository.getFeedbackSummary(ev.id).getOrDefault(com.greenstage.data.model.FeedbackSummary())

            catCounts[ev.category] = (catCounts[ev.category] ?: 0) + participants.size.coerceAtLeast(1)

            EventAnalytics(
                eventId = ev.id,
                eventTitle = ev.title,
                totalRegistrations = confirmed,
                waitlistedCount = waitlisted,
                confirmedAttendees = attended,
                attendancePercentage = attendancePct,
                eventViews = views,
                savedCount = 0L,
                registrationConversionPercentage = convPct,
                feedbackSummary = fbSummary
            )
        }
        analyticsList = items
        categoryDist = catCounts
        isLoading = false
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Organiser Analytics", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when {
            isLoading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            error != null -> ErrorState(error!!, onBack, Modifier.fillMaxSize().padding(paddingValues))
            analyticsList.isEmpty() -> EmptyState("Create events to see registration, attendance, and feedback analytics.", Modifier.fillMaxSize().padding(paddingValues))
            else -> {
                val totalRegs = analyticsList.sumOf { it.totalRegistrations }
                val totalAttended = analyticsList.sumOf { it.confirmedAttendees }
                val totalViews = analyticsList.sumOf { it.eventViews }
                val avgAttendance = if (totalRegs > 0) (totalAttended * 100.0) / totalRegs else 0.0
                val shape = RoundedCornerShape(8.dp)

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        ScreenHeading("Performance Insights", "Aggregated metrics for events owned by your organisation.")
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AnalyticsMetricBox("Registrations", totalRegs.toString(), PowderBlue, Modifier.weight(1f))
                            AnalyticsMetricBox("Checked In", totalAttended.toString(), Secondary.copy(alpha = 0.35f), Modifier.weight(1f))
                            AnalyticsMetricBox("Attendance", String.format(Locale.US, "%.0f%%", avgAttendance), SoftYellow, Modifier.weight(1f))
                        }
                    }
                    item {
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Interest Category Distribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Total Event Views: $totalViews", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                val maxCat = (categoryDist.values.maxOrNull() ?: 1).coerceAtLeast(1)
                                categoryDist.forEach { (cat, count) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(cat, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                            Text("$count", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .background(Surface, RoundedCornerShape(4.dp))
                                                .border(1.dp, Outline, RoundedCornerShape(4.dp))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth((count.toFloat() / maxCat.toFloat()).coerceIn(0.05f, 1f))
                                                    .fillMaxHeight()
                                                    .background(Primary, RoundedCornerShape(4.dp))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    items(analyticsList, key = { it.eventId }) { item ->
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.eventTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                HorizontalDivider(thickness = 1.dp, color = OutlineVariant)
                                Text(
                                    "Registered: ${item.totalRegistrations} (Waitlist: ${item.waitlistedCount}) • Attended: ${item.confirmedAttendees} (${String.format(Locale.US, "%.0f%%", item.attendancePercentage)})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Views: ${item.eventViews} • Conversion: ${String.format(Locale.US, "%.1f%%", item.registrationConversionPercentage)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnSurfaceVariant
                                )
                                if (item.feedbackSummary.totalResponses > 0) {
                                    Text(
                                        "Feedback (${item.feedbackSummary.totalResponses}): ★ ${String.format(Locale.US, "%.1f", item.feedbackSummary.averageOverall)}/5 overall • ★ ${String.format(Locale.US, "%.1f", item.feedbackSummary.averageOrganisation)}/5 org",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsMetricBox(
    label: String,
    value: String,
    bg: androidx.compose.ui.graphics.Color,
    modifier: Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    OffsetShadowCard(
        modifier = modifier.border(2.dp, Outline, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = bg)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}
