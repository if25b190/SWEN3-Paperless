package at.fhtw.swen3.paperless.ocr.exception

class DocumentFilePersistenceException(cause: Throwable) : AppException(AppErrorMessage.OCR_STORAGE_FAILED, cause)
