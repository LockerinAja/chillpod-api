package com.chillpod.api.security

import com.chillpod.api.box.BoxRepository
import com.chillpod.api.box.LocationRepository
import com.chillpod.api.common.ForbiddenException
import org.springframework.stereotype.Component
import java.util.*

@Component
class LocationAccessGuard(
    private val locations: LocationRepository,
    private val boxes: BoxRepository,
) {
    fun requireLocation(user: CurrentUser, locationId: UUID) {
        if (!locations.existsByIdAndPartnerUserId(locationId, user.id)) throw ForbiddenException()
    }

    fun requireBox(user: CurrentUser, boxId: UUID) {
        if (!boxes.isOwnedBy(boxId, user.id)) throw ForbiddenException()
    }
}