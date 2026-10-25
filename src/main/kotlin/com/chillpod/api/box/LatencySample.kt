package com.chillpod.api.box

import jakarta.persistence.*
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.*

@Entity
@Table(name = "latency_samples")
class LatencySample(
    var locationId: UUID,
    var ts: Instant,
    var rttMs: Int,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
}

interface LatencySampleRepository : JpaRepository<LatencySample, Long> {
    fun findFirstByLocationIdOrderByTsDesc(locationId: UUID): LatencySample?
    fun findAllByLocationIdAndTsAfterOrderByTsAsc(locationId: UUID, after: Instant): List<LatencySample>
    fun deleteByTsLessThan(cutoff: Instant): Long
}
