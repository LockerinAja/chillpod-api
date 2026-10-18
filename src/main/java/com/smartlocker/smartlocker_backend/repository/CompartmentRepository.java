
package com.smartlocker.smartlocker_backend.repository;

import com.smartlocker.smartlocker_backend.entity.LockerCompartment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CompartmentRepository extends JpaRepository<LockerCompartment, UUID> {
}
