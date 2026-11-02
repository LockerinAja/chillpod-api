package com.chillpod.api.partner

import com.chillpod.api.booking.BookingDto
import com.chillpod.api.booking.BookingRepository
import com.chillpod.api.booking.BookingService
import com.chillpod.api.booking.BookingStatus
import com.chillpod.api.box.*
import com.chillpod.api.common.ApiException
import com.chillpod.api.common.ErrorCode
import com.chillpod.api.common.NotFoundException
import com.chillpod.api.security.CurrentUser
import com.chillpod.api.security.LocationAccessGuard
import com.chillpod.api.stream.toEvent
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*

@Component
class PartnerScope(
    private val guard: LocationAccessGuard,
    private val locations: LocationRepository,
) {
    fun locationIds(user: CurrentUser, locationId: UUID?): List<UUID> {
        if (locationId != null) {
            guard.requireLocation(user, locationId)
            return listOf(locationId)
        }
        return locations.findAllByPartnerUserId(user.id).map { it.id!! }
    }
}

@Service
class PartnerQueryService(
    private val guard: LocationAccessGuard,
    private val scope: PartnerScope,
    private val locations: LocationRepository,
    private val boxes: BoxRepository,
    private val bookings: BookingRepository,
    private val bookingService: BookingService,
    private val latency: LatencySampleRepository,
    private val registry: BoxRuntimeRegistry,
    private val clock: Clock,
) {
    fun overview(user: CurrentUser): OverviewDto {
        val owned = locations.findAllByPartnerUserId(user.id)
        if (owned.isEmpty()) return OverviewDto(emptyList())
        val boxesByLocation = boxes.findAllByLocationIdIn(owned.map { it.id!! }).groupBy { it.locationId }
        return OverviewDto(owned.map { loc ->
            val locId = loc.id!!
            val last = latency.findFirstByLocationIdOrderByTsDesc(locId)
            val boxDtos = boxesByLocation[locId].orEmpty().sortedBy { it.label }.map { box ->
                val view = registry.view(locId, box.id!!)
                BoxOverviewDto(
                    id = box.id!!,
                    label = box.label,
                    hasCooler = box.hasCooler,
                    status = view?.status ?: BoxStatus.OFFLINE,
                    currentBookingId = view?.currentBookingId,
                    reading = view?.reading?.toEvent(box.id!!, locId),
                )
            }
            LocationOverviewDto(locId, loc.name, loc.address, last?.rttMs, last?.ts, boxDtos)
        })
    }

    fun boxBooking(user: CurrentUser, boxId: UUID): BookingDto? {
        guard.requireBox(user, boxId)
        val box = boxes.findById(boxId).orElseThrow { NotFoundException() }
        val bookingId = registry.view(box.locationId, boxId)?.currentBookingId ?: return null
        val booking = bookings.findById(bookingId).orElse(null) ?: return null
        return bookingService.toDtos(listOf(booking)).first()
    }

    fun bookingsPage(
        user: CurrentUser,
        locationId: UUID?,
        status: BookingStatus?,
        from: Instant?,
        to: Instant?,
        sort: String?,
        page: Int,
        size: Int,
    ): PageDto<BookingDto> {
        val ids = scope.locationIds(user, locationId)
        val pageSize = size.coerceIn(1, MAX_PAGE_SIZE)
        val pageIndex = page.coerceAtLeast(0)
        if (ids.isEmpty()) return PageDto(emptyList(), pageIndex, pageSize, 0)
        val result = bookings.search(
            ids,
            status?.let { listOf(it) } ?: BookingStatus.entries,
            from ?: Instant.EPOCH,
            to ?: clock.instant().plus(31, ChronoUnit.DAYS),
            PageRequest.of(pageIndex, pageSize, parseSort(sort)),
        )
        return PageDto(bookingService.toDtos(result.content), pageIndex, pageSize, result.totalElements)
    }

    fun latency(user: CurrentUser, locationId: UUID?): List<LocationLatencyDto> {
        val since = clock.instant().minus(1, ChronoUnit.HOURS)
        return scope.locationIds(user, locationId).map { id ->
            val last = latency.findFirstByLocationIdOrderByTsDesc(id)
            val series = latency.findAllByLocationIdAndTsAfterOrderByTsAsc(id, since)
                .map { LatencyPointDto(it.ts, it.rttMs) }
            LocationLatencyDto(id, last?.rttMs, last?.ts, series)
        }
    }

    private fun parseSort(sort: String?): Sort {
        if (sort.isNullOrBlank()) return Sort.by(Sort.Direction.DESC, "startTime").and(Sort.by("id"))
        val parts = sort.split(",")
        val field = parts[0].trim()
        val direction = parts.getOrNull(1)?.trim()?.lowercase() ?: "asc"
        if (field !in SORT_FIELDS || direction !in setOf("asc", "desc")) {
            throw ApiException(
                ErrorCode.VALIDATION_ERROR,
                "sort must be field,asc or field,desc with field startTime, endTime, status or mode",
            )
        }
        val dir = if (direction == "desc") Sort.Direction.DESC else Sort.Direction.ASC
        return Sort.by(dir, field).and(Sort.by("id"))
    }

    private companion object {
        const val MAX_PAGE_SIZE = 100
        val SORT_FIELDS = setOf("startTime", "endTime", "status", "mode")
    }
}