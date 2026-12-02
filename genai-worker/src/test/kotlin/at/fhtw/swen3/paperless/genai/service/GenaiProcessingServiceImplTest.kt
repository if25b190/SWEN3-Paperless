package at.fhtw.swen3.paperless.genai.service

import at.fhtw.swen3.paperless.genai.engine.GenaiEngine
import at.fhtw.swen3.paperless.genai.engine.GenaiEngineException
import at.fhtw.swen3.paperless.genai.messaging.GenaiResultPublisher
import at.fhtw.swen3.paperless.genai.model.GenaiRequest
import at.fhtw.swen3.paperless.genai.model.GenaiResult
import at.fhtw.swen3.paperless.genai.model.GenaiResultStatus
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.doNothing
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.mockito.junit.jupiter.MockitoExtension
import java.util.UUID

@ExtendWith(MockitoExtension::class)
class GenaiProcessingServiceImplTest {
    @Mock lateinit var publisher: GenaiResultPublisher

    @Mock lateinit var engine: GenaiEngine

    @InjectMocks lateinit var service: GenaiProcessingServiceImpl

    private val request = GenaiRequest(
        UUID.randomUUID(),
        UUID.randomUUID(),
        "INVOICE #9821 Amount Due: 142.50 EUR",
        UUID.randomUUID(),
    )

    @Test
    fun started_then_summary_then_success_are_published_ok() {
        // given
        `when`(engine.summarize(request.extractedText)).thenReturn("Invoice #9821 for 142.50 EUR.")
        // when
        service.process(request)
        // then
        val order = inOrder(publisher, engine)
        order.verify(publisher).publish(result(GenaiResultStatus.STARTED))
        order.verify(engine).summarize(request.extractedText)
        order.verify(publisher).publish(result(GenaiResultStatus.SUCCEEDED, "Invoice #9821 for 142.50 EUR."))
    }

    @Test
    fun genai_failure_is_reported_for_backend_retry_ok() {
        // given
        `when`(engine.summarize(request.extractedText)).thenThrow(GenaiEngineException("upstream unavailable"))
        // when
        service.process(request)
        // then
        verify(publisher).publish(result(GenaiResultStatus.FAILED))
        verify(publisher, never()).publish(result(GenaiResultStatus.SUCCEEDED))
    }

    @Test
    fun started_publish_failure_prevents_work_ko() {
        // given
        val failure = IllegalStateException("broker unavailable")
        doThrow(failure).`when`(publisher).publish(result(GenaiResultStatus.STARTED))
        // when / then
        assertThatThrownBy { service.process(request) }.isSameAs(failure)
        verifyNoInteractions(engine)
    }

    @Test
    fun success_publish_failure_propagates_without_false_failure_result_ko() {
        // given
        `when`(engine.summarize(request.extractedText)).thenReturn("Summary")
        val failure = IllegalStateException("broker unavailable")
        doNothing().`when`(publisher).publish(result(GenaiResultStatus.STARTED))
        doThrow(failure).`when`(publisher).publish(result(GenaiResultStatus.SUCCEEDED, "Summary"))
        // when / then
        assertThatThrownBy { service.process(request) }.isSameAs(failure)
        verify(publisher, never()).publish(result(GenaiResultStatus.FAILED))
    }

    @Test
    fun failure_result_publish_failure_propagates_for_redelivery_ko() {
        // given
        `when`(engine.summarize(request.extractedText)).thenThrow(GenaiEngineException("api error"))
        val failure = IllegalStateException("broker unavailable")
        doNothing().`when`(publisher).publish(result(GenaiResultStatus.STARTED))
        doThrow(failure).`when`(publisher).publish(result(GenaiResultStatus.FAILED))
        // when / then
        assertThatThrownBy { service.process(request) }.isSameAs(failure)
    }

    private fun result(status: GenaiResultStatus, summary: String? = null) =
        GenaiResult(request.jobId, request.documentId, request.attemptId, status, summary)
}
