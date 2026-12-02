package at.fhtw.swen3.paperless.genai

import at.fhtw.swen3.paperless.document.model.DocumentUpdate
import at.fhtw.swen3.paperless.document.model.DocumentUpload
import at.fhtw.swen3.paperless.document.model.ProcessingStatus
import at.fhtw.swen3.paperless.document.persistence.repository.DocumentRepository
import at.fhtw.swen3.paperless.document.service.DocumentService
import at.fhtw.swen3.paperless.genai.messaging.GenaiMessagePublisher
import at.fhtw.swen3.paperless.genai.model.GenaiRequest
import at.fhtw.swen3.paperless.genai.model.GenaiResult
import at.fhtw.swen3.paperless.genai.model.GenaiResultStatus
import at.fhtw.swen3.paperless.genai.persistence.repository.GenaiJobRepository
import at.fhtw.swen3.paperless.genai.service.GenaiDispatchService
import at.fhtw.swen3.paperless.genai.service.GenaiResultService
import at.fhtw.swen3.paperless.ocr.messaging.OcrMessagePublisher
import at.fhtw.swen3.paperless.ocr.model.OcrRequest
import at.fhtw.swen3.paperless.ocr.model.OcrResult
import at.fhtw.swen3.paperless.ocr.model.OcrResultStatus
import at.fhtw.swen3.paperless.ocr.persistence.DocumentIndexPersistence
import at.fhtw.swen3.paperless.ocr.persistence.repository.OcrJobRepository
import at.fhtw.swen3.paperless.ocr.service.OcrDispatchService
import at.fhtw.swen3.paperless.ocr.service.OcrResultService
import at.fhtw.swen3.paperless.user.entity.UserEntity
import at.fhtw.swen3.paperless.user.persistence.repository.UserRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.bean.override.mockito.MockitoBean
import java.time.Instant
import java.util.UUID

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:genai-processing;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "paperless.ocr.final-status=GENAI_IN_PROGRESS",
    ],
)
class GenaiProcessingIntegrationTest {
    @Autowired lateinit var documents: DocumentService
    @Autowired lateinit var documentRepository: DocumentRepository
    @Autowired lateinit var ocrJobs: OcrJobRepository
    @Autowired lateinit var genaiJobs: GenaiJobRepository
    @Autowired lateinit var users: UserRepository
    @Autowired lateinit var ocrDispatch: OcrDispatchService
    @Autowired lateinit var ocrResults: OcrResultService
    @Autowired lateinit var genaiDispatch: GenaiDispatchService
    @Autowired lateinit var genaiResults: GenaiResultService
    @MockitoBean lateinit var ocrPublisher: OcrMessagePublisher
    @MockitoBean lateinit var genaiPublisher: GenaiMessagePublisher
    @MockitoBean lateinit var index: DocumentIndexPersistence
    private lateinit var ownerId: UUID

    @BeforeEach
    fun createActor() {
        ownerId = requireNotNull(users.saveAndFlush(UserEntity(username = "genai-owner", password = "hash")).id)
    }

    @AfterEach
    fun cleanUp() {
        genaiJobs.deleteAll()
        ocrJobs.deleteAll()
        documentRepository.findAll().forEach { documents.deleteDocument(ownerId, requireNotNull(it.id)) }
        users.deleteAll()
    }

    @Test
    fun ocr_completion_enqueues_genai_and_stores_summary_while_preserving_metadata_ok() {
        // given
        val ocrRequest = dispatchUpload()
        ocrResults.apply(OcrResult(ocrRequest.jobId, ocrRequest.documentId, ocrRequest.attemptId, OcrResultStatus.SUCCEEDED, "Invoice text"))
        assertThat(documents.getDocument(ownerId, ocrRequest.documentId).status).isEqualTo(ProcessingStatus.GENAI_IN_PROGRESS)
        assertThat(genaiJobs.count()).isEqualTo(1)

        // when
        genaiDispatch.dispatchNext()
        val genaiRequest = latestGenaiRequest(1)
        genaiResults.apply(genaiResult(genaiRequest, GenaiResultStatus.STARTED))
        documents.updateDocument(ownerId, ocrRequest.documentId, DocumentUpdate(null, false, "Edited after OCR", null))
        genaiResults.apply(genaiResult(genaiRequest, GenaiResultStatus.SUCCEEDED, "Invoice summary"))

        // then
        assertThat(genaiRequest.extractedText).isEqualTo("Invoice text")
        val document = documents.getDocument(ownerId, ocrRequest.documentId)
        assertThat(document.title).isEqualTo("Edited after OCR")
        assertThat(document.ocrContent).isEqualTo("Invoice text")
        assertThat(document.summary).isEqualTo("Invoice summary")
        assertThat(document.status).isEqualTo(ProcessingStatus.COMPLETED)
        assertThat(genaiJobs.count()).isZero()
    }

