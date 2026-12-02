package at.fhtw.swen3.paperless.genai.service

import at.fhtw.swen3.paperless.document.model.Document
import at.fhtw.swen3.paperless.document.model.ProcessingStatus
import at.fhtw.swen3.paperless.document.persistence.DocumentPersistence
import at.fhtw.swen3.paperless.genai.config.GenaiProcessingProperties
import at.fhtw.swen3.paperless.genai.model.GenaiJob
import at.fhtw.swen3.paperless.genai.model.GenaiResult
import at.fhtw.swen3.paperless.genai.model.GenaiResultStatus
import at.fhtw.swen3.paperless.genai.persistence.GenaiJobPersistence
import at.fhtw.swen3.paperless.testsupport.any
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.Mock
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.time.Instant
import java.util.UUID

@ExtendWith(MockitoExtension::class)
class GenaiResultServiceImplTest {
    @Mock lateinit var documents: DocumentPersistence
    @Mock lateinit var jobs: GenaiJobPersistence
    private val documentId = UUID.randomUUID()
    private val jobId = UUID.randomUUID()
    private val attemptId = UUID.randomUUID()
    private val job = GenaiJob(jobId, documentId, "OCR text", attemptId, 1)
    private val document = Document(
        documentId, "Edited title", "file.pdf", "application/pdf", 42, ProcessingStatus.GENAI_IN_PROGRESS,
        "OCR text", null, "documents/file.pdf", null, Instant.now(), Instant.now(), UUID.randomUUID(), UUID.randomUUID(), 7,
    )

    private fun service(properties: GenaiProcessingProperties = GenaiProcessingProperties()) =
        GenaiResultServiceImpl(documents, jobs, properties)

    @Test
    fun started_is_noop_when_already_genai_in_progress_ok() {
        // given
        activeJob()
        // when
        service().apply(result(GenaiResultStatus.STARTED))
        // then
        verify(documents, never()).update(any(UUID::class.java), any(Document::class.java))
        verify(jobs, never()).delete(jobId)
    }

    @Test
    fun started_restores_genai_in_progress_when_retrying_from_failed_ok() {
        // given
        `when`(documents.findLockedById(documentId)).thenReturn(document.copy(status = ProcessingStatus.FAILED))
        `when`(jobs.findLockedById(jobId)).thenReturn(job)
        // when
        service().apply(result(GenaiResultStatus.STARTED))
        // then
        verify(documents).update(documentId, document.copy(status = ProcessingStatus.GENAI_IN_PROGRESS))
        verify(jobs, never()).delete(jobId)
    }

    @Test
    fun success_stores_summary_completes_document_and_finishes_job_ok() {
        // given
        activeJob()
        // when
        service().apply(result(GenaiResultStatus.SUCCEEDED, "Concise invoice summary."))
        // then
        val order = inOrder(documents, jobs)
        order.verify(documents).findLockedById(documentId)
        order.verify(jobs).findLockedById(jobId)
        order.verify(documents).update(
            documentId,
            document.copy(status = ProcessingStatus.COMPLETED, summary = "Concise invoice summary."),
        )
        order.verify(jobs).delete(jobId)
    }

    @Test
    fun obsolete_attempt_does_not_update_document_ok() {
        // given
        activeJob()
        // when
        service().apply(result(GenaiResultStatus.SUCCEEDED, "stale").copy(attemptId = UUID.randomUUID()))
        // then
        verify(documents, never()).update(any(UUID::class.java), any(Document::class.java))
        verify(jobs, never()).delete(jobId)
    }

    @Test
    fun mismatched_document_is_rejected_ok() {
        // given
        `when`(documents.findLockedById(documentId)).thenReturn(document)
        `when`(jobs.findLockedById(jobId)).thenReturn(job.copy(documentId = UUID.randomUUID()))
        // when
        service().apply(result(GenaiResultStatus.SUCCEEDED, "summary"))
        // then
        verify(documents, never()).update(any(UUID::class.java), any(Document::class.java))
    }

    @Test
    fun deleted_document_is_ignored_ok() {
        // when
        service().apply(result(GenaiResultStatus.SUCCEEDED, "summary"))
        // then
        verifyNoInteractions(jobs)
        verify(documents, never()).update(any(UUID::class.java), any(Document::class.java))
    }

    @Test
    fun failure_invalidates_attempt_before_scheduling_retry_ok() {
        // given
        activeJob()
        // when
        service().apply(result(GenaiResultStatus.FAILED))
        // then
        verify(documents).update(documentId, document.copy(status = ProcessingStatus.FAILED))
        val captor = ArgumentCaptor.forClass(GenaiJob::class.java)
        verify(jobs).update(captor.capture() ?: job)
        assertThat(captor.value.attemptId).isNull()
        assertThat(captor.value.availableAt).isAfter(Instant.now())
    }

    @Test
    fun exhausted_failure_stops_retrying_ok() {
        // given
        activeJob()
        // when
        service(GenaiProcessingProperties(maxAttempts = 1)).apply(result(GenaiResultStatus.FAILED))
        // then
        verify(jobs).delete(jobId)
        verify(jobs, never()).update(any(GenaiJob::class.java))
    }

    @Test
    fun successful_result_without_summary_is_rejected_ko() {
        // given
        activeJob()
        // when / then
        assertThatThrownBy { service().apply(result(GenaiResultStatus.SUCCEEDED)) }
            .isInstanceOf(IllegalArgumentException::class.java)
        verify(documents, never()).update(any(UUID::class.java), any(Document::class.java))
        verify(jobs, never()).delete(jobId)
    }

    private fun activeJob() {
        `when`(documents.findLockedById(documentId)).thenReturn(document)
        `when`(jobs.findLockedById(jobId)).thenReturn(job)
    }

    private fun result(status: GenaiResultStatus, summary: String? = null) =
        GenaiResult(jobId, documentId, attemptId, status, summary)
}
