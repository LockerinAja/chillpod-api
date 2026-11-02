package com.chillpod.api.stream

import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.*
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors

enum class StreamKind { BOX, ME, PARTNER }

class Subscriber(
    val kind: StreamKind,
    val userId: UUID,
    val boxId: UUID?,
    val bookingId: UUID?,
    val emitter: SseEmitter,
)

@Component
class StreamHub {
    private val log = LoggerFactory.getLogger(javaClass)
    private val subscribers = CopyOnWriteArraySet<Subscriber>()
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "sse-sender").apply { isDaemon = true } }

    fun subscribe(kind: StreamKind, userId: UUID, boxId: UUID? = null, bookingId: UUID? = null): Subscriber {
        val emitter = SseEmitter(0L)
        val sub = Subscriber(kind, userId, boxId, bookingId, emitter)
        subscribers.add(sub)
        emitter.onCompletion { subscribers.remove(sub) }
        emitter.onTimeout { subscribers.remove(sub) }
        emitter.onError { subscribers.remove(sub) }
        return sub
    }

    fun send(sub: Subscriber, name: String, data: Any) {
        val id = UUID.randomUUID().toString()
        run { deliver(sub, name, data, id) }
    }

    fun publish(name: String, data: Any, filter: (Subscriber) -> Boolean) {
        val id = UUID.randomUUID().toString()
        run { subscribers.filter(filter).forEach { deliver(it, name, data, id) } }
    }

    fun sendToUser(userId: UUID, name: String, data: Any) =
        publish(name, data) { it.userId == userId && it.kind != StreamKind.BOX }

    fun closeBooking(bookingId: UUID) = run {
        subscribers.filter { it.kind == StreamKind.BOX && it.bookingId == bookingId }.forEach {
            subscribers.remove(it)
            runCatching { it.emitter.complete() }
        }
    }

    @Scheduled(fixedDelay = 15_000, initialDelay = 15_000)
    fun heartbeat() = run {
        subscribers.forEach { sub ->
            try {
                sub.emitter.send(SseEmitter.event().comment("hb"))
            } catch (e: Exception) {
                drop(sub)
            }
        }
    }

    @PreDestroy
    fun shutdown(): List<Runnable?> = executor.shutdownNow()

    private fun deliver(sub: Subscriber, name: String, data: Any, id: String) {
        try {
            sub.emitter.send(SseEmitter.event().id(id).name(name).data(data, MediaType.APPLICATION_JSON))
        } catch (e: Exception) {
            drop(sub)
        }
    }

    private fun drop(sub: Subscriber) {
        subscribers.remove(sub)
        runCatching { sub.emitter.complete() }
    }

    private fun run(task: () -> Unit) {
        executor.execute {
            try {
                task()
            } catch (e: Exception) {
                log.warn("stream task failed", e)
            }
        }
    }
}