package com.chillpod.api.box

import jakarta.persistence.*
import jakarta.transaction.Transactional
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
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

    @Transactional
    @Modifying
    @Query("DELETE FROM LatencySample s WHERE s.ts < :cutoff")
    fun deleteOlderThan(cutoff: Instant): Int
}
