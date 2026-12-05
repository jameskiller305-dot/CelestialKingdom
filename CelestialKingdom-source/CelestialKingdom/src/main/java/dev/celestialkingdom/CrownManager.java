package dev.celestialkingdom;

import dev.celestialkingdom.Layout.Feature;
import dev.celestialkingdom.Layout.FeatureType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.block.BlockState;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static dev.celestialkingdom.Consts.*;

/** Crown of Ascension: Heavenly Wrath + "The True Guardian" mechanics. */
public final class CrownManager {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final CelestialKingdomPlugin plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Map<Long, BlockDisplay>> markers = new HashMap<>();
    private final Map<UUID, Integer> portalCharge = new HashMap<>();
    private BukkitTask task;

    public CrownManager(CelestialKingdomPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean worn(Player p) { return plugin.items().wearsCrown(p); }

    public void start() { task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L); }

    public void stop() {
        if (task != null) task.cancel();
        for (Map<Long, BlockDisplay> m : markers.values()) for (BlockDisplay d : m.values()) d.remove();
        markers.clear();
    }

    public void cleanup(Player p) {
        Map<Long, BlockDisplay> m = markers.remove(p.getUniqueId());
        if (m != null) for (BlockDisplay d : m.values()) d.remove();
        portalCharge.remove(p.getUniqueId());
    }

    // ------------------------------------------------------------------ Heavenly Wrath

    public void wrath(Player p) {
        UUID id = p.getUniqueId();
        long now = System.currentTimeMillis();
        Long until = cooldowns.get(id);
        if (until != null && until > now) {
            p.sendActionBar(MM.deserialize("<gold>Heavenly Wrath recovers in " + ((until - now + 999) / 1000) + "s"));
            return;
        }
        cooldowns.put(id, now + plugin.getConfig().getInt("cooldowns.crown-seconds", 45) * 1000L);

        Location c = p.getLocation();
        World w = c.getWorld();
        w.playSound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f, 1.6f);
        w.playSound(c, Sound.BLOCK_BEACON_POWER_SELECT, 1.5f, 1.2f);

