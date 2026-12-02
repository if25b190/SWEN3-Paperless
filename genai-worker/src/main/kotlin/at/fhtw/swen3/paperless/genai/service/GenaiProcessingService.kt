package at.fhtw.swen3.paperless.genai.service

import at.fhtw.swen3.paperless.genai.model.GenaiRequest

interface GenaiProcessingService {
    fun process(request: GenaiRequest)
}
