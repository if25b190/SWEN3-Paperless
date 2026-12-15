package at.fhtw.swen3.paperless.schedule.persistence.repository

import at.fhtw.swen3.paperless.schedule.entity.AccessLogHistoryEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface AccessLogHistoryRepository : JpaRepository<AccessLogHistoryEntity, UUID>
