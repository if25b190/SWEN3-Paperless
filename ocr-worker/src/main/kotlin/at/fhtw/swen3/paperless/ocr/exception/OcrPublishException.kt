package at.fhtw.swen3.paperless.ocr.exception

class OcrPublishException(cause: Throwable? = null) : AppException(AppErrorMessage.OCR_PUBLISH_FAILED, cause)
