package com.greenstage.ui.organiser.verification

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.greenstage.data.model.OrganisationType
import com.greenstage.data.model.VerificationStatus
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LabeledInput
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.components.verificationColor
import com.greenstage.ui.home.ScreenHeading

@Composable
fun OrganiserVerificationScreen(
    viewModel: OrganiserVerificationViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Organiser Verification", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when (val state = uiState) {
            is OrganiserVerificationUiState.Loading -> LoadingIndicator(
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            )
            is OrganiserVerificationUiState.Error -> ErrorState(
                message = state.message,
                onRetry = { viewModel.loadVerificationState() },
                modifier = Modifier.fillMaxSize().padding(paddingValues)
            )
            is OrganiserVerificationUiState.Ready -> {
                val req = state.existingRequest
                val currentStatus = req?.status ?: state.user.verificationStatus

                var fullName by remember(req) { mutableStateOf(req?.fullName ?: state.user.name) }
                var universityEmail by remember(req) { mutableStateOf(req?.universityEmail ?: state.user.email) }
                var universityId by remember(req) { mutableStateOf(req?.universityIdNumber ?: "") }
                var department by remember(req) {
                    mutableStateOf(req?.department?.ifBlank { CampusConstants.DEPARTMENTS.first() } ?: CampusConstants.DEPARTMENTS.first())
                }
                var orgName by remember(req) { mutableStateOf(req?.organisationName ?: state.community.name) }
                var orgType by remember(req) { mutableStateOf(req?.organisationType ?: state.community.organisationType) }
                var designation by remember(req) { mutableStateOf(req?.designation ?: "") }
                var facultyName by remember(req) { mutableStateOf(req?.facultyCoordinatorName ?: "") }
                var facultyEmail by remember(req) { mutableStateOf(req?.facultyCoordinatorEmail ?: "") }
                var docUri by remember { mutableStateOf<Uri?>(null) }
                var docName by remember(req) { mutableStateOf(req?.supportingDocumentName) }

                val filePicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    if (uri != null) {
                        docUri = uri
                        docName = uri.lastPathSegment ?: "supporting_document"
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ScreenHeading(
                        title = "Verify Your Organisation",
                        subtitle = "University Admins verify organisers before events appear on the student feed."
                    )

                    val cardShape = RoundedCornerShape(8.dp)
                    OffsetShadowCard(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, cardShape),
                        shape = cardShape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Current Status",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(
                                    text = currentStatus.name,
                                    backgroundColor = verificationColor(currentStatus.name)
                                )
                            }
                            Text(
                                text = when (currentStatus) {
                                    VerificationStatus.VERIFIED -> "Your organisation is verified. Submitted events can be approved for campus-wide discovery."
                                    VerificationStatus.PENDING -> "Your verification request is awaiting University Admin review."
                                    VerificationStatus.REJECTED -> "Your request was rejected. Update your details and resubmit below."
                                    VerificationStatus.SUSPENDED -> "Your organiser account is suspended. Contact a University Admin."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceVariant
                            )
                            req?.adminNotes?.let { notes ->
                                Text(
                                    text = "Admin Note: $notes",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurfaceCard
                                )
                            }
                        }
                    }

                    if (currentStatus != VerificationStatus.SUSPENDED) {
                        OffsetShadowCard(
                            modifier = Modifier.fillMaxWidth().border(2.dp, Outline, cardShape),
                            shape = cardShape,
                            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                LabeledInput("Full Name *", fullName, { fullName = it }, "e.g. Aarav Sharma")
                                LabeledInput("University Email *", universityEmail, { universityEmail = it }, "e.g. aarav@university.edu")
                                LabeledInput("Student / Faculty ID *", universityId, { universityId = it }, "e.g. REG-2024-1082")

                                Text("Department *", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CampusConstants.DEPARTMENTS.forEach { dept ->
                                        val selected = department == dept
                                        Box(
                                            modifier = Modifier
                                                .background(if (selected) Primary else Surface, RoundedCornerShape(50))
                                                .border(2.dp, Outline, RoundedCornerShape(50))
                                                .clickable { department = dept }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                dept,
                                                color = if (selected) OnPrimary else OnSurfaceCard,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                LabeledInput("Club / Society / Organisation Name *", orgName, { orgName = it }, "e.g. Android Developer Group")

                                Text("Organisation Type *", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OrganisationType.entries.forEach { type ->
                                        val selected = orgType == type
                                        Box(
                                            modifier = Modifier
                                                .background(if (selected) Primary else Surface, RoundedCornerShape(50))
                                                .border(2.dp, Outline, RoundedCornerShape(50))
                                                .clickable { orgType = type }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                type.displayName,
                                                color = if (selected) OnPrimary else OnSurfaceCard,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                LabeledInput("Organiser Designation *", designation, { designation = it }, "e.g. President / Event Lead")
                                LabeledInput("Faculty Coordinator Name", facultyName, { facultyName = it }, "e.g. Dr. Priya Nair")
                                LabeledInput("Faculty Coordinator Email", facultyEmail, { facultyEmail = it }, "e.g. priya.nair@university.edu")

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Supporting Document (Optional PDF/Image)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    GreenStageButton(
                                        text = if (docName.isNullOrBlank()) "Attach Verification Document" else "Selected: $docName",
                                        onClick = { filePicker.launch("*/*") },
                                        containerColor = SoftYellow,
                                        contentColor = OnSurfaceCard,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                state.errorMessage?.let {
                                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }
                                state.successMessage?.let {
                                    Text(it, color = Primary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                }

                                if (state.isSubmitting) {
                                    LoadingIndicator(modifier = Modifier.fillMaxWidth())
                                } else {
                                    GreenStageButton(
                                        text = if (req == null) "Submit Verification Request" else "Update & Resubmit Request",
                                        onClick = {
                                            viewModel.submitVerification(
                                                fullName = fullName,
                                                universityEmail = universityEmail,
                                                universityIdNumber = universityId,
                                                department = department,
                                                organisationName = orgName,
                                                organisationType = orgType,
                                                designation = designation,
                                                facultyCoordinatorName = facultyName,
                                                facultyCoordinatorEmail = facultyEmail,
                                                supportingDocumentUri = docUri,
                                                supportingDocumentName = docName
                                            )
                                        },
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
}
