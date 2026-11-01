package com.chillpod.api.common

import org.springframework.stereotype.Component
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

@Component
class LocationLocks {
    private val locks = ConcurrentHashMap<UUID, ReentrantLock>()

    fun <T> withLock(locationId: UUID, block: () -> T): T {
        val lock = locks.computeIfAbsent(locationId) { ReentrantLock() }
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }
}