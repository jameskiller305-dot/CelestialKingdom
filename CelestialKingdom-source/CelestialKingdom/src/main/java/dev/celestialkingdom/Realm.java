package dev.celestialkingdom;

import dev.celestialkingdom.CelestialGenerator.Region;
import dev.celestialkingdom.Layout.Bridge;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

import static dev.celestialkingdom.Consts.*;

/**
 * Everything that ticks in the Celestial Kingdom:
 * eternal noon, golden particles, Divine Judgment, reduced gravity (Cloudlands), Cloudstep Boots,
 * bridges of light that appear when approached, drifting cloud islets and the exit gates.
 */
public final class Realm {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final CelestialKingdomPlugin plugin;
    private final NamespacedKey gravityKey;
    private final Set<String> activePieces = new HashSet<>();
    private final int[] drifterPos = new int[DRIFTERS.length];
    private final List<BukkitTask> tasks = new ArrayList<>();
    private int saveCounter = 0;

    public Realm(CelestialKingdomPlugin plugin) {
        this.plugin = plugin;
        this.gravityKey = new NamespacedKey(plugin, "heavenly_gravity");
        activePieces.addAll(plugin.data().activePieces());
        for (int i = 0; i < drifterPos.length; i++) drifterPos[i] = plugin.data().drifterPos(i);
    }

