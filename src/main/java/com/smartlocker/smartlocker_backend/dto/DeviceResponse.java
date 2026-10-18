package com.smartlocker.smartlocker_backend.dto;

import lombok.Builder;
import lombok.Data;
import lombok.Setter;

// Response untuk perintah membuka loker setelah divalidasi pin dari ESP32 nya
@Data
@Setter
@Builder
public class DeviceResponse {
    boolean valid;
    Integer lockerNumber;
    String command;
}
