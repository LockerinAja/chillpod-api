package com.chillpod.api.box

import com.chillpod.api.mqtt.ReadingMsg
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.sql.PreparedStatement
import java.sql.Timestamp
import java.sql.Types
import java.time.Instant
import java.util.*
import java.util.concurrent.ConcurrentHashMap

@Component
class SampleWriter(
    private val jdbc: JdbcTemplate,
    private val registry: BoxRuntimeRegistry,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val lastWritten = ConcurrentHashMap<UUID, Instant>()

    @Scheduled(fixedDelay = 30_000, initialDelay = 15_000)
    fun write() {
        val rows = registry.onlineViews().mapNotNull { view ->
            val reading = view.reading ?: return@mapNotNull null
            val last = lastWritten[view.boxId]
            if (last != null && !reading.ts.isAfter(last)) null else view.boxId to reading
        }
        if (rows.isEmpty()) return
        try {
            jdbc.batchUpdate(SQL, rows, rows.size) { ps, row -> bind(ps, row.first, row.second) }
            rows.forEach { (boxId, reading) -> lastWritten[boxId] = reading.ts }
        } catch (e: Exception) {
            log.warn("sample write failed", e)
        }
    }

    private fun bind(ps: PreparedStatement, boxId: UUID, r: ReadingMsg) {
        ps.setObject(1, boxId)
        ps.setTimestamp(2, Timestamp.from(r.ts))
        setNullableFloat(ps, 3, r.temperatureC)
        setNullableFloat(ps, 4, r.humidityPct)
        ps.setBoolean(5, r.objectPresent)
        ps.setBoolean(6, r.doorOpen)
        ps.setBoolean(7, r.locked)
        ps.setBoolean(8, r.coolerOn)
    }

    private fun setNullableFloat(ps: PreparedStatement, index: Int, value: Float?) {
        if (value == null) ps.setNull(index, Types.REAL) else ps.setFloat(index, value)
    }

    private companion object {
        const val SQL = "INSERT INTO box_samples " +
                "(box_id, ts, temperature_c, humidity_pct, object_present, door_open, locked, cooler_on) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
    }
}