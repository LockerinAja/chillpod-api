package com.chillpod.api.box

import org.springframework.stereotype.Service
import java.util.*

data class LocationDto(val id: UUID, val name: String, val address: String, val freeNow: Int)

@Service
class LocationService(
    private val locations: LocationRepository,
    private val boxes: BoxRepository,
    private val registry: BoxRuntimeRegistry,
) {
    fun list(): List<LocationDto> {
        val all = locations.findAll()
        if (all.isEmpty()) return emptyList()
        val boxesByLocation = boxes.findAllByLocationIdIn(all.map { it.id!! }).groupBy { it.locationId }
        return all.map { location ->
            val free = boxesByLocation[location.id].orEmpty().count {
                registry.view(location.id!!, it.id!!)?.status == BoxStatus.AVAILABLE
            }
            LocationDto(location.id!!, location.name, location.address, free)
        }
    }
}