package com.chillpod.api.mqtt

import java.util.*

object Topics {
    const val ROOT = "locker"

    const val STATUS_FILTER = "$ROOT/+/status"
    const val READING_FILTER = "$ROOT/+/box/+/reading"
    const val BOX_EVENT_FILTER = "$ROOT/+/box/+/event"
    const val LOCATION_EVENT_FILTER = "$ROOT/+/event"
    const val COMMAND_RESULT_FILTER = "$ROOT/+/command-result"
    const val PONG_FILTER = "$ROOT/+/pong"

    val RELIABLE_FILTERS = listOf(
        STATUS_FILTER,
        BOX_EVENT_FILTER,
        LOCATION_EVENT_FILTER,
        COMMAND_RESULT_FILTER,
        PONG_FILTER,
    )

    fun command(locId: UUID) = "$ROOT/$locId/command"

    fun config(locId: UUID) = "$ROOT/$locId/config"

    fun ping(locId: UUID) = "$ROOT/$locId/ping"
}
