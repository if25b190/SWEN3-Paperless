package at.fhtw.swen3.paperless.genai.config

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import org.hibernate.validator.constraints.time.DurationMin
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated
import java.time.Duration

@Validated
@ConfigurationProperties("paperless.genai")
data class GenaiMessagingProperties(
    @field:NotBlank
    val exchange: String = "paperless.genai",
    @field:NotBlank
    val queue: String = "paperless.genai.requests",
    @field:NotBlank
    val routingKey: String = "document.ocr.completed",
    @field:NotBlank
    val resultQueue: String = "paperless.genai.results",
    @field:NotBlank
    val resultRoutingKey: String = "document.genai.result",
    @field:NotBlank
    val deadLetterExchange: String = "paperless.genai.dead-letter",
    @field:NotBlank
    val deadLetterQueue: String = "paperless.genai.failed",
    @field:NotNull
    @field:DurationMin(nanos = 1, message = "must be a positive duration")
    val confirmTimeout: Duration = Duration.ofSeconds(5),
)
