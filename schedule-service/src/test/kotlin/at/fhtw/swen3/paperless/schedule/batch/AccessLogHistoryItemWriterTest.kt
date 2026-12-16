package at.fhtw.swen3.paperless.schedule.batch

import at.fhtw.swen3.paperless.schedule.model.AccessLogEntry
import at.fhtw.swen3.paperless.schedule.persistence.AccessLogHistoryPersistence
import at.fhtw.swen3.paperless.testsupport.any
import at.fhtw.swen3.paperless.testsupport.eq
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.io.TempDir
import org.mockito.ArgumentCaptor
import org.mockito.Mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.batch.core.job.JobExecution
import org.springframework.batch.core.job.JobInstance
import org.springframework.batch.core.job.parameters.JobParameters
import org.springframework.batch.core.step.StepExecution
import org.springframework.batch.infrastructure.item.Chunk
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

@ExtendWith(MockitoExtension::class)
class AccessLogHistoryItemWriterTest {
    @Mock lateinit var history: AccessLogHistoryPersistence

    @TempDir lateinit var logDir: Path

    private lateinit var writer: AccessLogHistoryItemWriter

    private lateinit var stepExecution: StepExecution

    @BeforeEach
    fun setUp() {
        writer = AccessLogHistoryItemWriter(history, logDir)
        stepExecution =
            StepExecution("accessLogStep", JobExecution(1L, JobInstance(1L, "accessLogJob"), JobParameters()))
        writer.beforeStep(stepExecution)
    }

    @AfterEach
    fun tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    @Test
    fun entries_are_recorded_and_file_removed_after_commit_ok() {
        // given
        val file = writeFile("access-1.xml")
        TransactionSynchronizationManager.initSynchronization()
        // when
        writer.write(Chunk(listOf(AccessLogFile(file, entries()))))
        // then: rows recorded, but the file survives until the chunk commits
        val processedAt = ArgumentCaptor.forClass(Instant::class.java)
        verify(history).recordAll(eq(entries()), processedAt.capture() ?: Instant.EPOCH)
        assertThat(file).exists()
        assertThat(stepExecution.executionContext.getLong(AccessLogHistoryItemWriter.ENTRIES_RECORDED_KEY))
            .isEqualTo(2)
        // when the chunk transaction commits
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit)
        // then
        assertThat(file).doesNotExist()
    }

    @Test
    fun file_with_no_entries_is_removed_without_writes_ok() {
        // given
        val file = writeFile("access-empty.xml")
        // when
        writer.write(Chunk(listOf(AccessLogFile(file, emptyList()))))
        // then
        verify(history, never()).recordAll(any(), any())
        assertThat(file).doesNotExist()
        assertThat(
            stepExecution.executionContext.containsKey(AccessLogHistoryItemWriter.ENTRIES_RECORDED_KEY),
        ).isFalse()
    }

    private fun writeFile(name: String): Path {
        val file = logDir.resolve(name)
        Files.writeString(file, "<access-log/>")
        return file
    }

    private fun entries(): List<AccessLogEntry> = listOf(
        AccessLogEntry(
            sourceFile = "access-1.xml",
            loggedAt = Instant.parse("2026-12-11T10:15:30Z"),
            username = "alice",
            action = "DOCUMENT_VIEWED",
            resource = null,
            ipAddress = null,
        ),
        AccessLogEntry(
            sourceFile = "access-1.xml",
            loggedAt = Instant.parse("2026-12-11T10:16:00Z"),
            username = "bob",
            action = "DOCUMENT_DOWNLOADED",
            resource = null,
            ipAddress = null,
        ),
    )
}
