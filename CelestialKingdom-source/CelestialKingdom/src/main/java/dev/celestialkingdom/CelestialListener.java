package dev.celestialkingdom;

import com.destroystokyo.paper.event.player.PlayerSetSpawnEvent;
import dev.celestialkingdom.CelestialGenerator.Region;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.event.entity.ItemDespawnEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Dimension rules, item handling and loot. */
public final class CelestialListener implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private static final Set<String> FRAGMENT_TABLES = Set.of(
            "minecraft:chests/end_city_treasure", "minecraft:chests/ancient_city", "minecraft:chests/stronghold_library",
            "minecraft:chests/woodland_mansion", "minecraft:chests/stronghold_corridor");

    private static final Set<CreatureSpawnEvent.SpawnReason> ALLOWED_SPAWNS = EnumSet.of(
            CreatureSpawnEvent.SpawnReason.CUSTOM, CreatureSpawnEvent.SpawnReason.COMMAND, CreatureSpawnEvent.SpawnReason.SPAWNER_EGG,
            CreatureSpawnEvent.SpawnReason.BREEDING, CreatureSpawnEvent.SpawnReason.EGG, CreatureSpawnEvent.SpawnReason.DISPENSE_EGG);

    private final CelestialKingdomPlugin plugin;
    private final Map<UUID, Long> dashCooldown = new HashMap<>();

    public CelestialListener(CelestialKingdomPlugin plugin) {
        this.plugin = plugin;
    }

    private World world() { return plugin.world(); }
    private boolean inWorld(Player p) { return p.getWorld().equals(world()); }

    // ------------------------------------------------------------------ items

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack it = e.getItem();
        Items.Id id = plugin.items().idOf(it);

        if (id == Items.Id.HALO_OF_ASCENSION) {
            e.setCancelled(true); // do not equip it; right-click activates
            plugin.ascension().use(p, it);
            return;
        }
        if (e.getHand() != EquipmentSlot.HAND) return;

        if (a == Action.RIGHT_CLICK_BLOCK && inWorld(p) && e.getClickedBlock() != null
                && plugin.builder().tryPedestal(p, e.getClickedBlock(), it)) {
            e.setCancelled(true);
            return;
        }

        if (id == Items.Id.HEAVENLY_TEAR) {
            e.setCancelled(true);
            it.setAmount(it.getAmount() - 1);
            double max = p.getAttribute(Attribute.MAX_HEALTH).getValue();
            p.setHealth(Math.min(max, p.getHealth() + 8.0));
            p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 0));
            p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 25, 0.4, 0.7, 0.4, 0.03);
            p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1f, 1.4f);
            return;
        }
        if (id == Items.Id.DIVINE_FRAGMENT) {
            e.setCancelled(true);
            it.setAmount(it.getAmount() - 1);
            p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 600, 1));
            p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 0));
            p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 30, 0.4, 0.7, 0.4, 0.03);
            p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
            return;
        }
        if (id == Items.Id.WING_OF_DAWN) {
            e.setCancelled(true);
            long now = System.currentTimeMillis();
            Long until = dashCooldown.get(p.getUniqueId());
            if (until != null && until > now) {
                p.sendActionBar(MM.deserialize("<gray>The wing is still warm... " + ((until - now + 999) / 1000) + "s"));
                return;
            }
            dashCooldown.put(p.getUniqueId(), now + 6000);
            Vector v = p.getLocation().getDirection().multiply(1.6);
            v.setY(Math.max(0.45, v.getY() + 0.3));
            p.setVelocity(v);
            p.setFallDistance(0f);
            p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation(), 25, 0.4, 0.3, 0.4, 0.08);
            p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 1f, 1.5f);
            return;
        }

        // Crown of Ascension: Heavenly Wrath (sneak + right-click while wearing it)
        if (p.isSneaking() && plugin.crown().worn(p)) plugin.crown().wrath(p);
    }

    // ------------------------------------------------------------------ dimension rules

    /** Only peaceful life up here: no natural/hostile spawns. */
    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (!e.getLocation().getWorld().equals(world())) return;
        if (!ALLOWED_SPAWNS.contains(e.getSpawnReason())) e.setCancelled(true);
    }

    /** Light's Punishment: harming peaceful celestial creatures weakens the attacker. */
    @EventHandler(ignoreCancelled = true)
    public void onHitCelestial(EntityDamageByEntityEvent e) {
        if (!e.getEntity().getPersistentDataContainer().has(plugin.celestialKey(), PersistentDataType.BYTE)) return;
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
        if (!(d instanceof Player p) || plugin.crown().worn(p)) return;
        p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 1));
        p.sendActionBar(MM.deserialize("<gold>Light's Punishment."));
        p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.03);
    }

    @EventHandler(ignoreCancelled = true)
    public void onGlide(EntityToggleGlideEvent e) {
        if (!(e.getEntity() instanceof Player p) || !inWorld(p) || !e.isGliding()) return;
        Region r = plugin.generator().regionAt(p.getLocation().getBlockX(), p.getLocation().getBlockZ());
        if (r == Region.PALACE && !plugin.crown().worn(p)) {
            e.setCancelled(true);
            p.sendActionBar(MM.deserialize("<gold>These skies are restricted."));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent e) {
        if (!e.getFrom().getWorld().equals(world())) return;
        TeleportCause c = e.getCause();
        if (c != TeleportCause.NETHER_PORTAL && c != TeleportCause.END_PORTAL && c != TeleportCause.END_GATEWAY) return;
        if (plugin.crown().worn(e.getPlayer())) return;
        e.setCancelled(true);
        e.getPlayer().sendActionBar(MM.deserialize("<gold>There is no easy escape."));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSetSpawn(PlayerSetSpawnEvent e) {
        Location l = e.getLocation();
        if (l != null && l.getWorld() != null && l.getWorld().equals(world())) e.setCancelled(true);
    }

    /** Heavenly Gravity: reduced fall damage in the Cloudlands and around the palace. */
    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !inWorld(p)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        Region r = plugin.generator().regionAt(p.getLocation().getBlockX(), p.getLocation().getBlockZ());
        if (r == Region.CLOUDS || r == Region.PALACE) e.setDamage(e.getDamage() * 0.25);
    }

    // ------------------------------------------------------------------ worlds / players

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent e) {
        if (e.getFrom().equals(world())) plugin.realm().removeGravity(e.getPlayer());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!plugin.ascension().isBusy(p.getUniqueId())) p.setGravity(true);
        if (!inWorld(p)) plugin.realm().removeGravity(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.realm().removeGravity(e.getPlayer());
        plugin.crown().cleanup(e.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
            p.setGravity(true);
            if (!inWorld(p)) plugin.realm().removeGravity(p);
        });
    }

    @EventHandler
    public void onChunk(ChunkLoadEvent e) {
        if (e.isNewChunk() && e.getWorld().equals(world())) plugin.builder().onNewChunk(e.getChunk());
    }

    // ------------------------------------------------------------------ death, drops, loot

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        if (!inWorld(p)) return;
        p.getWorld().dropItemNaturally(p.getLocation(), plugin.items().create(Items.Id.DIVINE_FRAGMENT));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!inWorld(p) || p.getGameMode() == GameMode.CREATIVE) return;
        Material m = e.getBlock().getType();
        Location l = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
        if (m == Material.AMETHYST_BLOCK && plugin.getConfig().getBoolean("drops.shard-from-amethyst", true)) {
            e.setDropItems(false);
            int n = 1 + (ThreadLocalRandom.current().nextInt(100) < 50 ? 1 : 0);
            l.getWorld().dropItemNaturally(l, plugin.items().create(Items.Id.CELESTIAL_SHARD, n));
        } else if (m == Material.OCHRE_FROGLIGHT
                && plugin.generator().regionAt(l.getBlockX(), l.getBlockZ()) == Region.GARDENS
                && ThreadLocalRandom.current().nextDouble() < plugin.getConfig().getDouble("drops.heavenly-tear-chance", 0.15)) {
            l.getWorld().dropItemNaturally(l, plugin.items().create(Items.Id.HEAVENLY_TEAR));
        }
    }

    /** Celestial Fragments also turn up in a few rare vanilla treasure chests. */
    @EventHandler
    public void onLoot(LootGenerateEvent e) {
        if (!FRAGMENT_TABLES.contains(e.getLootTable().getKey().toString())) return;
        if (ThreadLocalRandom.current().nextDouble() < plugin.getConfig().getDouble("loot.fragment-chance", 0.10)) {
            e.getLoot().add(plugin.items().create(Items.Id.CELESTIAL_FRAGMENT));
        }
    }

    // ------------------------------------------------------------------ one-crown rule

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent e) {
        if (plugin.items().isCrown(e.getEntity().getItemStack())) {
            e.getEntity().setInvulnerable(true);
            e.getEntity().setUnlimitedLifetime(true);
        }
    }

    @EventHandler
    public void onItemDespawn(ItemDespawnEvent e) {
        if (plugin.items().isCrown(e.getEntity().getItemStack())) e.setCancelled(true);
    }
}
