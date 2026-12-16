package at.fhtw.swen3.paperless.schedule.batch

import at.fhtw.swen3.paperless.schedule.exception.AccessLogParseException
import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import at.fhtw.swen3.paperless.schedule.parser.XmlAccessLogParser
import at.fhtw.swen3.paperless.testsupport.any
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

@ExtendWith(MockitoExtension::class)
class AccessLogFileItemProcessorTest {
    @Mock lateinit var parser: XmlAccessLogParser

    private lateinit var processor: AccessLogFileItemProcessor

    @TempDir lateinit var logDir: Path

    @BeforeEach
    fun setUp() {
        processor = AccessLogFileItemProcessor(parser)
    }

    @Test
    fun parsed_file_becomes_item_with_entries_ok() {
        // given
        val file = writeFile("access-1.xml")
        val entries = listOf(entry())
        `when`(parser.parse(file)).thenReturn(entries)
        // when
        val item = processor.process(file)
        // then
        assertThat(item).isEqualTo(AccessLogFile(file, entries))
    }

    @Test
    fun unparsable_file_is_filtered_out_ok() {
        // given
        val file = writeFile("access-broken.xml")
        `when`(parser.parse(any())).thenThrow(AccessLogParseException())
        // when
        val item = processor.process(file)
        // then
        assertThat(item).isNull()
    }

    private fun writeFile(name: String): Path {
        val file = logDir.resolve(name)
        Files.writeString(file, "<access-log/>")
        return file
    }

    private fun entry(): AccessLogEntry = AccessLogEntry(
        sourceFile = "access-1.xml",
        loggedAt = Instant.parse("2026-12-11T10:15:30Z"),
        username = "alice",
        action = "DOCUMENT_VIEWED",
        resource = null,
        ipAddress = null,
    )
}
