package xyz.devvydont.smprpg.attribute.listeners

import io.papermc.paper.event.entity.EntityEquipmentChangedEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import xyz.devvydont.smprpg.services.AttributeService

/** Applies the custom attributes of gear, because Minecraft only does so for its own attributes. */
class GearAttributeListener(private val attributeService: AttributeService) : Listener {

    @EventHandler
    @Suppress("unused")
    private fun onEquipmentChange(event: EntityEquipmentChangedEvent) = attributeService.updateGear(event.entity)
}
