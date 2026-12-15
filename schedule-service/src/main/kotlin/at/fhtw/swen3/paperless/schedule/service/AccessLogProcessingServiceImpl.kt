package at.fhtw.swen3.paperless.schedule.service

import at.fhtw.swen3.paperless.schedule.config.ScheduleServiceProperties
import at.fhtw.swen3.paperless.schedule.exception.AccessLogParseException
import at.fhtw.swen3.paperless.schedule.model.AccessLogRunSummary
import at.fhtw.swen3.paperless.schedule.parser.XmlAccessLogParser
import at.fhtw.swen3.paperless.schedule.persistence.AccessLogHistoryPersistence
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.PathMatcher
import java.time.Instant

@Service
@Transactional
class AccessLogProcessingServiceImpl(
    private val parser: XmlAccessLogParser,
    private val history: AccessLogHistoryPersistence,
    private val properties: ScheduleServiceProperties,
) : AccessLogProcessingService {
    private val matchers: List<PathMatcher> =
        properties.filenamePatterns.map { FileSystems.getDefault().getPathMatcher("glob:$it") }

    override fun processPendingLogs(): AccessLogRunSummary {
        val logDir = properties.accessLogDir
        Files.createDirectories(logDir)
        var filesProcessed = 0
        var entriesRecorded = 0

        for (file in pendingFiles(logDir)) {
            val entries = try {
                parser.parse(file)
            } catch (exception: AccessLogParseException) {
                logger.warn(
                    "[SCHEDULE] - ACTION: processPendingLogs: parseFailed: file: {}, exceptionType: {}",
                    file.fileName,
                    exception.javaClass.name,
                )

                continue
            }

            history.recordAll(entries, Instant.now())
            Files.delete(file)
            filesProcessed++
            entriesRecorded += entries.size
            logger.info(
                "[SCHEDULE] - ACTION: processPendingLogs: fileProcessed: file: {}, entries: {}",
                file.fileName,
                entries.size,
            )
        }

        return AccessLogRunSummary(filesProcessed, entriesRecorded)
    }

    private fun pendingFiles(logDir: Path): List<Path> = Files.list(logDir).use { stream ->
        stream
            .filter { Files.isRegularFile(it) }
            .filter { file -> matchers.any { it.matches(file.fileName) } }
            .sorted()
            .toList()
    }

    private companion object {
        val logger = LoggerFactory.getLogger(AccessLogProcessingServiceImpl::class.java)
    }
}
