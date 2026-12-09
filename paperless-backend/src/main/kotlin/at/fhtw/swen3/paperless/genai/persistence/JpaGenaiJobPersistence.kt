package at.fhtw.swen3.paperless.genai.persistence

import at.fhtw.swen3.paperless.genai.model.GenaiJob
import at.fhtw.swen3.paperless.genai.persistence.mapper.GenaiJobEntityMapper
import at.fhtw.swen3.paperless.genai.persistence.repository.GenaiJobRepository
import jakarta.persistence.EntityManager
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Repository
class JpaGenaiJobPersistence(
    private val repository: GenaiJobRepository,
    private val mapper: GenaiJobEntityMapper,
    private val entityManager: EntityManager,
) : GenaiJobPersistence {
    override fun enqueue(job: GenaiJob) {
        repository.saveAndFlush(mapper.toEntity(job))
    }

    override fun findNextForDispatch(): GenaiJob? {
        val entity = repository.findByAvailableAtLessThanEqualOrderByCreatedAtAsc(Instant.now(), PageRequest.of(0, 1))
            .firstOrNull() ?: return null
        val candidate = mapper.toModel(entity)
        // Another dispatcher may change this row while we wait for the document lock.
        entityManager.detach(entity)

        return candidate
    }

    override fun findLockedById(id: UUID): GenaiJob? {
        val entity = repository.findLockedById(id) ?: return null
        entityManager.refresh(entity)

        return mapper.toModel(entity)
    }

    override fun update(job: GenaiJob) {
        val entity = requireNotNull(repository.findLockedById(requireNotNull(job.id)))
        entity.attemptId = job.attemptId
        entity.attempts = job.attempts
        entity.availableAt = job.availableAt
        repository.flush()
    }

    override fun delete(id: UUID) {
        repository.deleteById(id)
        repository.flush()
    }
}
