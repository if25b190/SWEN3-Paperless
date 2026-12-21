package at.fhtw.swen3.paperless.schedule.entity

import at.fhtw.swen3.paperless.common.entity.AbstractEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "access_log_history")
class AccessLogHistoryEntity(
    @Column(nullable = false)
    val sourceFile: String,
    @Column(nullable = false)
    val username: String,
    @Column(nullable = false, length = 100)
    val action: String,
    val resource: String?,
    val ipAddress: String?,
    @Column(nullable = false)
    val loggedAt: Instant,
    @Column(nullable = false)
    val processedAt: Instant,
) : AbstractEntity()