    @Test
    fun failure_retries_with_new_attempt_and_fences_stale_result_ok() {
        // given
        val ocrRequest = dispatchUpload()
        ocrResults.apply(OcrResult(ocrRequest.jobId, ocrRequest.documentId, ocrRequest.attemptId, OcrResultStatus.SUCCEEDED, "Extracted text"))
        genaiDispatch.dispatchNext()
        val first = latestGenaiRequest(1)

        // when
        genaiResults.apply(genaiResult(first, GenaiResultStatus.FAILED))
        genaiResults.apply(genaiResult(first, GenaiResultStatus.SUCCEEDED, "obsolete"))

        // then
        assertThat(documents.getDocument(ownerId, first.documentId).status).isEqualTo(ProcessingStatus.FAILED)
        assertThat(documents.getDocument(ownerId, first.documentId).summary).isNull()

        // when
        makeReady(first.jobId)
        genaiDispatch.dispatchNext()
        val retry = latestGenaiRequest(2)
        genaiResults.apply(genaiResult(retry, GenaiResultStatus.SUCCEEDED, "Recovered summary"))

        // then
        val document = documents.getDocument(ownerId, first.documentId)
        assertThat(document.status).isEqualTo(ProcessingStatus.COMPLETED)
        assertThat(document.summary).isEqualTo("Recovered summary")
        assertThat(genaiJobs.count()).isZero()
    }

    @Test
    fun deleted_document_ignores_late_genai_result_ok() {
        // given
        val ocrRequest = dispatchUpload()
        ocrResults.apply(OcrResult(ocrRequest.jobId, ocrRequest.documentId, ocrRequest.attemptId, OcrResultStatus.SUCCEEDED, "Text"))
        genaiDispatch.dispatchNext()
        val genaiRequest = latestGenaiRequest(1)
        documents.deleteDocument(ownerId, ocrRequest.documentId)

        // when
        genaiResults.apply(genaiResult(genaiRequest, GenaiResultStatus.SUCCEEDED, "Late summary"))

        // then
        assertThat(documentRepository.existsById(ocrRequest.documentId)).isFalse()
    }

    private fun dispatchUpload(): OcrRequest {
        documents.uploadDocument(ownerId, DocumentUpload("GenAI test", "test.pdf", "application/pdf", byteArrayOf(1, 2), null, null))
        ocrDispatch.dispatchNext()
        val captor = ArgumentCaptor.forClass(OcrRequest::class.java)
        verify(ocrPublisher).publish(captor.capture() ?: OcrRequest(UUID.randomUUID(), UUID.randomUUID(), "", "", UUID.randomUUID()))

        return captor.value
    }

    private fun latestGenaiRequest(count: Int): GenaiRequest {
        val captor = ArgumentCaptor.forClass(GenaiRequest::class.java)
        verify(genaiPublisher, times(count)).publish(captor.capture() ?: GenaiRequest(UUID.randomUUID(), UUID.randomUUID(), "", UUID.randomUUID()))

        return captor.allValues.last()
    }

    private fun makeReady(id: UUID) {
        val job = genaiJobs.findById(id).orElseThrow()
        job.availableAt = Instant.now().minusSeconds(1)
        genaiJobs.saveAndFlush(job)
    }

    private fun genaiResult(request: GenaiRequest, status: GenaiResultStatus, summary: String? = null) =
        GenaiResult(request.jobId, request.documentId, request.attemptId, status, summary)
}
