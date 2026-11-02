package com.chillpod.api.booking

import com.chillpod.api.common.LowercaseEnumConverter
import jakarta.persistence.*
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.*

enum class BookingMode { NORMAL, COOLING }

@Converter(autoApply = true)
class BookingModeConverter : LowercaseEnumConverter<BookingMode>(BookingMode::class.java)

enum class BookingStatus { BOOKED, IN_USE, DELIVERED, PICKED_UP, OVERDUE, COMPLETED, CANCELLED }

@Converter(autoApply = true)
class BookingStatusConverter : LowercaseEnumConverter<BookingStatus>(BookingStatus::class.java)

@Entity
@Table(name = "bookings")
class Booking(
    var boxId: UUID,
    var locationId: UUID,
    var userId: UUID,
    var mode: BookingMode,
    var startTime: Instant,
    var endTime: Instant,
    var status: BookingStatus = BookingStatus.BOOKED,
    var deliveryPinIssued: Boolean = false,
    var deliveryPinUsed: Boolean = false,
    var coolerSuppressed: Boolean = false,
    var createdAt: Instant = Instant.now(),
    var updatedAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null

    @PreUpdate
    fun touch() {
        updatedAt = Instant.now()
    }
}

interface BookingRepository : JpaRepository<Booking, UUID> {
    fun findByIdAndUserId(id: UUID, userId: UUID): Booking?
    fun findAllByUserIdOrderByStartTimeDesc(userId: UUID): List<Booking>
    fun findAllByStatusIn(statuses: Collection<BookingStatus>): List<Booking>
    fun findAllByBoxIdAndStatusIn(boxId: UUID, statuses: Collection<BookingStatus>): List<Booking>
    fun findAllByLocationIdAndStatusIn(locationId: UUID, statuses: Collection<BookingStatus>): List<Booking>

    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(:key)) t", nativeQuery = true)
    fun lockLocation(key: Long): Int

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Booking b SET b.userId = :newUserId WHERE b.userId = :guestUserId")
    fun reassignUser(guestUserId: UUID, newUserId: UUID): Int

    @Query(
        "SELECT DISTINCT b.locationId FROM Booking b WHERE b.status IN :statuses AND " +
                "((b.startTime > :from AND b.startTime <= :to) OR (b.endTime > :from AND b.endTime <= :to))"
    )
    fun findLocationIdsWithBoundaryBetween(statuses: Collection<BookingStatus>, from: Instant, to: Instant): List<UUID>

    @Query("SELECT b.id FROM Booking b WHERE b.status IN :statuses AND b.endTime <= :now ORDER BY b.endTime")
    fun findEndedIds(statuses: Collection<BookingStatus>, now: Instant): List<UUID>

    @Query(
        "SELECT b FROM Booking b WHERE b.locationId IN :locationIds AND b.status IN :statuses " +
                "AND b.startTime >= :from AND b.startTime < :to"
    )
    fun search(
        locationIds: Collection<UUID>, statuses: Collection<BookingStatus>,
        from: Instant, to: Instant, pageable: Pageable,
    ): Page<Booking>
}
