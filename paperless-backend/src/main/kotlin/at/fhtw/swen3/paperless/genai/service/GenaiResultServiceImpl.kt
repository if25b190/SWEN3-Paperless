package at.fhtw.swen3.paperless.genai.service

import at.fhtw.swen3.paperless.document.model.ProcessingStatus
import at.fhtw.swen3.paperless.document.persistence.DocumentPersistence
import at.fhtw.swen3.paperless.genai.config.GenaiProcessingProperties
import at.fhtw.swen3.paperless.genai.model.GenaiResult
import at.fhtw.swen3.paperless.genai.model.GenaiResultStatus
import at.fhtw.swen3.paperless.genai.persistence.GenaiJobPersistence
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
@Transactional
class GenaiResultServiceImpl(
    private val documents: DocumentPersistence,
    private val jobs: GenaiJobPersistence,
    private val properties: GenaiProcessingProperties,
) : GenaiResultService {
    override fun apply(result: GenaiResult) {
        // Lock in document -> job order, matching dispatch and document deletion.
        val document = documents.findLockedById(result.documentId) ?: return
        val job = jobs.findLockedById(result.jobId) ?: return
        if (job.documentId != result.documentId || job.attemptId != result.attemptId) return

        when (result.status) {
            GenaiResultStatus.STARTED -> {
                if (document.status == ProcessingStatus.GENAI_IN_PROGRESS) return

                documents.update(result.documentId, document.copy(status = ProcessingStatus.GENAI_IN_PROGRESS))
            }
            GenaiResultStatus.SUCCEEDED -> {
                val summary = requireNotNull(result.summary) { "Successful GenAI result must contain summary" }
                documents.update(
                    result.documentId,
                    document.copy(status = ProcessingStatus.COMPLETED, summary = summary),
                )
                jobs.delete(result.jobId)
            }
            GenaiResultStatus.FAILED -> {
                documents.update(result.documentId, document.copy(status = ProcessingStatus.FAILED))
                if (job.attempts >= properties.maxAttempts) {
                    jobs.delete(result.jobId)
                } else {
                    jobs.update(job.copy(attemptId = null, availableAt = Instant.now().plus(properties.retryDelay)))
                }
            }
        }
        logger.info(
            "[GENAI] - ACTION: applyResult: jobId: {}, documentId: {}, attemptId: {}, status: {}",
            result.jobId,
            result.documentId,
            result.attemptId,
            result.status,
        )
    }

    private companion object {
        val logger = LoggerFactory.getLogger(GenaiResultServiceImpl::class.java)
    }
}
