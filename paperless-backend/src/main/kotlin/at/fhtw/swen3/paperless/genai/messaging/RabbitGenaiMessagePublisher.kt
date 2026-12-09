package at.fhtw.swen3.paperless.genai.messaging

import at.fhtw.swen3.paperless.exception.GenaiPublishException
import at.fhtw.swen3.paperless.genai.config.GenaiMessagingProperties
import at.fhtw.swen3.paperless.genai.model.GenaiRequest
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
class RabbitGenaiMessagePublisher(
    private val template: RabbitTemplate,
    private val properties: GenaiMessagingProperties,
) : GenaiMessagePublisher {
    override fun publish(request: GenaiRequest) {
        send(properties.routingKey, request.jobId.toString(), request)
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
