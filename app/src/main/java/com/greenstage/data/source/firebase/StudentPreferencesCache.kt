package com.greenstage.data.source.firebase

import android.content.Context
import com.greenstage.data.model.User

class StudentPreferencesCache(context: Context) {

    private val prefs = context.getSharedPreferences("greenstage_student_prefs", Context.MODE_PRIVATE)

    fun savePreferences(
        uid: String,
        department: String,
        academicYear: String,
        onboardingCompleted: Boolean,
        personalisedRecommendationsEnabled: Boolean,
        recommendationNotificationsEnabled: Boolean,
        eventRemindersEnabled: Boolean
    ) {
        prefs.edit()
            .putString("${uid}_dept", department)
            .putString("${uid}_year", academicYear)
            .putBoolean("${uid}_onboarded", onboardingCompleted)
            .putBoolean("${uid}_rec_enabled", personalisedRecommendationsEnabled)
            .putBoolean("${uid}_rec_notif", recommendationNotificationsEnabled)
            .putBoolean("${uid}_reminders", eventRemindersEnabled)
            .apply()
    }

    fun recordSignal(uid: String, eventId: String, isInterested: Boolean) {
        val interested = prefs.getStringSet("${uid}_interested", emptySet())?.toMutableSet() ?: mutableSetOf()
        val dismissed = prefs.getStringSet("${uid}_dismissed", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (isInterested) {
            interested.add(eventId)
            dismissed.remove(eventId)
        } else {
            dismissed.add(eventId)
            interested.remove(eventId)
        }
        prefs.edit()
            .putStringSet("${uid}_interested", interested)
            .putStringSet("${uid}_dismissed", dismissed)
            .apply()
    }

    fun mergeInto(user: User): User {
        val uid = user.id
        val cachedOnboarded = prefs.getBoolean("${uid}_onboarded", false)
        val cachedDept = prefs.getString("${uid}_dept", "") ?: ""
        val cachedYear = prefs.getString("${uid}_year", "") ?: ""
        val cachedRecEnabled = if (prefs.contains("${uid}_rec_enabled")) prefs.getBoolean("${uid}_rec_enabled", true) else user.personalisedRecommendationsEnabled
        val cachedRecNotif = if (prefs.contains("${uid}_rec_notif")) prefs.getBoolean("${uid}_rec_notif", true) else user.recommendationNotificationsEnabled
        val cachedReminders = if (prefs.contains("${uid}_reminders")) prefs.getBoolean("${uid}_reminders", true) else user.eventRemindersEnabled
        val cachedInterested = prefs.getStringSet("${uid}_interested", emptySet())?.toList() ?: emptyList()
        val cachedDismissed = prefs.getStringSet("${uid}_dismissed", emptySet())?.toList() ?: emptyList()

        return user.copy(
            department = user.department.ifBlank { cachedDept },
            academicYear = user.academicYear.ifBlank { cachedYear },
            onboardingCompleted = user.onboardingCompleted || cachedOnboarded,
            personalisedRecommendationsEnabled = cachedRecEnabled,
            recommendationNotificationsEnabled = cachedRecNotif,
            eventRemindersEnabled = cachedReminders,
            interestedEventIds = (user.interestedEventIds + cachedInterested).distinct(),
            dismissedEventIds = (user.dismissedEventIds + cachedDismissed).distinct()
        )
    }
}
