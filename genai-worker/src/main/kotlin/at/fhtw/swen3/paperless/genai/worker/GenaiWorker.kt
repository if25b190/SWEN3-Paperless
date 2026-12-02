package at.fhtw.swen3.paperless.genai.worker

import at.fhtw.swen3.paperless.genai.dto.GenaiRequestDTO
import at.fhtw.swen3.paperless.genai.mapper.GenaiRequestMapper
import at.fhtw.swen3.paperless.genai.service.GenaiProcessingService
import org.slf4j.LoggerFactory
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component

@Component
class GenaiWorker(private val service: GenaiProcessingService, private val mapper: GenaiRequestMapper) {
    @RabbitListener(id = "genaiWorker", queues = ["\${paperless.genai.queue:paperless.genai.requests}"])
    fun process(dto: GenaiRequestDTO) {
        val request = try {
            mapper.fromDto(dto)
        } catch (exception: Exception) {
            logger.error(
                "[GENAI] - ACTION: requestRejected: exceptionType: {}, stackTrace: {}",
                exception.javaClass.name,
                exception.stackTrace.contentToString(),
            )
            throw exception
        }
        logger.info("[GENAI] - ACTION: process: jobId: {}, documentId: {}", request.jobId, request.documentId)
        try {
            service.process(request)
        } catch (exception: Exception) {
            logger.error(
                "[GENAI] - ACTION: processFailed: jobId: {}, documentId: {}, attemptId: {}, exceptionType: {}, stackTrace: {}",
                request.jobId,
                request.documentId,
                request.attemptId,
                exception.javaClass.name,
                exception.stackTrace.contentToString(),
            )
            throw exception
        }
    }

    private companion object {
        val logger = LoggerFactory.getLogger(GenaiWorker::class.java)
    }
}
