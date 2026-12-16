package at.fhtw.swen3.paperless.schedule.service

import at.fhtw.swen3.paperless.schedule.batch.AccessLogHistoryItemWriter
import at.fhtw.swen3.paperless.schedule.model.AccessLogRunSummary
import org.springframework.batch.core.job.Job
import org.springframework.batch.core.job.parameters.JobParametersBuilder
import org.springframework.batch.core.launch.JobLauncher
import org.springframework.stereotype.Service
import java.time.LocalDateTime

/**
 * Launches the batch job that parses and records the pending access-log files. The
 * transaction boundary is the step's chunk commit, not this method — wrapping the job
 * run in a service-level transaction would keep the whole run open.
 */
@Service
class AccessLogProcessingServiceImpl(private val job: Job, private val jobLauncher: JobLauncher) :
    AccessLogProcessingService {
    override fun processPendingLogs(): AccessLogRunSummary {
        // A fresh timestamp per run makes each scheduled run its own job instance;
        // identical parameters would be rejected as an already-completed instance.
        val parameters = JobParametersBuilder()
            .addLocalDateTime("runAt", LocalDateTime.now())
            .toJobParameters()
        val execution = jobLauncher.run(job, parameters)
        val step = execution.stepExecutions.single()
        return AccessLogRunSummary(
            filesProcessed = step.writeCount.toInt(),
            entriesRecorded = step.executionContext.getLong(
                AccessLogHistoryItemWriter.ENTRIES_RECORDED_KEY,
                0L,
            ).toInt(),
        )
    }
}
