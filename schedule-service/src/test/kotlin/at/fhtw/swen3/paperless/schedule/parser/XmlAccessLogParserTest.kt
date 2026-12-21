package at.fhtw.swen3.paperless.schedule.parser

import at.fhtw.swen3.paperless.schedule.exception.AccessLogParseException
import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

class XmlAccessLogParserTest {
    @TempDir lateinit var dir: Path

    private val parser = XmlAccessLogParser()

    @Test
    fun entries_with_optional_fields_are_parsed_ok() {
        // given
        val file = writeLog(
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
                    <resource>documents/xyz</resource>
                    <ip-address>10.0.0.6</ip-address>
                </entry>
            </access-log>
            """.trimIndent(),
        )
        // when
        val entries = parser.parse(file)
        // then
        assertThat(entries).containsExactly(
            entry(
                sourceFile = "access-20261211.xml",
                loggedAt = "2026-12-11T10:15:30Z",
                username = "alice",
                action = "DOCUMENT_VIEWED",
                resource = "documents/abc",
                ipAddress = "10.0.0.5",
            ),
            entry(
                sourceFile = "access-20261211.xml",
                loggedAt = "2026-12-11T10:16:00Z",
                username = "bob",
                action = "DOCUMENT_DOWNLOADED",
                resource = "documents/xyz",
                ipAddress = "10.0.0.6",
            ),
        )
    }

    @Test
    fun missing_optional_fields_are_parsed_as_null_ok() {
        // given
        val file = writeLog(
            "access-minimal.xml",
            """
            <access-log>
                <entry>
                    <timestamp>2026-12-11T10:15:30Z</timestamp>
                    <username>carol</username>
                    <action>DOCUMENT_VIEWED</action>
                </entry>
            </access-log>
            """.trimIndent(),
        )
        // when
        val entries = parser.parse(file)
        // then
        assertThat(entries).containsExactly(
            entry(
                sourceFile = "access-minimal.xml",
                loggedAt = "2026-12-11T10:15:30Z",
                username = "carol",
                action = "DOCUMENT_VIEWED",
                resource = null,
                ipAddress = null,
            ),
        )
    }

    @Test
    fun missing_username_is_rejected_ko() {
        // given
        val file = writeLog(
            "access-no-user.xml",
            """
            <access-log>
                <entry>
                    <timestamp>2026-12-11T10:15:30Z</timestamp>
                    <action>DOCUMENT_VIEWED</action>
                </entry>
            </access-log>
            """.trimIndent(),
        )
        // then
        assertThatThrownBy { parser.parse(file) }.isInstanceOf(AccessLogParseException::class.java)
    }

    @Test
    fun missing_timestamp_is_rejected_ko() {
        // given
        val file = writeLog(
            "access-no-timestamp.xml",
            """
            <access-log>
                <entry>
                    <username>alice</username>
                    <action>DOCUMENT_VIEWED</action>
                </entry>
            </access-log>
            """.trimIndent(),
        )
        // then
        assertThatThrownBy { parser.parse(file) }.isInstanceOf(AccessLogParseException::class.java)
    }

    @Test
    fun invalid_timestamp_is_rejected_ko() {
        // given
        val file = writeLog(
            "access-bad-timestamp.xml",
            """
            <access-log>
                <entry>
                    <timestamp>yesterday</timestamp>
                    <username>alice</username>
                    <action>DOCUMENT_VIEWED</action>
                </entry>
            </access-log>
            """.trimIndent(),
        )
        // then
        assertThatThrownBy { parser.parse(file) }.isInstanceOf(AccessLogParseException::class.java)
    }

    @Test
    fun malformed_xml_is_rejected_ko() {
        // given
        val file = writeLog("access-broken.xml", "<access-log><entry>broken")
        // then
        assertThatThrownBy { parser.parse(file) }.isInstanceOf(AccessLogParseException::class.java)
    }

    @Test
    fun doctype_declaration_is_rejected_ko() {
        // given
        val doctype = "<!DOCTYPE access-log [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><access-log/>"
        val file = writeLog("access-doctype.xml", doctype)
        // then
        assertThatThrownBy { parser.parse(file) }.isInstanceOf(AccessLogParseException::class.java)
    }

    @Test
    fun file_without_entries_parses_empty_ok() {
        // given
        val file = writeLog("access-empty.xml", "<access-log></access-log>")
        // when
        val entries = parser.parse(file)
        // then
        assertThat(entries).isEmpty()
    }

    private fun writeLog(name: String, content: String): Path {
        val file = dir.resolve(name)
        Files.writeString(file, content)
        return file
    }

    private fun entry(
        sourceFile: String,
        loggedAt: String,
        username: String,
        action: String,
        resource: String?,
        ipAddress: String?,
    ) = AccessLogEntry(
        sourceFile = sourceFile,
        loggedAt = Instant.parse(loggedAt),
        username = username,
        action = action,
        resource = resource,
        ipAddress = ipAddress,
    )
}
