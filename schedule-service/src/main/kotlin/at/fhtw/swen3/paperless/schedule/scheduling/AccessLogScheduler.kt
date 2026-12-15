package at.fhtw.swen3.paperless.schedule.scheduling

import at.fhtw.swen3.paperless.schedule.service.AccessLogProcessingService
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(prefix = "paperless.schedule", name = ["enabled"], havingValue = "true", matchIfMissing = true)
class AccessLogScheduler(private val service: AccessLogProcessingService) {
    @Scheduled(cron = "\${paperless.schedule.cron:0 */5 * * * *}")
    fun processAccessLogs() {
        val summary = service.processPendingLogs()
        logger.info(
            "[SCHEDULE] - ACTION: processAccessLogs: filesProcessed: {}, entriesRecorded: {}",
            summary.filesProcessed,
            summary.entriesRecorded,
        )
    }

    private companion object {
        val logger = LoggerFactory.getLogger(AccessLogScheduler::class.java)
    }
}
