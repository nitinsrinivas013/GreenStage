package com.greenstage.ui.calendar

import android.content.Intent
import android.provider.CalendarContract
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.CampusConstants
import com.greenstage.data.model.Community
import com.greenstage.data.model.Event
import com.greenstage.data.repository.BookmarkRepository
import com.greenstage.data.repository.CommunityRepository
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.ui.components.EmptyState
import com.greenstage.ui.components.EventCard
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.home.ScreenHeading
import java.util.Calendar

@Composable
fun EventCalendarScreen(
    eventRepository: EventRepository,
    registrationRepository: RegistrationRepository,
    bookmarkRepository: BookmarkRepository,
    communityRepository: CommunityRepository,
    onEventClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var events by remember { mutableStateOf<List<Event>>(emptyList()) }
    var registeredIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var savedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var communities by remember { mutableStateOf<Map<String, Community>>(emptyMap()) }

    var selectedRangeTab by remember { mutableIntStateOf(0) } // 0: Today, 1: This Week, 2: Upcoming, 3: Registered, 4: Saved
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedType by remember { mutableStateOf<String?>(null) }
    var selectedDepartment by remember { mutableStateOf<String?>(null) }
    var selectedOrgId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        events = eventRepository.getPublishedEvents().getOrDefault(emptyList())
        registeredIds = registrationRepository.getCurrentUserRegistrations().getOrDefault(emptyList()).map { it.eventId }.toSet()
        savedIds = bookmarkRepository.getCurrentUserBookmarks().getOrDefault(emptyList()).map { it.eventId }.toSet()
        communities = communityRepository.getAllCommunities().getOrDefault(emptyList()).associateBy { it.id }
        isLoading = false
    }

    val now = System.currentTimeMillis()
    val endOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
    }.timeInMillis
    val endOfWeek = now + 7 * 86_400_000L

    val filtered = events.filter { ev ->
        val matchesTab = when (selectedRangeTab) {
            0 -> ev.startAt in now..endOfToday || (ev.startAt <= now && ev.endAt > now)
            1 -> ev.startAt in now..endOfWeek
            2 -> ev.endAt > now
            3 -> ev.id in registeredIds
            4 -> ev.id in savedIds
            else -> true
        }
        val matchesCat = selectedCategory == null || ev.category.equals(selectedCategory, ignoreCase = true)
        val matchesType = selectedType == null || ev.eventType.equals(selectedType, ignoreCase = true)
        val matchesDept = selectedDepartment == null || ev.department.equals(selectedDepartment, ignoreCase = true)
        val matchesOrg = selectedOrgId == null || ev.communityId == selectedOrgId
        matchesTab && matchesCat && matchesType && matchesDept && matchesOrg
    }.sortedBy { it.startAt }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Event Calendar", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        if (isLoading) {
            LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ScreenHeading("Campus Schedule", "Browse events by timeframe and export to your device calendar.")
                }
                item {
                    val tabs = listOf("Today", "This Week", "Upcoming", "Registered", "Saved")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tabs.forEachIndexed { idx, label ->
                            val sel = selectedRangeTab == idx
                            Box(
                                modifier = Modifier
                                    .background(if (sel) Primary else SurfaceCard, RoundedCornerShape(50))
                                    .border(2.dp, Outline, RoundedCornerShape(50))
                                    .clickable { selectedRangeTab = idx }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(label, color = if (sel) OnPrimary else OnSurfaceCard, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Filter by Type / Department", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChipPill("All Types", selectedType == null) { selectedType = null }
                            CampusConstants.EVENT_TYPES.forEach { t ->
                                FilterChipPill(t, selectedType == t) { selectedType = if (selectedType == t) null else t }
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChipPill("All Categories", selectedCategory == null) { selectedCategory = null }
                            CampusConstants.EVENT_CATEGORIES.take(8).forEach { c ->
                                FilterChipPill(c, selectedCategory == c) { selectedCategory = if (selectedCategory == c) null else c }
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChipPill("All Orgs", selectedOrgId == null) { selectedOrgId = null }
                            communities.values.forEach { org ->
                                FilterChipPill(org.name, selectedOrgId == org.id) { selectedOrgId = if (selectedOrgId == org.id) null else org.id }
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item { EmptyState("No events match the selected schedule filters.", Modifier.fillMaxWidth().height(220.dp)) }
                } else {
                    items(filtered, key = { it.id }) { event ->
                        val shape = RoundedCornerShape(8.dp)
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                EventCard(event = event, compact = true, onClick = { onEventClick(event.id) })
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        communities[event.communityId]?.name ?: event.eventType,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OnSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    GreenStageButton(
                                        text = "+ Device Calendar",
                                        containerColor = SoftYellow,
                                        contentColor = OnSurfaceCard,
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_INSERT).apply {
                                                data = CalendarContract.Events.CONTENT_URI
                                                putExtra(CalendarContract.Events.TITLE, event.title)
                                                putExtra(CalendarContract.Events.DESCRIPTION, event.description)
                                                putExtra(CalendarContract.Events.EVENT_LOCATION, event.venue)
                                                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.startAt)
                                                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.endAt)
                                            }
                                            runCatching { context.startActivity(intent) }
                                        }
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
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (selected) SoftYellow else SurfaceCard, RoundedCornerShape(50))
            .border(1.5.dp, Outline, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = OnSurfaceCard)
    }
}
