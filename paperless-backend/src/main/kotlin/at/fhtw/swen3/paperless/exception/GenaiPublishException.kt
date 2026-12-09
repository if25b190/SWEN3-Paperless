package at.fhtw.swen3.paperless.exception

class GenaiPublishException(cause: Throwable? = null) : AppException(AppErrorMessage.GENAI_PUBLISH_FAILED, cause)
