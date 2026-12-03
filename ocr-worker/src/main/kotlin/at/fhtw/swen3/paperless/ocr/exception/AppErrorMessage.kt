package at.fhtw.swen3.paperless.ocr.exception

import org.springframework.http.HttpStatus

enum class AppErrorMessage(val status: HttpStatus, val title: String, val detail: String) {
    OCR_ENGINE_FAILED(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "Internal Server Error",
        "The OCR text extraction failed.",
    ),
    OCR_SOURCE_MISSING(HttpStatus.NOT_FOUND, "Not Found", "The OCR source file is missing."),
    OCR_STORAGE_FAILED(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "Internal Server Error",
        "The document file storage operation failed.",
    ),
    OCR_PUBLISH_FAILED(
        HttpStatus.SERVICE_UNAVAILABLE,
        "Service Unavailable",
        "The OCR message could not be published to the broker.",
    ),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", "An unexpected error occurred."),
}
