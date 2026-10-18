
package com.smartlocker.smartlocker_backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "locker_compartments")
@Getter
@Setter
@NoArgsConstructor
public class LockerCompartment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "compartment_number", nullable = false, unique = true)
    private Integer compartmentNumber;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "door_status", nullable = false)
    private String doorStatus;

    @Column(name = "temperature_c")
    private Float temperatureC;

    @Column(name = "humidity")
    private Float humidity;

    @Column(name = "package_detected", nullable = false)
    private boolean packageDetected;

    @Column(name = "updated_at", insertable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;
}
