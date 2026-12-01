package com.greenstage.ui.organisations

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.OutlineVariant
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.ui.components.EmptyState
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.EventCard
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.home.ScreenHeading

@Composable
fun OrganisationsDirectoryScreen(
    viewModel: OrganisationsViewModel,
    onOrganisationClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.loadDirectory() }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Campus Organisations", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when (val state = uiState) {
            is OrganisationsUiState.Loading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            is OrganisationsUiState.Error -> ErrorState(state.message, { viewModel.loadDirectory() }, Modifier.fillMaxSize().padding(paddingValues))
            is OrganisationsUiState.Directory -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScreenHeading("Organisations", "Follow verified clubs, societies, and departments.")
                    }
                    if (state.organisations.isEmpty()) {
                        item { EmptyState("No organisations registered yet.", Modifier.fillMaxWidth().height(240.dp)) }
                    } else {
                        items(state.organisations, key = { it.id }) { org ->
                            val isFollowing = org.id in state.followedIds
                            val shape = RoundedCornerShape(8.dp)
                            OffsetShadowCard(
                                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape).clickable { onOrganisationClick(org.id) },
                                shape = shape,
                                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(org.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        if (org.isVerified) {
                                            StatusPill("VERIFIED", Secondary.copy(alpha = 0.35f))
                                        } else {
                                            StatusPill("PENDING", SoftYellow)
                                        }
                                    }
                                    Text("${org.organisationType.displayName} • ${org.category}", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                    Text(org.description, style = MaterialTheme.typography.bodySmall)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${org.followerCount} Followers", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                                        GreenStageButton(
                                            text = if (isFollowing) "Following ✓" else "+ Follow",
                                            onClick = { viewModel.toggleFollow(org.id, isFollowing, isProfileView = false) },
                                            containerColor = if (isFollowing) PowderBlue else Primary,
                                            contentColor = if (isFollowing) OnSurfaceCard else OnPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            is OrganisationsUiState.Profile -> Unit
        }
    }
}

@Composable
fun OrganisationProfileScreen(
    communityId: String,
    viewModel: OrganisationsViewModel,
    onEventClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(communityId) { viewModel.loadOrganisationProfile(communityId) }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Organisation Profile", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when (val state = uiState) {
            is OrganisationsUiState.Loading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            is OrganisationsUiState.Error -> ErrorState(state.message, { viewModel.loadOrganisationProfile(communityId) }, Modifier.fillMaxSize().padding(paddingValues))
            is OrganisationsUiState.Profile -> {
                val org = state.organisation
                val shape = RoundedCornerShape(8.dp)
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(org.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    StatusPill(
                                        text = if (org.isVerified) "VERIFIED" else org.verificationStatus.name,
                                        backgroundColor = if (org.isVerified) Secondary.copy(alpha = 0.35f) else SoftYellow
                                    )
                                }
                                Text(
                                    "${org.organisationType.displayName} • ${org.category}" +
                                        if (org.department.isNotBlank()) " • ${org.department}" else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OnSurfaceVariant
                                )
                                Text(org.description, style = MaterialTheme.typography.bodyMedium)
                                HorizontalDivider(thickness = 2.dp, color = OutlineVariant)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${org.followerCount} Followers", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    GreenStageButton(
                                        text = if (state.isFollowing) "Following ✓" else "+ Follow Organisation",
                                        onClick = { viewModel.toggleFollow(org.id, state.isFollowing, isProfileView = true) },
                                        containerColor = if (state.isFollowing) PowderBlue else Primary,
                                        contentColor = if (state.isFollowing) OnSurfaceCard else OnPrimary
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Text("Upcoming Events (${state.upcomingEvents.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    if (state.upcomingEvents.isEmpty()) {
                        item { EmptyState("No upcoming events from this organisation.", Modifier.fillMaxWidth().height(160.dp)) }
                    } else {
                        items(state.upcomingEvents, key = { "up_${it.id}" }) { event ->
                            EventCard(event = event, compact = true, onClick = { onEventClick(event.id) })
                        }
                    }
                    if (state.pastEvents.isNotEmpty()) {
                        item {
                            Text("Past Events (${state.pastEvents.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        items(state.pastEvents, key = { "past_${it.id}" }) { event ->
                            EventCard(event = event, compact = true, onClick = { onEventClick(event.id) })
                        }
                    }
                }
            }
            is OrganisationsUiState.Directory -> Unit
        }
    }
}
