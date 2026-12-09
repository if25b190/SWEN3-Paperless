package at.fhtw.swen3.paperless.genai.messaging

import at.fhtw.swen3.paperless.genai.config.GenaiMessagingProperties
import at.fhtw.swen3.paperless.genai.exception.GenaiPublishException
import at.fhtw.swen3.paperless.genai.model.GenaiResult
import org.springframework.amqp.AmqpException
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.rabbit.connection.CorrelationData
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.stereotype.Component
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

@Component
class RabbitGenaiResultPublisher(
    private val template: RabbitTemplate,
    private val properties: GenaiMessagingProperties,
) : GenaiResultPublisher {
    override fun publish(result: GenaiResult) {
        send(properties.resultRoutingKey, "${result.attemptId}:${result.status}", result)
    }

    private fun send(routingKey: String, messageId: String, payload: Any) {
        val correlation = CorrelationData(UUID.randomUUID().toString())
        try {
            template.convertAndSend(properties.exchange, routingKey, payload, { message ->
                message.messageProperties.messageId = messageId
                message.messageProperties.deliveryMode = MessageDeliveryMode.PERSISTENT
                message
            }, correlation)
            val confirm = correlation.future.get(properties.confirmTimeout.toMillis(), TimeUnit.MILLISECONDS)
            if (!confirm.ack() || correlation.returned != null) {
                throw GenaiPublishException()
            }
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            throw GenaiPublishException(exception)
        } catch (exception: AmqpException) {
            throw GenaiPublishException(exception)
        } catch (exception: TimeoutException) {
            throw GenaiPublishException(exception)
        } catch (exception: ExecutionException) {
            throw GenaiPublishException(exception)
        }
    }
}
