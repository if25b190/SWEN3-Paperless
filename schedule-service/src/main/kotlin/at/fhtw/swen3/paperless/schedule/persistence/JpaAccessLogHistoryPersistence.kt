package at.fhtw.swen3.paperless.schedule.persistence

import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import at.fhtw.swen3.paperless.schedule.persistence.mapper.AccessLogHistoryEntityMapper
import at.fhtw.swen3.paperless.schedule.persistence.repository.AccessLogHistoryRepository
import org.springframework.stereotype.Repository
import java.time.Instant

@Repository
class JpaAccessLogHistoryPersistence(
    private val repository: AccessLogHistoryRepository,
    private val mapper: AccessLogHistoryEntityMapper,
) : AccessLogHistoryPersistence {
    override fun recordAll(entries: List<AccessLogEntry>, processedAt: Instant) {
        repository.saveAll(entries.map { mapper.toEntity(it, processedAt) })
    }
}
