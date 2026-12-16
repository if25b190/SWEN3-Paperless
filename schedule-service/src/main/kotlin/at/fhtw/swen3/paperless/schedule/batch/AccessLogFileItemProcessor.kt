package at.fhtw.swen3.paperless.schedule.batch

import at.fhtw.swen3.paperless.schedule.exception.AccessLogParseException
import at.fhtw.swen3.paperless.schedule.parser.XmlAccessLogParser
import org.slf4j.LoggerFactory
import org.springframework.batch.infrastructure.item.ItemProcessor
import java.nio.file.Path

/**
 * Parses one access-log file into its entries. Returning `null` filters the item: an
 * unparsable file is skipped and stays in the drop folder, matching the pre-batch
 * behaviour.
 */
class AccessLogFileItemProcessor(private val parser: XmlAccessLogParser) : ItemProcessor<Path, AccessLogFile> {
    override fun process(file: Path): AccessLogFile? = try {
        AccessLogFile(file, parser.parse(file))
    } catch (exception: AccessLogParseException) {
        logger.warn(
            "[SCHEDULE] - ACTION: processPendingLogs: parseFailed: file: {}, exceptionType: {}",
            file.fileName,
            exception.javaClass.name,
        )
        null
    }

    private companion object {
        val logger = LoggerFactory.getLogger(AccessLogFileItemProcessor::class.java)
    }
}
