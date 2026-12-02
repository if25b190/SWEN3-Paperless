package at.fhtw.swen3.paperless.genai.config

import jakarta.validation.Validation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration
import java.time.Duration

class ConfigurationPropertiesValidationTest {
    private val validator = Validation.buildDefaultValidatorFactory().validator

    @Test
    fun invalid_bound_property_fails_startup_ko() {
        ApplicationContextRunner()
            .withUserConfiguration(EnableGenaiWorkerProperties::class.java)
            .withPropertyValues("paperless.worker.max-input-characters=0")
            .run { context ->
                assertThat(context).hasFailed()
                assertThat(context.startupFailure).hasStackTraceContaining("maxInputCharacters")
            }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(GenaiWorkerProperties::class)
    class EnableGenaiWorkerProperties

    @Test
    fun default_worker_properties_are_valid_ok() {
        assertThat(validator.validate(GenaiWorkerProperties())).isEmpty()
    }

    @Test
    fun blank_model_is_rejected_ko() {
        val violations = validator.validate(GenaiWorkerProperties(model = " "))

        assertThat(violations).anySatisfy {
            assertThat(it.propertyPath.toString()).isEqualTo("model")
        }
    }

    @Test
    fun blank_base_url_is_rejected_ko() {
        val violations = validator.validate(GenaiWorkerProperties(baseUrl = ""))

        assertThat(violations).anySatisfy {
            assertThat(it.propertyPath.toString()).isEqualTo("baseUrl")
        }
    }

    @Test
    fun out_of_range_temperature_is_rejected_ko() {
        val violations = validator.validate(GenaiWorkerProperties(temperature = 2.5))

        assertThat(violations).anySatisfy {
            assertThat(it.propertyPath.toString()).isEqualTo("temperature")
        }
    }

    @Test
    fun non_positive_max_input_characters_is_rejected_ko() {
        val violations = validator.validate(GenaiWorkerProperties(maxInputCharacters = 0))

        assertThat(violations).anySatisfy {
            assertThat(it.propertyPath.toString()).isEqualTo("maxInputCharacters")
        }
    }

    @Test
    fun default_messaging_properties_are_valid_ok() {
        assertThat(validator.validate(GenaiMessagingProperties())).isEmpty()
    }

    @Test
    fun blank_queue_is_rejected_ko() {
        val violations = validator.validate(GenaiMessagingProperties(queue = ""))

        assertThat(violations).anySatisfy {
            assertThat(it.propertyPath.toString()).isEqualTo("queue")
        }
    }

    @Test
    fun zero_confirm_timeout_is_rejected_ko() {
        val violations = validator.validate(GenaiMessagingProperties(confirmTimeout = Duration.ZERO))

        assertThat(violations).anySatisfy {
            assertThat(it.propertyPath.toString()).isEqualTo("confirmTimeout")
        }
    }
}