        // a massive golden beam + golden lightning around the wearer
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 7; i++) {
            double a = r.nextDouble(Math.PI * 2), d = i == 0 ? 0 : 2 + r.nextDouble(8);
            Location s = c.clone().add(Math.cos(a) * d, 0, Math.sin(a) * d);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                w.strikeLightningEffect(s);
                for (int y = 0; y < 45; y += 1) {
                    w.spawnParticle(Particle.DUST, s.getX(), s.getY() + y, s.getZ(), 2, 0.25, 0, 0.25, 0,
                            new Particle.DustOptions(Color.fromRGB(255, 205, 40), 2.2f));
                }
                w.spawnParticle(Particle.END_ROD, s, 30, 1, 0.3, 1, 0.2);
            }, i * 3L);
        }

        for (Entity e : p.getNearbyEntities(10, 10, 10)) {
            if (!(e instanceof LivingEntity le)) continue;
            if (e instanceof Player o) {
                if (o.getGameMode() == GameMode.CREATIVE || o.getGameMode() == GameMode.SPECTATOR) continue;
            } else if (!(e instanceof Enemy)) {
                continue;
            }
            if (le.getLocation().distanceSquared(c) > 100) continue;
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1));
            le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1));
            le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0));
        }
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
    }

    // ------------------------------------------------------------------ The True Guardian (twice a second)

    private final boolean[] passageOpen = new boolean[PASSAGES.length];

    private void tick() {
        World w = plugin.world();
        List<Player> wearers = new ArrayList<>();
        for (Player p : w.getPlayers()) if (worn(p)) wearers.add(p);
        palaceDoors(w, wearers);
        templeDoors(w, wearers);
        portal(w);
        markers(w, wearers);
    }

    private void palaceDoors(World w, List<Player> wearers) {
        for (int i = 0; i < PASSAGES.length; i++) {
            int px = PASSAGES[i][0], pz = PASSAGES[i][1];
            if (!w.isChunkLoaded(px >> 4, pz >> 4)) continue;
            Location c = new Location(w, px + 0.5, PALACE_Y + 2, pz + 0.5);
            boolean open = w.getBlockAt(px, PALACE_Y + 1, pz).getType() == Material.AIR;
            boolean near = false, far = true;
            for (Player p : wearers) {
                double d = p.getLocation().distanceSquared(c);
                if (d < 36) near = true;
                if (d < 196) far = false;
            }
            toggle(w, px, PALACE_Y + 1, pz, open, near, far, Material.QUARTZ_BRICKS, c);
        }
    }

    /** Sealed temples: the south door appears only for the wearer. */
    private void templeDoors(World w, List<Player> wearers) {
        Set<Long> seen = new HashSet<>();
        for (Player p : w.getPlayers()) {
            Location pl = p.getLocation();
            for (Feature f : plugin.layout().featuresNear(pl.getBlockX(), pl.getBlockZ())) {
                if (f.type() != FeatureType.TEMPLE_SEALED) continue;
                long key = ((long) f.x() << 32) ^ (f.z() & 0xffffffffL);
                if (!seen.add(key)) continue;
                int dx = f.x(), dz = f.z() + 3, y = f.y() + 1;
                if (!w.isChunkLoaded(dx >> 4, dz >> 4)) continue;
                Location c = new Location(w, dx + 0.5, y + 1, dz + 0.5);
                boolean open = w.getBlockAt(dx, y, dz).getType() == Material.AIR;
                boolean near = false, far = true;
                for (Player q : wearers) {
                    double d = q.getLocation().distanceSquared(c);
                    if (d < 36) near = true;
                    if (d < 196) far = false;
                }
                toggle(w, dx, y, dz, open, near, far, Material.QUARTZ_BRICKS, c);
            }
        }
    }

    private void toggle(World w, int x, int y, int z, boolean open, boolean near, boolean far, Material plug, Location c) {
        if (!open && near) {
            w.getBlockAt(x, y, z).setType(Material.AIR, false);
            w.getBlockAt(x, y + 1, z).setType(Material.AIR, false);
            w.playSound(c, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.4f, 0.8f);
            w.spawnParticle(Particle.END_ROD, c, 25, 0.3, 0.6, 0.3, 0.03);
        } else if (open && far && w.getNearbyPlayers(c, 3).isEmpty()) {
            w.getBlockAt(x, y, z).setType(plug, false);
            w.getBlockAt(x, y + 1, z).setType(plug, false);
            w.playSound(c, Sound.BLOCK_AMETHYST_BLOCK_PLACE, 1.2f, 0.8f);
        }
    }

    private void portal(World w) {
        Location pc = new Location(w, 0.5, PALACE_Y + 3.5, PORTAL_Z + 0.5);
        if (!w.getNearbyPlayers(pc, 24).isEmpty()) w.spawnParticle(Particle.END_ROD, pc, 30, 1, 1.6, 0.2, 0.03);
        Set<UUID> seen = new HashSet<>();
        for (Player p : w.getNearbyPlayers(pc, 2.2)) {
            UUID id = p.getUniqueId();
            if (plugin.ascension().isBusy(id)) continue;
            if (worn(p)) {
                seen.add(id);
                int c = portalCharge.merge(id, 1, Integer::sum);
                p.sendActionBar(MM.deserialize("<gold>The Original Gate recognises its guardian..."));
                if (c >= 3) {
                    portalCharge.remove(id);
                    plugin.ascension().leave(p); // no Celestial Fragment needed
                }
            } else {
                Vector away = p.getLocation().toVector().subtract(pc.toVector()).setY(0);
                if (away.lengthSquared() < 0.01) away = new Vector(0, 0, -1);
                p.setVelocity(away.normalize().multiply(0.7).setY(0.25));
                p.sendActionBar(MM.deserialize("<gray>The gate does not know you."));
            }
        }
        portalCharge.keySet().removeIf(id -> !seen.contains(id));
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    /** Special treasure chests glow through walls for the wearer only. */
    private void markers(World w, List<Player> wearers) {
        Set<UUID> active = new HashSet<>();
        for (Player p : wearers) {
            active.add(p.getUniqueId());
            Map<Long, BlockDisplay> mine = markers.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>());
            Set<Long> want = new HashSet<>();
            Location pl = p.getLocation();
            int pcx = pl.getBlockX() >> 4, pcz = pl.getBlockZ() >> 4;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (!w.isChunkLoaded(pcx + dx, pcz + dz)) continue;
                    Chunk ch = w.getChunkAt(pcx + dx, pcz + dz);
                    for (BlockState bs : ch.getTileEntities(b -> b.getType() == Material.CHEST, false)) {
                        if (!(bs instanceof org.bukkit.block.Chest chest)) continue;
                        if (!chest.getPersistentDataContainer().has(plugin.items().specialKey, PersistentDataType.BYTE)) continue;
                        Location cl = chest.getLocation();
                        if (cl.distanceSquared(pl) > 48 * 48) continue;
                        long key = pack(cl.getBlockX(), cl.getBlockY(), cl.getBlockZ());
                        want.add(key);
                        if (!mine.containsKey(key)) {
                            BlockDisplay d = w.spawn(cl, BlockDisplay.class, e -> {
                                e.setBlock(chest.getBlockData());
                                e.setTransformation(new Transformation(new Vector3f(-0.01f, -0.01f, -0.01f), new AxisAngle4f(0, 0, 0, 1),
                                        new Vector3f(1.02f, 1.02f, 1.02f), new AxisAngle4f(0, 0, 0, 1)));
                                e.setBrightness(new Display.Brightness(15, 15));
                                e.setGlowing(true);
                                e.setGlowColorOverride(Color.fromRGB(255, 215, 60));
                                e.setVisibleByDefault(false);
                                e.setPersistent(false);
                            });
                            p.showEntity(plugin, d);
                            mine.put(key, d);
                        }
                    }
                }
            }
            Iterator<Map.Entry<Long, BlockDisplay>> it = mine.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Long, BlockDisplay> en = it.next();
                if (!want.contains(en.getKey()) || !en.getValue().isValid()) {
                    en.getValue().remove();
                    it.remove();
                }
            }
        }
        Iterator<Map.Entry<UUID, Map<Long, BlockDisplay>>> it = markers.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Map<Long, BlockDisplay>> en = it.next();
            if (!active.contains(en.getKey())) {
                for (BlockDisplay d : en.getValue().values()) d.remove();
                it.remove();
            }
        }
    }
}
