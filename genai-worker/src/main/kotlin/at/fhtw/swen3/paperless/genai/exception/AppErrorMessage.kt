package at.fhtw.swen3.paperless.genai.exception

import org.springframework.http.HttpStatus

enum class AppErrorMessage(val status: HttpStatus, val title: String, val detail: String) {
    GENAI_JOB_INVALID(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "Internal Server Error",
        "The GenAI job is in an invalid state.",
    ),
    GENAI_PUBLISH_FAILED(
        HttpStatus.SERVICE_UNAVAILABLE,
        "Service Unavailable",
        "The GenAI message could not be published to the broker.",
    ),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", "An unexpected error occurred."),
}
