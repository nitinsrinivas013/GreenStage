package com.greenstage.data.repository

import com.greenstage.data.model.Event
import com.greenstage.data.model.EventApprovalStatus

interface EventRepository {

    suspend fun createEvent(
        event: Event
    ): Result<String>

    suspend fun getPublishedEvents(): Result<List<Event>>

    suspend fun getEvent(
        eventId: String
    ): Result<Event>

    suspend fun getOwnedCommunityEvents(): Result<List<Event>>

    suspend fun updateEvent(
        event: Event
    ): Result<Unit>

    suspend fun deleteEvent(
        eventId: String
    ): Result<Unit>

    suspend fun setPublished(
        eventId: String,
        isPublished: Boolean
    ): Result<Unit>

    suspend fun submitForApproval(eventId: String): Result<Unit>

    suspend fun getPendingReviewEvents(): Result<List<Event>>

    suspend fun getAllEventsForAdmin(): Result<List<Event>>

    suspend fun updateApprovalStatus(
        eventId: String,
        status: EventApprovalStatus,
        notes: String? = null,
        publishImmediately: Boolean = false
    ): Result<Unit>

    suspend fun cancelEvent(
        eventId: String,
        reason: String? = null
    ): Result<Unit>

    suspend fun incrementEventView(eventId: String): Result<Unit>

    suspend fun getEventsByCommunity(communityId: String): Result<List<Event>>
}
