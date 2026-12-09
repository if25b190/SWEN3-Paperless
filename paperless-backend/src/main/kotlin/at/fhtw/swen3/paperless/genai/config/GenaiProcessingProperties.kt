package at.fhtw.swen3.paperless.genai.config

import jakarta.validation.constraints.Positive
import org.hibernate.validator.constraints.time.DurationMin
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

@Validated
@ConfigurationProperties("paperless.genai")
data class GenaiProcessingProperties(
    @field:DurationMin(nanos = 1)
    val leaseDuration: Duration = Duration.ofMinutes(5),
    @field:DurationMin(nanos = 1)
    val retryDelay: Duration = Duration.ofSeconds(5),
    @field:Positive
    val maxAttempts: Int = 4,
)
