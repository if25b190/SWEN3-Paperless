package at.fhtw.swen3.paperless.genai.engine

import at.fhtw.swen3.paperless.genai.config.GenaiWorkerProperties
import at.fhtw.swen3.paperless.genai.exception.InternalServerException
import com.sun.net.httpserver.HttpServer
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class MistralGenaiEngineTest {
    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    @BeforeEach
    fun start_server() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @AfterEach
    fun stop_server() {
        server.stop(0)
    }

    @Test
    fun summarize_sends_prompt_and_returns_trimmed_summary_ok() {
        // given
        val authHeader = AtomicReference<String?>()
        val requestBody = AtomicReference<String>()
        server.createContext("/v1/chat/completions") { exchange ->
            authHeader.set(exchange.requestHeaders.getFirst("Authorization"))
            requestBody.set(String(exchange.requestBody.readAllBytes(), StandardCharsets.UTF_8))
            val body = """
                {
                  "id": "cmpl-test",
                  "object": "chat.completion",
                  "created": 1700000000,
                  "model": "mistral-small-latest",
                  "choices": [
                    {
                      "index": 0,
                      "message": {
                        "role": "assistant",
                        "content": "  Invoice #9821 for 142.50 EUR.  "
                      },
                      "finish_reason": "stop"
                    }
                  ],
                  "usage": {
                    "prompt_tokens": 12,
                    "completion_tokens": 8,
                    "total_tokens": 20
                  }
                }
            """.trimIndent().toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        val engine = MistralGenaiEngine(GenaiWorkerProperties(apiKey = "test-key", baseUrl = baseUrl))

        // when
        val summary = engine.summarize("INVOICE #9821 Amount Due: 142.50 EUR")

        // then
        assertThat(summary).isEqualTo("Invoice #9821 for 142.50 EUR.")
        assertThat(authHeader.get()).isEqualTo("Bearer test-key")
        assertThat(requestBody.get()).contains("INVOICE #9821 Amount Due: 142.50 EUR")
    }

    @Test
    fun blank_text_returns_empty_summary_without_calling_api_ok() {
        // given
        val calls = AtomicInteger(0)
        server.createContext("/v1/chat/completions") { exchange ->
            calls.incrementAndGet()
            exchange.sendResponseHeaders(500, -1)
        }
        val engine = MistralGenaiEngine(GenaiWorkerProperties(apiKey = "", baseUrl = baseUrl))

        // when
        val summary = engine.summarize("   \n\t ")

        // then
        assertThat(summary).isEmpty()
        assertThat(calls.get()).isZero()
    }

    @Test
    fun missing_api_key_throws_internal_server_exception_ko() {
        // given
        val engine = MistralGenaiEngine(GenaiWorkerProperties(apiKey = " ", baseUrl = baseUrl))

        // when / then
        assertThatThrownBy { engine.summarize("Invoice text") }
            .isInstanceOf(InternalServerException::class.java)
    }

    @Test
    fun upstream_http_error_throws_internal_server_exception_ko() {
        // given
        server.createContext("/v1/chat/completions") { exchange ->
            val body = """{"message":"unauthorized"}""".toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(401, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        val engine = MistralGenaiEngine(GenaiWorkerProperties(apiKey = "bad-key", baseUrl = baseUrl))

        // when / then
        assertThatThrownBy { engine.summarize("Invoice text") }
            .isInstanceOf(InternalServerException::class.java)
            .hasCauseInstanceOf(Exception::class.java)
    }

    @Test
    fun long_input_is_truncated_to_max_characters_ok() {
        // given
        val requestBody = AtomicReference<String>()
        server.createContext("/v1/chat/completions") { exchange ->
            requestBody.set(String(exchange.requestBody.readAllBytes(), StandardCharsets.UTF_8))
            val body = """
                {
                  "id": "cmpl-trunc",
                  "object": "chat.completion",
                  "created": 1700000000,
                  "model": "mistral-small-latest",
                  "choices": [
                    {
                      "index": 0,
                      "message": {
                        "role": "assistant",
                        "content": "Truncated summary."
                      },
                      "finish_reason": "stop"
                    }
                  ],
                  "usage": {
                    "prompt_tokens": 5,
                    "completion_tokens": 3,
                    "total_tokens": 8
                  }
                }
            """.trimIndent().toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        val engine = MistralGenaiEngine(
            GenaiWorkerProperties(apiKey = "test-key", baseUrl = baseUrl, maxInputCharacters = 10),
        )

        // when
        val summary = engine.summarize("ABCDEFGHIJ1234567890")

        // then
        assertThat(summary).isEqualTo("Truncated summary.")
        assertThat(requestBody.get()).contains("ABCDEFGHIJ")
        assertThat(requestBody.get()).doesNotContain("1234567890")
    }
}
