import org.bukkit.*; import org.bukkit.block.Block; import java.util.*;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
public class Isle extends org.bukkit.plugin.java.JavaPlugin {
    public void onEnable() { Bukkit.getScheduler().runTaskLater(this, () -> { try { go(); } catch (Throwable t) { getLogger().log(java.util.logging.Level.SEVERE, "ISLE threw", t); } getLogger().info("ISLE DONE"); }, 120); }
    String count(World w, int x0, int y0, int z0, int x1, int y1, int z1) { Map<String,Integer> m = new TreeMap<>();
        for (int x = x0; x < x1; x++) for (int y = Math.max(y0, w.getMinHeight()); y < Math.min(y1, w.getMaxHeight()); y++) for (int z = z0; z < z1; z++) { Block b = w.getBlockAt(x, y, z); if (b.getType().isAir()) continue; var s = CraftEngineBlocks.getCustomBlockState(b); m.merge(s != null ? "*" + s.owner().value().id() : b.getType().name(), 1, Integer::sum); }
        return m.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(14).toList().toString(); }
    void go() {
        var w = Bukkit.getWorld(NamespacedKey.fromString("smprpg:the_aether")); int i = 0; getLogger().info("ISLE height " + w.getMinHeight() + ".." + w.getMaxHeight());
        String[] t = {"binary_sapling", "golden_oak_sapling", "skyroot_sapling", "crystal_sapling"}; i = 0;
        for (String f : t) { int x = 5000 + 64 * i++; for (int cx = (x >> 4) - 2; cx < (x >> 4) + 3; cx++) for (int cz = -2; cz < 3; cz++) w.getChunkAt(cx, cz);
            int grown = 0; Map<String,Integer> tot = new TreeMap<>(); String last = "";
            for (int k = 0; k < 8; k++) {
                for (int a = -12; a < 13; a++) for (int b = -12; b < 13; b++) for (int y = 60; y < 125; y++) w.getBlockAt(x + a, y, b).setType(y < 65 ? Material.DIRT : Material.AIR, false);
                var at = w.getBlockAt(x, 65, 0); boolean placed = CraftEngineBlocks.place(at.getLocation(), net.momirealms.craftengine.core.util.Key.of("smprpg:" + f), false);
                int n = 0; var st = CraftEngineBlocks.getCustomBlockState(at); for (; n < 400; n++) { st = CraftEngineBlocks.getCustomBlockState(at); if (st == null || !st.owner().value().id().toString().endsWith(f)) break; at.applyBoneMeal(org.bukkit.block.BlockFace.UP); }
                if (n < 400) { grown++; last = count(w, x - 12, 65, -12, x + 13, 125, 13); } else last += " stuck placed=" + placed;
            }
            getLogger().info("ISLE tree " + f + " grown=" + grown + "/8 last=" + last); }
        for (String dim : List.of("smprpg:the_aether", "minecraft:the_end")) { var d = Bukkit.getWorld(NamespacedKey.fromString(dim)); int o = dim.endsWith("end") ? 100 : 0;
            for (int cx = o; cx < o + 18; cx++) for (int cz = 0; cz < 18; cz++) d.getChunkAt(cx, cz);
            Map<String,Integer> m = new TreeMap<>(); for (int x = o * 16; x < (o + 18) * 16; x++) for (int z = 0; z < 288; z++) for (int y = d.getMinHeight(); y < d.getMaxHeight(); y++) { var b = d.getBlockAt(x, y, z); if (b.getType().isAir()) continue; var q = CraftEngineBlocks.getCustomBlockState(b); if (q != null) { String id = q.owner().value().id().toString(); if (id.contains("wood") || id.contains("log") || id.contains("prism") || id.contains("aercloud")) m.merge(id, 1, Integer::sum); } }
            getLogger().info("ISLE natural trees " + dim + " " + m); }
    }
}
