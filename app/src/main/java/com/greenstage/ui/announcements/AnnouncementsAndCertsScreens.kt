package com.greenstage.ui.announcements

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftCoral
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.certificates.CertificatePdfExporter
import com.greenstage.data.model.AnnouncementPriority
import com.greenstage.data.model.AppNotification
import com.greenstage.data.model.CampusAnnouncement
import com.greenstage.data.model.EventCertificate
import com.greenstage.data.repository.AnnouncementRepository
import com.greenstage.data.repository.CertificateRepository
import com.greenstage.data.repository.NotificationRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.ui.components.EmptyState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.home.ScreenHeading
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CampusAnnouncementsScreen(
    announcementRepository: AnnouncementRepository,
    userRepository: UserRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf<List<CampusAnnouncement>>(emptyList()) }

    LaunchedEffect(Unit) {
        val user = userRepository.getCurrentUser().getOrNull()
        items = announcementRepository.getActiveAnnouncements(
            department = user?.department ?: "",
            academicYear = user?.academicYear ?: ""
        ).getOrDefault(emptyList())
        isLoading = false
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Campus Announcements", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when {
            isLoading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            items.isEmpty() -> EmptyState("No active university announcements right now.", Modifier.fillMaxSize().padding(paddingValues))
            else -> {
                val shape = RoundedCornerShape(8.dp)
                val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { ScreenHeading("University Notices", "Official announcements from Campus Administration.") }
                    items(items, key = { it.id }) { ann ->
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(ann.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    StatusPill(
                                        ann.priority.label,
                                        when (ann.priority) {
                                            AnnouncementPriority.URGENT -> SoftCoral
                                            AnnouncementPriority.IMPORTANT -> SoftYellow
                                            AnnouncementPriority.NORMAL -> PowderBlue
                                        }
                                    )
                                }
                                Text(ann.description, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${ann.category} • ${ann.targetAudience.label} • Valid until ${fmt.format(Date(ann.expiresAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentCertificatesScreen(
    certificateRepository: CertificateRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var certs by remember { mutableStateOf<List<EventCertificate>>(emptyList()) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        certs = certificateRepository.getCertificatesForCurrentStudent().getOrDefault(emptyList())
        isLoading = false
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "My Certificates", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when {
            isLoading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            certs.isEmpty() -> EmptyState("No certificates issued yet. Attend verified campus events to earn certificates!", Modifier.fillMaxSize().padding(paddingValues))
            else -> {
                val shape = RoundedCornerShape(8.dp)
                val fmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { ScreenHeading("Earned Certificates", "Download or share verified attendance certificates.") }
                    message?.let { item { Text(it, color = Primary, fontWeight = FontWeight.Bold) } }
                    items(certs, key = { it.id }) { cert ->
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cert.eventTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    StatusPill("VERIFIED", Secondary.copy(alpha = 0.35f))
                                }
                                Text("Issued to: ${cert.studentName}", style = MaterialTheme.typography.bodyMedium)
                                Text("Organisation: ${cert.organisationName}", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                                Text("Code: ${cert.certificateCode} • Event Date: ${fmt.format(Date(cert.eventDate))}", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                                GreenStageButton(
                                    text = "Download / Share PDF Certificate",
                                    onClick = {
                                        CertificatePdfExporter.createAndShareCertificate(context, cert).fold(
                                            onSuccess = { intent ->
                                                runCatching { context.startActivity(android.content.Intent.createChooser(intent, "Share Certificate PDF")) }
                                            },
                                            onFailure = { message = it.message ?: "Failed to generate PDF." }
                                        )
                                    },
                                    containerColor = SoftYellow,
                                    contentColor = OnSurfaceCard,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsInboxScreen(
    notificationRepository: NotificationRepository,
    onEventClick: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(true) }
    var notifications by remember { mutableStateOf<List<AppNotification>>(emptyList()) }

    fun reload() {
        scope.launch {
            isLoading = true
            notifications = notificationRepository.getMyNotifications().getOrDefault(emptyList())
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Notifications", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when {
            isLoading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            notifications.isEmpty() -> EmptyState("No notifications yet.", Modifier.fillMaxSize().padding(paddingValues))
            else -> {
                val shape = RoundedCornerShape(8.dp)
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(paddingValues),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            ScreenHeading("Inbox", "${notifications.count { !it.isRead }} unread")
                            TextButton(onClick = {
                                scope.launch {
                                    notificationRepository.markAllAsRead()
                                    reload()
                                }
                            }) { Text("Mark All Read", fontWeight = FontWeight.Bold) }
                        }
                    }
                    items(notifications, key = { it.id }) { notif ->
                        OffsetShadowCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(2.dp, Outline, shape)
                                .clickable {
                                    scope.launch { notificationRepository.markAsRead(notif.id) }
                                    notif.eventId?.let { onEventClick(it) }
                                },
                            shape = shape,
                            colors = CardDefaults.cardColors(
                                containerColor = if (notif.isRead) SurfaceCard else SoftYellow.copy(alpha = 0.35f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    if (!notif.isRead) StatusPill("NEW", PowderBlue)
                                }
                                Text(notif.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
