package at.fhtw.swen3.paperless.genai.worker

import at.fhtw.swen3.paperless.genai.model.GenaiResult
import at.fhtw.swen3.paperless.genai.service.GenaiResultService
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component

@Component
class GenaiResultWorker(private val service: GenaiResultService) {
    @RabbitListener(id = "genaiResults", queues = ["\${paperless.genai.result-queue:paperless.genai.results}"])
    fun apply(result: GenaiResult) {
        service.apply(result)
    }
}
