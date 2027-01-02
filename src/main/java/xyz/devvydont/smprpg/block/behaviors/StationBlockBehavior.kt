package xyz.devvydont.smprpg.block.behaviors

import net.minecraft.world.level.LevelAccessor
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor
import net.momirealms.craftengine.bukkit.block.behavior.BukkitBlockBehavior
import net.momirealms.craftengine.bukkit.plugin.gui.BukkitInventory
import net.momirealms.craftengine.bukkit.util.LocationUtils
import net.momirealms.craftengine.core.block.BlockDefinition
import net.momirealms.craftengine.core.block.ImmutableBlockState
import net.momirealms.craftengine.core.block.behavior.EntityBlock
import net.momirealms.craftengine.core.block.behavior.WorldlyContainerHolder
import net.momirealms.craftengine.core.entity.player.InteractionHand
import net.momirealms.craftengine.core.entity.player.InteractionResult
import net.momirealms.craftengine.core.plugin.context.PlayerOptionalContext
import net.momirealms.craftengine.core.util.AdventureHelper
import net.momirealms.craftengine.core.world.BlockPos
import net.momirealms.craftengine.core.world.CEWorld
import net.momirealms.craftengine.core.world.context.UseOnContext
import xyz.devvydont.smprpg.block.entity.StationBlockEntityController

/** Opens the menu of a station when someone uses the block, and lets hoppers reach its items. */
abstract class StationBlockBehavior<C : StationBlockEntityController<*>>(
    blockDefinition: BlockDefinition,
    private val controllerType: Class<C>,
    private val title: String,
) : BukkitBlockBehavior(blockDefinition), EntityBlock, WorldlyContainerHolder {

    private var controllerId = -1

    override fun initControllerId(id: Int) {
        controllerId = id
    }

    override fun useWithoutItem(context: UseOnContext, state: ImmutableBlockState?): InteractionResult {
        val player = context.player ?: return InteractionResult.SUCCESS_AND_CANCEL
        val station = stationAt(context.level.storageWorld(), context.clickedPos) ?: return InteractionResult.FAIL
        BukkitInventory(station.inventory).open(player, AdventureHelper.deserialize(title, PlayerOptionalContext.of(player)))
        player.swingHand(InteractionHand.MAIN_HAND)
        return InteractionResult.SUCCESS_AND_CANCEL
    }

    /** CraftEngine passes this on to Minecraft, so it has to be the vanilla container and not the Bukkit inventory. */
    override fun getContainer(thisBlock: Any, args: Array<Any?>): Any? {
        val world = (args[1] as LevelAccessor).minecraftWorld.world
        return stationAt(BukkitAdaptor.adapt(world).storageWorld(), LocationUtils.fromBlockPos(args[2]))?.container
    }

    protected fun stationAt(world: CEWorld, position: BlockPos): C? =
        world.getBlockEntityAtIfLoaded(position)?.controller?.let<C, C>(controllerType, controllerId) { it }
}
