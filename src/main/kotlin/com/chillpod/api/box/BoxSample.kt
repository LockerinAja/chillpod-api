package com.chillpod.api.box

import jakarta.persistence.*
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.*

@Entity
@Table(name = "box_samples")
class BoxSample(
    var boxId: UUID,
    var ts: Instant,
    @Column(name = "temperature_c")
    var temperatureC: Float?,
    var humidityPct: Float?,
    var objectPresent: Boolean,
    var doorOpen: Boolean,
    var locked: Boolean,
    var coolerOn: Boolean,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
}

interface BoxSampleRepository : JpaRepository<BoxSample, Long> {
    fun findAllByBoxIdAndTsBetweenOrderByTsAsc(boxId: UUID, from: Instant, to: Instant): List<BoxSample>
    fun deleteByTsLessThan(cutoff: Instant): Long
}
