package at.fhtw.swen3.paperless.schedule.config

import jakarta.validation.Validation
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Configuration

class ConfigurationPropertiesValidationTest {
    private val validator = Validation.buildDefaultValidatorFactory().validator

    @Test
    fun invalid_bound_property_fails_startup_ko() {
        ApplicationContextRunner()
            .withUserConfiguration(EnableScheduleServiceProperties::class.java)
            .withPropertyValues("paperless.schedule.filename-patterns=")
            .run { context ->
                assertThat(context).hasFailed()
                assertThat(context.startupFailure).hasStackTraceContaining("filenamePatterns")
            }
    }

    @Test
    fun default_schedule_properties_are_valid_ok() {
        assertThat(validator.validate(ScheduleServiceProperties())).isEmpty()
    }

    @Test
    fun empty_filename_patterns_are_rejected_ko() {
        val violations = validator.validate(ScheduleServiceProperties(filenamePatterns = emptyList()))

        assertThat(violations).isNotEmpty()
        assertThat(violations).anySatisfy {
            assertThat(it.propertyPath.toString()).isEqualTo("filenamePatterns")
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(ScheduleServiceProperties::class)
    class EnableScheduleServiceProperties
}