    public void start() {
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::secondTick, 20L, 20L));
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::gateTick, 10L, 10L));
    }

    public void stop() {
        for (BukkitTask t : tasks) t.cancel();
        tasks.clear();
        plugin.data().setActivePieces(activePieces);
        for (int i = 0; i < drifterPos.length; i++) plugin.data().setDrifterPos(i, drifterPos[i]);
        for (Player p : Bukkit.getOnlinePlayers()) removeGravity(p);
    }

    // ------------------------------------------------------------------ gravity attribute

    public void applyGravity(Player p) {
        AttributeInstance inst = p.getAttribute(Attribute.GRAVITY);
        if (inst == null) return;
        for (AttributeModifier m : inst.getModifiers()) if (m.getKey().equals(gravityKey)) return;
        inst.addModifier(new AttributeModifier(gravityKey, -0.3, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
    }

    public void removeGravity(Player p) {
        AttributeInstance inst = p.getAttribute(Attribute.GRAVITY);
        if (inst == null) return;
        for (AttributeModifier m : new ArrayList<>(inst.getModifiers())) if (m.getKey().equals(gravityKey)) inst.removeModifier(m);
    }

    // ------------------------------------------------------------------ once a second

    private void secondTick() {
        World w = plugin.world();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        // the sun never sets
        w.setTime(6000);
        if (w.hasStorm()) w.setStorm(false);
        if (w.isThundering()) w.setThundering(false);

        // the Crown's permanent Slow Falling (any world)
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (plugin.items().wearsCrown(p)) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, true, false, false));
            }
        }

        double chance = plugin.getConfig().getDouble("judgment.chance-per-second", 0.022);
        double base = plugin.getConfig().getDouble("judgment.damage", 1.0);
        double extra = plugin.getConfig().getDouble("judgment.netherite-extra-per-piece", 0.5);

        for (Player p : w.getPlayers()) {
            if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) continue;
            Location loc = p.getLocation();
            boolean crown = plugin.items().wearsCrown(p);
            Region region = plugin.generator().regionAt(loc.getBlockX(), loc.getBlockZ());

            // golden light falling from the sky
            p.spawnParticle(Particle.FALLING_DUST, loc.clone().add(0, 5, 0), 18, 8, 3, 8, 0, Material.YELLOW_CONCRETE_POWDER.createBlockData());
            p.spawnParticle(Particle.END_ROD, loc.clone().add(0, 3, 0), 5, 7, 4, 7, 0.01);

            // reduced gravity in the Cloudlands and around the palace
            if (region == Region.CLOUDS || region == Region.PALACE) applyGravity(p);
            else removeGravity(p);

            // Cloudstep Boots
            if (plugin.items().idOf(p.getInventory().getBoots()) == Items.Id.CLOUDSTEP_BOOTS) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 40, 1, true, false, false));
            }

            // Divine Judgment
            if (!crown && p.getGameMode() != GameMode.CREATIVE && rnd.nextDouble() < chance) judge(p, base, extra);
        }

        drifters(w);
        bridges(w);
        if (++saveCounter >= 30) {
            saveCounter = 0;
            plugin.data().setActivePieces(activePieces);
            for (int i = 0; i < drifterPos.length; i++) plugin.data().setDrifterPos(i, drifterPos[i]);
            plugin.data().save();
        }
    }

    private void judge(Player p, double base, double extra) {
        int netherite = 0;
        for (ItemStack a : p.getInventory().getArmorContents()) {
            if (a == null) continue;
            switch (a.getType()) {
                case NETHERITE_HELMET, NETHERITE_CHESTPLATE, NETHERITE_LEGGINGS, NETHERITE_BOOTS -> netherite++;
                default -> { }
            }
        }
        Location l = p.getLocation();
        World w = l.getWorld();
        for (int i = 0; i < 40; i += 2) {
            w.spawnParticle(Particle.END_ROD, l.getX(), l.getY() + i, l.getZ(), 2, 0.1, 0, 0.1, 0.01);
        }
        w.playSound(l, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.4f, 2f);
        p.damage(base + extra * netherite, DamageSource.builder(DamageType.MAGIC).build());
        p.sendActionBar(MM.deserialize(netherite > 0
                ? "<gold>Divine Judgment. <gray>Netherite is a poor shield against heaven."
                : "<gold>Divine Judgment."));
    }

    // ------------------------------------------------------------------ drifting cloud islets

    private void drifters(World w) {
        long steps = w.getGameTime() / 40;
        for (int i = 0; i < DRIFTERS.length; i++) {
            int[] d = DRIFTERS[i];
            int len = d[5];
            int phase = (int) (steps % (2L * len));
            int pos = phase < len ? phase : 2 * len - phase;
            if (pos == drifterPos[i]) continue;

            int oldX = d[0] + (drifterPos[i] < 0 ? 0 : d[3] * drifterPos[i]);
            int oldZ = d[2] + (drifterPos[i] < 0 ? 0 : d[4] * drifterPos[i]);
            int newX = d[0] + d[3] * pos, newZ = d[2] + d[4] * pos;
            boolean hadOld = drifterPos[i] >= 0;

            if (w.getPlayers().stream().noneMatch(p -> p.getLocation().distanceSquared(new Location(w, newX, d[1], newZ)) < 130 * 130)) continue;
            if (!w.isChunkLoaded(newX >> 4, newZ >> 4) || (hadOld && !w.isChunkLoaded(oldX >> 4, oldZ >> 4))) continue;

            // carry passengers
            if (hadOld) {
                int dx = newX - oldX, dz = newZ - oldZ;
                for (Player p : w.getPlayers()) {
                    Location l = p.getLocation();
                    if (Math.hypot(l.getX() - (oldX + 0.5), l.getZ() - (oldZ + 0.5)) <= 4.6
                            && l.getY() >= d[1] + 0.5 && l.getY() <= d[1] + 3.5) {
                        p.teleport(l.add(dx, 0, dz));
                    }
                }
                clearDisc(w, oldX, d[1], oldZ);
            }
            placeDisc(w, newX, d[1], newZ);
            drifterPos[i] = pos;
        }
    }

    private void placeDisc(World w, int cx, int y, int cz) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz > 17) continue;
                w.getBlockAt(cx + dx, y, cz + dz).setType(Material.WHITE_WOOL, false);
                if (dx * dx + dz * dz <= 10) w.getBlockAt(cx + dx, y - 1, cz + dz).setType(Material.LIGHT_GRAY_WOOL, false);
            }
        }
    }

    private void clearDisc(World w, int cx, int y, int cz) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz > 17) continue;
                Block a = w.getBlockAt(cx + dx, y, cz + dz);
                if (a.getType() == Material.WHITE_WOOL) a.setType(Material.AIR, false);
                Block b = w.getBlockAt(cx + dx, y - 1, cz + dz);
                if (b.getType() == Material.LIGHT_GRAY_WOOL) b.setType(Material.AIR, false);
            }
        }
    }

    // ------------------------------------------------------------------ bridges of light

    private void bridges(World w) {
        Layout layout = plugin.layout();
        List<Player> players = w.getPlayers();
        // appear when approached
        for (Player p : players) {
            Location pl = p.getLocation();
            for (Bridge b : layout.bridgesNear(pl.getBlockX(), pl.getBlockZ())) {
                for (int k = 0; k < b.pieces(); k++) {
                    String key = b.id() + "#" + k;
                    if (activePieces.contains(key)) continue;
                    double[] m = layout.pieceMid(b, k);
                    double dx = pl.getX() - m[0], dy = pl.getY() - m[1], dz = pl.getZ() - m[2];
                    if (dx * dx + dy * dy + dz * dz > 28 * 28) continue;
                    placePiece(w, layout, b, k);
                    activePieces.add(key);
                }
            }
        }
        // fade when nobody is near
        for (String key : new ArrayList<>(activePieces)) {
            int hash = key.lastIndexOf('#');
            Bridge b = hash < 0 ? null : layout.byId(key.substring(0, hash));
            int k;
            try {
                k = Integer.parseInt(key.substring(hash + 1));
            } catch (RuntimeException e) {
                activePieces.remove(key);
                continue;
            }
            if (b == null || k >= b.pieces()) {
                activePieces.remove(key);
                continue;
            }
            double[] m = layout.pieceMid(b, k);
            boolean near = false;
            for (Player p : players) {
                Location l = p.getLocation();
                double dx = l.getX() - m[0], dy = l.getY() - m[1], dz = l.getZ() - m[2];
                if (dx * dx + dy * dy + dz * dz < 56 * 56) { near = true; break; }
            }
            if (near) continue;
            if (removePiece(w, layout, b, k)) activePieces.remove(key);
        }
    }

    private void placePiece(World w, Layout layout, Bridge b, int k) {
        for (int[] pos : layout.pieceBlocks(b, k)) {
            Block blk = w.getBlockAt(pos[0], pos[1], pos[2]);
            if (blk.getType() != Material.AIR) continue;
            blk.setType(Layout.bridgeMaterial(pos[3]), false);
        }
        double[] m = layout.pieceMid(b, k);
        Location l = new Location(w, m[0], m[1] + 1, m[2]);
        w.spawnParticle(Particle.END_ROD, l, 30, 6, 0.5, 6, 0.02);
        w.playSound(l, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.5f);
    }

    /** Returns false if part of the piece lies in an unloaded chunk (retry later). */
    private boolean removePiece(World w, Layout layout, Bridge b, int k) {
        List<int[]> blocks = layout.pieceBlocks(b, k);
        for (int[] pos : blocks) if (!w.isChunkLoaded(pos[0] >> 4, pos[2] >> 4)) return false;
        for (int[] pos : blocks) {
            Block blk = w.getBlockAt(pos[0], pos[1], pos[2]);
            if (Layout.isBridgeMaterial(blk.getType())) blk.setType(Material.AIR, false);
        }
        return true;
    }

    // ------------------------------------------------------------------ exit gates (every half second)

    private void gateTick() {
        World w = plugin.world();
        boolean needFragment = plugin.getConfig().getBoolean("ascension.exit-requires-fragment", true);
        for (Player p : w.getPlayers()) {
            if (p.isDead() || plugin.ascension().isBusy(p.getUniqueId())) continue;
            Location gate = plugin.builder().gateAt(p.getLocation());
            if (gate == null) continue;
            w.spawnParticle(Particle.END_ROD, gate.clone().add(0, 1.2, 0), 6, 0.4, 0.8, 0.4, 0.02);
            if (!needFragment || plugin.items().consume(p, Items.Id.CELESTIAL_FRAGMENT, 1)) {
                plugin.ascension().leave(p);
            } else {
                p.sendActionBar(MM.deserialize("<gold>The gate hungers for a <aqua>Celestial Fragment</aqua>."));
            }
        }
    }
}
