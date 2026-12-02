package at.fhtw.swen3.paperless.genai.exception

class InternalServerException(cause: Throwable? = null) : AppException(AppErrorMessage.INTERNAL_SERVER_ERROR, cause)
