package xyz.devvydont.smprpg

import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.NamedTextColor
import net.momirealms.craftengine.core.plugin.CraftEngine
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import xyz.devvydont.smprpg.ability.listeners.PlayerFreezeService
import xyz.devvydont.smprpg.block.behaviors.SMPRPGBlockBehaviors
import xyz.devvydont.smprpg.block.behaviors.SMPRPGItemBehaviors
import xyz.devvydont.smprpg.gui.items.search.ItemBrowserCache
import xyz.devvydont.smprpg.items.listeners.ToolListeners
import xyz.devvydont.smprpg.lifecycle.Lifecycle
import xyz.devvydont.smprpg.lifecycle.ServiceRegistry
import xyz.devvydont.smprpg.listeners.ShutdownListener
import xyz.devvydont.smprpg.listeners.advancement.AdvancementTriggerListener
import xyz.devvydont.smprpg.listeners.block.*
import xyz.devvydont.smprpg.listeners.crafting.AnvilMenuListener
import xyz.devvydont.smprpg.listeners.crafting.CraftingTableMenuListener
import xyz.devvydont.smprpg.listeners.damage.*
import xyz.devvydont.smprpg.listeners.entity.CatPufferfishPoisonListener
import xyz.devvydont.smprpg.listeners.entity.HealthRegenerationListener
import xyz.devvydont.smprpg.listeners.entity.HealthScaleListener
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
import xyz.devvydont.smprpg.util.time.TickTime

class SMPRPG : JavaPlugin() {
    private val services = ServiceRegistry(this)

    /** Listeners that aren't core enough to be services. They stop first, because they use the services. */
    private val listeners = Lifecycle(this, "General listeners")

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
        services.add(DamageService()) // Logic for most damage calculations.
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

        services.start()

        listeners.listen(
            HealthScaleListener(), // Makes health scale update correctly.
            HealthRegenerationListener(), // Scales HP regeneration based on max HP.
            DimensionPortalLockingListener(), // Implements dimension requirements.
            AnvilMenuListener(), // Replaces the vanilla anvil GUI with our custom anvil menu.
            CraftingTableMenuListener(), // Replaces the vanilla crafting table with our custom crafting menu.
            PvPListener(), // Disables PVP in certain contexts.
            StructureEntitySpawnListener(), // Allows entities to spawn as the level of the structure they're in.
            LootListener(), // Overrides vanilla loot tables by injecting our items into it.
            TrialChamberVaultFix(), // Allows trial chambers to work with our custom item system.
            SlimeRapidAttackFixListener(), // Fixes the vanilla bug of slimes being able to attack every tick.
            MultiBlockBreakListener(), // Lets tools break several blocks at once.
            MeleeVisualListener(), // Visuals melee attack particles for weapons like staffs
            XPOrbDisablerListener(), // Overrides experience orb drops, as to disable vanilla EXP
            ItemDurabilityListener(), // Prevents items from fully breaking, capping them at 1 durability remaining.
            EquipmentRequirementValidationListener(), // Validates skill requirements, disallowing items to be used if you do not meet requirements.
            UnderwaterArrowListener(), // Listens for arrows that are shot underwater
            CraftEngineBlockEventListener(), // Listens for custom "events" sent by CraftEngine
            AscendingBlockListener(), // Listens for transitions regarding the Aether, including portal manufacture
            AdvancementTriggerListener(), // Listens for bukkit events to award advancement criterion
            PlayerInventoryButtonsListener(), // Listens for events regarding player inventory buttons.
            CustomNoteblockSoundListener(), // Listens for custom note block instruments
            CatPufferfishPoisonListener(), // Feeding our pufferfish to a cat poisons it.
            NameTagListener(), // Restores name tag usage (dialog + PDC) now that the vanilla anvil GUI is gone.
            ToolListeners(), // Listens for events related to tool progression/management
            StationListener(), // Limits what players can move in cooking pots and freezers.
            VillagerTradeListener(), // Replaces vanilla villager trades with our own.
            ShutdownListener(), // Returns items in open menus and saves stations when the server stops.
        )

        // Begin gradually indexing the item browser registry (used by /search). This spreads the expensive item
        // generation across many ticks instead of freezing the server the first time someone opens the browser.
        listeners.onClose { ItemBrowserCache.shutdown() }
        ItemBrowserCache.beginBuild()

        // CraftEngine Compat

        // Leveler provider, allows us to add skill xp with CraftEngine script functions
        CraftEngine.instance().compatibilityManager().registerLevelerProvider(CraftEngineLevelerProvider("smprpg"))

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
        listeners.close()
        services.close()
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
        fun <T : IService> getService(clazz: Class<T>): T {
            val plugin = INSTANCE
                ?: throw IllegalStateException("Plugin is not initialized yet! You cannot call this!")
            return plugin.services.get(clazz)
        }
    }
}
