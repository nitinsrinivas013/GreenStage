package com.greenstage.ui.admin.createevent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.PowderBlue
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.SoftLavender
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.CampusConstants
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LabeledInput
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.home.ScreenHeading

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateEventScreen(
    viewModel: CreateEventViewModel,
    onEventCreated: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Technology") }
    var secondaryCategories by remember { mutableStateOf<Set<String>>(emptySet()) }
    var tagsText by remember { mutableStateOf("") }
    var eventType by remember { mutableStateOf("Workshop") }
    var department by remember { mutableStateOf(CampusConstants.DEPARTMENTS.first()) }
    var targetAudience by remember { mutableStateOf("All Students") }
    var venue by remember { mutableStateOf("") }
    var buildingName by remember { mutableStateOf("") }
    var campusLocation by remember { mutableStateOf("") }
    var accessibilityInfo by remember { mutableStateOf("") }
    var capacityText by remember { mutableStateOf("") }
    var imageUrlText by remember { mutableStateOf("") }
    var isTeamEvent by remember { mutableStateOf(false) }
    var certificatesEnabled by remember { mutableStateOf(true) }
    var submitForApproval by remember { mutableStateOf(true) }

    val defaultZone = remember { java.time.ZoneId.systemDefault() }
    var selectedDate by remember { mutableStateOf<java.time.LocalDate?>(java.time.LocalDate.now(defaultZone).plusDays(1)) }
    var startTime by remember { mutableStateOf<java.time.LocalTime?>(java.time.LocalTime.of(14, 0)) }
    var endTime by remember { mutableStateOf<java.time.LocalTime?>(java.time.LocalTime.of(17, 0)) }
    val scheduleValidation = remember(selectedDate, startTime, endTime) {
        com.greenstage.data.model.EventScheduleHelper.validateSchedule(selectedDate, startTime, endTime)
    }

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            viewModel.resetState()
            onEventCreated()
        }
    }

    Scaffold(
        containerColor = Surface,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ScreenHeading(
                title = "Create Event",
                subtitle = "Create a draft or submit an event for University Admin approval."
            )

            val formShape = RoundedCornerShape(8.dp)
            OffsetShadowCard(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, formShape),
                shape = formShape,
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Event Title", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it; viewModel.clearError() },
                            placeholder = { Text("e.g. Building Your First App with Kotlin & Compose") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Outline,
                                unfocusedBorderColor = Outline,
                                focusedContainerColor = Surface,
                                unfocusedContainerColor = Surface
                            ),
                            shape = RoundedCornerShape(6.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Description", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it; viewModel.clearError() },
                            placeholder = { Text("Describe the agenda, skills covered, speakers, and eligibility...") },
                            modifier = Modifier.fillMaxWidth().height(120.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Outline,
                                unfocusedBorderColor = Outline,
                                focusedContainerColor = Surface,
                                unfocusedContainerColor = Surface
                            ),
                            shape = RoundedCornerShape(6.dp)
                        )
                    }

                    // AI Assistive Tagging Button
                    GreenStageButton(
                        text = if (uiState.isAnalyzingAi) "Analyzing with AI..." else "AI Suggest Categories, Skills & Summary",
                        onClick = { viewModel.analyzeWithAi(title, description) },
                        containerColor = SoftLavender,
                        contentColor = OnSurfaceCard,
                        enabled = !uiState.isAnalyzingAi,
                        modifier = Modifier.fillMaxWidth()
                    )

                    uiState.aiAnalysis?.let { ai ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SoftYellow.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                .border(1.5.dp, Outline, RoundedCornerShape(6.dp))
                                .padding(12.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("AI Suggestions (Review & Edit Before Saving)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text("Summary: ${ai.summary}", style = MaterialTheme.typography.bodySmall)
                                Text("Suggested Primary: ${ai.suggestedPrimaryCategory} • Type: ${ai.suggestedEventType}", style = MaterialTheme.typography.bodySmall)
                                if (ai.extractedSkills.isNotEmpty()) {
                                    Text("Extracted Skills: ${ai.extractedSkills.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                                }
                                GreenStageButton(
                                    text = "Apply AI Suggestions to Form",
                                    onClick = {
                                        category = ai.suggestedPrimaryCategory
                                        secondaryCategories = ai.suggestedSecondaryCategories.toSet()
                                        eventType = ai.suggestedEventType
                                        if (ai.extractedSkills.isNotEmpty()) {
                                            tagsText = ai.extractedSkills.joinToString(", ")
                                        }
                                    },
                                    containerColor = PowderBlue,
                                    contentColor = OnSurfaceCard
                                )
                            }
                        }
                    }

                    // Primary Category
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Primary Category", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CampusConstants.EVENT_CATEGORIES.forEach { cat ->
                                val isSelected = category.equals(cat, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .then(if (isSelected) Modifier.shadow(2.dp, RoundedCornerShape(50)) else Modifier)
                                        .background(if (isSelected) Primary else SurfaceCard, RoundedCornerShape(50))
                                        .border(2.dp, Outline, RoundedCornerShape(50))
                                        .clickable { category = cat; viewModel.clearError() }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(cat, color = if (isSelected) OnPrimary else OnSurfaceCard, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Secondary Categories
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Additional Categories (Optional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CampusConstants.EVENT_CATEGORIES.take(10).filter { !it.equals(category, true) }.forEach { cat ->
                                val sel = cat in secondaryCategories
                                Box(
                                    modifier = Modifier
                                        .background(if (sel) PowderBlue else Surface, RoundedCornerShape(50))
                                        .border(1.5.dp, Outline, RoundedCornerShape(50))
                                        .clickable {
                                            secondaryCategories = if (sel) secondaryCategories - cat else secondaryCategories + cat
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(if (sel) "✓ $cat" else cat, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Event Type & Department
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Event Type", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CampusConstants.EVENT_TYPES.forEach { t ->
                                val sel = eventType == t
                                Box(
                                    modifier = Modifier
                                        .background(if (sel) Primary else Surface, RoundedCornerShape(50))
                                        .border(2.dp, Outline, RoundedCornerShape(50))
                                        .clickable { eventType = t }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(t, color = if (sel) OnPrimary else OnSurfaceCard, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Department Relevance", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CampusConstants.DEPARTMENTS.forEach { dept ->
                                val sel = department == dept
                                Box(
                                    modifier = Modifier
                                        .background(if (sel) Primary else Surface, RoundedCornerShape(50))
                                        .border(2.dp, Outline, RoundedCornerShape(50))
                                        .clickable { department = dept }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(dept, color = if (sel) OnPrimary else OnSurfaceCard, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Skills / Tags
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Skills / Topics Tags", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = tagsText,
                            onValueChange = { tagsText = it },
                            placeholder = { Text("e.g. Kotlin, Jetpack Compose, UI/UX") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Outline, unfocusedBorderColor = Outline, focusedContainerColor = Surface, unfocusedContainerColor = Surface),
                            shape = RoundedCornerShape(6.dp)
                        )
                    }

                    com.greenstage.ui.components.EventScheduleSection(
                        selectedDate = selectedDate,
                        startTime = startTime,
                        endTime = endTime,
                        validation = scheduleValidation,
                        onDateSelected = { selectedDate = it; viewModel.clearError() },
                        onStartTimeSelected = { startTime = it; viewModel.clearError() },
                        onEndTimeSelected = { endTime = it; viewModel.clearError() }
                    )

                    // Venue & Campus Location
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Venue / Room", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = venue,
                            onValueChange = { venue = it; viewModel.clearError() },
                            placeholder = { Text("e.g. Main Auditorium / Room 101") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Outline, unfocusedBorderColor = Outline, focusedContainerColor = Surface, unfocusedContainerColor = Surface),
                            shape = RoundedCornerShape(6.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = buildingName,
                            onValueChange = { buildingName = it },
                            label = { Text("Building") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp)
                        )
                        OutlinedTextField(
                            value = capacityText,
                            onValueChange = { capacityText = it.filter { c -> c.isDigit() } },
                            label = { Text("Capacity") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(6.dp)
                        )
                    }
                    OutlinedTextField(
                        value = campusLocation,
                        onValueChange = { campusLocation = it },
                        label = { Text("Campus Zone / Directions") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp)
                    )
                    OutlinedTextField(
                        value = accessibilityInfo,
                        onValueChange = { accessibilityInfo = it },
                        label = { Text("Accessibility Notes (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp)
                    )

                    // Toggles
                    Row(
                        modifier = Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(6.dp)).border(2.dp, Outline, RoundedCornerShape(6.dp)).clickable { isTeamEvent = !isTeamEvent }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = isTeamEvent, onCheckedChange = { isTeamEvent = it })
                        Text("Enable Hackathon Team Formation", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(6.dp)).border(2.dp, Outline, RoundedCornerShape(6.dp)).clickable { certificatesEnabled = !certificatesEnabled }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = certificatesEnabled, onCheckedChange = { certificatesEnabled = it })
                        Text("Issue Attendance Certificates", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Surface, RoundedCornerShape(6.dp))
                            .border(2.dp, Outline, RoundedCornerShape(6.dp))
                            .clickable { submitForApproval = !submitForApproval }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = submitForApproval,
                            onCheckedChange = { submitForApproval = it },
                            colors = CheckboxDefaults.colors(checkedColor = Primary, checkmarkColor = OnPrimary)
                        )
                        Text(
                            text = "Submit for University Admin Approval",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurfaceCard
                        )
                    }

                    uiState.errorMessage?.let { error ->
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }

                    LabeledInput(
                        label = "Event Image URL (optional)",
                        value = imageUrlText,
                        onValueChange = { imageUrlText = it },
                        placeholder = "https://example.com/event-banner.jpg"
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (uiState.isLoading) {
                        LoadingIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        Button(
                            enabled = scheduleValidation.isValid,
                            onClick = {
                                val resolvedStart = scheduleValidation.startMillis ?: return@Button
                                val resolvedEnd = scheduleValidation.endMillis ?: return@Button
                                viewModel.createEnhancedEvent(
                                    title = title,
                                    description = description,
                                    category = category,
                                    secondaryCategories = secondaryCategories.toList(),
                                    tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                    eventType = eventType,
                                    targetAudience = targetAudience,
                                    department = department,
                                    eligibleYears = emptyList(),
                                    venue = venue,
                                    buildingName = buildingName,
                                    campusLocation = campusLocation,
                                    accessibilityInfo = accessibilityInfo,
                                    capacity = capacityText.toIntOrNull(),
                                    registrationDeadline = resolvedStart - 3_600_000L,
                                    startAt = resolvedStart,
                                    endAt = resolvedEnd,
                                    isTeamEvent = isTeamEvent,
                                    minTeamSize = 2,
                                    maxTeamSize = 4,
                                    certificatesEnabled = certificatesEnabled,
                                    submitForApproval = submitForApproval,
                                    imageUrl = imageUrlText
                                )
                            },
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Primary, contentColor = OnPrimary),
                            modifier = Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(6.dp)).border(2.dp, Outline, RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = if (submitForApproval) "Submit Event for Approval" else "Save as Draft",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
