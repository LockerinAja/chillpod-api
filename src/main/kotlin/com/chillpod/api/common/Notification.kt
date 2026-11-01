package com.chillpod.api.common

import java.time.Instant
import java.util.*

enum class NotificationType { DELIVERY_DETECTED, BOOKING_OVERDUE, BOX_OFFLINE }

data class Notification(
    val recipientUserId: UUID,
    val type: NotificationType,
    val locationId: UUID,
    val boxId: UUID?,
    val bookingId: UUID?,
    val ts: Instant,
)