package com.greenstage.ui.qr

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftCoral
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.CheckInResult
import com.greenstage.data.model.ParticipantInfo
import com.greenstage.data.repository.RegistrationRepository
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LabeledInput
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.home.ScreenHeading
import kotlinx.coroutines.launch

@Composable
fun QrCheckInScreen(
    eventId: String,
    registrationRepository: RegistrationRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var manualCode by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var participants by remember { mutableStateOf<List<ParticipantInfo>>(emptyList()) }
    var isProcessing by remember { mutableStateOf(false) }

    fun refreshParticipants() {
        scope.launch {
            participants = registrationRepository.getEventParticipants(eventId).getOrDefault(emptyList())
        }
    }

    fun verifyCode(payload: String) {
        if (payload.isBlank() || isProcessing) return
        isProcessing = true
        scope.launch {
            val res = registrationRepository.checkInWithTicket(eventId, payload)
            isProcessing = false
            res.fold(
                onSuccess = { result ->
                    statusBanner = when (result) {
                        is CheckInResult.Success -> "Checked in: ${result.participantName} ✓" to true
                        is CheckInResult.AlreadyCheckedIn -> "Already checked in: ${result.participantName}" to false
                        is CheckInResult.CancelledTicket -> "Ticket was cancelled." to false
                        is CheckInResult.InvalidTicket -> "Invalid ticket: ${result.reason}" to false
                    }
                    if (result is CheckInResult.Success) manualCode = ""
                    refreshParticipants()
                },
                onFailure = {
                    statusBanner = (it.message ?: "Check-in failed.") to false
                }
            )
        }
    }

    LaunchedEffect(eventId) { refreshParticipants() }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "QR Attendance Check-In", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        val shape = RoundedCornerShape(8.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ScreenHeading("Attendee Check-In", "Scan student QR tickets or enter a ticket code.")
            }

            item {
                OffsetShadowCard(
                    modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        GreenStageButton(
                            text = "Scan Ticket QR with Camera",
                            onClick = {
                                val options = GmsBarcodeScannerOptions.Builder()
                                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                    .build()
                                runCatching {
                                    val scanner = GmsBarcodeScanning.getClient(context, options)
                                    scanner.startScan()
                                        .addOnSuccessListener { barcode ->
                                            barcode.rawValue?.let { verifyCode(it) }
                                        }
                                        .addOnFailureListener { e ->
                                            statusBanner = ("Scanner unavailable: ${e.localizedMessage}. Use manual token below.") to false
                                        }
                                }.onFailure {
                                    statusBanner = "Camera scanner unavailable on this device. Enter ticket code manually." to false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        LabeledInput(
                            label = "Manual Ticket Code / QR Payload",
                            value = manualCode,
                            onValueChange = { manualCode = it },
                            placeholder = "Paste QR JSON or enter 16-char ticket code"
                        )

                        GreenStageButton(
                            text = if (isProcessing) "Verifying..." else "Verify & Mark Attendance",
                            onClick = { verifyCode(manualCode) },
                            containerColor = SoftYellow,
                            contentColor = OnSurfaceCard,
                            enabled = !isProcessing && manualCode.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            statusBanner?.let { (msg, ok) ->
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (ok) Secondary.copy(alpha = 0.35f) else SoftCoral, shape)
                            .border(2.dp, Outline, shape)
                            .padding(14.dp)
                    ) {
                        Text(msg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                val confirmedList = participants.filter { it.status == com.greenstage.data.model.RegistrationStatus.CONFIRMED }
                val totalConfirmed = confirmedList.size
                val attendedCount = confirmedList.count { it.attended }
                val remainingExpected = (totalConfirmed - attendedCount).coerceAtLeast(0)
                val percentage = if (totalConfirmed > 0) (attendedCount * 100) / totalConfirmed else 0

                OffsetShadowCard(
                    modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Attendance Overview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Confirmed", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                                Text("$totalConfirmed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("Checked In", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                                Text("$attendedCount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("Remaining", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                                Text("$remainingExpected", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("Rate", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                                Text("$percentage%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                val attendedCount = participants.count { it.attended }
                Text(
                    "Attendance List ($attendedCount / ${participants.size} Checked In)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(participants, key = { it.userId }) { p ->
                OffsetShadowCard(
                    modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                    shape = shape,
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(p.name, fontWeight = FontWeight.Bold)
                            Text("Ticket: ${p.ticketToken.ifBlank { "N/A" }}", style = MaterialTheme.typography.labelSmall, color = OnSurfaceVariant)
                        }
                        StatusPill(
                            text = if (p.attended) "ATTENDED" else p.status.name,
                            backgroundColor = if (p.attended) Secondary.copy(alpha = 0.35f) else PowderBlue
                        )
                    }
                }
            }
        }
    }
}
