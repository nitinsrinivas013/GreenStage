package com.greenstage.ui.idcard

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.greenstage.app.BuildConfig
import com.greenstage.app.ui.theme.OnPrimary
import com.greenstage.app.ui.theme.OnSoftCoral
import com.greenstage.app.ui.theme.OnSurfaceCard
import com.greenstage.app.ui.theme.OnSurfaceVariant
import com.greenstage.app.ui.theme.Outline
import com.greenstage.app.ui.theme.Primary
import com.greenstage.app.ui.theme.SoftCoral
import com.greenstage.app.ui.theme.SoftYellow
import com.greenstage.app.ui.theme.Surface
import com.greenstage.app.ui.theme.SurfaceCard
import com.greenstage.data.model.IdCardStatus
import com.greenstage.data.model.User
import com.greenstage.data.repository.IdCardImageRepository
import com.greenstage.data.repository.UserRepository
import com.greenstage.ui.components.GreenStageButton
import com.greenstage.ui.components.LoadingIndicator
import com.greenstage.ui.components.OffsetShadowCard
import com.greenstage.ui.components.StatusPill
import com.greenstage.ui.components.StudentHeader
import kotlinx.coroutines.launch

@Composable
fun UniversityIdCardScreen(
    userRepository: UserRepository,
    idCardImageRepository: IdCardImageRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf<User?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var idBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        isLoading = true
        val fetched = userRepository.getCurrentUser().getOrNull()
        user = fetched
        idBitmap = if (fetched != null) {
            idCardImageRepository.loadIdCardBitmap(fetched.id, fetched.idCardImageReference)
        } else null
        isLoading = false
    }

    LaunchedEffect(Unit) {
        reload()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val currentUser = user ?: return@rememberLauncherForActivityResult
            scope.launch {
                isSaving = true
                errorMessage = null
                statusMessage = null
                val saveRes = idCardImageRepository.saveIdCardFromUri(currentUser.id, uri)
                if (saveRes.isFailure) {
                    errorMessage = saveRes.exceptionOrNull()?.message ?: "Could not read selected image."
                    isSaving = false
                    return@launch
                }
                val fileRef = saveRes.getOrThrow()
                val now = System.currentTimeMillis()
                val metaRes = userRepository.updateIdCardMetadata(
                    status = IdCardStatus.UPLOADED,
                    uploadedAt = now,
                    storageType = "LOCAL_DEVICE",
                    imageReference = fileRef
                )
                if (metaRes.isFailure) {
                    errorMessage = metaRes.exceptionOrNull()?.message ?: "Could not update ID card metadata."
                } else {
                    statusMessage = "ID Card saved on this device for demonstration."
                    reload()
                }
                isSaving = false
            }
        }
    }

    Scaffold(
        containerColor = Surface,
        topBar = { StudentHeader(title = "University ID Card", onBack = onBack) },
        modifier = modifier
    ) { paddingValues ->
        if (isLoading) {
            LoadingIndicator(modifier = Modifier.fillMaxSize().padding(paddingValues))
            return@Scaffold
        }

        val currentUser = user
        if (currentUser == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Please sign in to manage your University ID Card.", color = OnSurfaceVariant)
            }
            return@Scaffold
        }

        val hasLocal = idBitmap != null
        val effectiveStatus = if (hasLocal && currentUser.idCardStatus == IdCardStatus.NOT_UPLOADED) {
            IdCardStatus.UPLOADED
        } else {
            currentUser.idCardStatus
        }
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
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Verify Your University Identity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = OnSurfaceCard,
                            modifier = Modifier.weight(1f)
                        )
                        val pillColor = when {
                            hasLocal || effectiveStatus == IdCardStatus.UPLOADED || effectiveStatus == IdCardStatus.VERIFIED -> Primary
                            effectiveStatus == IdCardStatus.REJECTED -> SoftCoral
                            else -> SoftYellow
                        }
                        val pillText = when {
                            effectiveStatus == IdCardStatus.VERIFIED -> "VERIFIED"
                            hasLocal || effectiveStatus == IdCardStatus.UPLOADED -> "UPLOADED"
                            effectiveStatus == IdCardStatus.PENDING_VERIFICATION -> "PENDING"
                            effectiveStatus == IdCardStatus.REJECTED -> "REJECTED"
                            else -> "NOT UPLOADED"
                        }
                        StatusPill(
                            text = pillText,
                            backgroundColor = pillColor,
                            textColor = if (pillColor == Primary) OnPrimary else OnSurfaceCard
                        )
                    }

                    Text(
                        text = "Upload your university ID card to unlock event participation features. " +
                            if (BuildConfig.DEMO_MODE) {
                                "Presentation Demo Mode is active — uploading is optional and saved on this device for demonstration."
                            } else {
                                "Your ID card image is stored privately on this device and metadata is synced to your profile."
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnSurfaceVariant
                    )
                }
            }

            OffsetShadowCard(
                modifier = Modifier.fillMaxWidth().border(2.dp, Outline, shape),
                shape = shape,
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "ID Card Preview",
                        style = MaterialTheme.typography.labelLarge,
                        color = OnSurfaceCard
                    )

                    val bmp = idBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "University ID Card Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(2.dp, Outline, RoundedCornerShape(8.dp))
                                .background(Surface)
                        )
                        Text(
                            text = "Saved on this device for the demo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(2.dp, Outline, RoundedCornerShape(8.dp))
                                .background(Surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No University ID Card selected yet.\nTap below to choose an image from your gallery.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    GreenStageButton(
                        text = if (isSaving) "Saving..." else if (bmp != null) "Replace ID Card" else "Select University ID Card",
                        onClick = {
                            if (!isSaving) {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        enabled = !isSaving,
                        containerColor = Primary,
                        contentColor = OnPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (bmp != null || currentUser.idCardStatus != IdCardStatus.NOT_UPLOADED) {
                        GreenStageButton(
                            text = "Remove ID Card",
                            onClick = {
                                if (!isSaving) {
                                    scope.launch {
                                        isSaving = true
                                        errorMessage = null
                                        statusMessage = null
                                        idCardImageRepository.removeIdCard(currentUser.id, currentUser.idCardImageReference)
                                        val res = userRepository.updateIdCardMetadata(
                                            status = IdCardStatus.NOT_UPLOADED,
                                            uploadedAt = null,
                                            storageType = null,
                                            imageReference = null
                                        )
                                        if (res.isFailure) {
                                            errorMessage = res.exceptionOrNull()?.message ?: "Failed to remove ID card."
                                        } else {
                                            statusMessage = "ID Card removed from this device."
                                            reload()
                                        }
                                        isSaving = false
                                    }
                                }
                            },
                            enabled = !isSaving,
                            containerColor = SoftCoral,
                            contentColor = OnSoftCoral,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
