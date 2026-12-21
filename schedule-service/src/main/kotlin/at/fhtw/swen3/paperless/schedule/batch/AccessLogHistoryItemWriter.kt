package at.fhtw.swen3.paperless.schedule.batch

import at.fhtw.swen3.paperless.schedule.persistence.AccessLogHistoryPersistence
import org.springframework.batch.core.listener.StepExecutionListener
import org.springframework.batch.core.step.StepExecution
import org.springframework.batch.infrastructure.item.Chunk
import org.springframework.batch.infrastructure.item.ItemWriter
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

/**
 * Records one parsed access-log file's entries as history and removes the file. The
 * deletion is deferred until the chunk transaction has committed, so a database failure
 * cannot roll back rows for files that were already removed from disk.
 */
class AccessLogHistoryItemWriter(private val history: AccessLogHistoryPersistence, private val logDir: Path) :
    ItemWriter<AccessLogFile>,
    StepExecutionListener {
    private lateinit var stepExecution: StepExecution

    override fun beforeStep(stepExecution: StepExecution) {
        this.stepExecution = stepExecution
    }

    override fun write(chunk: Chunk<out AccessLogFile>) {
        val processedAt = Instant.now()
        for (file in chunk.items) {
            if (file.entries.isNotEmpty()) {
                history.recordAll(file.entries, processedAt)
                recordEntriesRecorded(entriesRecorded() + file.entries.size)
            }
            deleteAfterCommit(file.file)
        }
    }

    private fun entriesRecorded(): Long = stepExecution.executionContext.getLong(ENTRIES_RECORDED_KEY, 0L)

    private fun recordEntriesRecorded(count: Long) {
        stepExecution.executionContext.putLong(ENTRIES_RECORDED_KEY, count)
    }

    private fun deleteAfterCommit(file: Path) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() {
                    Files.deleteIfExists(file)
                }
            })
        } else {
            Files.deleteIfExists(file)
        }
    }

    companion object {
        const val ENTRIES_RECORDED_KEY = "schedule.entriesRecorded"
    }
}
