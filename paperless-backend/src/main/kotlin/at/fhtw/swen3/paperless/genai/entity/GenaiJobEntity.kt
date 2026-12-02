package at.fhtw.swen3.paperless.genai.entity

import at.fhtw.swen3.paperless.common.entity.AbstractEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "genai_jobs")
class GenaiJobEntity(
    @Column(nullable = false, unique = true)
    val documentId: UUID,
    @Column(nullable = false, columnDefinition = "TEXT")
    val ocrContent: String,
    var attemptId: UUID? = null,
    @Column(nullable = false)
    var attempts: Int = 0,
    @Column(nullable = false)
    var availableAt: Instant = Instant.now(),
) : AbstractEntity()
