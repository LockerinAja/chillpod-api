
package com.smartlocker.smartlocker_backend.controller;

import com.smartlocker.smartlocker_backend.dto.ApiResponse;
import com.smartlocker.smartlocker_backend.dto.DeviceResponse;
import com.smartlocker.smartlocker_backend.dto.PinRequest;
import com.smartlocker.smartlocker_backend.entity.Device;
import com.smartlocker.smartlocker_backend.entity.LockerCompartment;
import com.smartlocker.smartlocker_backend.service.DeviceService;
import com.smartlocker.smartlocker_backend.service.LockerCompartmentService;
import com.smartlocker.smartlocker_backend.service.MqttPublisherService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService deviceService;
    private final LockerCompartmentService lockerCompartmentService;
//    private final MqttPublisherService mqttService;
//
//    @PostMapping("/test-mqtt")
//    public ResponseEntity<ApiResponse> testMqtt(){
//
//        mqttService.unlock("12");
//
//        return ResponseEntity.ok(
//                ApiResponse.success(
//                        HttpStatus.OK,
//                        "success",
//                        null
//                )
//        );
//    }

    // End point buat cek status BE
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "message", "Smart Locker backend is running"
        ));
    }

    // End point buat validasi pin buat buka loker. setiap request wajib kirim hash token untuk validasi request dari ESP32
    @PostMapping("/validate-pin")
    public ResponseEntity<ApiResponse> heartbeat(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody PinRequest pin
    ) {
        // cek ada token dari ESP32 nya
        if (authorization == null ||
                !authorization.startsWith("Bearer ")) {

            return  ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(
                            ApiResponse.error(
                                    HttpStatus.UNAUTHORIZED,
                                    "Missing device token",
                                    null
                            )
                    );
        }

        String token = authorization.substring(7).trim();

        // validasi token dari ESP32 nya
        Device device = deviceService
                .authenticateAndUpdate(token)
                .orElse(null);

        if (device == null) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(
                            ApiResponse.error(
                                    HttpStatus.UNAUTHORIZED,
                                    "Invalid or inactive device",
                                    null
                            )
                    );
        }

        // validasi pin dari user/kurir yg input ke loker
        LockerCompartment compartment = lockerCompartmentService.authenticatePin(pin.pin())
                .orElse(null);

        DeviceResponse response = DeviceResponse.builder()
                .valid(false)
                .lockerNumber(null)
                .command("Close")
                .build();

        // kalau compartment nya null berarti pin nya salah
        if(compartment == null) {
            return ResponseEntity.ok(
                    ApiResponse.success(
                            HttpStatus.OK,
                            "Invalid pin",
                            response
                    )
            );
        }

        lockerCompartmentService.updateLockerDoorStatus("OPEN", compartment);
        // pin nya bener
        response.setValid(true);
        response.setLockerNumber(compartment.getCompartmentNumber());
        response.setCommand("Open");

        return ResponseEntity.ok(
                ApiResponse.success(
                        HttpStatus.OK,
                        "Pin is valid",
                        response
                )
        );
    }
}
