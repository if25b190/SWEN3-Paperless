package at.fhtw.swen3.paperless.genai.config

import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

@Validated
@ConfigurationProperties("paperless.worker")
data class GenaiWorkerProperties(
    val enabled: Boolean = true,
    val apiKey: String = "",
    @field:NotBlank
    val baseUrl: String = "https://api.mistral.ai/v1",
    @field:NotBlank
    val model: String = "mistral-small-latest",
    @field:DecimalMin("0.0")
    @field:DecimalMax("2.0")
    val temperature: Double = 0.3,
    @field:Positive
    val maxInputCharacters: Int = 30000,
    @field:NotBlank
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
) {
    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "Summarize the following OCR-extracted document text concisely in 2 to 4 sentences, " +
                "capturing its document type, key entities, dates, and amounts when present. Return plain text only."
    }
}
