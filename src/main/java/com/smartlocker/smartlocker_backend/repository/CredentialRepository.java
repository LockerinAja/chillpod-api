
package com.smartlocker.smartlocker_backend.repository;

import com.smartlocker.smartlocker_backend.entity.Credential;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CredentialRepository extends JpaRepository<Credential, UUID> {

    Optional<Credential> findByPinHash(String tokenHash);
}
