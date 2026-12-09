package at.fhtw.swen3.paperless.genai.service

import at.fhtw.swen3.paperless.document.model.ProcessingStatus
import at.fhtw.swen3.paperless.document.persistence.DocumentPersistence
import at.fhtw.swen3.paperless.exception.GenaiJobInvalidException
import at.fhtw.swen3.paperless.genai.config.GenaiProcessingProperties
import at.fhtw.swen3.paperless.genai.messaging.GenaiMessagePublisher
import at.fhtw.swen3.paperless.genai.model.GenaiRequest
import at.fhtw.swen3.paperless.genai.persistence.GenaiJobPersistence
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
@Transactional
class GenaiDispatchServiceImpl(
    private val jobs: GenaiJobPersistence,
    private val publisher: GenaiMessagePublisher,
    private val documents: DocumentPersistence,
    private val properties: GenaiProcessingProperties,
) : GenaiDispatchService {
    override fun dispatchNext() {
        val candidate = jobs.findNextForDispatch() ?: return
        val jobId = candidate.id ?: throw GenaiJobInvalidException()
        // Select without a lock, then always acquire document -> job locks.
        val document = documents.findLockedById(candidate.documentId) ?: return
        val job = jobs.findLockedById(jobId) ?: return
        val now = Instant.now()
        if (job.availableAt.isAfter(now)) return

        if (job.attempts >= properties.maxAttempts) {
            documents.update(job.documentId, document.copy(status = ProcessingStatus.FAILED))
            jobs.delete(jobId)

            return
        }
        val attemptId = UUID.randomUUID()
        jobs.update(
            job.copy(attemptId = attemptId, attempts = job.attempts + 1, availableAt = now.plus(properties.leaseDuration)),
        )
        publisher.publish(GenaiRequest(jobId, job.documentId, job.ocrContent, attemptId))
        logger.info("[GENAI] - ACTION: dispatchNext: jobId: {}, documentId: {}, attemptId: {}", jobId, job.documentId, attemptId)
    }

    private companion object {
        val logger = LoggerFactory.getLogger(GenaiDispatchServiceImpl::class.java)
    }
}
