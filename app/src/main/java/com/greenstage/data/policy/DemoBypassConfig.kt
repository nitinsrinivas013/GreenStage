package com.greenstage.data.policy

import com.greenstage.app.BuildConfig

/**
 * TEMPORARY PRESENTATION DEMO BYPASS — REMOVE BEFORE RELEASE
 *
 * Centralised configuration for the temporary college-presentation organiser verification bypass.
 * Server-side enforcement lives in `firestore.rules` (`isDemoBypassOrganiser(uid)`).
 */
object DemoBypassConfig {

    // TEMPORARY PRESENTATION DEMO BYPASS — REMOVE BEFORE RELEASE
    // Add your live Chess Club organiser Firebase Auth UID here and in `firestore.rules`
    // (`isDemoBypassOrganiser`) before deploying rules to `green-stage-app`.
    val ALLOWLISTED_DEMO_ORGANISER_UIDS: Set<String> = setOf(
        "demo-admin",
        "kDFd0TSStKQ0EfocWA47WiRcESr2"
    )

    fun isDemoOrganiserAllowlisted(
        uid: String?,
        demoMode: Boolean = BuildConfig.DEMO_MODE
    ): Boolean {
        if (!demoMode || uid.isNullOrBlank()) return false
        return uid in ALLOWLISTED_DEMO_ORGANISER_UIDS
    }
}
