package at.fhtw.swen3.paperless.genai.persistence

import at.fhtw.swen3.paperless.genai.model.GenaiJob
import java.util.UUID

interface GenaiJobPersistence {
    fun enqueue(job: GenaiJob)
    fun findNextForDispatch(): GenaiJob?
    fun findLockedById(id: UUID): GenaiJob?
    fun update(job: GenaiJob)
    fun delete(id: UUID)
}
