package com.chillpod.api.booking

import com.chillpod.api.box.BoxRuntimeRegistry
import com.chillpod.api.box.LocationRepository
import com.chillpod.api.common.ApiException
import com.chillpod.api.common.InvalidDurationException
import com.chillpod.api.common.InvalidStartException
import com.chillpod.api.common.NotFoundException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class CalendarAvailabilityServiceTest {
    private val locationId = UUID.fromString("00000000-0000-0000-0000-000000000001")
    private val now = Instant.parse("2026-12-05T03:00:00Z")
    private val locations = mock(LocationRepository::class.java)
    private val registry = mock(BoxRuntimeRegistry::class.java)
    private val jdbc = mock(NamedParameterJdbcTemplate::class.java)
    private val service = CalendarAvailabilityService(locations, registry, jdbc, Clock.fixed(now, ZoneOffset.UTC))

    @Test
    fun `offline location reports offline without querying availability`() {
        `when`(locations.existsById(locationId)).thenReturn(true)
        `when`(registry.location(locationId)).thenReturn(BoxRuntimeRegistry.LocationRuntime(locationId, null))
        val result = service.get(locationId, BookingMode.COOLING, now.plusSeconds(1800), now.plusSeconds(7200), 120)
        assertFalse(result.online)
        assertEquals(emptyList<CalendarAvailabilitySlot>(), result.slots)
        verifyNoInteractions(jdbc)
    }

    @Test
    fun `calendar validates range duration and scheduling horizon`() {
        `when`(locations.existsById(locationId)).thenReturn(true)
        val from = now.plusSeconds(1800)
        assertThrows(ApiException::class.java) { service.get(locationId, BookingMode.NORMAL, from, from, 30) }
        assertThrows(ApiException::class.java) { service.get(locationId, BookingMode.NORMAL, from, from.plusSeconds(8 * 86400L + 1), 30) }
        assertThrows(InvalidDurationException::class.java) { service.get(locationId, BookingMode.NORMAL, from, from.plusSeconds(3600), 45) }
        assertThrows(InvalidStartException::class.java) { service.get(locationId, BookingMode.NORMAL, now.minusSeconds(60), from, 30) }
        val nearLimit = now.plusSeconds(30 * 86400L - 1800)
        assertThrows(InvalidStartException::class.java) {
            service.get(locationId, BookingMode.NORMAL, nearLimit, nearLimit.plusSeconds(3601), 30)
        }
        verifyNoInteractions(jdbc)
    }

    @Test
    fun `unknown location is rejected`() {
        assertThrows(NotFoundException::class.java) {
            service.get(locationId, BookingMode.NORMAL, now.plusSeconds(1800), now.plusSeconds(3600), 30)
        }
        verifyNoInteractions(registry, jdbc)
    }
}
