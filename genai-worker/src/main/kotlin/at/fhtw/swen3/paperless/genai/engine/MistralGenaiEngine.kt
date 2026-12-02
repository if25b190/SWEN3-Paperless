package at.fhtw.swen3.paperless.genai.engine

import at.fhtw.swen3.paperless.genai.config.GenaiWorkerProperties
import at.fhtw.swen3.paperless.genai.exception.AppException
import at.fhtw.swen3.paperless.genai.exception.GenaiJobInvalidException
import at.fhtw.swen3.paperless.genai.exception.InternalServerException
import org.slf4j.LoggerFactory
import org.springframework.ai.chat.messages.SystemMessage
import org.springframework.ai.chat.messages.UserMessage
import org.springframework.ai.chat.prompt.Prompt
import org.springframework.ai.mistralai.MistralAiChatModel
import org.springframework.ai.mistralai.MistralAiChatOptions
import org.springframework.ai.mistralai.api.MistralAiApi
import org.springframework.stereotype.Component

@Component
class MistralGenaiEngine(private val properties: GenaiWorkerProperties) : GenaiEngine {
    override fun summarize(text: String): String {
        if (text.isBlank()) {
            return ""
        }
        if (properties.apiKey.isBlank()) {
            throw InternalServerException()
        }
        val boundedText = text.take(properties.maxInputCharacters)
        val summary = try {
            val api = MistralAiApi.builder()
                .baseUrl(properties.baseUrl)
                .apiKey(properties.apiKey)
                .build()
            val options = MistralAiChatOptions.builder().apply {
                model(properties.model)
                temperature(properties.temperature)
            }.build()
            val chatModel = MistralAiChatModel.builder()
                .mistralAiApi(api)
                .options(options)
                .build()
            val response = chatModel.call(
                Prompt(listOf(SystemMessage(properties.systemPrompt), UserMessage(boundedText))),
            )

            response.result?.output?.text?.trim()
                ?.takeIf(String::isNotBlank)
                ?: throw GenaiJobInvalidException()
        } catch (exception: AppException) {
            throw exception
        } catch (exception: Exception) {
            throw InternalServerException(exception)
        }
        logger.info(
            "[GENAI] - ACTION: summarize: inputLength: {}, summaryLength: {}, model: {}",
            boundedText.length,
            summary.length,
            properties.model,
        )

        return summary
    }

    private companion object {
        val logger = LoggerFactory.getLogger(MistralGenaiEngine::class.java)
    }
}
