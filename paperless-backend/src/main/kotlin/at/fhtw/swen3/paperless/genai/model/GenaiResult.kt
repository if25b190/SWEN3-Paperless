package at.fhtw.swen3.paperless.genai.model

import java.util.UUID

data class GenaiResult(
    val jobId: UUID,
    val documentId: UUID,
    val attemptId: UUID,
    val status: GenaiResultStatus,
    val summary: String? = null,
)

enum class GenaiResultStatus { STARTED, SUCCEEDED, FAILED }
