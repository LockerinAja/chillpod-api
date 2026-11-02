package com.chillpod.api.box

import com.chillpod.api.mqtt.ReadingMsg
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant
import java.util.*
import java.util.concurrent.ConcurrentHashMap

data class BoxRuntimeView(
    val boxId: UUID,
    val locationId: UUID,
    val status: BoxStatus,
    val online: Boolean,
    val reading: ReadingMsg?,
    val lastSeen: Instant,
    val currentBookingId: UUID?,
)

@Component
class BoxRuntimeRegistry(
    private val jdbc: JdbcTemplate,
    private val boxRepository: BoxRepository,
) {
    class LocationRuntime(val id: UUID, val partnerUserId: UUID?) {
        val boxes = ConcurrentHashMap<UUID, BoxRuntime>()

        @Volatile
        var online = false

        @Volatile
        var lastSeen: Instant = Instant.EPOCH
    }

    private val locations = ConcurrentHashMap<UUID, LocationRuntime>()

    fun location(locId: UUID): LocationRuntime =
        locations[locId] ?: load(locId).let { locations.putIfAbsent(locId, it) ?: it }

    fun box(locId: UUID, boxId: UUID): BoxRuntime? {
        val loc = location(locId)
        loc.boxes[boxId]?.let { return it }
        addBoxes(loc)
        return loc.boxes[boxId]
    }

    fun view(locId: UUID, boxId: UUID): BoxRuntimeView? {
        val loc = location(locId)
        val rt = box(locId, boxId) ?: return null
        return BoxRuntimeView(boxId, locId, rt.status, loc.online, rt.reading, loc.lastSeen, rt.currentBookingId)
    }

    fun staleLocations(now: Instant, maxAge: Duration): List<UUID> =
        locations.values.filter { it.online && Duration.between(it.lastSeen, now) > maxAge }.map { it.id }

    fun onlineViews(): List<BoxRuntimeView> =
        locations.values.filter { it.online }.flatMap { loc ->
            loc.boxes.values.map { rt ->
                BoxRuntimeView(rt.boxId, loc.id, rt.status, true, rt.reading, loc.lastSeen, rt.currentBookingId)
            }
        }.filter { it.reading != null }

    fun onlineLocationIds(): List<UUID> = locations.values.filter { it.online }.map { it.id }

    private fun load(locId: UUID): LocationRuntime {
        val partner = jdbc.queryForObject(
            "SELECT partner_user_id FROM locations WHERE id = ?", UUID::class.java, locId,
        )
        return LocationRuntime(locId, partner).also { addBoxes(it) }
    }

    private fun addBoxes(loc: LocationRuntime) {
        boxRepository.findAllByLocationId(loc.id).forEach { box ->
            loc.boxes.putIfAbsent(
                box.id!!,
                BoxRuntime(box.id!!, loc.id, box.hasCooler).also { it.adminState = box.adminState },
            )
        }
    }
}