package at.fhtw.swen3.paperless.ocr.exception

class OcrEngineException(cause: Throwable? = null) : AppException(AppErrorMessage.OCR_ENGINE_FAILED, cause)
