package com.chillpod.api.partner

import com.chillpod.api.box.BoxSampleRepository
import com.chillpod.api.common.ApiException
import com.chillpod.api.common.ErrorCode
import com.chillpod.api.security.CurrentUser
import com.chillpod.api.security.LocationAccessGuard
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*

data class SampleDto(
    val ts: Instant,
    val temperatureC: Float?,
    val humidityPct: Float?,
    val objectPresent: Boolean,
    val doorOpen: Boolean,
    val locked: Boolean,
    val coolerOn: Boolean,
)

@Service
class SampleService(
    private val guard: LocationAccessGuard,
    private val samples: BoxSampleRepository,
    private val clock: Clock,
) {
    fun list(user: CurrentUser, boxId: UUID, from: Instant?, to: Instant?): List<SampleDto> {
        guard.requireBox(user, boxId)
        val end = to ?: clock.instant()
        val start = from ?: end.minus(1, ChronoUnit.DAYS)
        if (!start.isBefore(end) || Duration.between(start, end) > MAX_RANGE) {
            throw ApiException(ErrorCode.VALIDATION_ERROR, "from must be before to and the range at most 7 days")
        }
        return samples.findAllByBoxIdAndTsBetweenOrderByTsAsc(boxId, start, end).map {
            SampleDto(it.ts, it.temperatureC, it.humidityPct, it.objectPresent, it.doorOpen, it.locked, it.coolerOn)
        }
    }

    private companion object {
        val MAX_RANGE: Duration = Duration.ofDays(7)
    }
}