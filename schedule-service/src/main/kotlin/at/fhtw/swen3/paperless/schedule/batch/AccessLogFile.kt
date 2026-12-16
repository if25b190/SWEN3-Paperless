package at.fhtw.swen3.paperless.schedule.batch

import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import java.nio.file.Path

/** One parsed access-log file and its entries — the item flowing through the batch step. */
data class AccessLogFile(val file: Path, val entries: List<AccessLogEntry>)
