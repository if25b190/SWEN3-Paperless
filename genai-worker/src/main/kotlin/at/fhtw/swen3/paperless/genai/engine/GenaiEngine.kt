package at.fhtw.swen3.paperless.genai.engine

interface GenaiEngine {
    fun summarize(text: String): String
}
