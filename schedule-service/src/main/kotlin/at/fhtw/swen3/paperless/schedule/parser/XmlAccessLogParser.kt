package at.fhtw.swen3.paperless.schedule.parser

import at.fhtw.swen3.paperless.schedule.exception.AccessLogParseException
import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import org.springframework.stereotype.Component
import org.w3c.dom.Element
import java.nio.file.Path
import java.time.Instant
import java.time.format.DateTimeParseException
import javax.xml.parsers.DocumentBuilderFactory

@Component
class XmlAccessLogParser {
    fun parse(file: Path): List<AccessLogEntry> {
        val document = try {
            newDocumentBuilder().parse(file.toFile())
        } catch (exception: Exception) {
            throw AccessLogParseException(exception)
        }
        val entries = document.getElementsByTagName("entry")
        return buildList(entries.length) {
            for (index in 0 until entries.length) {
                add(toEntry(entries.item(index) as Element, file.fileName.toString()))
            }
        }
    }

    private fun toEntry(element: Element, sourceFile: String): AccessLogEntry {
        val timestamp = optionalChild(element, "timestamp")
            ?: throw AccessLogParseException()
        return try {
            AccessLogEntry(
                sourceFile = sourceFile,
                loggedAt = Instant.parse(timestamp),
                username = requiredChild(element, "username"),
                action = requiredChild(element, "action"),
                resource = optionalChild(element, "resource"),
                ipAddress = optionalChild(element, "ip-address"),
            )
        } catch (exception: DateTimeParseException) {
            throw AccessLogParseException(exception)
        }
    }

    private fun requiredChild(element: Element, name: String): String =
        optionalChild(element, name) ?: throw AccessLogParseException()

    private fun optionalChild(element: Element, name: String): String? = element.getElementsByTagName(name)
        .item(0)
        ?.textContent
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    private fun newDocumentBuilder() = DocumentBuilderFactory.newInstance().apply {
        isXIncludeAware = false
        isExpandEntityReferences = false
        // XXE hardening: no DTDs and no external entities in access-log files.
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        setFeature("http://xml.org/sax/features/external-general-entities", false)
        setFeature("http://xml.org/sax/features/external-parameter-entities", false)
    }.newDocumentBuilder()
}
