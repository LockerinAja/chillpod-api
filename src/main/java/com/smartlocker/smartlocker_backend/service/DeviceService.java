
package com.smartlocker.smartlocker_backend.service;

import com.smartlocker.smartlocker_backend.entity.Device;
import com.smartlocker.smartlocker_backend.repository.DeviceRepository;
import com.smartlocker.smartlocker_backend.util.Utility;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Optional;

@Slf4j
@Service
@AllArgsConstructor
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final Utility utility;

    @Transactional
    public Optional<Device> authenticateAndUpdate(String token) {
        if (token == null || token.isBlank()) {
            log.info("Token is null or empty");
            return Optional.empty();
        }

        String tokenHash = utility.hashToken(token);

        Optional<Device> result =
            deviceRepository.findByTokenHash(tokenHash);

        if (result.isEmpty()) {
            log.info("Device not found or token is invalid");
            return Optional.empty();
        }

        Device device = result.get();

        if (!device.isActive()) {
            log.info("Device is inactive or maintenance");
            return Optional.empty();
        }

        device.setLastSeenAt(OffsetDateTime.now());
        deviceRepository.save(device);

        return Optional.of(device);
    }
}
