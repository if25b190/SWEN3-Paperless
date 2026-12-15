package at.fhtw.swen3.paperless.schedule.exception

enum class AppErrorMessage(val title: String, val detail: String) {
    ACCESS_LOG_PARSE_FAILED("Bad Request", "The access log file could not be parsed."),
    ACCESS_LOG_HISTORY_WRITE_FAILED("Internal Server Error", "The access log history could not be written."),
    INTERNAL_SERVER_ERROR("Internal Server Error", "An unexpected error occurred."),
}
