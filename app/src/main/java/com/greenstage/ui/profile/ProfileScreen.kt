package com.greenstage.ui.profile

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.greenstage.app.BuildConfig
import com.greenstage.app.R
import com.greenstage.app.ui.theme.OnSoftCoral
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.OutlineVariant
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.SoftCoral
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.AccountType
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.verificationColor
import com.greenstage.ui.home.ScreenHeading

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenSettings: () -> Unit = {},
    onOpenCertificates: () -> Unit = {},
    onOpenOrganisations: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenVerification: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenIdCard: () -> Unit = {},
    onOpenQrTicket: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = Surface,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        modifier = modifier
    ) { paddingValues ->
        when (val state = uiState) {
            is ProfileUiState.Loading -> LoadingIndicator(
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            )
            is ProfileUiState.Error -> ErrorState(
                message = state.message,
                onRetry = { viewModel.loadProfile() },
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            )
            is ProfileUiState.Success -> {
                val user = state.user
                val initials = user.name.split(" ")
                    .mapNotNull { it.firstOrNull()?.toString() }
                    .take(2)
                    .joinToString("")
                    .uppercase()
                    .ifEmpty { "U" }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    ScreenHeading(
                        title = if (user.accountType == AccountType.STUDENT) "Student Profile" else "Organiser Profile"
                    )

                    val shape = RoundedCornerShape(8.dp)
                    OffsetShadowCard(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .border(2.dp, Outline, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(color = PowderBlue, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxSize()) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(initials, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(user.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(user.accountType.name, SoftYellow)
                                        if (user.accountType == AccountType.ADMIN) {
                                            StatusPill(user.verificationStatus.name, verificationColor(user.verificationStatus.name))
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 2.dp, color = OutlineVariant)
                            ProfileField("Full Name", user.name)
                            ProfileField("Email Address", user.email)
                            if (user.department.isNotBlank()) ProfileField("Department", user.department)
                            if (user.academicYear.isNotBlank()) ProfileField("Academic Year", user.academicYear)

                            if (user.accountType == AccountType.STUDENT) {
                                HorizontalDivider(thickness = 1.dp, color = OutlineVariant)
                                Text("Interests (${user.interests.size})", style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
                                if (user.interests.isEmpty()) {
                                    Text("No interests selected yet.", style = MaterialTheme.typography.bodySmall, color = OnSurfaceVariant)
                                } else {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        user.interests.forEach { StatusPill(it, PowderBlue) }
                                    }
                                }
                            }
                        }
                    }

                    if (user.accountType == AccountType.STUDENT) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GreenStageButton(
                                text = "Manage Interests & Settings",
                                onClick = onOpenSettings,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GreenStageButton(
                                    text = "My Certificates",
                                    onClick = onOpenCertificates,
                                    containerColor = SoftYellow,
                                    contentColor = OnSurfaceCard,
                                    modifier = Modifier.weight(1f)
                                )
                                GreenStageButton(
                                    text = "Organisations",
                                    onClick = onOpenOrganisations,
                                    containerColor = PowderBlue,
                                    contentColor = OnSurfaceCard,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            GreenStageButton(
                                text = "Event Calendar",
                                onClick = onOpenCalendar,
                                containerColor = SurfaceCard,
                                contentColor = OnSurfaceCard,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GreenStageButton(
                                text = "University ID Card (${user.idCardStatus.name})",
                                onClick = onOpenIdCard,
                                containerColor = SoftYellow,
                                contentColor = OnSurfaceCard,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // My Event QR Codes section
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, RoundedCornerShape(8.dp)),
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "My Event QR Codes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurfaceCard
                                )
                                HorizontalDivider(thickness = 2.dp, color = OutlineVariant)
                                val dateFmt = androidx.compose.runtime.remember {
                                    java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault())
                                }
                                if (state.registeredTickets.isEmpty()) {
                                    Text(
                                        text = "No registered events yet. Register for an upcoming event to unlock your QR attendance pass.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OnSurfaceVariant
                                    )
                                } else {
                                    state.registeredTickets.forEach { ticket ->
                                        val isConfirmed = ticket.registration.status == com.greenstage.data.model.RegistrationStatus.CONFIRMED &&
                                            ticket.registration.ticketToken.isNotBlank()
                                        val attendanceLabel = if (ticket.registration.attended) "PRESENT ✓" else "NOT_CHECKED_IN"
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(1.dp, OutlineVariant, RoundedCornerShape(6.dp))
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = ticket.event.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = OnSurfaceCard
                                            )
                                            Text(
                                                text = "${com.greenstage.data.model.EventScheduleHelper.formatScheduleLine(ticket.event)} • ${ticket.event.venue}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = OnSurfaceVariant
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                StatusPill(
                                                    text = ticket.registration.status.name,
                                                    backgroundColor = if (isConfirmed) PowderBlue else SoftYellow,
                                                    textColor = OnSurfaceCard
                                                )
                                                StatusPill(
                                                    text = attendanceLabel,
                                                    backgroundColor = if (ticket.registration.attended) com.greenstage.app.ui.theme.Secondary.copy(alpha = 0.35f) else Surface,
                                                    textColor = OnSurfaceCard
                                                )
                                            }
                                            if (isConfirmed) {
                                                GreenStageButton(
                                                    text = "View QR Code",
                                                    onClick = { onOpenQrTicket(ticket.event.id) },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            } else {
                                                Text(
                                                    text = when (ticket.registration.status) {
                                                        com.greenstage.data.model.RegistrationStatus.WAITLISTED ->
                                                            "QR code unlocks when promoted from waitlist."
                                                        com.greenstage.data.model.RegistrationStatus.CANCELLED ->
                                                            "Registration cancelled — QR unavailable."
                                                        else -> "QR pass unavailable."
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = OnSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else if (user.accountType == AccountType.ADMIN) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GreenStageButton(
                                text = "University ID Card (${user.idCardStatus.name})",
                                onClick = onOpenIdCard,
                                containerColor = SoftYellow,
                                contentColor = OnSurfaceCard,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GreenStageButton(
                                text = "Organiser Verification (${user.verificationStatus.name})",
                                onClick = onOpenVerification,
                                containerColor = SoftYellow,
                                contentColor = OnSurfaceCard,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GreenStageButton(
                                text = "Organiser Analytics",
                                onClick = onOpenAnalytics,
                                containerColor = PowderBlue,
                                contentColor = OnSurfaceCard,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.logout() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(2.dp, RoundedCornerShape(6.dp))
                            .border(2.dp, Outline, RoundedCornerShape(6.dp)),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SoftCoral,
                            contentColor = OnSoftCoral
                        )
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(R.drawable.left_long_solid_full),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = OnSoftCoral
                            )
                            Text("Sign Out", fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        color = OnSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ProfileField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = OnSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = OnSurfaceCard)
    }
}
