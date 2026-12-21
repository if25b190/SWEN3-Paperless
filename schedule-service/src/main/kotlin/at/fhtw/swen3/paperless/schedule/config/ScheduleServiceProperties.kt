package at.fhtw.swen3.paperless.schedule.config

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.nio.file.Path
import java.nio.file.Paths

@Validated
@ConfigurationProperties("paperless.schedule")
data class ScheduleServiceProperties(
    val enabled: Boolean = true,
    // Spring cron expression (second minute hour day-of-month month day-of-week).
    val cron: String = "0 */5 * * * *",
    @field:NotNull
    val accessLogDir: Path = Paths.get("/tmp/paperless-access-logs"),
    // Glob patterns matched against file names, e.g. "access-*.xml".
    @field:NotEmpty
    val filenamePatterns: List<String> = listOf("access-*.xml"),
    // Number of access-log files processed per batch chunk (one transaction each).
    @field:Min(1)
    val chunkSize: Int = 10,
)
