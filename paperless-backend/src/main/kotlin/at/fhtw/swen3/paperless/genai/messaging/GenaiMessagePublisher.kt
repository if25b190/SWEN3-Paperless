package at.fhtw.swen3.paperless.genai.messaging

import at.fhtw.swen3.paperless.genai.model.GenaiRequest

interface GenaiMessagePublisher {
    fun publish(request: GenaiRequest)
}
