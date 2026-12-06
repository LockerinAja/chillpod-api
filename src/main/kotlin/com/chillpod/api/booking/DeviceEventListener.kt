package com.chillpod.api.booking

import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.box.BoxStatusService
import com.chillpod.api.mqtt.BoxEventReceived
import com.chillpod.api.mqtt.DeviceEventType
import com.chillpod.api.mqtt.DeviceStatusReceived
import com.chillpod.api.mqtt.ReadingReceived
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.time.Clock

@Component
class DeviceEventListener(
    private val registry: BoxRuntimeRegistry,
    private val status: BoxStatusService,
    private val machine: BookingStateMachine,
    private val clock: Clock,
) {
    @EventListener
    fun onStatus(e: DeviceStatusReceived) {
        if (e.online) status.markOnline(e.locId) else status.markOffline(e.locId)
    }

    @EventListener
    fun onReading(e: ReadingReceived) {
        val loc = registry.location(e.locId)
        val rt = registry.box(e.locId, e.boxId)
        val before = rt?.objectPresent
        rt?.applyReading(e.reading)
        loc.lastSeen = clock.instant()
        if (!loc.online) status.markOnline(e.locId)
        if (rt != null && rt.objectPresent != before) machine.syncObject(e.locId)
    }

    @EventListener
    fun onBoxEvent(e: BoxEventReceived) {
        when (e.type) {
            DeviceEventType.PIN_USED -> machine.onPinUsed(e.locId, e.boxId, e.data?.pinId, e.ts)
            DeviceEventType.OBJECT_APPEARED -> machine.onObjectAppeared(e.locId, e.boxId, e.ts)
            DeviceEventType.OBJECT_REMOVED -> machine.onObjectRemoved(e.locId, e.boxId, e.ts)
            DeviceEventType.DOOR_OPENED -> machine.onDoorOpened(e.locId, e.boxId, e.ts)
            DeviceEventType.DOOR_CLOSED -> machine.onDoorClosed(e.locId, e.boxId, e.ts)
            else -> Unit
        }
    }
}