package com.chillpod.api.mqtt

import com.chillpod.api.command.CommandType
import java.time.Instant
import java.util.*

const val CONTRACT_VERSION = 1

enum class DeviceEventType {
    PIN_USED, DOOR_OPENED, DOOR_CLOSED, OBJECT_APPEARED, OBJECT_REMOVED, THERMAL_CUTOFF, KEYPAD_LOCKOUT, UNKNOWN;

    companion object {
        fun fromWire(value: String): DeviceEventType =
            entries.firstOrNull { it != UNKNOWN && it.name.lowercase() == value } ?: UNKNOWN
    }
}

sealed interface InboundMsg {
    val v: Int
}

data class StatusMsg(
    override val v: Int,
    val state: String,
    val ts: Instant? = null,
    val fw: String? = null,
    val boxCount: Int? = null,
) : InboundMsg

data class ReadingMsg(
    override val v: Int,
    val ts: Instant,
    val temperatureC: Double? = null,
    val humidityPct: Double? = null,
    val objectPresent: Boolean,
    val doorOpen: Boolean,
    val locked: Boolean,
    val coolerOn: Boolean,
) : InboundMsg

data class EventDataMsg(
    val pinId: UUID? = null,
    val pinType: String? = null,
    val reason: String? = null,
    val until: Instant? = null,
    val failedAttempts: Int? = null,
)

data class EventMsg(
    override val v: Int,
    val eventId: UUID,
    val ts: Instant,
    val type: String,
    val queued: Boolean = false,
    val data: EventDataMsg? = null,
) : InboundMsg

data class CommandResultMsg(
    override val v: Int,
    val commandId: UUID,
    val boxId: UUID,
    val ok: Boolean,
    val error: String? = null,
    val ts: Instant,
) : InboundMsg

data class PongMsg(
    override val v: Int,
    val pingId: UUID,
    val ts: Instant,
) : InboundMsg

data class CommandMsg(
    val v: Int = CONTRACT_VERSION,
    val commandId: UUID,
    val boxId: UUID,
    val type: CommandType,
    val issuedAt: Instant,
    val expiresAt: Instant,
)

data class BoxFlagMsg(
    val boxId: UUID,
    val enabled: Boolean,
    val cooling: Boolean,
)

data class PinMsg(
    val pinId: UUID,
    val boxId: UUID,
    val type: String,
    val salt: String,
    val hash: String,
    val validFrom: Instant,
    val validTo: Instant,
    val singleUse: Boolean,
)

data class PinListMsg(
    val v: Int = CONTRACT_VERSION,
    val generatedAt: Instant,
    val revision: Long,
    val box: List<BoxFlagMsg>,
    val pin: List<PinMsg>,
)

data class PingMsg(
    val v: Int = CONTRACT_VERSION,
    val pingId: UUID,
    val ts: Instant,
)
