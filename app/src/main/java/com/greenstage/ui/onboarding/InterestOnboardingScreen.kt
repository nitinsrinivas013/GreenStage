package com.greenstage.ui.onboarding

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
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
import com.greenstage.data.model.User
import com.greenstage.data.repository.UserRepository
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.home.ScreenHeading
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterestOnboardingScreen(
    user: User,
    userRepository: UserRepository,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedInterests by remember { mutableStateOf(user.interests.toSet()) }
    var selectedDepartment by remember {
        mutableStateOf(user.department.ifBlank { CampusConstants.DEPARTMENTS.first() })
    }
    var selectedYear by remember {
        mutableStateOf(user.academicYear.ifBlank { CampusConstants.ACADEMIC_YEARS.first() })
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun saveAndFinish(interestsToSave: List<String>, forceProceedOnSkip: Boolean = false) {
        isSaving = true
        errorMessage = null
        scope.launch {
            val result = userRepository.updateStudentPreferences(
                department = selectedDepartment,
                academicYear = selectedYear,
                interests = interestsToSave,
                onboardingCompleted = true,
                personalisedRecommendationsEnabled = true,
                recommendationNotificationsEnabled = true,
                eventRemindersEnabled = true
            )
            isSaving = false
            if (result.isSuccess || forceProceedOnSkip) {
                onFinished()
            } else {
                errorMessage = result.exceptionOrNull()?.message ?: "Failed to save preferences."
            }
        }
    }

    Scaffold(
        containerColor = Surface,
        topBar = { com.greenstage.ui.components.StudentHeader(title = "Welcome to Green Stage") },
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
                title = "Personalise Your Campus Feed",
                subtitle = "Select interests so Green Stage can surface workshops, hackathons, and clubs tailored to you."
            )

            val shape = RoundedCornerShape(8.dp)
            OffsetShadowCard(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Department", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CampusConstants.DEPARTMENTS.forEach { dept ->
                            val selected = selectedDepartment == dept
                            Box(
                                modifier = Modifier
                                    .background(if (selected) Primary else Surface, RoundedCornerShape(50))
                                    .border(2.dp, Outline, RoundedCornerShape(50))
                                    .clickable { selectedDepartment = dept }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(dept, color = if (selected) OnPrimary else OnSurfaceCard, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Text("Academic Year", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CampusConstants.ACADEMIC_YEARS.forEach { yr ->
                            val selected = selectedYear == yr
                            Box(
                                modifier = Modifier
                                    .background(if (selected) Primary else Surface, RoundedCornerShape(50))
                                    .border(2.dp, Outline, RoundedCornerShape(50))
                                    .clickable { selectedYear = yr }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(yr, color = if (selected) OnPrimary else OnSurfaceCard, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                    Text(
                        "Pick Your Interests (${selectedInterests.size} selected)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CampusConstants.INTERESTS.forEach { interest ->
                            val selected = interest in selectedInterests
                            Box(
                                modifier = Modifier
                                    .then(if (selected) Modifier.shadow(2.dp, RoundedCornerShape(50)) else Modifier)
                                    .background(if (selected) Primary else SoftYellow.copy(alpha = 0.4f), RoundedCornerShape(50))
                                    .border(2.dp, Outline, RoundedCornerShape(50))
                                    .clickable {
                                        selectedInterests = if (selected) selectedInterests - interest else selectedInterests + interest
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (selected) "✓ $interest" else interest,
                                    color = if (selected) OnPrimary else OnSurfaceCard,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            GreenStageButton(
                text = if (isSaving) "Saving..." else "Save & Continue",
                onClick = { saveAndFinish(selectedInterests.toList()) },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            TextButton(
                onClick = { saveAndFinish(user.interests, forceProceedOnSkip = true) },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Skip for Now & Explore Manually", color = OnSurfaceVariant, fontWeight = FontWeight.Bold)
            }
        }
    }
}
