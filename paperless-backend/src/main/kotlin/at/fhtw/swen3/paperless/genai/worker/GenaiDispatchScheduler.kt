package at.fhtw.swen3.paperless.genai.worker

import at.fhtw.swen3.paperless.exception.GenaiPublishException
import at.fhtw.swen3.paperless.genai.service.GenaiDispatchService
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(prefix = "paperless.genai", name = ["dispatch-enabled"], havingValue = "true", matchIfMissing = true)
class GenaiDispatchScheduler(private val dispatch: GenaiDispatchService) {
    @Scheduled(fixedDelayString = "\${paperless.genai.dispatch-delay:1000}")
    fun dispatchPending() {
        try {
            dispatch.dispatchNext()
        } catch (exception: GenaiPublishException) {
            logger.warn("[GENAI] - ACTION: dispatchPending: exceptionType: {}", exception.javaClass.name)
        } catch (exception: Exception) {
            logger.error(
                "[GENAI] - ACTION: dispatchPending: exceptionType: {}, stackTrace: {}",
                exception.javaClass.name,
                exception.stackTrace.contentToString(),
            )
        }
    }

    private companion object {
        val logger = LoggerFactory.getLogger(GenaiDispatchScheduler::class.java)
    }
}
