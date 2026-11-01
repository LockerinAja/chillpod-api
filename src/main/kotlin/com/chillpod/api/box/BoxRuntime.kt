package com.chillpod.api.box

import com.chillpod.api.mqtt.ReadingMsg
import java.time.Instant
import java.util.*

class BoxRuntime(val boxId: UUID, val locationId: UUID, val hasCooler: Boolean) {
    @Volatile
    var adminState = BoxAdminState.AVAILABLE
    @Volatile
    var status = BoxStatus.OFFLINE
    @Volatile
    var currentBookingId: UUID? = null
    @Volatile
    var reading: ReadingMsg? = null
        private set
    @Volatile
    var objectPresent = false
        private set
    @Volatile
    var doorOpen = false
        private set

    private var objectTs: Instant = Instant.EPOCH
    private var doorTs: Instant = Instant.EPOCH

    var trackedBookingId: UUID? = null
    var deliveryOpenedAt: Instant? = null
    var deliveredAt: Instant? = null
    var doorOpenedSinceDelivery = false
    var doorOpenedSinceEnd = false

    @Synchronized
    fun applyReading(r: ReadingMsg) {
        val current = reading
        if (current == null || !r.ts.isBefore(current.ts)) reading = r
        setObject(r.objectPresent, r.ts)
        setDoor(r.doorOpen, r.ts)
    }

    @Synchronized
    fun setObject(present: Boolean, ts: Instant) {
        if (ts.isBefore(objectTs)) return
        objectTs = ts
        objectPresent = present
    }

    @Synchronized
    fun setDoor(open: Boolean, ts: Instant) {
        if (ts.isBefore(doorTs)) return
        doorTs = ts
        doorOpen = open
    }

    fun resetTracking(bookingId: UUID?) {
        trackedBookingId = bookingId
        deliveryOpenedAt = null
        deliveredAt = null
        doorOpenedSinceDelivery = false
        doorOpenedSinceEnd = false
    }
}