package at.fhtw.swen3.paperless.genai.worker

import at.fhtw.swen3.paperless.genai.config.GenaiMessagingProperties
import at.fhtw.swen3.paperless.genai.engine.GenaiEngine
import at.fhtw.swen3.paperless.genai.engine.GenaiEngineException
import at.fhtw.swen3.paperless.genai.model.GenaiRequest
import at.fhtw.swen3.paperless.genai.model.GenaiResult
import at.fhtw.swen3.paperless.genai.model.GenaiResultStatus
import at.fhtw.swen3.paperless.testsupport.any
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.rabbit.core.RabbitAdmin
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import tools.jackson.databind.json.JsonMapper
import java.util.UUID

@SpringBootTest(
    properties = [
        "spring.config.location=file:src/main/resources/application.yaml",
        "spring.rabbitmq.listener.simple.retry.initial-interval=10ms",
        "spring.rabbitmq.listener.simple.retry.max-interval=10ms",
        "paperless.worker.enabled=true",
    ],
)
@EnabledIfEnvironmentVariable(named = "PAPERLESS_RABBITMQ_TEST", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GenaiWorkerIntegrationTest {
    @Autowired lateinit var template: RabbitTemplate

    @Autowired lateinit var admin: RabbitAdmin

    @Autowired lateinit var registry: RabbitListenerEndpointRegistry

    @Autowired lateinit var properties: GenaiMessagingProperties

    @Autowired lateinit var jsonMapper: JsonMapper

    @MockitoBean lateinit var engine: GenaiEngine

    @AfterAll
    fun cleanUp() {
        registry.stop()
        admin.deleteQueue(properties.queue)
        admin.deleteQueue(properties.resultQueue)
        admin.deleteQueue(properties.deadLetterQueue)
        admin.deleteExchange(properties.exchange)
        admin.deleteExchange(properties.deadLetterExchange)
    }

    @Test
    fun backend_json_without_type_headers_produces_confirmed_results_ok() {
        // given
        val request = request()
        `when`(engine.summarize(any())).thenReturn("Monthly invoice summary.")
        // when
        template.send(properties.exchange, properties.routingKey, jsonMessage(request))
        // then
        assertThat(receiveResult()).isEqualTo(result(request, GenaiResultStatus.STARTED))
        assertThat(receiveResult()).isEqualTo(result(request, GenaiResultStatus.SUCCEEDED, "Monthly invoice summary."))
    }

    @Test
    fun genai_failure_is_reported_for_backend_retry_without_reprocessing_locally_ok() {
        // given
        val request = request()
        `when`(engine.summarize(any())).thenThrow(GenaiEngineException("api unavailable"))
        // when
        template.send(properties.exchange, properties.routingKey, jsonMessage(request))
        // then
        assertThat(receiveResult()).isEqualTo(result(request, GenaiResultStatus.STARTED))
        assertThat(receiveResult()).isEqualTo(result(request, GenaiResultStatus.FAILED))
    }

    @Test
    fun invalid_json_is_dead_lettered_without_processing_ko() {
        // given
        val message = Message("{invalid".toByteArray(), jsonProperties())
        // when
        template.send(properties.exchange, properties.routingKey, message)
        // then
        val rejected = requireNotNull(template.receive(properties.deadLetterQueue, 10000))
        assertThat(rejected.body).isEqualTo(message.body)
        verifyNoInteractions(engine)
    }

    private fun receiveResult(): GenaiResult {
        val message = requireNotNull(template.receive(properties.resultQueue, 10000))
        assertThat(message.messageProperties.receivedDeliveryMode).isEqualTo(MessageDeliveryMode.PERSISTENT)
        val result = jsonMapper.readValue(message.body, GenaiResult::class.java)
        assertThat(message.messageProperties.messageId).isEqualTo("${result.attemptId}:${result.status}")

        return result
    }

    private fun request() = GenaiRequest(
        UUID.randomUUID(),
        UUID.randomUUID(),
        "INVOICE #9821 Amount Due: 142.50 EUR",
        UUID.randomUUID(),
    )

    private fun result(request: GenaiRequest, status: GenaiResultStatus, summary: String? = null) =
        GenaiResult(request.jobId, request.documentId, request.attemptId, status, summary)

    private fun jsonMessage(request: GenaiRequest) = Message(jsonMapper.writeValueAsBytes(request), jsonProperties())
    private fun jsonProperties() = MessageProperties().apply { contentType = "application/json" }

    companion object {
        private val name = "paperless.genai.worker.test.${UUID.randomUUID()}"

        @JvmStatic
        @DynamicPropertySource
        fun rabbitProperties(registry: DynamicPropertyRegistry) {
            registry.add("paperless.genai.exchange") { name }
            registry.add("paperless.genai.queue") { "$name.requests" }
            registry.add("paperless.genai.result-queue") { "$name.results" }
            registry.add("paperless.genai.dead-letter-exchange") { "$name.dlx" }
            registry.add("paperless.genai.dead-letter-queue") { "$name.failed" }
        }
    }
}
