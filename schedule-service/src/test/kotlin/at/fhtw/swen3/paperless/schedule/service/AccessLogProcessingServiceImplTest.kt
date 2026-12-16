package at.fhtw.swen3.paperless.schedule.service

import at.fhtw.swen3.paperless.schedule.batch.AccessLogHistoryItemWriter
import at.fhtw.swen3.paperless.schedule.model.AccessLogRunSummary
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.batch.core.job.Job
import org.springframework.batch.core.job.JobExecution
import org.springframework.batch.core.job.JobInstance
import org.springframework.batch.core.job.parameters.JobParameters
import org.springframework.batch.core.launch.JobLauncher
import org.springframework.batch.core.step.StepExecution

@ExtendWith(MockitoExtension::class)
class AccessLogProcessingServiceImplTest {
    @Mock lateinit var job: Job

    @Mock lateinit var jobLauncher: JobLauncher

    private lateinit var service: AccessLogProcessingServiceImpl

    private fun service() = AccessLogProcessingServiceImpl(job, jobLauncher)

    @Test
    fun summary_is_taken_from_the_step_execution_ok() {
        // given
        service = service()
        val execution = JobExecution(1L, JobInstance(1L, "accessLogJob"), JobParameters())
        val step = StepExecution("accessLogStep", execution).apply {
            writeCount = 2
            executionContext.putLong(AccessLogHistoryItemWriter.ENTRIES_RECORDED_KEY, 5L)
        }
        execution.addStepExecution(step)
        `when`(jobLauncher.run(any(Job::class.java), any(JobParameters::class.java))).thenReturn(execution)
        // when
        val summary = service.processPendingLogs()
        // then
        assertThat(summary).isEqualTo(AccessLogRunSummary(filesProcessed = 2, entriesRecorded = 5))
    }

    @Test
    fun each_run_uses_its_own_job_instance_ok() {
        // given
        service = service()
        val execution = JobExecution(1L, JobInstance(1L, "accessLogJob"), JobParameters())
        execution.addStepExecution(StepExecution("accessLogStep", execution))
        val parameters = ArgumentCaptor.forClass(JobParameters::class.java)
        `when`(jobLauncher.run(any(Job::class.java), parameters.capture() ?: JobParameters())).thenReturn(execution)
        // when
        service.processPendingLogs()
        val firstRunAt = parameters.value.getLocalDateTime("runAt")
        service.processPendingLogs()
        // then: a second launch with identical parameters would fail as an
        // already-completed job instance, so runAt must differ.
        assertThat(parameters.value.getLocalDateTime("runAt")).isNotEqualTo(firstRunAt)
    }
}
