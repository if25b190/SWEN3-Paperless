package at.fhtw.swen3.paperless.genai.config

import org.springframework.amqp.core.BindingBuilder
import org.springframework.amqp.core.Declarables
import org.springframework.amqp.core.DirectExchange
import org.springframework.amqp.core.QueueBuilder
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GenaiMessagingProperties::class, GenaiProcessingProperties::class)
class GenaiRabbitConfiguration {
    @Bean
    fun genaiTopology(properties: GenaiMessagingProperties): Declarables {
        val exchange = DirectExchange(properties.exchange)
        val deadLetterExchange = DirectExchange(properties.deadLetterExchange)
        val queue = QueueBuilder.durable(properties.queue)
            .deadLetterExchange(properties.deadLetterExchange)
            .deadLetterRoutingKey(properties.routingKey)
            .build()
        val resultQueue = QueueBuilder.durable(properties.resultQueue)
            .deadLetterExchange(properties.deadLetterExchange)
            .deadLetterRoutingKey(properties.resultRoutingKey)
            .build()
        val deadLetterQueue = QueueBuilder.durable(properties.deadLetterQueue).build()

        return Declarables(
            exchange,
            deadLetterExchange,
            queue,
            resultQueue,
            deadLetterQueue,
            BindingBuilder.bind(queue).to(exchange).with(properties.routingKey),
            BindingBuilder.bind(resultQueue).to(exchange).with(properties.resultRoutingKey),
            BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(properties.routingKey),
            BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(properties.resultRoutingKey),
        )
    }
}
