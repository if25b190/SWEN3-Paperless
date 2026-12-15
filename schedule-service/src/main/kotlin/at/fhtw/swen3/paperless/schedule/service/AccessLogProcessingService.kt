package at.fhtw.swen3.paperless.schedule.service

import at.fhtw.swen3.paperless.schedule.model.AccessLogRunSummary

interface AccessLogProcessingService {
    fun processPendingLogs(): AccessLogRunSummary
}
