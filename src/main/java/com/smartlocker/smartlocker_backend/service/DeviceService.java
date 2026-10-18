
package com.smartlocker.smartlocker_backend.service;

import com.smartlocker.smartlocker_backend.entity.Device;
import com.smartlocker.smartlocker_backend.repository.DeviceRepository;
import com.smartlocker.smartlocker_backend.util.Utility;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.Optional;

@Service
@AllArgsConstructor
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final Utility utility;

    @Transactional
    public Optional<Device> authenticateAndUpdate(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }

        String tokenHash = utility.hashToken(token);

        Optional<Device> result =
            deviceRepository.findByTokenHash(tokenHash);

        if (result.isEmpty()) {
            return Optional.empty();
        }

        Device device = result.get();

        if (!device.isActive()) {
            return Optional.empty();
        }

        device.setLastSeenAt(OffsetDateTime.now());
        deviceRepository.save(device);

        return Optional.of(device);
    }
}
