package at.fhtw.swen3.paperless.genai.exception

class GenaiPublishException(cause: Throwable? = null) : AppException(AppErrorMessage.GENAI_PUBLISH_FAILED, cause)
