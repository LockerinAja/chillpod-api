
package com.smartlocker.smartlocker_backend.dto;

import org.springframework.http.HttpStatus;

public record ApiResponse<T>(
        HttpStatus httpCode,
        String status,
        String message,
        T result
) {

    public static <T> ApiResponse<T> success(
            HttpStatus httpCode,
            String message,
            T result
    ) {
        return new ApiResponse<>(
                httpCode,
                "success",
                message,
                result
        );
    }

    public static <T> ApiResponse<T> error(
            HttpStatus httpCode,
            String message,
            T result
    ) {
        return new ApiResponse<>(
                httpCode,
                "error",
                message,
                result
        );
    }
}
