package at.fhtw.swen3.paperless.genai.service

import at.fhtw.swen3.paperless.genai.engine.GenaiEngine
import at.fhtw.swen3.paperless.genai.messaging.GenaiResultPublisher
import at.fhtw.swen3.paperless.genai.model.GenaiRequest
import at.fhtw.swen3.paperless.genai.model.GenaiResult
import at.fhtw.swen3.paperless.genai.model.GenaiResultStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class GenaiProcessingServiceImpl(private val publisher: GenaiResultPublisher, private val engine: GenaiEngine) :
    GenaiProcessingService {
    override fun process(request: GenaiRequest) {
        publisher.publish(result(request, GenaiResultStatus.STARTED))
        val summary = try {
            engine.summarize(request.extractedText)
        } catch (exception: Exception) {
            publisher.publish(result(request, GenaiResultStatus.FAILED))
            logger.error(
                "[GENAI] - ACTION: processFailed: jobId: {}, documentId: {}, attemptId: {}, exceptionType: {}, causeType: {}, stackTrace: {}",
                request.jobId,
                request.documentId,
                request.attemptId,
                exception.javaClass.name,
                exception.cause?.javaClass?.name,
                exception.stackTrace.contentToString(),
            )

            return
        }
        // A publication failure must propagate for broker redelivery, never become a GenAI failure result.
        publisher.publish(result(request, GenaiResultStatus.SUCCEEDED).copy(summary = summary))
        logger.info(
            "[GENAI] - ACTION: processCompleted: jobId: {}, documentId: {}, attemptId: {}, summaryLength: {}",
            request.jobId,
            request.documentId,
            request.attemptId,
            summary.length,
        )
    }

    private fun result(request: GenaiRequest, status: GenaiResultStatus): GenaiResult =
        GenaiResult(request.jobId, request.documentId, request.attemptId, status)

    private companion object {
        val logger = LoggerFactory.getLogger(GenaiProcessingServiceImpl::class.java)
    }
}
