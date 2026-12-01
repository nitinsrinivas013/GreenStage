package com.greenstage.ui.admin.createevent

import com.greenstage.ai.AiEventAnalysis

data class CreateEventUiState(
    val isLoading: Boolean = false,
    val isSuccess: Boolean = false,
    val errorMessage: String? = null,
    val isAnalyzingAi: Boolean = false,
    val aiAnalysis: AiEventAnalysis? = null,
    val moderationWarnings: List<String> = emptyList(),
    val requiresIdCardUpload: Boolean = false
)
