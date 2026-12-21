package at.fhtw.swen3.paperless.schedule.persistence

import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import java.time.Instant

interface AccessLogHistoryPersistence {
    fun recordAll(entries: List<AccessLogEntry>, processedAt: Instant)
}
