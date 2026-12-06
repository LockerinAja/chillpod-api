package com.chillpod.api.common

open class ApiException(val errorCode: ErrorCode, message: String) : RuntimeException(message)

class ForbiddenException(message: String = "Access denied") : ApiException(ErrorCode.FORBIDDEN, message)

class NotFoundException(message: String = "Resource not found") : ApiException(ErrorCode.NOT_FOUND, message)

class InvalidDurationException(message: String = "Duration must be a multiple of 30 minutes up to 360") :
    ApiException(ErrorCode.INVALID_DURATION, message)

class BookingConflictException(message: String = "No box is free for the requested range") :
    ApiException(ErrorCode.BOOKING_CONFLICT, message)

class BookingNotCancellableException(message: String = "Booking can only be cancelled while it is not in use") :
    ApiException(ErrorCode.BOOKING_NOT_CANCELLABLE, message)

class BookingEndedException(message: String = "Booking has ended") :
    ApiException(ErrorCode.BOOKING_ENDED, message)

class DeviceOfflineException(message: String = "Device is offline") :
    ApiException(ErrorCode.DEVICE_OFFLINE, message)

class InvalidStartException(message: String = "Start must be now or within the next 30 days") :
    ApiException(ErrorCode.INVALID_START, message)