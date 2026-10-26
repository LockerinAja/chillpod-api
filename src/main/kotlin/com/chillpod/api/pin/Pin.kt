package com.chillpod.api.pin

import com.chillpod.api.common.LowercaseEnumConverter
import jakarta.persistence.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.*

enum class PinType { CUSTOMER, DELIVERY }

@Converter(autoApply = true)
class PinTypeConverter : LowercaseEnumConverter<PinType>(PinType::class.java)

@Entity
@Table(name = "pins")
class Pin(
    var bookingId: UUID,
    var boxId: UUID,
    var locationId: UUID,
    var type: PinType,
    var salt: String,
    var hash: String,
    var validFrom: Instant,
    var validTo: Instant,
    var usedAt: Instant? = null,
    var revokedAt: Instant? = null,
    var createdAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
}

interface PinRepository : JpaRepository<Pin, UUID> {
    fun findAllByBookingId(bookingId: UUID): List<Pin>

    @Query(
        "SELECT p FROM Pin p WHERE p.locationId = :locationId " +
                "AND p.usedAt IS NULL AND p.revokedAt IS NULL AND p.validTo > :now " +
                "AND p.bookingId IN (SELECT b.id FROM Booking b " +
                "WHERE b.status <> com.chillpod.api.booking.BookingStatus.CANCELLED)"
    )
    fun findActiveByLocationId(locationId: UUID, now: Instant): List<Pin>

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query(
        "UPDATE Pin p SET p.revokedAt = :now WHERE p.bookingId = :bookingId " +
                "AND p.type = com.chillpod.api.pin.PinType.DELIVERY " +
                "AND p.usedAt IS NULL AND p.revokedAt IS NULL"
    )
    fun revokeDeliveryPins(bookingId: UUID, now: Instant): Int

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Pin p SET p.revokedAt = :now WHERE p.bookingId = :bookingId AND p.revokedAt IS NULL")
    fun revokeAll(bookingId: UUID, now: Instant): Int
}
