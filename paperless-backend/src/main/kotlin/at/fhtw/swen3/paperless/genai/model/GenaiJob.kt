package at.fhtw.swen3.paperless.genai.model

import java.time.Instant
import java.util.UUID

data class GenaiJob(
    val id: UUID?,
    val documentId: UUID,
    val ocrContent: String,
    val attemptId: UUID? = null,
    val attempts: Int = 0,
    val availableAt: Instant = Instant.EPOCH,
)
