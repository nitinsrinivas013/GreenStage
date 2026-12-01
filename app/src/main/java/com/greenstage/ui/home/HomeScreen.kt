package com.greenstage.ui.home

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSoftCoral
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftCoral
import com.greenstage.app.ui.theme.SoftLavender
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.recommendation.RecommendedEvent
import com.greenstage.ui.components.CategoryChip
import com.greenstage.ui.components.EmptyState
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.EventCard
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onEventClick: (String) -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenOrganisations: () -> Unit = {},
    onOpenAnnouncements: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = Surface,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        modifier = modifier
    ) { paddingValues ->
        when (val state = uiState) {
            is HomeUiState.Loading -> LoadingIndicator(modifier = Modifier.padding(paddingValues))
            is HomeUiState.Empty -> EmptyState(
                message = "No published events available at this time.",
                modifier = Modifier.padding(paddingValues)
            )
            is HomeUiState.Error -> ErrorState(
                message = state.message,
                onRetry = { viewModel.loadEvents() },
                modifier = Modifier.padding(paddingValues)
            )
            is HomeUiState.Success -> {
                val feed = state.feed
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        ScreenHeading(
                            title = "Published Events",
                            subtitle = "Discover verified campus events, clubs, and personalised picks."
                        )
                    }

                    // Quick campus navigation pills
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickPill("Calendar", PowderBlue, onOpenCalendar)
                            QuickPill("Organisations", SoftYellow, onOpenOrganisations)
                            QuickPill("Notices (${state.announcements.size})", SoftLavender, onOpenAnnouncements)
                            QuickPill(
                                if (state.unreadNotificationsCount > 0) "Alerts (${state.unreadNotificationsCount})" else "Alerts",
                                if (state.unreadNotificationsCount > 0) SoftCoral else SurfaceCard,
                                onOpenNotifications
                            )
                        }
                    }

                    state.feedbackMessage?.let { msg ->
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Secondary.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                                    .border(1.5.dp, Outline, RoundedCornerShape(6.dp))
                                    .padding(10.dp)
                            ) {
                                Text(msg, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Top active campus announcement banner
                    state.announcements.firstOrNull()?.let { ann ->
                        item {
                            val shape = RoundedCornerShape(8.dp)
                            OffsetShadowCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(2.dp, Outline, shape)
                                    .clickable { onOpenAnnouncements() },
                                shape = shape,
                                colors = CardDefaults.cardColors(containerColor = SoftYellow)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        StatusPill(ann.priority.label, SoftCoral)
                                        Text("Campus Notice →", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    }
                                    Text(ann.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(ann.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // Recommended for You section
                    if (feed.recommended.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Recommended for You",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(feed.recommended.take(8), key = { "rec_${it.event.id}" }) { rec ->
                                        RecommendedEventCard(
                                            item = rec,
                                            orgName = state.communities[rec.event.communityId]?.name,
                                            onViewDetails = { onEventClick(rec.event.id) },
                                            onInterested = { viewModel.markInterested(rec.event.id) },
                                            onNotInterested = { viewModel.markNotInterested(rec.event.id) },
                                            onSave = { viewModel.saveEvent(rec.event.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Events from Followed Organisations
                    if (feed.followedOrganisations.isNotEmpty()) {
                        item {
                            Text(
                                "From Followed Organisations",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(feed.followedOrganisations.take(4), key = { "fol_${it.id}" }) { event ->
                            EventCard(
                                event = event,
                                compact = true,
                                onClick = { onEventClick(event.id) }
                            )
                        }
                    }

                    // Trending on Campus
                    if (feed.trending.isNotEmpty()) {
                        item {
                            Text(
                                "Trending on Campus",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(feed.trending.take(3), key = { "tr_${it.id}" }) { event ->
                            EventCard(
                                event = event,
                                compact = true,
                                onClick = { onEventClick(event.id) }
                            )
                        }
                    }

                    // All Campus Events (ensuring nothing is hidden!)
                    item {
                        Text(
                            "All Campus Events",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(state.events, key = { it.id }) { event ->
                        EventCard(
                            event = event,
                            onClick = { onEventClick(event.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPill(label: String, bg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(bg, RoundedCornerShape(50))
            .border(2.dp, Outline, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnSurfaceCard)
    }
}

@Composable
private fun RecommendedEventCard(
    item: RecommendedEvent,
    orgName: String?,
    onViewDetails: () -> Unit,
    onInterested: () -> Unit,
    onNotInterested: () -> Unit,
    onSave: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    OffsetShadowCard(
        modifier = Modifier
            .width(300.dp)
            .border(2.dp, Outline, shape)
            .clickable(onClick = onViewDetails),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                CategoryChip(category = item.event.category)
                if (item.isSemanticMatch) {
                    StatusPill("AI Match", SoftLavender)
                }
            }
            Text(
                text = item.event.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            orgName?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Primary, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PowderBlue.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .border(1.dp, Outline, RoundedCornerShape(6.dp))
                    .padding(8.dp)
            ) {
                Text(
                    text = item.matchReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = OnSurfaceCard,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GreenStageButton(
                    text = "Interested",
                    onClick = onInterested,
                    modifier = Modifier.weight(1f)
                )
                GreenStageButton(
                    text = "Not Now",
                    onClick = onNotInterested,
                    containerColor = SoftCoral,
                    contentColor = OnSoftCoral,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onSave) { Text("Save Event", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                TextButton(onClick = onViewDetails) { Text("View Details →", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
fun ScreenHeading(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = OnSurfaceVariant
            )
        }
    }
}
