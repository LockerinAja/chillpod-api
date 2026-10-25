package com.chillpod.api.box

import jakarta.persistence.*
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.*

@Entity
@Table(name = "locations")
class Location(
    var partnerUserId: UUID,
    var name: String,
    var address: String,
    var createdAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
}

interface LocationRepository : JpaRepository<Location, UUID> {
    fun findAllByPartnerUserId(partnerUserId: UUID): List<Location>
    fun existsByIdAndPartnerUserId(id: UUID, partnerUserId: UUID): Boolean
}
