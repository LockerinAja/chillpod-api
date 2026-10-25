package com.chillpod.api.mqtt

import java.time.Instant
import java.util.*

object MqttConnected

data class DeviceStatusReceived(
    val locId: UUID,
    val online: Boolean,
    val ts: Instant,
)

data class ReadingReceived(
    val locId: UUID,
    val boxId: UUID,
    val reading: ReadingMsg,
)

data class BoxEventReceived(
    val locId: UUID,
    val boxId: UUID,
    val eventId: UUID,
    val type: DeviceEventType,
    val ts: Instant,
    val queued: Boolean,
    val data: EventDataMsg?,
)

data class LocationEventReceived(
    val locId: UUID,
    val eventId: UUID,
    val type: DeviceEventType,
    val ts: Instant,
    val queued: Boolean,
    val data: EventDataMsg?,
)

data class CommandResultReceived(
    val locId: UUID,
    val boxId: UUID,
    val commandId: UUID,
    val ok: Boolean,
    val error: String?,
    val ts: Instant,
)

data class PongReceived(
    val locId: UUID,
    val pingId: UUID,
    val ts: Instant,
)
