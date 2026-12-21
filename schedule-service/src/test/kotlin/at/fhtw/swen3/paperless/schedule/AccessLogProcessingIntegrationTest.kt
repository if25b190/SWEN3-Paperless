package at.fhtw.swen3.paperless.schedule

import at.fhtw.swen3.paperless.schedule.persistence.repository.AccessLogHistoryRepository
import at.fhtw.swen3.paperless.schedule.service.AccessLogProcessingService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.nio.file.Files
import java.nio.file.Path

@SpringBootTest
class AccessLogProcessingIntegrationTest {
    @Autowired lateinit var service: AccessLogProcessingService

    @Autowired lateinit var repository: AccessLogHistoryRepository

    companion object {
        @TempDir lateinit var accessLogDir: Path

        @JvmStatic
        @DynamicPropertySource
        fun accessLogProperties(registry: DynamicPropertyRegistry) {
            registry.add("paperless.schedule.access-log-dir") { accessLogDir.toAbsolutePath().toString() }
        }
    }

    @Test
    fun xml_log_is_persisted_as_history_and_removed_ok() {
        // given
        val accessLog = writeAccessLog(
            "access-20261211.xml",
            """
            <access-log>
                <entry>
                    <timestamp>2026-12-11T10:15:30Z</timestamp>
                    <username>alice</username>
                    <action>DOCUMENT_VIEWED</action>
                    <resource>documents/abc</resource>
                    <ip-address>10.0.0.5</ip-address>
                </entry>
                <entry>
                    <timestamp>2026-12-11T10:16:00Z</timestamp>
                    <username>bob</username>
                    <action>DOCUMENT_DOWNLOADED</action>
                </entry>
            </access-log>
            """.trimIndent(),
        )
        val before = repository.count()
        // when
        service.processPendingLogs()
        // then
        assertThat(accessLog).doesNotExist()
        val rows = repository.findAll()
        assertThat(rows).hasSize(before.toInt() + 2)
        val alice = rows.first { it.username == "alice" }
        val bob = rows.first { it.username == "bob" }
        assertThat(alice.sourceFile).isEqualTo("access-20261211.xml")
        assertThat(alice.action).isEqualTo("DOCUMENT_VIEWED")
        assertThat(alice.resource).isEqualTo("documents/abc")
        assertThat(alice.ipAddress).isEqualTo("10.0.0.5")
        assertThat(alice.loggedAt.toString()).isEqualTo("2026-12-11T10:15:30Z")
        assertThat(bob.sourceFile).isEqualTo("access-20261211.xml")
        assertThat(bob.resource).isNull()
        assertThat(bob.ipAddress).isNull()
    }

    @Test
    fun non_xml_file_stays_in_folder_ok() {
        // given
        val notes = writeAccessLog("readme.txt", "not a log")
        val before = repository.count()
        // when
        service.processPendingLogs()
        // then
        assertThat(notes).exists()
        assertThat(repository.count()).isEqualTo(before)
    }

    private fun writeAccessLog(name: String, content: String): Path {
        val file = accessLogDir.resolve(name)
        Files.writeString(file, content)
        return file
    }
}
