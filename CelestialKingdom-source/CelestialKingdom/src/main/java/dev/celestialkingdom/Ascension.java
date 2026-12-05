package dev.celestialkingdom;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.*;

import static dev.celestialkingdom.Consts.*;

/** Halo of Ascension: Ascension -> The Gates -> Arrival, and the way back out. */
public final class Ascension {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Particle.DustOptions GOLD = new Particle.DustOptions(Color.fromRGB(255, 200, 40), 1.6f);
    private static final Particle.DustOptions WHITE = new Particle.DustOptions(Color.fromRGB(255, 255, 240), 1.4f);

    private final CelestialKingdomPlugin plugin;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Set<UUID> busy = new HashSet<>();
    private final NamespacedKey originKey;

    public Ascension(CelestialKingdomPlugin plugin) {
        this.plugin = plugin;
        this.originKey = new NamespacedKey(plugin, "origin");
    }

    public boolean isBusy(UUID id) { return busy.contains(id); }

    // ------------------------------------------------------------------ use the Halo

    public void use(Player p, ItemStack halo) {
        UUID id = p.getUniqueId();
        if (busy.contains(id)) return;
        if (p.getWorld().equals(plugin.world())) {
            p.sendActionBar(MM.deserialize("<gold><italic>Not everyone who reaches the heavens is worthy of staying."));
            return;
        }
        long now = System.currentTimeMillis();
        Long until = cooldowns.get(id);
        if (until != null && until > now) {
            p.sendActionBar(MM.deserialize("<red>The Halo is still dim... " + ((until - now + 999) / 1000) + "s"));
            return;
        }
        int tier = plugin.items().haloTier(halo);
        if (plugin.getConfig().getBoolean("ascension.entry-requires-fragment", false)
                && !plugin.items().consume(p, Items.Id.CELESTIAL_FRAGMENT, 1)) {
            p.sendActionBar(MM.deserialize("<red>The Halo needs a <aqua>Celestial Fragment</aqua>."));
            return;
        }
        long cd = tier >= 1 ? plugin.getConfig().getInt("cooldowns.halo-upgraded-seconds", 60)
                : plugin.getConfig().getInt("cooldowns.halo-seconds", 120);
        cooldowns.put(id, now + cd * 1000);
        saveOrigin(p);
        begin(p, tier);
    }

    // ------------------------------------------------------------------ steps 1 + 2: activation and ascension

