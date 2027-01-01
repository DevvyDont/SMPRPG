import java.util.UUID; import org.bukkit.*; import org.bukkit.entity.Player; import org.bukkit.inventory.*;
import net.minecraft.world.inventory.ContainerInput; import net.minecraft.network.protocol.game.*;
public class Dupe extends org.bukkit.plugin.java.JavaPlugin {
    void difficulty(Player p) { try {
        var cl = Bukkit.getPluginManager().getPlugin("SMPRPG").getClass().getClassLoader();
        Class<?> ds = Class.forName("xyz.devvydont.smprpg.services.DifficultyService", true, cl), pl = Class.forName("xyz.devvydont.smprpg.SMPRPG", true, cl);
        Object svc = pl.getMethod("getService", Class.class).invoke(null, ds);
        for (var m : ds.getMethods()) if (m.getName().equals("setDifficulty")) m.invoke(svc, p, m.getParameterTypes()[1].getEnumConstants()[2]);
    } catch (ReflectiveOperationException x) { throw new RuntimeException(x); } }
    Player join(String n) {
        var srv = ((org.bukkit.craftbukkit.CraftServer) Bukkit.getServer()).getServer();
        var prof = new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(("OfflinePlayer:" + n).getBytes()), n);
        var sp = new net.minecraft.server.level.ServerPlayer(srv, srv.overworld(), prof, net.minecraft.server.level.ClientInformation.createDefault());
        var c = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(c); c.address = new java.net.InetSocketAddress("127.0.0.1", 1);
        try { difficulty(sp.getBukkitEntity()); } catch (RuntimeException x) { getLogger().info("DUPE early difficulty: " + x.getCause()); }
        srv.getPlayerList().placeNewPlayer(c, sp, net.minecraft.server.network.CommonListenerCookie.createInitial(prof, false)); return sp.getBukkitEntity(); }
    void later(int t, Runnable r) { Bukkit.getScheduler().runTaskLater(this, () -> { try { r.run(); } catch (Throwable x) { getLogger().log(java.util.logging.Level.SEVERE, "DUPE threw", x); getLogger().info("DUPE DONE"); } }, t); }
    void click(Player p, int slot, ContainerInput in) { var h = ((org.bukkit.craftbukkit.entity.CraftPlayer) p).getHandle(); var m = h.containerMenu;
        h.connection.handleContainerClick(new ServerboundContainerClickPacket(m.containerId, m.getStateId(), (short) slot, (byte) 0, in, new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>(), net.minecraft.network.HashedStack.EMPTY)); }
    String s(ItemStack i) { return i == null || i.isEmpty() ? "empty" : i.getAmount() + "x" + i.getType(); }
    void log(Player p, String w) { var t = p.getOpenInventory().getTopInventory(); getLogger().info("DUPE [menu size " + t.getSize() + "] " + w + ": cursor=" + s(p.getItemOnCursor()) + " grid=" + s(t.getItem(10)) + " result=" + s(t.getItem(24))); }
    @Override public void onEnable() { later(100, () -> { var p = join("DupeProbe"); later(60, () -> start(p)); }); }
    void start(Player p) { p.getInventory().clear(); p.openWorkbench(null, true); later(10, () -> {
        p.getOpenInventory().getTopInventory().setItem(10, new ItemStack(Material.OAK_LOG, 2)); click(p, 60, ContainerInput.PICKUP);
        later(5, () -> { log(p, "2 logs placed"); click(p, 24, ContainerInput.PICKUP);
            later(5, () -> { log(p, "after one normal craft"); round(p, 1); }); }); }); }
    void round(Player p, int n) { if (n > 5) { getLogger().info("DUPE DONE"); return; } click(p, 60, ContainerInput.PICKUP_ALL); later(5, () -> { log(p, "after double-click " + n); round(p, n + 1); }); }
}
