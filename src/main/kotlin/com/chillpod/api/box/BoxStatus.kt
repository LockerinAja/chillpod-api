package com.chillpod.api.box

import java.time.Instant
import java.util.*

enum class BoxStatus { AVAILABLE, BOOKED, IN_USE, OFFLINE, DEACTIVATED, MAINTENANCE }

data class BoxStatusChanged(
    val locationId: UUID,
    val boxId: UUID,
    val oldStatus: BoxStatus,
    val newStatus: BoxStatus,
    val ts: Instant,
)

object BoxStatusCalculator {
    fun compute(
        adminState: BoxAdminState,
        online: Boolean,
        hasActiveBooking: Boolean,
        objectPresent: Boolean,
    ): BoxStatus = when {
        adminState == BoxAdminState.MAINTENANCE -> BoxStatus.MAINTENANCE
        adminState == BoxAdminState.DEACTIVATED -> BoxStatus.DEACTIVATED
        !online -> BoxStatus.OFFLINE
        !hasActiveBooking -> BoxStatus.AVAILABLE
        objectPresent -> BoxStatus.IN_USE
        else -> BoxStatus.BOOKED
    }
}