package com.greenstage.ui.settings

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.Secondary
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.CampusConstants
import com.greenstage.data.model.User
import com.greenstage.data.repository.UserRepository
import com.greenstage.ui.components.ErrorState
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LabeledInput
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StudentHeader
import com.greenstage.ui.home.ScreenHeading
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentSettingsScreen(
    userRepository: UserRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var user by remember { mutableStateOf<User?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var saveMessage by remember { mutableStateOf<String?>(null) }

    var interests by remember { mutableStateOf<List<String>>(emptyList()) }
    var customInterest by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var academicYear by remember { mutableStateOf("") }
    var personalisedEnabled by remember { mutableStateOf(true) }
    var recNotificationsEnabled by remember { mutableStateOf(true) }
    var remindersEnabled by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        userRepository.getCurrentUser().fold(
            onSuccess = { loaded ->
                user = loaded
                interests = loaded.interests
                department = loaded.department
                academicYear = loaded.academicYear
                personalisedEnabled = loaded.personalisedRecommendationsEnabled
                recNotificationsEnabled = loaded.recommendationNotificationsEnabled
                remindersEnabled = loaded.eventRemindersEnabled
                isLoading = false
            },
            onFailure = {
                errorMsg = it.message ?: "Failed to load settings."
                isLoading = false
            }
        )
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "Interests & Settings", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        when {
            isLoading -> LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            errorMsg != null && user == null -> ErrorState(errorMsg!!, onBack, Modifier.fillMaxSize().padding(paddingValues))
            else -> {
                val shape = RoundedCornerShape(8.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ScreenHeading("Personalisation & Alerts", "Manage your interests and notification preferences.")

                    OffsetShadowCard(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Your Interests (${interests.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                (CampusConstants.INTERESTS + interests).distinct().forEach { item ->
                                    val selected = item in interests
                                    Box(
                                        modifier = Modifier
                                            .background(if (selected) Primary else SoftYellow.copy(alpha = 0.4f), RoundedCornerShape(50))
                                            .border(2.dp, Outline, RoundedCornerShape(50))
                                            .clickable {
                                                interests = if (selected) interests - item else interests + item
                                                saveMessage = null
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            if (selected) "✓ $item" else "+ $item",
                                            color = if (selected) OnPrimary else OnSurfaceCard,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                                LabeledInput(
                                    label = "Add Custom Interest",
                                    value = customInterest,
                                    onValueChange = { customInterest = it },
                                    placeholder = "e.g. Open Source",
                                    modifier = Modifier.weight(1f)
                                )
                                GreenStageButton(
                                    text = "Add",
                                    onClick = {
                                        val trimmed = customInterest.trim()
                                        if (trimmed.isNotBlank() && trimmed !in interests) {
                                            interests = interests + trimmed
                                            customInterest = ""
                                            saveMessage = null
                                        }
                                    }
                                )
                            }
                        }
                    }

                    OffsetShadowCard(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Academic Context", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                                        Text(dept, color = if (sel) OnPrimary else OnSurfaceCard, fontSize = 12.sp)
                                    }
                                }
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CampusConstants.ACADEMIC_YEARS.forEach { yr ->
                                    val sel = academicYear == yr
                                    Box(
                                        modifier = Modifier
                                            .background(if (sel) Primary else Surface, RoundedCornerShape(50))
                                            .border(2.dp, Outline, RoundedCornerShape(50))
                                            .clickable { academicYear = yr }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(yr, color = if (sel) OnPrimary else OnSurfaceCard, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    OffsetShadowCard(
                        modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Recommendation & Reminder Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            PreferenceToggleRow("Personalised Recommendations", personalisedEnabled) { personalisedEnabled = it }
                            PreferenceToggleRow("Recommendation Notifications", recNotificationsEnabled) { recNotificationsEnabled = it }
                            PreferenceToggleRow("Event Reminders & Updates", remindersEnabled) { remindersEnabled = it }
                        }
                    }

                    saveMessage?.let {
                        Text(it, color = Primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }

                    GreenStageButton(
                        text = "Save Preferences",
                        onClick = {
                            scope.launch {
                                userRepository.updateStudentPreferences(
                                    department = department,
                                    academicYear = academicYear,
                                    interests = interests,
                                    onboardingCompleted = true,
                                    personalisedRecommendationsEnabled = personalisedEnabled,
                                    recommendationNotificationsEnabled = recNotificationsEnabled,
                                    eventRemindersEnabled = remindersEnabled
                                ).fold(
                                    onSuccess = { saveMessage = "Preferences saved!" },
                                    onFailure = { errorMsg = it.message }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun PreferenceToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = OnPrimary, checkedTrackColor = Secondary)
        )
    }
}
