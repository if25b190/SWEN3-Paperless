package at.fhtw.swen3.paperless.schedule.batch

import at.fhtw.swen3.paperless.schedule.config.ScheduleServiceProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.batch.infrastructure.item.ExecutionContext
import java.nio.file.Files
import java.nio.file.Path

class AccessLogFileItemReaderTest {
    @TempDir lateinit var logDir: Path

    private lateinit var reader: AccessLogFileItemReader

    @BeforeEach
    fun setUp() {
        reader = AccessLogFileItemReader(ScheduleServiceProperties(accessLogDir = logDir))
    }

    @Test
    fun matching_files_are_read_sorted_ok() {
        // given
        Files.writeString(logDir.resolve("access-2.xml"), "<access-log/>")
        Files.writeString(logDir.resolve("access-1.xml"), "<access-log/>")
        reader.open(ExecutionContext())
        // when / then
        assertThat(reader.read()).isEqualTo(logDir.resolve("access-1.xml"))
        assertThat(reader.read()).isEqualTo(logDir.resolve("access-2.xml"))
        assertThat(reader.read()).isNull()
    }

    @Test
    fun non_matching_file_is_ignored_ok() {
        // given
        Files.writeString(logDir.resolve("notes.txt"), "not a log")
        Files.writeString(logDir.resolve("access-1.xml"), "<access-log/>")
        reader.open(ExecutionContext())
        // when / then
        assertThat(reader.read()).isEqualTo(logDir.resolve("access-1.xml"))
        assertThat(reader.read()).isNull()
    }

    @Test
    fun missing_directory_is_created_ok() {
        // given
        val reader = AccessLogFileItemReader(ScheduleServiceProperties(accessLogDir = logDir.resolve("nested")))
        // when / then
        reader.open(ExecutionContext())
        assertThat(reader.read()).isNull()
        assertThat(logDir.resolve("nested")).exists()
    }

    @Test
    fun directory_listing_is_refreshed_per_execution_ok() {
        // given
        val file = logDir.resolve("access-1.xml")
        Files.writeString(file, "<access-log/>")
        reader.open(ExecutionContext())
        assertThat(reader.read()).isEqualTo(logDir.resolve("access-1.xml"))
        reader.close()
        // when: the processed file is removed and a new log arrives between runs
        Files.delete(logDir.resolve("access-1.xml"))
        Files.writeString(logDir.resolve("access-2.xml"), "<access-log/>")
        reader.open(ExecutionContext())
        // then
        assertThat(reader.read()).isEqualTo(logDir.resolve("access-2.xml"))
        assertThat(reader.read()).isNull()
    }
}
