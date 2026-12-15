package at.fhtw.swen3.paperless.schedule.service

import at.fhtw.swen3.paperless.schedule.config.ScheduleServiceProperties
import at.fhtw.swen3.paperless.schedule.exception.AccessLogParseException
import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import at.fhtw.swen3.paperless.schedule.model.AccessLogRunSummary
import at.fhtw.swen3.paperless.schedule.parser.XmlAccessLogParser
import at.fhtw.swen3.paperless.schedule.persistence.AccessLogHistoryPersistence
import at.fhtw.swen3.paperless.testsupport.any
import at.fhtw.swen3.paperless.testsupport.eq
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.ArgumentCaptor
import org.mockito.Mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.temporal.ChronoUnit

@ExtendWith(MockitoExtension::class)
class AccessLogProcessingServiceImplTest {
    @Mock lateinit var parser: XmlAccessLogParser

    @Mock lateinit var history: AccessLogHistoryPersistence

    private lateinit var service: AccessLogProcessingServiceImpl

    @TempDir lateinit var logDir: Path

    private lateinit var properties: ScheduleServiceProperties

    @BeforeEach
    fun setUp() {
        properties = ScheduleServiceProperties(accessLogDir = logDir)
        service = AccessLogProcessingServiceImpl(parser, history, properties)
    }

    @Test
    fun matching_file_is_recorded_and_removed_ok() {
        // given
        val file = writeFile("access-20261211.xml")
        val entries = listOf(entry("alice"))
        `when`(parser.parse(file)).thenReturn(entries)
        val before = Instant.now()
        // when
        val summary = service.processPendingLogs()
        // then
        assertThat(summary).isEqualTo(AccessLogRunSummary(filesProcessed = 1, entriesRecorded = 1))
        assertThat(file).doesNotExist()
        val processedAt = ArgumentCaptor.forClass(Instant::class.java)
        verify(history).recordAll(eq(entries), processedAt.capture() ?: Instant.EPOCH)
        assertThat(processedAt.value).isAfter(before.minus(1, ChronoUnit.SECONDS))
    }

    @Test
    fun non_matching_file_is_ignored_ok() {
        // given
        writeFile("notes.txt")
        // when
        val summary = service.processPendingLogs()
        // then
        assertThat(summary).isEqualTo(AccessLogRunSummary(filesProcessed = 0, entriesRecorded = 0))
        verify(parser, never()).parse(any(Path::class.java))
        verify(history, never()).recordAll(any(), any())
        assertThat(logDir.resolve("notes.txt")).exists()
    }

    @Test
    fun unparsable_file_is_kept_and_next_file_is_processed_ok() {
        // given
        val broken = writeFile("access-broken.xml")
        val valid = writeFile("access-valid.xml")
        val entries = listOf(entry("bob"))
        `when`(parser.parse(broken)).thenThrow(AccessLogParseException())
        `when`(parser.parse(valid)).thenReturn(entries)
        // when
        val summary = service.processPendingLogs()
        // then
        assertThat(summary).isEqualTo(AccessLogRunSummary(filesProcessed = 1, entriesRecorded = 1))
        assertThat(broken).exists()
        assertThat(valid).doesNotExist()
        verify(history).recordAll(any(), any())
    }

    @Test
    fun custom_filename_pattern_selects_files_ok() {
        // given
        properties = ScheduleServiceProperties(accessLogDir = logDir, filenamePatterns = listOf("audit-*.xml"))
        service = AccessLogProcessingServiceImpl(parser, history, properties)
        val file = writeFile("audit-20261211.xml")
        writeFile("access-20261211.xml")
        val entries = listOf(entry("carol"))
        `when`(parser.parse(file)).thenReturn(entries)
        // when
        val summary = service.processPendingLogs()
        // then
        assertThat(summary).isEqualTo(AccessLogRunSummary(filesProcessed = 1, entriesRecorded = 1))
        assertThat(file).doesNotExist()
        assertThat(logDir.resolve("access-20261211.xml")).exists()
    }

    @Test
    fun missing_directory_is_created_ok() {
        // given
        properties = ScheduleServiceProperties(accessLogDir = logDir.resolve("nested/logs"))
        service = AccessLogProcessingServiceImpl(parser, history, properties)
        // when
        val summary = service.processPendingLogs()
        // then
        assertThat(summary).isEqualTo(AccessLogRunSummary(filesProcessed = 0, entriesRecorded = 0))
        assertThat(logDir.resolve("nested/logs")).exists()
    }

    private fun writeFile(name: String): Path {
        val file = logDir.resolve(name)
        Files.writeString(file, "<access-log/>")
        return file
    }

    private fun entry(username: String): AccessLogEntry = AccessLogEntry(
        sourceFile = "access-20261211.xml",
        loggedAt = Instant.parse("2026-12-11T10:15:30Z"),
        username = username,
        action = "DOCUMENT_VIEWED",
        resource = "documents/abc",
        ipAddress = "10.0.0.5",
    )
}
