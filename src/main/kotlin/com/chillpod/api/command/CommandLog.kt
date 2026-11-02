package com.chillpod.api.command

import com.chillpod.api.common.LowercaseEnumConverter
import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.*

enum class CommandType {
    UNLOCK, DEACTIVATE, ACTIVATE, MAINTENANCE_ON, MAINTENANCE_OFF, COOLER_OFF, RESET;

    @JsonValue
    fun toWire(): String = name.lowercase()
}

@Converter(autoApply = true)
class CommandTypeConverter : LowercaseEnumConverter<CommandType>(CommandType::class.java)

enum class CommandState { PENDING, SUCCESS, FAILED }

@Converter(autoApply = true)
class CommandStateConverter : LowercaseEnumConverter<CommandState>(CommandState::class.java)

@Entity
@Table(name = "command_log")
class CommandLog(
    var boxId: UUID,
    var locationId: UUID,
    var userId: UUID,
    var type: CommandType,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    var params: Map<String, Any?>? = null,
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
    fun findAllByStateAndCreatedAtBefore(state: CommandState, cutoff: Instant): List<CommandLog>
}
