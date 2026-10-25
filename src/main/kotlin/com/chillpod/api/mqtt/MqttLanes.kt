package com.chillpod.api.mqtt

import jakarta.annotation.PreDestroy
import org.springframework.stereotype.Component
import java.util.concurrent.*

@Component
class MqttLanes {
    val events: ExecutorService = Executors.newSingleThreadExecutor(daemon("mqtt-events"))

    val readings: ExecutorService = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        ArrayBlockingQueue<Runnable>(READING_QUEUE_SIZE),
        daemon("mqtt-readings"),
        ThreadPoolExecutor.DiscardOldestPolicy(),
    )

    @PreDestroy
    fun stop() {
        events.shutdown()
        readings.shutdownNow()
    }

    private fun daemon(name: String) = ThreadFactory { task ->
        Thread(task, name).apply { isDaemon = true }
    }

    private companion object {
        const val READING_QUEUE_SIZE = 1000
    }
}
