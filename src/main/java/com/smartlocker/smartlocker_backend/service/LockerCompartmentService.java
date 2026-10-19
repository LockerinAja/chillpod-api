package com.smartlocker.smartlocker_backend.service;

import com.smartlocker.smartlocker_backend.entity.Credential;
import com.smartlocker.smartlocker_backend.entity.LockerCompartment;
import com.smartlocker.smartlocker_backend.repository.CompartmentRepository;
import com.smartlocker.smartlocker_backend.repository.PackageRepository;
import com.smartlocker.smartlocker_backend.util.Utility;
import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.smartlocker.smartlocker_backend.repository.CredentialRepository;

import java.util.UUID;
import java.util.Optional;

@Slf4j
@Service
@AllArgsConstructor
public class LockerCompartmentService {

    private final CredentialRepository credentialRepository;
    private final PackageRepository packageRepository;
    private final CompartmentRepository compartmentRepository;
    private final Utility utility;

    @Transactional
    public Optional<LockerCompartment> authenticatePin(String pin){
        if(pin == null || pin.isBlank()){
            log.info("Pin is empty or null");
            return Optional.empty();
        }

        String pinHash = utility.hashToken(pin);

        Optional<Credential> credential = credentialRepository.findByPinHash(pinHash);

        if(credential.isEmpty()){
            log.info("Pin is invalid");

            return Optional.empty();
        }

        UUID packageId = credential.get().getPackageId();

        return compartmentRepository.findById(packageRepository.findById(packageId).get().getCompartmentId());

    }

    @Transactional
    public void updateLockerDoorStatus(String status, LockerCompartment locker){
        if (!status.equals("OPEN") && !status.equals("CLOSED")){
            log.info("Invalid status");
            return;
        }

        locker.setDoorStatus(status);

        compartmentRepository.save(locker);
    }

}
