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
        val request = mapper.fromDto(dto)
        logger.info("[GENAI] - ACTION: process: jobId: {}, documentId: {}", request.jobId, request.documentId)
        service.process(request)
    }

    private companion object {
        val logger = LoggerFactory.getLogger(GenaiWorker::class.java)
    }
}
