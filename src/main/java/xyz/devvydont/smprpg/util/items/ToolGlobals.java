package xyz.devvydont.smprpg.util.items;

import io.papermc.paper.datacomponent.item.Tool;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.keys.tags.BlockTypeTagKeys;
import net.kyori.adventure.util.TriState;
import org.bukkit.Registry;
import org.bukkit.block.BlockType;
import org.jetbrains.annotations.NotNull;

public class ToolGlobals {

    public static final int WOOD_TOOL_DURABILITY = 64;
    public static final int STONE_TOOL_DURABILITY = 80;
    public static final int DIAMOND_TOOL_DURABILITY = 1_024;

    public static final int IRON_TOOL_POWER = 7;
    public static final int GOLD_TOOL_POWER = 10;
    public static final int STEEL_TOOL_POWER = 11;
    public static final int MITHRIL_TOOL_POWER = 12;
    public static final int NETHERITE_TOOL_POWER = 40;
    public static final int DIAMOND_TOOL_POWER = 15;

    public static final int WOOD_TOOL_SPEED = 200;
    public static final int COPPER_TOOL_SPEED = 400;
    public static final int IRON_TOOL_SPEED = 600;
    public static final int GOLD_TOOL_SPEED = 800;
    public static final int NETHERITE_TOOL_SPEED = 1600;
    public static final int STONE_TOOL_SPEED = 400;
    public static final int DIAMOND_TOOL_SPEED = 800;

    public static final int STONE_TOOL_MINING_POWER = 2;
    public static final int DIAMOND_TOOL_MINING_POWER = 5;

    // Attack Cooldowns
    public static final double FISHING_ROD_COOLDOWN = -0.5;

    // Tool Components
    public static final Registry<@NotNull BlockType> blockRegistry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BLOCK);

}
