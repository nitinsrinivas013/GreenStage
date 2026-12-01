package com.greenstage.data.model

data class EventCertificate(
    val id: String,
    val eventId: String,
    val eventTitle: String,
    val organisationName: String,
    val studentId: String,
    val studentName: String,
    val certificateCode: String,
    val issuedAt: Long,
    val issuedBy: String,
    val eventDate: Long
)
