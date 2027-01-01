package xyz.devvydont.smprpg

import io.papermc.paper.threadedregions.scheduler.AsyncScheduler
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.NamedTextColor
import net.momirealms.craftengine.core.item.recipe.result.PostProcessors
import net.momirealms.craftengine.core.plugin.CraftEngine
import net.momirealms.craftengine.core.plugin.locale.MessageConstants
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.Listener
import org.bukkit.plugin.java.JavaPlugin
import xyz.devvydont.smprpg.ability.listeners.PlayerFreezeService
import xyz.devvydont.smprpg.block.behaviors.SMPRPGBlockBehaviors
import xyz.devvydont.smprpg.block.behaviors.SMPRPGItemBehaviors
import xyz.devvydont.smprpg.gui.items.search.ItemBrowserCache
import xyz.devvydont.smprpg.items.CraftEngineItemSource
import xyz.devvydont.smprpg.items.listeners.ToolListeners
import xyz.devvydont.smprpg.listeners.ShutdownListener
import xyz.devvydont.smprpg.listeners.advancement.AdvancementTriggerListener
import xyz.devvydont.smprpg.listeners.block.*
import xyz.devvydont.smprpg.listeners.crafting.AnvilMenuListener
import xyz.devvydont.smprpg.listeners.crafting.CraftingTableMenuListener
import xyz.devvydont.smprpg.listeners.damage.*
import xyz.devvydont.smprpg.listeners.entity.CatPufferfishPoisonListener
import xyz.devvydont.smprpg.listeners.entity.HealthRegenerationListener
import xyz.devvydont.smprpg.listeners.entity.HealthScaleListener
import xyz.devvydont.smprpg.listeners.entity.PlayerInputListener
import xyz.devvydont.smprpg.listeners.entity.PlayerInventoryButtonsListener
import xyz.devvydont.smprpg.listeners.entity.StructureEntitySpawnListener
import xyz.devvydont.smprpg.listeners.item.EquipmentRequirementValidationListener
import xyz.devvydont.smprpg.listeners.item.ItemDurabilityListener
import xyz.devvydont.smprpg.listeners.nametag.NameTagListener
import xyz.devvydont.smprpg.loot.LootListener
import xyz.devvydont.smprpg.market.MarketService
import xyz.devvydont.smprpg.services.*
import xyz.devvydont.smprpg.trading.VillagerTradeListener
import xyz.devvydont.smprpg.skills.CraftEngineLevelerProvider
import xyz.devvydont.smprpg.util.animations.AnimationService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.listeners.ToggleableListener
import xyz.devvydont.smprpg.util.time.TickTime
import net.momirealms.craftengine.core.util.Key as CEKey


class SMPRPG : JavaPlugin() {
    /**
     * A list of listeners that provide basic game mechanics that can be toggled on and off.
     */
    var generalListeners: MutableList<ToggleableListener> = ArrayList()

    /**
     * A list of services that are meant to provide core plugin functionality between other services.
     */
    var services: MutableList<IService> = ArrayList()

    /**
     * The services whose setup completed. Startup aborts when a service fails, and the server still disables the plugin
     * afterwards, so only these are safe to clean up.
     */
    private val startedServices: MutableList<IService> = ArrayList()

    fun getServices(): MutableCollection<IService> {
        return services
    }

    val listeners: MutableCollection<ToggleableListener>
        get() = generalListeners

