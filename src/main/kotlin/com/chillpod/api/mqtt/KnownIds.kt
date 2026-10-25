package com.chillpod.api.mqtt

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant
import java.util.*

@Component
class KnownIds(private val jdbc: JdbcTemplate) {

    private class Snapshot(
        val boxesByLocation: Map<UUID, Set<UUID>>,
        val loadedAt: Instant,
    )

    @Volatile
    private var snapshot: Snapshot? = null

    fun isKnown(locId: UUID, boxId: UUID? = null): Boolean {
        if (matches(current(), locId, boxId)) return true
        val loaded = snapshot
        if (loaded != null && age(loaded) < MISS_REFRESH_INTERVAL) return false
        return matches(refresh(), locId, boxId)
    }

    private fun current(): Snapshot {
        val loaded = snapshot
        if (loaded != null && age(loaded) < TTL) return loaded
        return refresh()
    }

    @Synchronized
    private fun refresh(): Snapshot {
        val boxesByLocation = HashMap<UUID, MutableSet<UUID>>()
        jdbc.queryForList("SELECT id FROM locations").forEach { row ->
            boxesByLocation[row["id"] as UUID] = HashSet()
        }
        jdbc.queryForList("SELECT id, location_id FROM boxes").forEach { row ->
            boxesByLocation.getOrPut(row["location_id"] as UUID) { HashSet() }.add(row["id"] as UUID)
        }
        return Snapshot(boxesByLocation, Instant.now()).also { snapshot = it }
    }

    private fun matches(snapshot: Snapshot, locId: UUID, boxId: UUID?): Boolean {
        val boxes = snapshot.boxesByLocation[locId] ?: return false
        return boxId == null || boxId in boxes
    }

    private fun age(snapshot: Snapshot): Duration = Duration.between(snapshot.loadedAt, Instant.now())

    private companion object {
        val TTL: Duration = Duration.ofSeconds(60)
        val MISS_REFRESH_INTERVAL: Duration = Duration.ofSeconds(5)
    }
}
