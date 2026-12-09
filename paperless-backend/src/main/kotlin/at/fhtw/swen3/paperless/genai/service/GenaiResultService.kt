package at.fhtw.swen3.paperless.genai.service

import at.fhtw.swen3.paperless.genai.model.GenaiResult

interface GenaiResultService {
    fun apply(result: GenaiResult)
}
