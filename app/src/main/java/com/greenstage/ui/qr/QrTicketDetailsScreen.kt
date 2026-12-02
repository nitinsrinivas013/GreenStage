package com.greenstage.ui.qr

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.greenstage.app.ui.theme.OnPrimary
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
import com.greenstage.data.model.Event
import com.greenstage.data.model.Registration
import com.greenstage.data.model.RegistrationStatus
import com.greenstage.data.repository.EventRepository
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.qr.QrTicketGenerator
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun QrTicketDetailsScreen(
    eventId: String,
    eventRepository: EventRepository,
    registrationRepository: RegistrationRepository,
    userRepository: UserRepository? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var event by remember { mutableStateOf<Event?>(null) }
    var registration by remember { mutableStateOf<Registration?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(eventId) {
        isLoading = true
        errorMessage = null
        val evRes = eventRepository.getEvent(eventId)
        val regRes = registrationRepository.getRegistrationForEvent(eventId)
        if (evRes.isFailure) {
            errorMessage = evRes.exceptionOrNull()?.message ?: "Could not load event."
            isLoading = false
            return@LaunchedEffect
        }
        val ev = evRes.getOrThrow()
        val reg = regRes.getOrNull()
        val uid = userRepository?.getCurrentUser()?.getOrNull()?.id ?: ""
        event = ev
        registration = reg
        qrBitmap = if (reg != null && reg.status == RegistrationStatus.CONFIRMED && reg.ticketToken.isNotBlank()) {
            val payload = QrTicketGenerator.buildPayload(ev.id, reg.ticketToken, uid)
            QrTicketGenerator.generateQrBitmap(payload, sizePx = 640)
        } else {
            null
        }
        isLoading = false

        registrationRepository.observeRegistrationForEvent(eventId).collect { liveReg ->
            if (liveReg != null) {
                registration = liveReg
                qrBitmap = if (liveReg.status == RegistrationStatus.CONFIRMED && liveReg.ticketToken.isNotBlank()) {
                    val payload = QrTicketGenerator.buildPayload(ev.id, liveReg.ticketToken, uid)
                    QrTicketGenerator.generateQrBitmap(payload, sizePx = 640)
                } else {
                    null
                }
            }
        }
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Event QR Ticket", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        if (isLoading) {
            LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            return@Scaffold
        }
        val ev = event
        val reg = registration
        if (errorMessage != null || ev == null) {
            ErrorState(
                message = errorMessage ?: "Event not found.",
                onRetry = onBack,
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            )
            return@Scaffold
        }

        val dateFormatter = remember { SimpleDateFormat("EEE, dd MMM yyyy • hh:mm a", Locale.getDefault()) }
        val shape = RoundedCornerShape(8.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OffsetShadowCard(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = ev.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = OnSurfaceCard
                    )
                    Text(
                        text = dateFormatter.format(Date(ev.startAt)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = "Venue: ${ev.venue}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceCard
                    )
                    HorizontalDivider(thickness = 2.dp, color = OutlineVariant)

                    if (reg == null) {
                        StatusPill("NOT REGISTERED", SoftCoral, OnSurfaceCard)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val regColor = when (reg.status) {
                                RegistrationStatus.CONFIRMED -> Primary
                                RegistrationStatus.WAITLISTED -> SoftYellow
                                RegistrationStatus.CANCELLED -> SoftCoral
                            }
                            StatusPill(
                                text = reg.status.name,
                                backgroundColor = regColor,
                                textColor = if (regColor == Primary) OnPrimary else OnSurfaceCard
                            )
                            val attendanceText = if (reg.attended) "PRESENT ✓" else "NOT_CHECKED_IN"
                            val attendanceColor = if (reg.attended) Secondary.copy(alpha = 0.45f) else PowderBlue
                            StatusPill(
                                text = attendanceText,
                                backgroundColor = attendanceColor,
                                textColor = OnSurfaceCard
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
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val bmp = qrBitmap
                    when {
                        reg == null -> {
                            Text(
                                "You do not have an active registration for this event.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        reg.status == RegistrationStatus.WAITLISTED -> {
                            Text(
                                "Waitlist Position #${reg.waitlistPosition ?: 1}\nYour QR pass will unlock automatically if you are promoted to CONFIRMED.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceCard,
                                textAlign = TextAlign.Center
                            )
                        }
                        reg.status == RegistrationStatus.CANCELLED -> {
                            Text(
                                "This registration was cancelled. No QR pass is active.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                        bmp != null -> {
                            Text(
                                "Present this QR code to the event organiser at check-in",
                                style = MaterialTheme.typography.labelLarge,
                                color = OnSurfaceCard,
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .background(Color.White, RoundedCornerShape(8.dp))
                                    .border(2.dp, Outline, RoundedCornerShape(8.dp))
                                    .padding(12.dp)
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Event Attendance QR Code",
                                    modifier = Modifier.size(230.dp)
                                )
                            }
                            Text(
                                text = "Ticket Code: ${reg.ticketToken}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = OnSurfaceVariant
                            )
                            if (reg.attended) {
                                Text(
                                    text = "Attendance already recorded at venue.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
