package com.chillpod.api.pin

import com.chillpod.api.booking.BookingMode
import com.chillpod.api.booking.BookingRepository
import com.chillpod.api.booking.BookingStatus
import com.chillpod.api.box.BoxAdminState
import com.chillpod.api.box.BoxRepository
import com.chillpod.api.box.LocationRepository
import com.chillpod.api.mqtt.BoxFlagMsg
import com.chillpod.api.mqtt.MqttConnected
import com.chillpod.api.mqtt.MqttPublisher
import com.chillpod.api.mqtt.PinMsg
import org.slf4j.LoggerFactory
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import java.time.Instant
import java.util.*

@Component
class PinListPublisher(
    private val pinRepository: PinRepository,
    private val boxRepository: BoxRepository,
    private val bookingRepository: BookingRepository,
    private val locationRepository: LocationRepository,
    private val mqttPublisher: MqttPublisher,
) {
    private val log = LoggerFactory.getLogger(PinListPublisher::class.java)

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun onChanged(event: PinListChanged) = publish(event.locationId)

    @EventListener
    fun onConnected(event: MqttConnected) {
        Thread.startVirtualThread {
            locationRepository.findAll().forEach { publish(it.id!!) }
        }
    }

    @Synchronized
    private fun publish(locationId: UUID) {
        val now = Instant.now()
        val pins = pinRepository.findActiveByLocationId(locationId, now).map {
            PinMsg(
                pinId = it.id!!,
                boxId = it.boxId,
                type = it.type.name.lowercase(),
                salt = it.salt,
                hash = it.hash,
                validFrom = it.validFrom,
                validTo = it.validTo,
                singleUse = it.type == PinType.DELIVERY,
            )
        }
        val cooling = bookingRepository.findAllByLocationIdAndStatusIn(locationId, COOLING_STATUSES)
            .filter {
                it.mode == BookingMode.COOLING && !it.coolerSuppressed &&
                        !now.isBefore(it.startTime) && now.isBefore(it.endTime)
            }
            .map { it.boxId }
            .toSet()
        val boxes = boxRepository.findAllByLocationId(locationId).map {
            BoxFlagMsg(
                boxId = it.id!!,
                enabled = it.adminState != BoxAdminState.DEACTIVATED,
                cooling = it.id in cooling,
            )
        }
        mqttPublisher.publishConfig(locationId, boxes, pins).whenComplete { _, error ->
            if (error != null) log.warn("pin list publish failed for {}", locationId, error)
        }
    }

    private companion object {
        val COOLING_STATUSES = listOf(BookingStatus.BOOKED, BookingStatus.IN_USE, BookingStatus.DELIVERED)
    }
}