    private void begin(Player p, int tier) {
        UUID id = p.getUniqueId();
        busy.add(id);
        final int total = tier >= 1 ? plugin.getConfig().getInt("ascension.upgraded-ticks", 60)
                : plugin.getConfig().getInt("ascension.ticks", 100);
        final Location origin = p.getLocation().clone();
        World w = origin.getWorld();
        p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, total + 40, 0, false, false, false));
        w.playSound(origin, Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.5f);
        w.playSound(origin, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1.5f, 1.2f);
        w.playSound(origin, Sound.ENTITY_PLAYER_LEVELUP, 1f, 0.7f);
        p.setGravity(false);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    p.setGravity(true);
                    busy.remove(id);
                    cancel();
                    return;
                }
                Location l = p.getLocation();
                // golden beam from the origin into the sky
                if (t % 2 == 0) {
                    for (int i = 0; i < 70; i += 2) {
                        w.spawnParticle(Particle.DUST, origin.getX(), origin.getY() + i, origin.getZ(), 1, 0.15, 0, 0.15, 0, GOLD);
                        if (i % 6 == 0) w.spawnParticle(Particle.END_ROD, origin.getX(), origin.getY() + i, origin.getZ(), 1, 0.1, 0, 0.1, 0.005);
                    }
                }
                // white + gold particles circling the player
                for (int i = 0; i < 8; i++) {
                    double a = i * (Math.PI / 4) + t * 0.2, rad = 1.4;
                    w.spawnParticle(Particle.DUST, l.getX() + Math.cos(a) * rad, l.getY() + 0.2 + (t % 20) * 0.1, l.getZ() + Math.sin(a) * rad,
                            1, 0, 0, 0, 0, i % 2 == 0 ? GOLD : WHITE);
                }
                // the ground floods with golden light
                if (t % 3 == 0) {
                    for (int i = 0; i < 18; i++) {
                        double a = i * (Math.PI / 9), rad = Math.min(6, 1 + t * 0.07);
                        w.spawnParticle(Particle.DUST, origin.getX() + Math.cos(a) * rad, origin.getY() + 0.1, origin.getZ() + Math.sin(a) * rad, 1, 0.1, 0, 0.1, 0, GOLD);
                    }
                }
                if (t >= 10) {
                    // slow rise through a forming cloud bank
                    p.setVelocity(new Vector(0, 0.16, 0));
                    w.spawnParticle(Particle.CLOUD, l.getX(), l.getY() - 2.5, l.getZ(), 14, 2.4, 0.4, 2.4, 0.01);
                }
                // the golden portal opens beneath them
                if (t >= total - 40) {
                    double rad = Math.min(5, (t - (total - 40)) * 0.15 + 0.5);
                    for (int i = 0; i < 40; i++) {
                        double a = i * (Math.PI / 20);
                        w.spawnParticle(Particle.DUST, l.getX() + Math.cos(a) * rad, l.getY() - 2.2, l.getZ() + Math.sin(a) * rad, 1, 0, 0, 0, 0, GOLD);
                    }
                    if (t == total - 40) w.playSound(l, Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.6f);
                }
                if (++t >= total) {
                    cancel();
                    toGates(p);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ------------------------------------------------------------------ step 3: the Gates

    private void toGates(Player p) {
        UUID id = p.getUniqueId();
        Location start = new Location(plugin.world(), ARRIVAL_X + 0.5, ARRIVAL_Y + 6, START_Z + 0.5, 0f, 5f);
        p.teleportAsync(start).thenAccept(ok -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!ok || !p.isOnline()) {
                p.setGravity(true);
                busy.remove(id);
                return;
            }
            pull(p);
        }));
    }

    private void pull(Player p) {
        UUID id = p.getUniqueId();
        World w = plugin.world();
        p.setGravity(false);
        p.setVelocity(new Vector(0, 0, 0));
        BlockDisplay left = door(p, w, -9);
        BlockDisplay right = door(p, w, 1);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.4f);

        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    done(false);
                    return;
                }
                Location l = p.getLocation();
                // light spilling through the gates
                p.spawnParticle(Particle.END_ROD, ARRIVAL_X + 0.5, ARRIVAL_Y + 13, GATE_Z + 2.0, 30, 6, 12, 1.5, 0.03);
                if (t == 8) {
                    open(left, -9f);
                    open(right, 9f);
                    p.playSound(l, Sound.BLOCK_PISTON_EXTEND, 1f, 0.5f);
                    p.playSound(l, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1.5f, 0.6f);
                }
                if (t < 60) {
                    p.setVelocity(new Vector(0, 0, 0));
                } else {
                    double tx = ARRIVAL_X + 0.5, ty = ARRIVAL_Y + 2, tz = ARRIVAL_Z + 0.5;
                    Vector dir = new Vector(tx - l.getX(), 0, tz - l.getZ());
                    double dist = dir.length();
                    if (dist < 1.2 || t > 400) {
                        done(true);
                        return;
                    }
                    dir.normalize().multiply(Math.min(0.75, 0.2 + (t - 60) * 0.02));
                    dir.setY(Math.max(-0.1, Math.min(0.1, (ty - l.getY()) * 0.08)));
                    p.setVelocity(dir);
                    p.spawnParticle(Particle.END_ROD, l, 6, 0.6, 0.8, 0.6, 0.02);
                }
                t++;
            }

            private void done(boolean land) {
                cancel();
                left.remove();
                right.remove();
                p.setGravity(true);
                busy.remove(id);
                if (!land || !p.isOnline()) return;
                Location arrive = new Location(w, ARRIVAL_X + 0.5, ARRIVAL_Y + 1, ARRIVAL_Z + 0.5, 0f, 0f);
                p.teleport(arrive);
                w.spawnParticle(Particle.DUST, arrive.clone().add(0, 1, 0), 300, 3, 1.5, 3, 0, GOLD);
                w.spawnParticle(Particle.END_ROD, arrive.clone().add(0, 1, 0), 120, 3, 1.5, 3, 0.15);
                w.playSound(arrive, Sound.ENTITY_PLAYER_LEVELUP, 1f, 0.5f);
                w.playSound(arrive, Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.0f);
                p.removePotionEffect(PotionEffectType.NIGHT_VISION);
                p.showTitle(Title.title(
                        Component.text("THE CELESTIAL KINGDOM", NamedTextColor.GOLD, TextDecoration.BOLD),
                        Component.text("\"You have reached the heavens. But you were never invited.\"", NamedTextColor.WHITE, TextDecoration.ITALIC),
                        Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(4), Duration.ofSeconds(2))));
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private BlockDisplay door(Player p, World w, double x0) {
        BlockDisplay d = w.spawn(new Location(w, ARRIVAL_X + x0, ARRIVAL_Y, GATE_Z - 0.4), BlockDisplay.class, e -> {
            e.setBlock(Material.GOLD_BLOCK.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(0, 0, 0, 1),
                    new Vector3f(8f, 27f, 0.8f), new AxisAngle4f(0, 0, 0, 1)));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setVisibleByDefault(false);
            e.setPersistent(false);
        });
        p.showEntity(plugin, d);
        return d;
    }

    private void open(BlockDisplay d, float shift) {
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(50);
        d.setTransformation(new Transformation(new Vector3f(shift, 0, 0), new AxisAngle4f(0, 0, 0, 1),
                new Vector3f(8f, 27f, 0.8f), new AxisAngle4f(0, 0, 0, 1)));
    }

    // ------------------------------------------------------------------ leaving

    /** Plays the departure and sends the player back to where they ascended from. */
    public void leave(Player p) {
        UUID id = p.getUniqueId();
        if (!busy.add(id)) return;
        World w = p.getWorld();
        w.playSound(p.getLocation(), Sound.BLOCK_END_PORTAL_SPAWN, 0.8f, 1.8f);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead()) {
                    busy.remove(id);
                    cancel();
                    return;
                }
                Location l = p.getLocation();
                if (t < 40) {
                    for (int i = 0; i < 12; i++) {
                        double a = i * (Math.PI / 6) - t * 0.25, rad = 2.0 - t * 0.03;
                        w.spawnParticle(Particle.DUST, l.getX() + Math.cos(a) * rad, l.getY() + t * 0.05, l.getZ() + Math.sin(a) * rad, 1, 0, 0, 0, 0, GOLD);
                    }
                    t++;
                    return;
                }
                cancel();
                p.teleportAsync(readOrigin(p)).thenAccept(ok -> Bukkit.getScheduler().runTask(plugin, () -> {
                    busy.remove(id);
                    if (!ok || !p.isOnline()) return;
                    p.setGravity(true);
                    Location a = p.getLocation();
                    a.getWorld().spawnParticle(Particle.END_ROD, a.clone().add(0, 1, 0), 80, 0.6, 1, 0.6, 0.05);
                    a.getWorld().playSound(a, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.6f);
                    p.sendActionBar(Component.text("You have descended. The heavens remember you.", NamedTextColor.GOLD));
                }));
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ------------------------------------------------------------------ origin storage

    private void saveOrigin(Player p) {
        Location l = p.getLocation();
        String s = l.getWorld().getName() + ";" + l.getX() + ";" + l.getY() + ";" + l.getZ() + ";" + l.getYaw() + ";" + l.getPitch();
        p.getPersistentDataContainer().set(originKey, PersistentDataType.STRING, s);
    }

    private Location readOrigin(Player p) {
        String s = p.getPersistentDataContainer().get(originKey, PersistentDataType.STRING);
        if (s != null) {
            try {
                String[] a = s.split(";");
                World w = Bukkit.getWorld(a[0]);
                if (w != null) {
                    return new Location(w, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]),
                            Float.parseFloat(a[4]), Float.parseFloat(a[5]));
                }
            } catch (RuntimeException ignored) {
                // fall back below
            }
        }
        Location bed = p.getRespawnLocation();
        return bed != null ? bed : Bukkit.getWorlds().get(0).getSpawnLocation();
    }
}
