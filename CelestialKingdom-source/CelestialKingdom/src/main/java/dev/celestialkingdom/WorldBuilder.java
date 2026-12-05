package dev.celestialkingdom;

import dev.celestialkingdom.CelestialGenerator.Island;
import dev.celestialkingdom.CelestialGenerator.Region;
import dev.celestialkingdom.Layout.Feature;
import dev.celestialkingdom.Layout.FeatureType;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.entity.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static dev.celestialkingdom.Consts.*;

/** Fixed structures (arrival platform, Gates of Heaven, Divine Palace) and per-chunk features (temples, shrines, gardens). */
public final class WorldBuilder {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Items.Id[] OFFERINGS = {
            Items.Id.CELESTIAL_SHARD, Items.Id.DIVINE_ESSENCE, Items.Id.HEAVENLY_TEAR, Items.Id.WING_FRAGMENT};
    private static final String[] OFFERING_NAMES = {"Celestial Shard", "Divine Essence", "Heavenly Tear", "Wing Fragment"};
    private static final Material[] FLOWERS = {Material.DANDELION, Material.TORCHFLOWER, Material.OXEYE_DAISY, Material.AZURE_BLUET, Material.WHITE_TULIP};

    private final CelestialKingdomPlugin plugin;
    private final World world;
    private final CelestialGenerator gen;
    private final Layout layout;

    public WorldBuilder(CelestialKingdomPlugin plugin) {
        this.plugin = plugin;
        this.world = plugin.world();
        this.gen = plugin.generator();
        this.layout = plugin.layout();
    }

    // ------------------------------------------------------------------ helpers

