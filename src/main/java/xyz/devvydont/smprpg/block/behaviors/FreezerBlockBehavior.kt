package xyz.devvydont.smprpg.block.behaviors

import net.momirealms.craftengine.core.block.BlockDefinition
import net.momirealms.craftengine.core.block.behavior.BlockBehaviorFactory
import net.momirealms.craftengine.core.block.entity.BlockEntity
import xyz.devvydont.smprpg.block.entity.FreezerBlockEntityController
import xyz.devvydont.smprpg.util.formatting.Symbols

class FreezerBlockBehavior(blockDefinition: BlockDefinition) :
    StationBlockBehavior<FreezerBlockEntityController>(blockDefinition, FreezerBlockEntityController::class.java, TITLE) {

    override fun createBlockEntityController(blockEntity: BlockEntity) = FreezerBlockEntityController(blockEntity)

    companion object {
        private const val TITLE = "<white>${Symbols.OFFSET_NEG_1 + Symbols.FREEZER_MENU}</white>${Symbols.OVERLAY_BG_OFFSET_STANDARD + Symbols.OFFSET_NEG_8 + Symbols.OFFSET_NEG_3}<#3f3f3f>                   Freezer</#3f3f3f>"
        val FACTORY = BlockBehaviorFactory { block, _ -> FreezerBlockBehavior(block) }
    }
}
