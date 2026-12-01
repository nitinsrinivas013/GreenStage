package com.greenstage.data.repository

import com.greenstage.data.model.EventCertificate

interface CertificateRepository {
    suspend fun issueCertificate(eventId: String, studentId: String): Result<EventCertificate>

    suspend fun issueCertificatesToAllAttendees(eventId: String): Result<Int>

    suspend fun getCertificatesForCurrentStudent(): Result<List<EventCertificate>>

    suspend fun getCertificatesForEvent(eventId: String): Result<List<EventCertificate>>

    suspend fun getStudentCertificateForEvent(eventId: String): Result<EventCertificate?>
}
