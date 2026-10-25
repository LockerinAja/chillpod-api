package com.chillpod.api.command

import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.*

enum class CommandType { UNLOCK, DEACTIVATE, ACTIVATE, MAINTENANCE, COOLER_OFF, RESET }

enum class CommandState { PENDING, SUCCESS, FAILED }

@Entity
@Table(name = "command_log")
class CommandLog(
    var boxId: UUID,
    var locationId: UUID,
    var userId: UUID,
    @Enumerated(EnumType.STRING)
    var type: CommandType,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    var params: Map<String, Any?>? = null,
    @Enumerated(EnumType.STRING)
    var state: CommandState = CommandState.PENDING,
    var error: String? = null,
    var createdAt: Instant = Instant.now(),
    var completedAt: Instant? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
}

interface CommandLogRepository : JpaRepository<CommandLog, UUID> {
    fun findAllByBoxIdOrderByCreatedAtDesc(boxId: UUID): List<CommandLog>
}