    override fun onEnable() {
        INSTANCE = this
        saveDefaultConfig()

        // Instantiate services. As a programmer, if you create a service class in the codebase you should have it
        // instantiated here no matter what to prevent runtime exceptions from nonexistent services.
        // Services are meant to be singleton instances that ALWAYS exist.
        services.add(EconomyService()) // Allows transactions/money to work.
        services.add(ChatService()) // Provides plugin with player display names and chat formatting.
        services.add(EnchantmentService()) // Provides base enchantment functionality.
        services.add(AttributeService()) // Provides custom attribute functionality.
        services.add(EntityDamageCalculatorService()) // Logic for most damage calculations.
        services.add(ItemService()) // Provides custom items and handlers for them.
        services.add(AbilityService()) // Provides just about anything entity related, attributes, stats, etc.
        services.add(EntityService()) // Provides just about anything entity related, attributes, stats, etc.
        services.add(DifficultyService()) // Allows players to tweak their profile experience.
        services.add(SpecialEffectService()) // Implements the "ailments" system.
        services.add(SkillService()) // Logic for skills/skill experience for players.
        services.add(DropsService()) // Implements the "drop protection" mechanic, as well as some other QoL.
        services.add(FishingService()) // Implements fishing rework.
        services.add(RecipeService()) // Implements custom recipes.
        services.add(BlockLootService()) // Implements custom block drop behavior.
        services.add(ActionBarService()) // Broadcasts player information to player action bars.
        services.add(UnstableListenersService()) // Implements some listeners that depend on ProtocolLib.
        services.add(AnimationService()) // Mainly provides GUIs with an easy-to-use animation API.
        services.add(BlockBreakingService())
        services.add(WardrobeService()) // Manages wardrobe slot upgrades and progression.
        services.add(PlayerFreezeService()) // Manages player freezing, for NPCs, abilities, etc.
        services.add(MarketService()) // Manages the auction house and bazaar marketplace systems.
        services.add(SlayerService()) // Manages slayer quests
        services.add(LootService()) // Manages client sided, refreshable loot containers
        services.add(AetherDimensionService()) // Manages Aether dimensional interactions
        services.add(CropCritterService()) // Manages Crop Critter spawning and heartbeats

        // Start all the services. Make sure nothing goes wrong.
        for (service in services) {
            service.setup()
            startedServices.add(service)
            logger.info(service.javaClass.getSimpleName() + " service successfully enabled!")

            // If this service wants to listen to events, register it.
            // Keep in mind there's two cases here, one where a service wants to be toggleable and another where
            // the events should *always* fire, unless we manually unregister it the intended bukkit way.
            if (service is ToggleableListener) {
                service.start()
                logger.info(service.javaClass.getSimpleName() + " is now listening to events and can be toggled on/off.")
            } else if (service is Listener) {
                server.pluginManager.registerEvents(service, INSTANCE!!)
                logger.info(service.javaClass.getSimpleName() + " is now listening to events.")
            }
        }

        // Initialize the general listeners that aren't core enough to be considered services.
        generalListeners.add(EnvironmentalDamageListener()) // Scales environmental damage to be percentage based.
        generalListeners.add(HealthScaleListener()) // Makes health scale update correctly.
        generalListeners.add(HealthRegenerationListener()) // Scales HP regeneration based on max HP.
        generalListeners.add(AbsorptionDamageFix()) // Makes absorption work correctly.
        generalListeners.add(DimensionPortalLockingListener()) // Implements dimension requirements.
        generalListeners.add(AnvilMenuListener()) // Replaces the vanilla anvil GUI with our custom anvil menu.
        generalListeners.add(CraftingTableMenuListener()) // Replaces the vanilla crafting table with our custom crafting menu.
        generalListeners.add(PvPListener()) // Disables PVP in certain contexts.
        generalListeners.add(StructureEntitySpawnListener()) // Allows entities to spawn as the level of the structure they're in.
        generalListeners.add(LootListener()) // Overrides vanilla loot tables by injecting our items into it.
        generalListeners.add(TrialChamberVaultFix()) // Allows trial chambers to work with our custom item system.
        generalListeners.add(SlimeRapidAttackFixListener()) // Fixes the vanilla bug of slimes being able to attack every tick.
        generalListeners.add(MultiBlockBreakListener()) // Fixes the vanilla bug of slimes being able to attack every tick.
        generalListeners.add(MeleeVisualListener())  // Visuals melee attack particles for weapons like staffs
        generalListeners.add(XPOrbDisablerListener())  // Overrides experience orb drops, as to disable vanilla EXP
        generalListeners.add(ItemDurabilityListener())  // Prevents items from fully breaking, capping them at 1 durability remaining.
        generalListeners.add(EquipmentRequirementValidationListener())  // Validates skill requirements, disallowing items to be used if you do not meet requirements.
        generalListeners.add(UnderwaterArrowListener())  // Listens for arrows that are shot underwater
        generalListeners.add(CraftEngineBlockEventListener())  // Listens for custom "events" sent by CraftEngine
        generalListeners.add(AscendingBlockListener())  // Listens for transitions regarding the Aether, including portal manufacture
        generalListeners.add(AdvancementTriggerListener())  // Listens for bukkit events to award advancement criterion
        generalListeners.add(PlayerInventoryButtonsListener())  // Listens for events regarding player inventory buttons.
        generalListeners.add(CustomNoteblockSoundListener())  // Listens for custom note block instruments
        generalListeners.add(PlayerInputListener())  // Listens for player inputs
        generalListeners.add(CatPufferfishPoisonListener())  // Feeding our pufferfish to a cat poisons it.
        generalListeners.add(NameTagListener())  // Restores name tag usage (dialog + PDC) now that the vanilla anvil GUI is gone.
        generalListeners.add(ToolListeners())  // Listens for events related to tool progression/management
        generalListeners.add(VillagerTradeListener())  // Replaces vanilla villager trades with our own.

        generalListeners.add(ShutdownListener())  // Returns items in open menus and saves stations when the server stops.

        // Uncomment this if you want some debugging events.
//        generalListeners.add(new DebuggingListeners());  // Enables some debugging functionality.

        // Start all of them.
        for (listener in generalListeners) listener.start()

        // Begin gradually indexing the item browser registry (used by /search). This spreads the expensive item
        // generation across many ticks instead of freezing the server the first time someone opens the browser.
        ItemBrowserCache.beginBuild()


        // CraftEngine Compat

        // Leveler provider, allows us to add skill xp with CraftEngine script functions
        CraftEngine.instance().compatibilityManager().registerLevelerProvider(CraftEngineLevelerProvider("smprpg"))

        // Item source provider, allows us to use items generated via the ItemService in CraftEngine contexts.
        //CraftEngine.instance().compatibilityManager().registerItemSource(CraftEngineItemSource("smprpg"))



        // Initialize our CraftEngine block behaviors
        // TODO: This can be deleted if we ever directly access this class, we never do so currently
        SMPRPGBlockBehaviors()
        SMPRPGItemBehaviors()
        Bukkit.getScheduler().runTaskLater(this, Runnable {
            // Reloads CraftEngine's config, since we need to have config available both before and after plugin load.
            Bukkit.getServer().dispatchCommand(
                Bukkit.getServer().consoleSender,
                "ce reload"
            )
        }, TickTime.TICK)
    }

