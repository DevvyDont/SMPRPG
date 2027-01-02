package xyz.devvydont.smprpg.block.behaviors

import net.minecraft.world.level.Level
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor
import net.momirealms.craftengine.bukkit.util.LocationUtils
import net.momirealms.craftengine.core.block.BlockDefinition
import net.momirealms.craftengine.core.block.behavior.BlockBehaviorFactory
import net.momirealms.craftengine.core.block.entity.BlockEntity
import xyz.devvydont.smprpg.block.entity.CookingPotBlockEntityController
import xyz.devvydont.smprpg.util.formatting.Symbols

class CookingPotBlockBehavior(blockDefinition: BlockDefinition) :
    StationBlockBehavior<CookingPotBlockEntityController>(blockDefinition, CookingPotBlockEntityController::class.java, TITLE) {

    override fun createBlockEntityController(blockEntity: BlockEntity) = CookingPotBlockEntityController(blockEntity)

    override fun neighborChanged(thisBlock: Any?, args: Array<Any?>) {
        super.neighborChanged(thisBlock, args)
        val world = (args[1] as Level).world
        stationAt(BukkitAdaptor.adapt(world).storageWorld(), LocationUtils.fromBlockPos(args[2]))?.updateHeat()
    }

    companion object {
        private const val TITLE = "<white>${Symbols.OFFSET_NEG_1 + Symbols.COOKING_POT_MENU}</white>${Symbols.OVERLAY_BG_OFFSET_STANDARD + Symbols.OFFSET_NEG_5 + Symbols.OFFSET_NEG_3}<#3f3f3f>               Cooking Pot</#3f3f3f>"
        val FACTORY = BlockBehaviorFactory { block, _ -> CookingPotBlockBehavior(block) }
    }
}
