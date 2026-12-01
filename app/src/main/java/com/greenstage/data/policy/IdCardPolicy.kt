package com.greenstage.data.policy

import com.greenstage.app.BuildConfig
import com.greenstage.data.model.IdCardStatus
import com.greenstage.data.model.User

sealed interface IdCardGateResult {
    object Allowed : IdCardGateResult
    data class Blocked(val message: String) : IdCardGateResult
}

/**
 * Evaluates University ID Card eligibility for participation & event creation.
 * When BuildConfig.DEMO_MODE is true (presentation mode), ID card upload remains optional
 * and never blocks registration or event creation/publishing.
 * When DEMO_MODE is false (strict verification mode), a valid locally stored ID card is required.
 */
object IdCardPolicy {

    fun isDemoMode(): Boolean = BuildConfig.DEMO_MODE

    fun hasValidIdCard(user: User?, hasReadableLocalImage: Boolean): Boolean {
        if (user == null) return false
        val statusValid = user.idCardStatus == IdCardStatus.UPLOADED ||
            user.idCardStatus == IdCardStatus.VERIFIED
        return statusValid && hasReadableLocalImage
    }

    fun checkStudentRegistration(
        user: User?,
        hasReadableLocalImage: Boolean,
        demoMode: Boolean = isDemoMode()
    ): IdCardGateResult {
        if (demoMode) return IdCardGateResult.Allowed
        return if (hasValidIdCard(user, hasReadableLocalImage)) {
            IdCardGateResult.Allowed
        } else {
            IdCardGateResult.Blocked(
                "Upload your University ID card on your profile before registering for events."
            )
        }
    }

    fun checkOrganiserEventAction(
        user: User?,
        hasReadableLocalImage: Boolean,
        demoMode: Boolean = isDemoMode()
    ): IdCardGateResult {
        if (demoMode) return IdCardGateResult.Allowed
        return if (hasValidIdCard(user, hasReadableLocalImage)) {
            IdCardGateResult.Allowed
        } else {
            IdCardGateResult.Blocked(
                "Upload your University ID card before creating or publishing campus events."
            )
        }
    }
}
