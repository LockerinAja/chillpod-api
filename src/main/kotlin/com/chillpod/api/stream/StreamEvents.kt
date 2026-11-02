package com.chillpod.api.stream

import com.chillpod.api.booking.BookingStatus
import com.chillpod.api.box.BoxStatus
import com.chillpod.api.command.CommandState
import com.chillpod.api.command.CommandType
import com.chillpod.api.common.NotificationType
import com.chillpod.api.mqtt.ReadingMsg
import java.time.Instant
import java.util.*

data class ReadingEvent(
    val boxId: UUID,
    val locationId: UUID,
    val ts: Instant,
    val temperatureC: Float?,
    val humidityPct: Float?,
    val objectPresent: Boolean,
    val doorOpen: Boolean,
    val locked: Boolean,
    val coolerOn: Boolean,
)

data class BoxStatusEvent(val locationId: UUID, val boxId: UUID, val status: BoxStatus, val ts: Instant)

data class BookingStatusEvent(
    val bookingId: UUID,
    val boxId: UUID,
    val locationId: UUID,
    val status: BookingStatus,
    val ts: Instant,
)

data class NotificationEvent(
    val type: NotificationType,
    val locationId: UUID,
    val boxId: UUID?,
    val bookingId: UUID?,
    val ts: Instant,
)

data class CommandResultEvent(
    val commandId: UUID,
    val type: CommandType,
    val boxId: UUID,
    val state: CommandState,
    val error: String?,
    val ts: Instant,
)

fun ReadingMsg.toEvent(boxId: UUID, locationId: UUID) =
    ReadingEvent(boxId, locationId, ts, temperatureC, humidityPct, objectPresent, doorOpen, locked, coolerOn)