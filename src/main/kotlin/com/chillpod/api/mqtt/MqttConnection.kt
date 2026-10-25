package com.chillpod.api.mqtt

import com.hivemq.client.mqtt.MqttClient
import com.hivemq.client.mqtt.datatypes.MqttQos
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient
import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.net.URI
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class MqttUnavailableException : RuntimeException("mqtt broker not connected")

@Component
class MqttConnection(
    private val props: MqttProperties,
    private val dispatcher: MqttDispatcher,
    private val lanes: MqttLanes,
    private val events: ApplicationEventPublisher,
) {
    private val log = LoggerFactory.getLogger(MqttConnection::class.java)

    private val retry = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "mqtt-connect").apply { isDaemon = true }
    }

    private val client: Mqtt5AsyncClient = buildClient()

    val connected: Boolean
        get() = client.state.isConnected

    val stateName: String
        get() = client.state.name

    @EventListener(ApplicationReadyEvent::class)
    fun start() = connect(0)

    @PreDestroy
    fun stop() {
        retry.shutdownNow()
        if (client.state.isConnectedOrReconnect) {
            runCatching { client.disconnect().get(5, TimeUnit.SECONDS) }
        }
    }

    fun publish(topic: String, payload: ByteArray, retain: Boolean): CompletableFuture<Unit> {
        if (!connected) return CompletableFuture.failedFuture(MqttUnavailableException())
        return client.publishWith()
            .topic(topic)
            .qos(MqttQos.AT_LEAST_ONCE)
            .retain(retain)
            .payload(payload)
            .send()
            .thenApply { }
    }

    private fun buildClient(): Mqtt5AsyncClient {
        val uri = URI(props.url)
        require(uri.scheme == "ssl" || uri.scheme == "tcp") { "mqtt url must start with ssl or tcp" }
        val tls = uri.scheme == "ssl"
        val port = if (uri.port != -1) uri.port else if (tls) 8883 else 1883

        val builder = MqttClient.builder()
            .useMqttVersion5()
            .identifier(props.clientId)
            .serverHost(uri.host)
            .serverPort(port)
        if (tls) builder.sslWithDefaultConfig()

        return builder
            .automaticReconnect()
            .initialDelay(1, TimeUnit.SECONDS)
            .maxDelay(30, TimeUnit.SECONDS)
            .applyAutomaticReconnect()
            .addConnectedListener { onConnected() }
            .addDisconnectedListener { context -> log.warn("mqtt disconnected, cause {}", context.cause.message) }
            .buildAsync()
    }

    private fun connect(attempt: Int) {
        if (client.state.isConnectedOrReconnect) return
        client.connectWith()
            .simpleAuth()
            .username(props.username)
            .password(props.password.toByteArray())
            .applySimpleAuth()
            .cleanStart(false)
            .sessionExpiryInterval(SESSION_EXPIRY_SECONDS)
            .keepAlive(KEEP_ALIVE_SECONDS)
            .send()
            .whenComplete { _, error -> if (error != null) onConnectFailed(attempt, error) }
    }

    private fun onConnectFailed(attempt: Int, error: Throwable) {
        log.warn("mqtt connect failed, cause {}", error.message)
        if (client.state.isConnectedOrReconnect) return
        val delay = minOf(MAX_RETRY_SECONDS, 1L shl minOf(attempt, 5))
        runCatching { retry.schedule(Runnable { connect(attempt + 1) }, delay, TimeUnit.SECONDS) }
    }

    private fun onConnected() {
        log.info("mqtt connected")
        Topics.RELIABLE_FILTERS.forEach { subscribe(it, MqttQos.AT_LEAST_ONCE) }
        subscribe(Topics.READING_FILTER, MqttQos.AT_MOST_ONCE)
        runCatching { lanes.events.execute { events.publishEvent(MqttConnected) } }
    }

    private fun subscribe(filter: String, qos: MqttQos) {
        client.subscribeWith()
            .topicFilter(filter)
            .qos(qos)
            .callback { publish -> dispatcher.accept(publish.topic.toString(), publish.payloadAsBytes) }
            .send()
            .whenComplete { ack, error ->
                when {
                    error != null -> log.error("mqtt subscribe failed for {}", filter, error)
                    ack.reasonCodes.any { it.isError } -> log.error("mqtt subscribe refused for {}", filter)
                }
            }
    }

    private companion object {
        const val SESSION_EXPIRY_SECONDS = 3600L
        const val KEEP_ALIVE_SECONDS = 30
        const val MAX_RETRY_SECONDS = 30L
    }
}
