package at.fhtw.swen3.paperless.schedule.exception

class AccessLogParseException(cause: Throwable? = null) :
    AppException(AppErrorMessage.ACCESS_LOG_PARSE_FAILED, cause)
