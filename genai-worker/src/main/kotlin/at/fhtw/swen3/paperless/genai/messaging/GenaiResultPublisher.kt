package at.fhtw.swen3.paperless.genai.messaging

import at.fhtw.swen3.paperless.genai.model.GenaiResult

interface GenaiResultPublisher {
    fun publish(result: GenaiResult)
}