    private void set(int x, int y, int z, Material m) { world.getBlockAt(x, y, z).setType(m, false); }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    set(x, y, z, m);
    }

    private void label(double x, double y, double z, String mini) {
        world.spawn(new Location(world, x, y, z), TextDisplay.class, td -> {
            td.text(MM.deserialize(mini));
            td.setBillboard(Display.Billboard.CENTER);
            td.setPersistent(true);
        });
    }

    private void clearLabels(double x, double y, double z, double rx, double ry, double rz) {
        for (Entity e : world.getNearbyEntities(new Location(world, x, y, z), rx, ry, rz, en -> en instanceof TextDisplay)) e.remove();
    }

    private void placeChest(int x, int y, int z, BlockFace facing, boolean special, List<ItemStack> loot, Random r) {
        Block b = world.getBlockAt(x, y, z);
        org.bukkit.block.data.type.Chest cd = (org.bukkit.block.data.type.Chest) Material.CHEST.createBlockData();
        cd.setFacing(facing);
        b.setBlockData(cd, false);
        if (special && b.getState() instanceof org.bukkit.block.Chest st) {
            st.getPersistentDataContainer().set(plugin.items().specialKey, PersistentDataType.BYTE, (byte) 1);
            st.update(true, false);
        }
        if (b.getState() instanceof org.bukkit.block.Chest st) {
            Inventory inv = st.getBlockInventory();
            inv.clear();
            for (ItemStack it : loot) {
                int slot = r.nextInt(inv.getSize());
                for (int tries = 0; tries < inv.getSize() && inv.getItem(slot) != null; tries++) slot = (slot + 1) % inv.getSize();
                inv.setItem(slot, it);
            }
        }
    }

    // ------------------------------------------------------------------ one-time structures

    public void buildAll() {
        plugin.getLogger().info("Building the arrival platform and the Gates of Heaven...");
        buildArrival();
        plugin.getLogger().info("Building the Divine Palace (this can take a few seconds)...");
        buildPalace();
        world.setSpawnLocation(ARRIVAL_X, ARRIVAL_Y + 1, ARRIVAL_Z);
        plugin.data().setBuilt(true);
        plugin.data().save();
    }

    private void buildArrival() {
        int ax = ARRIVAL_X, az = ARRIVAL_Z, y = ARRIVAL_Y;
        // gold ring and lanterns on the marble platform
        for (int dx = -10; dx <= 10; dx++) {
            for (int dz = -10; dz <= 10; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= 5.0 && d < 6.0) set(ax + dx, y, az + dz, Material.YELLOW_CONCRETE);
                for (int yy = y + 1; yy <= y + 10; yy++) if (d < 11) set(ax + dx, yy, az + dz, Material.AIR);
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                set(ax + 8 * sx, y + 1, az + 4 * sz, Material.QUARTZ_PILLAR);
                set(ax + 8 * sx, y + 2, az + 4 * sz, Material.QUARTZ_PILLAR);
                set(ax + 8 * sx, y + 3, az + 4 * sz, Material.SEA_LANTERN);
            }
        }
        // exit gate (south side of the platform)
        int gz = az + 8;
        fill(ax - 3, y, gz - 1, ax + 3, y, gz + 1, Material.SMOOTH_QUARTZ);
        set(ax, y, gz, Material.YELLOW_CONCRETE);
        for (int yy = y + 1; yy <= y + 4; yy++) {
            set(ax - 2, yy, gz, Material.QUARTZ_PILLAR);
            set(ax + 2, yy, gz, Material.QUARTZ_PILLAR);
        }
        fill(ax - 2, y + 5, gz, ax + 2, y + 5, gz, Material.CHISELED_QUARTZ_BLOCK);
        set(ax - 2, y + 6, gz, Material.SEA_LANTERN);
        set(ax + 2, y + 6, gz, Material.SEA_LANTERN);
        clearLabels(ax + 0.5, y + 6.8, gz + 0.5, 2, 2, 2);
        label(ax + 0.5, y + 7.2, gz + 0.5, "<gold><bold>CELESTIAL GATE</bold><newline><gray>Step in with a <aqua>Celestial Fragment</aqua> to leave");

        // The Gates of Heaven: pillars floating in the sky north of the platform
        for (int sx = -1; sx <= 1; sx += 2) {
            int px = 9 * sx;
            fill(px - 1, y - 3, GATE_Z - 1, px + 1, y - 3, GATE_Z + 1, Material.SMOOTH_QUARTZ);
            for (int yy = y - 2; yy <= y + 26; yy++) {
                set(px, yy, GATE_Z, Material.QUARTZ_PILLAR);
                set(px + sx, yy, GATE_Z, Material.QUARTZ_PILLAR);
            }
            set(px, y + 27, GATE_Z, Material.OCHRE_FROGLIGHT);
            set(px + sx, y + 27, GATE_Z, Material.OCHRE_FROGLIGHT);
        }
        fill(-10, y + 27, GATE_Z, 10, y + 28, GATE_Z, Material.CHISELED_QUARTZ_BLOCK);
        for (int x = -8; x <= 8; x += 4) set(x, y + 29, GATE_Z, Material.OCHRE_FROGLIGHT);
    }

    private void buildPalace() {
        int fy = PALACE_Y;
        Random rnd = new Random(world.getSeed());

        clearLabels(0, fy + 2, 4, 40, 10, 40);
        fill(-26, fy + 1, -24, 26, fy + 20, 39, Material.AIR);

        // floor with gold inlay
        for (int x = -25; x <= 25; x++) {
            for (int z = -23; z <= 31; z++) {
                boolean inlay = Math.abs(x) % 8 == 0 || (z + 40) % 8 == 0;
                set(x, fy, z, inlay ? Material.YELLOW_CONCRETE : Material.SMOOTH_QUARTZ);
            }
        }
        // golden carpet
        for (int z = -22; z <= 21; z++) for (int x = -1; x <= 1; x++) set(x, fy + 1, z, Material.YELLOW_CARPET);

        // walls + roof
        for (int y = fy + 1; y <= fy + 14; y++) {
            for (int z = -23; z <= 31; z++) {
                set(-25, y, z, wall(y, fy, rnd));
                set(25, y, z, wall(y, fy, rnd));
            }
            for (int x = -24; x <= 24; x++) {
                set(x, y, -23, wall(y, fy, rnd));
                set(x, y, 31, wall(y, fy, rnd));
            }
        }
        for (int x = -25; x <= 25; x++) {
            for (int z = -23; z <= 31; z++) {
                boolean skylight = Math.abs(x) <= 8 && z >= -14 && z <= 20;
                set(x, fy + 15, z, skylight ? Material.YELLOW_STAINED_GLASS : Material.QUARTZ_BRICKS);
            }
        }
        // entrance (north wall)
        fill(-3, fy + 1, -23, 3, fy + 7, -23, Material.AIR);
        fill(-3, fy + 8, -23, 3, fy + 8, -23, Material.CHISELED_QUARTZ_BLOCK);

        // pillars
        for (int x : new int[]{-18, -12, 12, 18}) {
            for (int z : new int[]{-14, -4, 6, 16}) {
                for (int y = fy + 1; y <= fy + 14; y++) set(x, y, z, Material.QUARTZ_PILLAR);
                set(x, fy + 1, z, Material.CHISELED_QUARTZ_BLOCK);
                set(x, fy + 10, z, Material.OCHRE_FROGLIGHT);
            }
        }

        // dais + empty throne (south end)
        fill(-8, fy + 1, 21, 8, fy + 1, 28, Material.QUARTZ_BLOCK);
        fill(-5, fy + 2, 22, 5, fy + 2, 28, Material.YELLOW_CONCRETE);
        Stairs seat = (Stairs) Material.QUARTZ_STAIRS.createBlockData();
        seat.setFacing(BlockFace.SOUTH);
        world.getBlockAt(0, fy + 3, 25).setBlockData(seat, false);
        fill(-2, fy + 3, 26, 2, fy + 10, 26, Material.QUARTZ_BLOCK);
        fill(-1, fy + 5, 26, 1, fy + 8, 26, Material.OCHRE_FROGLIGHT);
        for (int x : new int[]{-2, 0, 2}) set(x, fy + 11, 26, Material.CHISELED_QUARTZ_BLOCK);
        set(-2, fy + 3, 25, Material.QUARTZ_SLAB);
        set(2, fy + 3, 25, Material.QUARTZ_SLAB);

        // offering altars
        for (int i = 0; i < PEDESTALS.length; i++) {
            int px = PEDESTALS[i][0], pz = PEDESTALS[i][1];
            set(px, fy + 1, pz, Material.CHISELED_QUARTZ_BLOCK);
            clearLabels(px + 0.5, fy + 2.4, pz + 0.5, 0.6, 0.6, 0.6);
            label(px + 0.5, fy + 2.4, pz + 0.5, pedestalText(i, plugin.data().pedestal(i)));
        }

        // sealed vault behind the throne
        fill(-3, fy, 31, 3, fy + 5, 38, Material.QUARTZ_BRICKS);
        fill(-2, fy + 1, 32, 2, fy + 4, 37, Material.AIR);
        set(-2, fy + 1, 37, Material.SEA_LANTERN);
        set(2, fy + 1, 37, Material.SEA_LANTERN);
        if (plugin.data().doorOpen()) {
            fill(-1, fy + 1, DOOR_Z, 1, fy + 3, DOOR_Z, Material.AIR);
        } else {
            fill(-1, fy + 1, DOOR_Z, 1, fy + 3, DOOR_Z, Material.CHISELED_QUARTZ_BLOCK);
            set(0, fy + 2, DOOR_Z, Material.OCHRE_FROGLIGHT);
        }
        List<ItemStack> crownLoot = new ArrayList<>();
        if (!plugin.data().crownPlaced()) {
            crownLoot.add(plugin.items().create(Items.Id.CROWN_OF_ASCENSION));
            plugin.data().setCrownPlaced(true);
        }
        placeChest(0, fy + 1, CHAMBER_CHEST_Z, BlockFace.NORTH, true, crownLoot, rnd);

        // hidden doors with special treasure chests
        for (int[] p : PASSAGES) {
            int px = p[0], pz = p[1], s = px > 0 ? 1 : -1;
            fill(px, fy, pz - 2, px + 4 * s, fy + 4, pz + 2, Material.QUARTZ_BRICKS);
            fill(px + s, fy + 1, pz - 1, px + 3 * s, fy + 3, pz + 1, Material.AIR);
            set(px + s, fy + 1, pz - 1, Material.SEA_LANTERN);
            set(px + s, fy + 1, pz + 1, Material.SEA_LANTERN);
            List<ItemStack> loot = new ArrayList<>();
            loot.add(plugin.items().create(Items.Id.CELESTIAL_SHARD, 2 + rnd.nextInt(4)));
            loot.add(plugin.items().create(Items.Id.WING_FRAGMENT, 1 + rnd.nextInt(3)));
            if (rnd.nextInt(3) == 0) loot.add(plugin.items().create(Items.Id.DIVINE_ESSENCE));
            if (rnd.nextInt(2) == 0) loot.add(plugin.items().create(Items.Id.CELESTIAL_FRAGMENT));
            loot.add(plugin.items().randomLoreBook(rnd));
            placeChest(px + 2 * s, fy + 1, pz, s > 0 ? BlockFace.WEST : BlockFace.EAST, true, loot, rnd);
            set(px, fy + 1, pz, Material.QUARTZ_BRICKS);
            set(px, fy + 2, pz, Material.QUARTZ_BRICKS);
        }

        // original exit portal frame
        for (int x = -2; x <= 2; x++) {
            set(x, fy + 1, PORTAL_Z, Material.CHISELED_QUARTZ_BLOCK);
            set(x, fy + 6, PORTAL_Z, Material.CHISELED_QUARTZ_BLOCK);
        }
        for (int y = fy + 1; y <= fy + 6; y++) {
            set(-2, y, PORTAL_Z, Material.CHISELED_QUARTZ_BLOCK);
            set(2, y, PORTAL_Z, Material.CHISELED_QUARTZ_BLOCK);
        }
        for (int y = fy + 2; y <= fy + 5; y++) for (int x = -1; x <= 1; x++) set(x, y, PORTAL_Z, Material.AIR);
        clearLabels(0.5, fy + 7.4, PORTAL_Z + 0.5, 1, 1, 1);
        label(0.5, fy + 7.4, PORTAL_Z + 0.5, "<gold>The Original Gate<newline><gray>It only opens for its ruler");

        // four golden towers on the plaza
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int tx = 36 * sx, tz = 8 + 36 * sz;
                for (int y = fy + 1; y <= fy + 26; y++) {
                    set(tx, y, tz, Material.QUARTZ_PILLAR);
                    set(tx + 1, y, tz, Material.QUARTZ_PILLAR);
                    set(tx, y, tz + 1, Material.QUARTZ_PILLAR);
                    set(tx + 1, y, tz + 1, Material.QUARTZ_PILLAR);
                }
                fill(tx - 1, fy + 27, tz - 1, tx + 2, fy + 27, tz + 2, Material.YELLOW_CONCRETE);
                fill(tx, fy + 28, tz, tx + 1, fy + 29, tz + 1, Material.OCHRE_FROGLIGHT);
            }
        }
    }

    private Material wall(int y, int fy, Random rnd) {
        if (y - fy > 11 && rnd.nextInt(100) < 20) return Material.CHISELED_QUARTZ_BLOCK;
        if (y == fy + 12 || y == fy + 13) return Material.YELLOW_CONCRETE;
        return Material.QUARTZ_BRICKS;
    }

    private String pedestalText(int i, boolean done) {
        return done
                ? "<green>Offered<newline><gray>" + OFFERING_NAMES[i]
                : "<gold>Altar<newline><gray>Offer: <aqua>" + OFFERING_NAMES[i];
    }

    // ------------------------------------------------------------------ palace puzzle

    public boolean tryPedestal(Player p, Block b, ItemStack held) {
        for (int i = 0; i < PEDESTALS.length; i++) {
            if (b.getX() != PEDESTALS[i][0] || b.getY() != PALACE_Y + 1 || b.getZ() != PEDESTALS[i][1]) continue;
            DataStore data = plugin.data();
            if (data.pedestal(i)) {
                p.sendActionBar(MM.deserialize("<gray>This altar has already been fed."));
                return true;
            }
            if (plugin.items().idOf(held) != OFFERINGS[i]) {
                p.sendActionBar(MM.deserialize("<gold>The altar asks for: <aqua>" + OFFERING_NAMES[i]));
                return true;
            }
            held.setAmount(held.getAmount() - 1);
            data.setPedestal(i, true);
            data.save();
            Location l = b.getLocation().add(0.5, 1.2, 0.5);
            world.spawnParticle(Particle.END_ROD, l, 40, 0.3, 0.5, 0.3, 0.05);
            world.playSound(l, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
            clearLabels(b.getX() + 0.5, PALACE_Y + 2.4, b.getZ() + 0.5, 0.6, 0.6, 0.6);
            label(b.getX() + 0.5, PALACE_Y + 2.4, b.getZ() + 0.5, pedestalText(i, true));
            if (data.allPedestals()) openDoor();
            return true;
        }
        return false;
    }

    public void openDoor() {
        fill(-1, PALACE_Y + 1, DOOR_Z, 1, PALACE_Y + 3, DOOR_Z, Material.AIR);
        plugin.data().setDoorOpen(true);
        plugin.data().save();
        Location l = new Location(world, 0.5, PALACE_Y + 2, DOOR_Z + 0.5);
        world.spawnParticle(Particle.END_ROD, l, 120, 1, 1, 1, 0.2);
        world.playSound(l, Sound.BLOCK_BEACON_POWER_SELECT, 2f, 0.8f);
        for (Player pl : world.getPlayers()) pl.sendMessage(MM.deserialize("<gold><italic>A seal opens somewhere behind the empty throne..."));
    }

    public boolean restoreCrown() {
        Block b = world.getBlockAt(0, PALACE_Y + 1, CHAMBER_CHEST_Z);
        if (b.getType() != Material.CHEST) {
            List<ItemStack> loot = new ArrayList<>();
            loot.add(plugin.items().create(Items.Id.CROWN_OF_ASCENSION));
            placeChest(0, PALACE_Y + 1, CHAMBER_CHEST_Z, BlockFace.NORTH, true, loot, new Random());
            return true;
        }
        BlockState st = b.getState();
        if (st instanceof org.bukkit.block.Chest chest) {
            chest.getBlockInventory().addItem(plugin.items().create(Items.Id.CROWN_OF_ASCENSION));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ exit gates

    /** Returns the centre of a gate the location is standing in, or null. Covers the arrival gate and island shrines. */
    public Location gateAt(Location loc) {
        if (loc.getWorld() == null || !loc.getWorld().equals(world)) return null;
        Location arrival = new Location(world, ARRIVAL_X + 0.5, ARRIVAL_Y + 1, ARRIVAL_Z + 8.5);
        if (within(loc, arrival)) return arrival;
        for (Feature f : layout.featuresNear(loc.getBlockX(), loc.getBlockZ())) {
            if (f.type() != FeatureType.SHRINE) continue;
            Location c = new Location(world, f.x() + 0.5, f.y() + 1, f.z() + 0.5);
            if (within(loc, c)) return c;
        }
        return null;
    }

    private static boolean within(Location a, Location c) {
        double dx = a.getX() - c.getX(), dz = a.getZ() - c.getZ();
        return dx * dx + dz * dz <= 2.25 && a.getY() >= c.getY() - 1 && a.getY() <= c.getY() + 3;
    }

    // ------------------------------------------------------------------ per-chunk features (new chunks only)

    public void onNewChunk(Chunk ch) {
        int cx = ch.getX(), cz = ch.getZ();
        int bx = cx * 16 + 8, bz = cz * 16 + 8;
        Random r = new Random(world.getSeed() * 31 + cx * 341873128712L + cz * 132897987541L);

        // 1) island features whose anchor lies in this chunk
        Feature feature = null;
        int cellX = Math.floorDiv(bx, CELL), cellZ = Math.floorDiv(bz, CELL);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                Island is = gen.islandInCell(cellX + i, cellZ + j);
                if (is == null) continue;
                Feature f = layout.featureFor(is);
                if (f.type() != FeatureType.NONE && (f.x() >> 4) == cx && (f.z() >> 4) == cz) feature = f;
            }
        }
        if (feature != null) {
            switch (feature.type()) {
                case TEMPLE_OPEN -> buildTemple(feature, false, r);
                case TEMPLE_SEALED -> buildTemple(feature, true, r);
                case SHRINE -> buildShrine(feature);
                case POND -> buildPond(feature);
                default -> { }
            }
        }

        // 2) Golden Gardens decoration
        int[] centre = gen.column(bx, bz);
        boolean gardens = false;
        for (int lx = 0; lx < 16 && !gardens; lx += 5) {
            for (int lz = 0; lz < 16; lz += 5) {
                int[] c = gen.column(cx * 16 + lx, cz * 16 + lz);
                if (c != null && c[2] == Region.GARDENS.ordinal()) { gardens = true; break; }
            }
        }
        if (!gardens) return;
        for (int i = 0; i < 6; i++) {
            int x = cx * 16 + 3 + r.nextInt(10), z = cz * 16 + 3 + r.nextInt(10);
            if (feature != null && Math.hypot(x - feature.x(), z - feature.z()) < 9) continue;
            int[] c = gen.column(x, z);
            if (c == null || c[2] != Region.GARDENS.ordinal()) continue;
            if (world.getBlockAt(x, c[0], z).getType() != Material.GRASS_BLOCK) continue;
            buildTree(x, c[0] + 1, z, r);
        }
        for (int i = 0; i < 22; i++) {
            int x = cx * 16 + r.nextInt(16), z = cz * 16 + r.nextInt(16);
            int[] c = gen.column(x, z);
            if (c == null || c[2] != Region.GARDENS.ordinal()) continue;
            if (feature != null && Math.hypot(x - feature.x(), z - feature.z()) < 8) continue;
            Block top = world.getBlockAt(x, c[0], z);
            Block above = top.getRelative(BlockFace.UP);
            if (top.getType() == Material.GRASS_BLOCK && above.getType() == Material.AIR) {
                above.setType(FLOWERS[r.nextInt(FLOWERS.length)], false);
            }
        }
        if (r.nextInt(100) < 45) {
            final int sx = cx * 16 + 4 + r.nextInt(8), sz = cz * 16 + 4 + r.nextInt(8);
            Bukkit.getScheduler().runTask(plugin, () -> spawnCreatures(sx, sz, r.nextBoolean()));
        }
    }

    private void buildTree(int x, int y, int z, Random r) {
        int h = 4 + r.nextInt(3);
        for (int i = 0; i < h; i++) set(x, y + i, z, Material.STRIPPED_BIRCH_LOG);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    double d = Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz);
                    if (d > 2.4 || (dx == 0 && dz == 0 && dy < 1)) continue;
                    Block b = world.getBlockAt(x + dx, y + h - 1 + dy, z + dz);
                    if (b.getType() != Material.AIR) continue;
                    b.setType(r.nextInt(100) < 35 ? Material.OCHRE_FROGLIGHT : Material.YELLOW_WOOL, false);
                }
            }
        }
    }

    private void buildPond(Feature f) {
        int x = f.x(), z = f.z(), y = f.y();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 10) continue;
                set(x + dx, y - 1, z + dz, Material.SEA_LANTERN);
                set(x + dx, y, z + dz, Material.WATER);
                set(x + dx, y + 1, z + dz, Material.AIR);
            }
        }
    }

    private void buildShrine(Feature f) {
        int x = f.x(), z = f.z(), y = f.y();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                set(x + dx, y, z + dz, Material.QUARTZ_BRICKS);
                for (int yy = y + 1; yy <= y + 7; yy++) set(x + dx, yy, z + dz, Material.AIR);
            }
        }
        set(x, y, z, Material.YELLOW_CONCRETE);
        for (int yy = y + 1; yy <= y + 4; yy++) {
            set(x - 2, yy, z, Material.QUARTZ_PILLAR);
            set(x + 2, yy, z, Material.QUARTZ_PILLAR);
        }
        fill(x - 2, y + 5, z, x + 2, y + 5, z, Material.CHISELED_QUARTZ_BLOCK);
        set(x - 2, y + 6, z, Material.SEA_LANTERN);
        set(x + 2, y + 6, z, Material.SEA_LANTERN);
        Bukkit.getScheduler().runTask(plugin, () -> label(x + 0.5, y + 7.2, z + 0.5,
                "<gold><bold>CELESTIAL GATE</bold><newline><gray>Step in with a <aqua>Celestial Fragment</aqua> to leave"));
    }

    private void buildTemple(Feature f, boolean sealed, Random r) {
        int x = f.x(), z = f.z(), y = f.y();
        Items items = plugin.items();
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 6.2) continue;
                for (int yy = y + 1; yy <= y + 9; yy++) set(x + dx, yy, z + dz, Material.AIR);
                if (d <= 5.5) set(x + dx, y, z + dz, ((dx + dz) & 1) == 0 ? Material.QUARTZ_BRICKS : Material.SMOOTH_QUARTZ);
            }
        }
        // ruined columns
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int px = x + (int) Math.round(Math.cos(a) * 5), pz = z + (int) Math.round(Math.sin(a) * 5);
            int hgt = 2 + r.nextInt(5);
            for (int yy = 1; yy <= hgt; yy++) set(px, y + yy, pz, Material.QUARTZ_PILLAR);
        }
        List<ItemStack> loot = new ArrayList<>();
        if (r.nextInt(100) < 40 || sealed) loot.add(items.create(Items.Id.DIVINE_ESSENCE, sealed ? 1 + r.nextInt(2) : 1));
        loot.add(items.create(Items.Id.CELESTIAL_SHARD, 1 + r.nextInt(3)));
        if (r.nextInt(100) < 35) loot.add(items.create(Items.Id.WING_FRAGMENT, 1 + r.nextInt(2)));
        if (r.nextInt(100) < (sealed ? 55 : 25)) loot.add(items.create(Items.Id.CELESTIAL_FRAGMENT));
        if (r.nextInt(100) < 45) loot.add(items.randomLoreBook(r));

        if (!sealed) {
            set(x, y + 1, z, Material.CHISELED_QUARTZ_BLOCK);
            placeChest(x, y + 2, z, BlockFace.SOUTH, false, loot, r);
        } else {
            // sealed inner sanctum: only the Crown's wearer can make the south door appear
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                    for (int yy = 1; yy <= 4; yy++) set(x + dx, y + yy, z + dz, edge ? Material.QUARTZ_BRICKS : Material.AIR);
                    set(x + dx, y + 5, z + dz, Material.QUARTZ_BRICKS);
                }
            }
            set(x, y + 4, z, Material.SEA_LANTERN);
            placeChest(x, y + 1, z, BlockFace.SOUTH, true, loot, r);
        }
    }

    private void spawnCreatures(int x, int z, boolean hares) {
        int[] c = gen.column(x, z);
        if (c == null || !world.isChunkLoaded(x >> 4, z >> 4)) return;
        Location l = new Location(world, x + 0.5, c[0] + 1, z + 0.5);
        int n = 1 + (int) (Math.random() * 2);
        for (int i = 0; i < n; i++) {
            if (hares) {
                Rabbit rb = (Rabbit) world.spawnEntity(l, EntityType.RABBIT);
                rb.setRabbitType(Rabbit.Type.WHITE);
                tag(rb, "<yellow>Celestial Hare");
            } else {
                Allay al = (Allay) world.spawnEntity(l.clone().add(0, 1.5, 0), EntityType.ALLAY);
                tag(al, "<aqua>Celestial Wisp");
            }
        }
    }

    private void tag(LivingEntity e, String name) {
        e.getPersistentDataContainer().set(plugin.celestialKey(), PersistentDataType.BYTE, (byte) 1);
        e.customName(MM.deserialize(name));
        e.setCustomNameVisible(false);
        e.setRemoveWhenFarAway(false);
    }
}
