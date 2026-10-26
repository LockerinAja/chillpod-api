package com.chillpod.api.pin

import com.chillpod.api.security.CurrentUser
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.*

data class DeliveryPinResponse(val pin: String, val validTo: Instant)

@RestController
@RequestMapping("/api/bookings")
@Tag(name = "PIN")
class PinController(private val pinService: PinService) {

    @PostMapping("/{id}/delivery-pin")
    @Operation(summary = "Create a Delivery PIN, returned once")
    fun createDeliveryPin(@PathVariable id: UUID, user: CurrentUser): DeliveryPinResponse {
        val issued = pinService.createDeliveryPin(user.id, id)
        return DeliveryPinResponse(issued.pin, issued.validTo)
    }
}