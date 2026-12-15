package at.fhtw.swen3.paperless.schedule.model

import java.time.Instant

data class AccessLogEntry(
    val sourceFile: String,
    val loggedAt: Instant,
    val username: String,
    val action: String,
    val resource: String?,
    val ipAddress: String?,
)
