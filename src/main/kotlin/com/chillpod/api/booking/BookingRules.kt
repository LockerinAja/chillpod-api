package com.chillpod.api.booking

import com.chillpod.api.common.InvalidDurationException
import com.chillpod.api.common.InvalidStartException
import java.time.Instant
import java.time.temporal.ChronoUnit

object BookingRules {
    private const val STEP_MIN = 30
    private const val MAX_MIN = 360
    private const val MAX_ADVANCE_DAYS = 30L

    data class Window(val start: Instant, val end: Instant)

    fun window(start: Instant?, durationMin: Int, now: Instant): Window {
        if (durationMin !in STEP_MIN..MAX_MIN || durationMin % STEP_MIN != 0) {
            throw InvalidDurationException()
        }
        val current = now.truncatedTo(ChronoUnit.MINUTES)
        val begin = (start ?: now).truncatedTo(ChronoUnit.MINUTES)
        if (begin.isBefore(current) || begin.isAfter(current.plus(MAX_ADVANCE_DAYS, ChronoUnit.DAYS))) {
            throw InvalidStartException()
        }
        return Window(begin, begin.plus(durationMin.toLong(), ChronoUnit.MINUTES))
    }
}