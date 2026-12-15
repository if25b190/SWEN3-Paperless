package at.fhtw.swen3.paperless.schedule.persistence.mapper

import at.fhtw.swen3.paperless.schedule.entity.AccessLogHistoryEntity
import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import org.springframework.stereotype.Component
import java.time.Instant

@Component
class AccessLogHistoryEntityMapper {
    fun toEntity(entry: AccessLogEntry, processedAt: Instant): AccessLogHistoryEntity = AccessLogHistoryEntity(
        sourceFile = entry.sourceFile,
        username = entry.username,
        action = entry.action,
        resource = entry.resource,
        ipAddress = entry.ipAddress,
        loggedAt = entry.loggedAt,
        processedAt = processedAt,
    )
}
