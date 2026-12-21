package at.fhtw.swen3.paperless.schedule.batch

import at.fhtw.swen3.paperless.schedule.config.ScheduleServiceProperties
import org.springframework.batch.infrastructure.item.ExecutionContext
import org.springframework.batch.infrastructure.item.ItemReader
import org.springframework.batch.infrastructure.item.ItemStream
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.PathMatcher

/**
 * Reads the pending access-log files, oldest first. The directory listing is refreshed
 * per step execution via [ItemStream.open]; files dropped during a run are picked up by
 * the next run.
 */
class AccessLogFileItemReader(private val properties: ScheduleServiceProperties) :
    ItemReader<Path>,
    ItemStream {
    private val matchers: List<PathMatcher> =
        properties.filenamePatterns.map { FileSystems.getDefault().getPathMatcher("glob:$it") }

    private var files: Iterator<Path> = emptyList<Path>().iterator()

    override fun read(): Path? = if (files.hasNext()) files.next() else null

    override fun open(executionContext: ExecutionContext) {
        Files.createDirectories(properties.accessLogDir)
        files = pendingFiles().iterator()
    }

    override fun update(executionContext: ExecutionContext) = Unit

    override fun close() {
        files = emptyList<Path>().iterator()
    }

    private fun pendingFiles(): List<Path> = Files.list(properties.accessLogDir).use { stream ->
        stream
            .filter { Files.isRegularFile(it) }
            .filter { file -> matchers.any { it.matches(file.fileName) } }
            .sorted()
            .toList()
    }
}
