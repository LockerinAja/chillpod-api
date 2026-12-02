package com.chillpod.api.box

import com.chillpod.api.common.LowercaseEnumConverter
import jakarta.persistence.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.time.Instant
import java.util.*

enum class BoxAdminState { AVAILABLE, DEACTIVATED, MAINTENANCE }

@Converter(autoApply = true)
class BoxAdminStateConverter : LowercaseEnumConverter<BoxAdminState>(BoxAdminState::class.java)

@Entity
@Table(name = "boxes")
class Box(
    var locationId: UUID,
    var label: String,
    var hasCooler: Boolean = true,
    var adminState: BoxAdminState = BoxAdminState.AVAILABLE,
    var createdAt: Instant = Instant.now(),
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    var id: UUID? = null
}

interface BoxRepository : JpaRepository<Box, UUID> {
    fun findAllByLocationId(locationId: UUID): List<Box>
    fun findAllByLocationIdIn(locationIds: Collection<UUID>): List<Box>

    @Query(
        "SELECT count(b) > 0 FROM Box b, Location l " +
                "WHERE b.id = :boxId AND l.id = b.locationId AND l.partnerUserId = :partnerUserId"
    )
    fun isOwnedBy(boxId: UUID, partnerUserId: UUID): Boolean

    @Query(
        value = """
            SELECT b.* FROM boxes b
            WHERE b.location_id = :locationId
              AND b.admin_state = 'available'
              AND (:cooling = FALSE OR b.has_cooler = TRUE)
              AND NOT EXISTS (
                SELECT 1 FROM bookings bk
                WHERE bk.box_id = b.id
                  AND (bk.status = 'overdue'
                       OR (bk.status <> 'cancelled'
                           AND bk.time_range && tstzrange(CAST(:startTime AS timestamptz), CAST(:endTime AS timestamptz), '[)')))
              )
            ORDER BY b.label
        """,
        nativeQuery = true,
    )
    fun findFreeBoxes(locationId: UUID, cooling: Boolean, startTime: Instant, endTime: Instant): List<Box>
}
