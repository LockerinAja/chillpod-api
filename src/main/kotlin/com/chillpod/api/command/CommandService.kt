package com.chillpod.api.command

import com.chillpod.api.booking.*
import com.chillpod.api.box.BoxRepository
import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.common.*
import com.chillpod.api.mqtt.MqttPublisher
import com.chillpod.api.security.CurrentUser
import com.chillpod.api.security.LocationAccessGuard
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.*

@Service
class CommandService(
    private val logs: CommandLogRepository,
    private val bookings: BookingRepository,
    private val boxes: BoxRepository,
    private val registry: BoxRuntimeRegistry,
    private val publisher: MqttPublisher,
    private val handler: CommandResultHandler,
    private val stateMachine: BookingStateMachine,
    private val guard: LocationAccessGuard,
    private val clock: Clock,
) {
    fun unlockBooking(userId: UUID, bookingId: UUID): UUID {
        val booking = startedBooking(userId, bookingId)
        return issue(userId, booking.locationId, booking.boxId, CommandType.UNLOCK)
    }

    fun coolerOffBooking(userId: UUID, bookingId: UUID): UUID {
        val booking = startedBooking(userId, bookingId)
        requireCoolingWindow(booking)
        return applyState(userId, booking.locationId, booking.boxId, CommandType.COOLER_OFF)
    }

    fun partnerCoolerOff(user: CurrentUser, boxId: UUID): UUID {
        guard.requireBox(user, boxId)
        val box = boxes.findById(boxId).orElseThrow { NotFoundException() }
        return applyState(user.id, box.locationId, boxId, CommandType.COOLER_OFF)
    }

    fun coolerOnBooking(userId: UUID, bookingId: UUID): UUID {
        val booking = startedBooking(userId, bookingId)
        requireCoolingWindow(booking)
        return applyState(userId, booking.locationId, booking.boxId, CommandType.COOLER_ON)
    }

    fun partnerCoolerOn(user: CurrentUser, boxId: UUID): UUID {
        guard.requireBox(user, boxId)
        val box = boxes.findById(boxId).orElseThrow { NotFoundException() }
        return applyState(user.id, box.locationId, boxId, CommandType.COOLER_ON)
    }

    private fun applyState(userId: UUID, locationId: UUID, boxId: UUID, type: CommandType): UUID {
        if (!registry.location(locationId).online) throw DeviceOfflineException()
        val id = logs.saveAndFlush(CommandLog(boxId, locationId, userId, type)).id!!
        handler.complete(id, true, null)
        return id
    }

    private fun requireCoolingWindow(booking: Booking) {
        if (booking.mode != BookingMode.COOLING || !clock.instant().isBefore(booking.endTime)) {
            throw ApiException(ErrorCode.VALIDATION_ERROR, "Cooler can only be switched during a Cooling booking")
        }
    }

    fun partnerCommand(user: CurrentUser, boxId: UUID, type: CommandType): UUID {
        guard.requireBox(user, boxId)
        val box = boxes.findById(boxId).orElseThrow { NotFoundException() }
        return issue(user.id, box.locationId, boxId, type)
    }

    fun deactivateAll(user: CurrentUser, locationId: UUID): List<UUID> {
        guard.requireLocation(user, locationId)
        return boxes.findAllByLocationId(locationId).map {
            issue(user.id, locationId, it.id!!, CommandType.DEACTIVATE)
        }
    }

    fun reset(user: CurrentUser, boxId: UUID): UUID {
        guard.requireBox(user, boxId)
        val box = boxes.findById(boxId).orElseThrow { NotFoundException() }
        val id = logs.saveAndFlush(CommandLog(boxId, box.locationId, user.id, CommandType.RESET)).id!!
        val done = stateMachine.forceComplete(box.locationId, boxId)
        handler.complete(id, done, if (done) null else "no_active_booking")
        return id
    }

    fun get(userId: UUID, commandId: UUID): CommandDto =
        logs.findById(commandId).filter { it.userId == userId }.orElseThrow { NotFoundException() }.toDto()

    private fun issue(userId: UUID, locationId: UUID, boxId: UUID, type: CommandType): UUID {
        if (!registry.location(locationId).online) throw DeviceOfflineException()
        val id = logs.saveAndFlush(CommandLog(boxId, locationId, userId, type)).id!!
        publisher.publishCommand(locationId, id, boxId, type).whenComplete { _, error ->
            if (error != null) handler.complete(id, false, "publish_failed")
        }
        return id
    }

    private fun startedBooking(userId: UUID, bookingId: UUID): Booking {
        val booking = bookings.findByIdAndUserId(bookingId, userId) ?: throw NotFoundException()
        if (booking.status !in ACTIVE_BOOKING_STATUSES) throw BookingEndedException()
        if (booking.startTime.isAfter(clock.instant())) throw ForbiddenException("Booking has not started")
        return booking
    }
}