import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Villager;
import org.bukkit.entity.Villager.Profession;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public class Probe extends JavaPlugin {
    public static class Dbg implements org.bukkit.event.Listener {
        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR) public void d(org.bukkit.event.player.PlayerInteractEvent e) { if (e.getAction().isLeftClick()) last += " " + e.getAction() + ":" + e.useInteractedBlock() + "/" + e.useItemInHand(); }
        int dmg, swing, brk; String last = "";
        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR) public void a(org.bukkit.event.block.BlockDamageEvent e) { dmg++; last = e.getBlock().getType() + " insta=" + e.getInstaBreak() + " cancelled=" + e.isCancelled(); }
        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR) public void b(io.papermc.paper.event.player.PlayerArmSwingEvent e) { swing++; }
        @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR) public void c(org.bukkit.event.block.BlockBreakEvent e) { brk++; last += " breakCancelled=" + e.isCancelled(); }
    }
    Dbg dbg = new Dbg();
    int fail = 0;
    void check(String n, Object want, Object got) { boolean ok = want.equals(got); if (!ok) fail++; getLogger().info((ok ? "PASS " : "FAIL ") + n + " want=" + want + " got=" + got); }
    String name(ItemStack i) { return i.getAmount() + "x" + i.getType() + "[" + PlainTextComponentSerializer.plainText().serialize(i.effectiveName()) + "]" + (i.getEnchantments().isEmpty() ? "" : " ench" + i.getEnchantments().size()); }
    @Override public void onEnable() { Bukkit.getPluginManager().registerEvents(dbg, this); Bukkit.getScheduler().runTaskLater(this, this::run, 60); }
    void run() {
        for (String c : new String[]{"util.persistence.KeyStore", "util.persistence.CustomStructures"}) try {
            Class<?> k = Class.forName("xyz.devvydont.smprpg." + c, true, Bukkit.getPluginManager().getPlugin("SMPRPG").getClass().getClassLoader());
            getLogger().info("CASTLE " + c + " = " + k.getField("CASTLE_DWELLING").get(null));
        } catch (ReflectiveOperationException | LinkageError x) { getLogger().info("CASTLE " + c + " missing: " + x); }
        var reg = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (reg == null) { getLogger().info("NO ECONOMY PROVIDER"); return; }
        Economy e = reg.getProvider();
        check("provider", "SMPRPG", e.getName());
        OfflinePlayer a = Bukkit.getOfflinePlayer(new UUID(1, 1)), b = Bukkit.getOfflinePlayer(new UUID(2, 2));
        if (e.getBalance(a) == 1000.0) {
            check("overdraw rejected", false, e.withdrawPlayer(a, 1001).transactionSuccess());
            check("unchanged", 1000.0, e.getBalance(a));
            check("withdraw", true, e.withdrawPlayer(a, 250.4).transactionSuccess());
            check("rounded", 750.0, e.getBalance(a));
            check("negative rejected", false, e.depositPlayer(a, -5).transactionSuccess());
            check("NaN rejected", false, e.depositPlayer(a, Double.NaN).transactionSuccess());
            check("huge rejected", false, e.depositPlayer(a, 1e21).transactionSuccess());
            check("cap", false, e.depositPlayer(a, 999_999_999_999.0).transactionSuccess());
            check("deposit", true, e.depositPlayer(a, 50).transactionSuccess());
            check("balance", 800.0, e.getBalance(a));
            check("b untouched", 1000.0, e.getBalance(b));
            long t = System.nanoTime(); for (int i = 0; i < 1000; i++) e.depositPlayer(b, 1); getLogger().info("1000 deposits ms=" + (System.nanoTime() - t) / 1_000_000);
        } else { check("PERSISTED a", 800.0, e.getBalance(a)); check("PERSISTED b", 2000.0, e.getBalance(b)); }
        players(e);
    }

    org.bukkit.entity.Player join(String n) {
        var srv = ((org.bukkit.craftbukkit.CraftServer) Bukkit.getServer()).getServer();
        var prof = new com.mojang.authlib.GameProfile(UUID.nameUUIDFromBytes(("OfflinePlayer:" + n).getBytes()), n);
        var sp = new net.minecraft.server.level.ServerPlayer(srv, srv.overworld(), prof, net.minecraft.server.level.ClientInformation.createDefault());
        var c = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(c);
        c.address = new java.net.InetSocketAddress("127.0.0.1", 1);
        srv.getPlayerList().placeNewPlayer(c, sp, net.minecraft.server.network.CommonListenerCookie.createInitial(prof, false));
        return sp.getBukkitEntity();
    }
    net.minecraft.server.level.ServerPlayer nms(org.bukkit.entity.Player p) { return ((org.bukkit.craftbukkit.entity.CraftPlayer) p).getHandle(); }
    void later(int t, Runnable r) { Bukkit.getScheduler().runTaskLater(this, () -> { try { r.run(); } catch (Throwable x) { fail++; getLogger().log(java.util.logging.Level.SEVERE, "FAIL threw", x); } }, t); }
    void mine(org.bukkit.entity.Player p, boolean swing, String label, boolean want, Runnable next) {
        var b = p.getWorld().getBlockAt(100, 200, 100); b.setType(org.bukkit.Material.DIRT);
        var l = new org.bukkit.Location(p.getWorld(), 100.5, 201, 100.5, 0, 90); p.teleport(l); p.setGameMode(org.bukkit.GameMode.SURVIVAL);
        later(10, () -> {
            var pos = new net.minecraft.core.BlockPos(100, 200, 100);
            nms(p).connection.handlePlayerAction(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, pos, net.minecraft.core.Direction.UP, 1));
            int[] t = {0};
            Bukkit.getScheduler().runTaskTimer(this, task -> {
                if (swing) nms(p).connection.handlePunch(net.minecraft.network.protocol.game.ServerboundPunchPacket.INSTANCE);
                if (t[0] == 3) getLogger().info("DBG damage=" + dbg.dmg + " swing=" + dbg.swing + " break=" + dbg.brk + " last=" + dbg.last + " target=" + p.getTargetBlockExact(5) + " loc=" + p.getLocation() + " loaded=" + nms(p).connection.hasClientLoaded() + " mode=" + p.getGameMode() + " dead=" + p.isDead());
                if (++t[0] < 200 && !b.getType().isAir()) return;
                task.cancel(); getLogger().info(label + " ticks=" + t[0] + " damage=" + dbg.dmg + " swing=" + dbg.swing + " break=" + dbg.brk + " " + dbg.last); check(label, want, b.getType().isAir()); next.run();
            }, 0, 1);
        });
    }
    String trades(Villager v) { var sb = new StringBuilder(); for (var r : v.getRecipes()) { for (var i : r.getIngredients()) sb.append(name(i)).append("+"); sb.append("->").append(name(r.getResult())).append("; "); } return sb.toString(); }
    void talk(org.bukkit.entity.Player p, Villager v) { nms(p).connection.handleInteract(new net.minecraft.network.protocol.game.ServerboundInteractPacket(v.getEntityId(), net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.Vec3(0, 1, 0), false)); }
    void players(Economy e) {
        try {
            var pl = new net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket(net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR, false, false, 0, 0, 0, 0f, 0f, 0f, 0f, 77);
            var pc = com.comphenix.protocol.events.PacketContainer.fromPacket(pl);
            check("particle type", org.bukkit.Particle.DAMAGE_INDICATOR, pc.getNewParticles().read(0).getParticle()); check("particle count", 77, pc.getIntegers().read(0));
        } catch (Throwable x) { fail++; getLogger().log(java.util.logging.Level.SEVERE, "FAIL particles", x); }
        var p = join("ProbeOne"); var q = join("ProbeTwo");
        later(100, () -> {
            check("online", 2, Bukkit.getOnlinePlayers().size());
            double x = e.getBalance(p), y = e.getBalance(q);
            getLogger().info("balances " + x + " " + y);
            p.performCommand("pay ProbeTwo 100"); check("paid from", x - 100, e.getBalance(p)); check("paid to", y + 100, e.getBalance(q));
            p.performCommand("pay ProbeTwo 99999999"); check("overpay", x - 100, e.getBalance(p));
            p.performCommand("pay ProbeOne 5"); check("selfpay", x - 100, e.getBalance(p));
            mine(p, false, "mine without swinging", false, () -> mine(p, true, "mine while swinging", true, () -> villagers(p)));
        });
    }
    void villagers(org.bukkit.entity.Player p) {
        var w = p.getWorld(); for (int i = -3; i < 4; i++) for (int k = -3; k < 4; k++) w.getBlockAt(i, 200, k).setType(org.bukkit.Material.STONE);
        p.teleport(new org.bukkit.Location(w, .5, 201, .5));
        var at = new org.bukkit.Location(w, 1.5, 201, .5);
        for (int kind = 0; kind < 3; kind++) {
            final int k = kind;
            later(10 + 20 * kind, () -> {
                Villager v = w.spawn(at, Villager.class, x -> { x.setAI(false); x.setProfession(k == 2 ? Profession.ARMORER : Profession.TOOLSMITH); x.setVillagerLevel(k == 2 ? 4 : 5); });
                if (k == 1) { v.getRecipes(); v.setRecipes(java.util.List.of()); for (var key : java.util.List.copyOf(v.getPersistentDataContainer().getKeys())) if (key.getKey().contains("rolled")) v.getPersistentDataContainer().remove(key); check("emptied", 0, v.getRecipes().size()); }
                talk(p, v); String first = trades(v);
                getLogger().info("VILLAGER " + k + " " + first);
                check("villager " + k + " count", k == 2 ? 2 : 4, v.getRecipes().size());
                check("villager " + k + " menu", org.bukkit.event.inventory.InventoryType.MERCHANT, p.getOpenInventory().getType());
                check("villager " + k + " no raw emeralds", false, first.contains("EMERALD["));
                p.closeInventory(); talk(p, v); check("villager " + k + " stable", first, trades(v)); p.closeInventory(); v.remove();
            });
        }
        later(80, () -> { int plain = 0, n = 0; for (int i = 0; i < 400; i++) { Villager v = w.spawn(at, Villager.class, x -> { x.setProfession(Profession.ARMORER); x.setVillagerLevel(4); }); n += v.getRecipes().size(); for (var r : v.getRecipes()) if (r.getResult().getEnchantments().isEmpty()) plain++; v.remove(); }
            getLogger().info("armorer L4 trades=" + n + " unenchanted=" + plain); check("none plain", 0, plain);
            p.performCommand("balancetop"); more(p); });
    }
    void strip(Villager v) { for (var key : java.util.List.copyOf(v.getPersistentDataContainer().getKeys())) if (key.getKey().contains("rolled")) v.getPersistentDataContainer().remove(key); }
    void more(org.bukkit.entity.Player p) {
        var w = p.getWorld(); var at = new org.bukkit.Location(w, 1.5, 201, .5);
        Villager v = w.spawn(at, Villager.class, x -> { x.setAI(false); x.setProfession(Profession.TOOLSMITH); x.setVillagerLevel(1); });
        check("legacy start", 4, v.getRecipes().size()); strip(v); talk(p, v); check("legacy not duplicated", 4, v.getRecipes().size()); p.closeInventory();
        talk(p, v); check("legacy still stable", 4, v.getRecipes().size()); p.closeInventory();
        v.setVillagerLevel(3); talk(p, v); check("missed level caught up", 8, v.getRecipes().size()); p.closeInventory(); v.remove();
        int[] chats = {0};
        getServer().getPluginManager().registerEvent(io.papermc.paper.event.player.AsyncChatEvent.class, dbg, org.bukkit.event.EventPriority.MONITOR, (l, ev) -> { chats[0]++; getLogger().info("CHAT async=" + ev.isAsynchronous()); }, this);
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> { try {
            Class<?> k = Class.forName("xyz.devvydont.smprpg.services.ChatService", true, Bukkit.getPluginManager().getPlugin("SMPRPG").getClass().getClassLoader()); Object comp = k.getField("Companion").get(null);
            var r = (io.papermc.paper.chat.ChatRenderer) comp.getClass().getMethod("getCHAT_RENDERER").invoke(comp);
            var out = r.render(p, p.displayName(), net.kyori.adventure.text.Component.text("hello"), p); chats[0]++;
            getLogger().info("CHAT primary=" + Bukkit.isPrimaryThread() + " " + PlainTextComponentSerializer.plainText().serialize(out));
        } catch (Throwable x) { getLogger().log(java.util.logging.Level.SEVERE, "FAIL chat", x); } });
        String[] blocks = {"cooking_pot", "freezer", "reforge_table"};
        for (int i = 0; i < 3; i++) { var l = new org.bukkit.Location(w, -1, 201, i - 1); boolean ok = net.momirealms.craftengine.bukkit.api.CraftEngineBlocks.place(l, net.momirealms.craftengine.core.util.Key.of("smprpg:" + blocks[i]), false); check("place " + blocks[i], true, ok); }
        var z = w.spawn(at, org.bukkit.entity.Zombie.class, x -> { x.setAI(false); x.setRemoveWhenFarAway(false); }); double hp = z.getHealth(); int[] t = {0};
        Bukkit.getScheduler().runTaskTimer(this, task -> {
            if (!z.isDead() && t[0] % 15 == 0) nms(p).attack(((org.bukkit.craftbukkit.entity.CraftEntity) z).getHandle());
            if (++t[0] < 900 && !z.isDead()) return;
            task.cancel(); getLogger().info("zombie hp " + hp + " -> " + z.getHealth() + " after " + t[0] + " ticks"); check("zombie hurt", true, z.getHealth() < hp);
            if (!z.isDead()) z.damage(1e9, p); 
            later(60, () -> { check("zombie dead", true, z.isDead()); check("chat delivered", 1, chats[0]); getLogger().info("drops=" + w.getEntitiesByClass(org.bukkit.entity.Item.class).size()); getLogger().info("PROBE DONE fails=" + fail); });
        }, 1, 1);
    }
}
