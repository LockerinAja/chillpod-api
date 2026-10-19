package com.smartlocker.smartlocker_backend.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttClient;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Slf4j
@Service
public class MqttPublisherService {

    private final MqttConnectOptions connectOptions;

    @Value("${mqtt.broker-url}")
    private String brokerUrl;

    @Value("${mqtt.client-id:smartlocker-backend}")
    private String clientId;

    @Value("${mqtt.topic.command:smartlocker/command}")
    private String commandTopic;

    private IMqttClient client;

    public MqttPublisherService(MqttConnectOptions connectOptions) {
        this.connectOptions = connectOptions;
    }

    @PostConstruct
    public void init() {
        try {
            // suffix "-pub" supaya client ID unik (tidak bentrok dengan subscriber)
            client = new MqttClient(brokerUrl, clientId + "-pub", new MemoryPersistence());
            client.connect(connectOptions);
            log.info("MQTT publisher terhubung ke {}", brokerUrl);
        } catch (MqttException e) {
            // aplikasi tetap jalan, koneksi akan dicoba lagi saat publish
            log.error("Gagal konek MQTT saat startup: {}", e.getMessage());
        }
    }

    public void publish(String topic, String payload) {
        publish(topic, payload, 1, false);
    }

    public synchronized void publish(String topic, String payload, int qos, boolean retained) {
        try {
            ensureConnected();
            client.publish(topic, payload.getBytes(StandardCharsets.UTF_8), qos, retained);
            log.info("MQTT publish [{}]: {}", topic, payload);
        } catch (MqttException e) {
            log.error("Gagal publish ke {}: {}", topic, e.getMessage());
            throw new IllegalStateException("Gagal mengirim pesan MQTT", e);
        }
    }

    // ===== Helper khusus Smart Locker =====
    public void sendCommand(String lockerId, String action, String topic) {
        String payload = String.format("{\"locker\":\"%s\",\"action\":\"%s\"}", lockerId, action);
        publish(topic, payload);
    }

    // fungsi untuk kirim command buka loker lewat apps
    public void publishMessage(String lockerId) {
        sendCommand(lockerId, "unlock", commandTopic);
    }


    private void ensureConnected() throws MqttException {
        if (client == null) {
            client = new MqttClient(brokerUrl, clientId + "-pub", new MemoryPersistence());
        }
        if (!client.isConnected()) {
            client.connect(connectOptions);
        }
    }

    @PreDestroy
    public void shutdown() {
        try {
            if (client != null && client.isConnected()) {
                client.disconnect();
            }
            if (client != null) {
                client.close();
            }
        } catch (MqttException e) {
            log.warn("Error saat menutup MQTT client: {}", e.getMessage());
        }
    }
}