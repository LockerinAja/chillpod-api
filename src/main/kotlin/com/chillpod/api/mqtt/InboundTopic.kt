package com.chillpod.api.mqtt

import java.util.*

sealed interface InboundTopic {
    val locId: UUID

    data class Status(override val locId: UUID) : InboundTopic
    data class Reading(override val locId: UUID, val boxId: UUID) : InboundTopic
    data class BoxEvent(override val locId: UUID, val boxId: UUID) : InboundTopic
    data class LocationEvent(override val locId: UUID) : InboundTopic
    data class CommandResult(override val locId: UUID) : InboundTopic
    data class Pong(override val locId: UUID) : InboundTopic

    companion object {
        fun parse(topic: String): InboundTopic? {
            val parts = topic.split('/')
            if (parts.size < 3 || parts[0] != Topics.ROOT) return null
            val locId = parts[1].toUuidOrNull() ?: return null
            return when (parts.size) {
                3 -> when (parts[2]) {
                    "status" -> Status(locId)
                    "event" -> LocationEvent(locId)
                    "command-result" -> CommandResult(locId)
                    "pong" -> Pong(locId)
                    else -> null
                }

                5 if parts[2] == "box" -> {
                    val boxId = parts[3].toUuidOrNull() ?: return null
                    when (parts[4]) {
                        "reading" -> Reading(locId, boxId)
                        "event" -> BoxEvent(locId, boxId)
                        else -> null
                    }
                }

                else -> null
            }
        }
    }
}

private fun String.toUuidOrNull(): UUID? =
    runCatching { UUID.fromString(this) }.getOrNull()?.takeIf { it.toString() == this }