    override fun onDisable() {
        ItemBrowserCache.shutdown()
        for (service in startedServices) service.cleanup()
        for (listener in generalListeners) listener.stop()
    }

    override fun onLoad() {
        val pack = this.server.datapackManager.getPack(pluginMeta.name + "/provided")
        if (pack != null) {
            if (pack.isEnabled) {
                this.logger.info("The datapack loaded successfully!")
            } else {
                this.logger.warning("The datapack failed to load.")
            }
        }
    }

    companion object {
        var INSTANCE: SMPRPG? = null

        /**
         * A global shortcut to retrieve the plugin instance.
         * In Kotlin, you can use the 'plugin' variable anywhere in the codebase.
         * In Java, you can use the 'SMPRPG.getPlugin()' call to retrieve the plugin anywhere in the codebase.
         */
        @JvmStatic
        val plugin: SMPRPG
            get() = INSTANCE!!

        /**
         * Sends a message to all online operators. This can be used as an alert if something somewhat serious happens.
         * @param alert The component to show to operators.
         */
        @JvmStatic
        fun broadcastToOperators(alert: TextComponent) {
            Bukkit.getLogger().warning(alert.content())
            for (player in Bukkit.getOnlinePlayers()) if (player.isOp || player.permissionValue("smprpg.receiveopmessages")
                    .toBooleanOrElse(false)
            ) player.sendMessage(ComponentUtils.alert(ComponentUtils.create("OP MSG", NamedTextColor.DARK_RED), alert))
        }

        /**
         * Sends a message to all online operators. This can be used as an alert if something somewhat serious happens.
         * The player parameter is a way to provide additional context by supplying a player who "caused" this message.
         * @param player The player that caused this interaction.
         * @param alert The component to show to operators.
         */
        @JvmStatic
        fun broadcastToOperatorsCausedBy(player: Player, alert: TextComponent) {
            Bukkit.getLogger().warning(alert.content())
            for (op in Bukkit.getOnlinePlayers()) if (op.isOp || op.permissionValue("smprpg.receiveopmessages")
                    .toBooleanOrElse(false)
            ) {
                op.sendMessage(
                    ComponentUtils.alert(
                        ComponentUtils.create("OP MSG", NamedTextColor.DARK_RED),
                        ComponentUtils.create("(Caused by " + player.name + ") ", NamedTextColor.RED).append(alert)
                    )
                )
            }
        }

        /**
         * The core method for cross plugin module communication.
         * Attempts to find a service that is of type clazz. They are programmatically guaranteed to exist.
         * If a service does not exist, a runtime exception will throw as this is a critical level programmer
         * error, as you should never reference services that don't exist.
         * @param clazz The class of the service you want.
         * @return The [IService] instance. If not found, an application exception throws.
         */
        @JvmStatic
        fun <T : IService?> getService(clazz: Class<T>): T {

            if (INSTANCE == null)
                throw IllegalStateException("Plugin is not initialized yet! You cannot call this!")
            val plugin = INSTANCE!!

            for (service in plugin.getServices())
                if (clazz.isAssignableFrom(service.javaClass))
                    return clazz.cast(service)

            plugin.logger.severe("Service " + clazz.getName() + " not instantiated. Did you forget to create it?")
            throw RuntimeException("Service " + clazz.getName() + " not instantiated?")
        }

        /**
         * Attempts to find a listener that is of type clazz. They are not guaranteed to exist.
         * @param clazz The class of the listener you want.
         * @return The [ToggleableListener] instance. If not found, returns null.
         */
        @JvmStatic
        fun <T : ToggleableListener?> getListener(clazz: Class<T>): T? {
            if (INSTANCE == null)
                throw IllegalStateException("Plugin is not initialized yet! You cannot call this!")
            val plugin = INSTANCE!!

            for (listener in plugin.listeners)
                if (clazz.isAssignableFrom(listener.javaClass))
                    return clazz.cast(listener)
            return null
        }
    }
}
