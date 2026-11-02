package com.chillpod.api.command

import java.time.Instant
import java.util.*

data class CommandAcceptedResponse(val commandId: UUID)

data class BulkCommandAcceptedResponse(val commandIds: List<UUID>)

data class MaintenanceRequest(val enabled: Boolean)

data class CommandDto(
    val commandId: UUID,
    val type: CommandType,
    val boxId: UUID,
    val state: CommandState,
    val error: String?,
    val createdAt: Instant,
    val completedAt: Instant?,
)

fun CommandLog.toDto() = CommandDto(id!!, type, boxId, state, error, createdAt, completedAt)