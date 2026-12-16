package at.fhtw.swen3.paperless.schedule.batch

import at.fhtw.swen3.paperless.schedule.config.ScheduleServiceProperties
import at.fhtw.swen3.paperless.schedule.parser.XmlAccessLogParser
import at.fhtw.swen3.paperless.schedule.persistence.AccessLogHistoryPersistence
import org.springframework.batch.core.job.Job
import org.springframework.batch.core.job.builder.JobBuilder
import org.springframework.batch.core.repository.JobRepository
import org.springframework.batch.core.step.Step
import org.springframework.batch.core.step.builder.StepBuilder
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager
import java.nio.file.Path

@Configuration(proxyBeanMethods = false)
class AccessLogBatchConfiguration {
    @Bean
    fun accessLogJob(jobRepository: JobRepository, accessLogStep: Step): Job = JobBuilder("accessLogJob", jobRepository)
        .start(accessLogStep)
        .build()

    @Bean
    fun accessLogStep(
        jobRepository: JobRepository,
        transactionManager: PlatformTransactionManager,
        parser: XmlAccessLogParser,
        history: AccessLogHistoryPersistence,
        properties: ScheduleServiceProperties,
    ): Step {
        val writer = AccessLogHistoryItemWriter(history, properties.accessLogDir)
        return StepBuilder("accessLogStep", jobRepository)
            .chunk<Path, AccessLogFile>(properties.chunkSize, transactionManager)
            .reader(AccessLogFileItemReader(properties))
            .processor(AccessLogFileItemProcessor(parser))
            .writer(writer)
            .listener(writer)
            .build()
    }
}
