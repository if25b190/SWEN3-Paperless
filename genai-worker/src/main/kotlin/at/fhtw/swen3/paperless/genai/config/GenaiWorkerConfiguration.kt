package at.fhtw.swen3.paperless.genai.config

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Configuration

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(GenaiWorkerProperties::class)
class GenaiWorkerConfiguration
