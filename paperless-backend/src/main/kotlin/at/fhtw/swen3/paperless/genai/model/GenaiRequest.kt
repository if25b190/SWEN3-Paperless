package at.fhtw.swen3.paperless.genai.model

import java.util.UUID

data class GenaiRequest(
    val jobId: UUID,
    val documentId: UUID,
    val extractedText: String,
    val attemptId: UUID,
)
