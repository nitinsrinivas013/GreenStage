package com.greenstage.data.source.mock

import com.greenstage.data.model.AccountType
import com.greenstage.data.model.EventCertificate
import com.greenstage.data.repository.CertificateRepository
import java.util.UUID

internal class MockCertificateRepository(
    private val dataSource: MockDataSource
) : CertificateRepository {

    override suspend fun issueCertificate(eventId: String, studentId: String): Result<EventCertificate> = runCatching {
        synchronized(dataSource.lock) {
            val adminId = dataSource.currentUserId ?: error("No authenticated user.")
            val admin = dataSource.users[adminId] ?: error("User profile not found.")
            val event = dataSource.events[eventId] ?: error("Event not found.")

            check(admin.accountType == AccountType.ADMIN && event.createdBy == adminId) {
                "Only the authorised event organiser can issue certificates."
            }
            check(event.certificatesEnabled) {
                "Certificates are not enabled for this event."
            }

            val reg = dataSource.registrations[studentId]?.get(eventId)
            check(reg != null && reg.attended) {
                "Cannot issue a certificate to a student who did not attend."
            }

            val certId = "${eventId}_$studentId"
            dataSource.certificates[certId]?.let { return@runCatching it }

            val studentName = dataSource.users[studentId]?.name ?: "Student"
            val orgName = dataSource.communities[event.communityId]?.name ?: "Campus Organisation"
            val cert = EventCertificate(
                id = certId,
                eventId = eventId,
                eventTitle = event.title,
                organisationName = orgName,
                studentId = studentId,
                studentName = studentName,
                certificateCode = "GS-${UUID.randomUUID().toString().take(8).uppercase()}",
                issuedAt = System.currentTimeMillis(),
                issuedBy = adminId,
                eventDate = event.startAt
            )
            dataSource.certificates[certId] = cert
            cert
        }
    }

    override suspend fun issueCertificatesToAllAttendees(eventId: String): Result<Int> = runCatching {
        val attendeeIds = synchronized(dataSource.lock) {
            val adminId = dataSource.currentUserId ?: error("No authenticated user.")
            val event = dataSource.events[eventId] ?: error("Event not found.")
            check(event.createdBy == adminId) { "Only the event organiser can issue certificates." }
            check(event.certificatesEnabled) { "Certificates are not enabled for this event." }
            dataSource.registrations.entries
                .filter { (_, map) -> map[eventId]?.attended == true }
                .map { it.key }
        }
        var count = 0
        attendeeIds.forEach { studentId ->
            if (issueCertificate(eventId, studentId).isSuccess) count++
        }
        count
    }

    override suspend fun getCertificatesForCurrentStudent(): Result<List<EventCertificate>> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.certificates.values.filter { it.studentId == uid }.sortedByDescending { it.issuedAt }
        }
    }

    override suspend fun getCertificatesForEvent(eventId: String): Result<List<EventCertificate>> = runCatching {
        synchronized(dataSource.lock) {
            dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.certificates.values.filter { it.eventId == eventId }
        }
    }

    override suspend fun getStudentCertificateForEvent(eventId: String): Result<EventCertificate?> = runCatching {
        synchronized(dataSource.lock) {
            val uid = dataSource.currentUserId ?: error("No authenticated user.")
            dataSource.certificates["${eventId}_$uid"]
        }
    }
}
