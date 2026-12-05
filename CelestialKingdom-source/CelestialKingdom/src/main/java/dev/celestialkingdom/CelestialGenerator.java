package dev.celestialkingdom;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexOctaveGenerator;

import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import static dev.celestialkingdom.Consts.*;

/**
 * Void world with floating islands.
 *  - PALACE  : one huge island (the Divine Palace) at y=200
 *  - ARRIVAL : the floating marble arrival platform
 *  - GARDENS : golden-grass islands (trees, flowers, ponds, creatures)
 *  - CLOUDS  : cloud islands (low gravity, embedded celestial crystals) connected by bridges of light
 */
public class CelestialGenerator extends ChunkGenerator {

    public enum Region { GARDENS, CLOUDS, PALACE, ARRIVAL }

    public record Island(int cx, int cy, int cz, int r, int depth, Region region, long hash) { }

    private static final Island NONE = new Island(0, 0, 0, 0, 0, null, 0);

    private volatile SimplexOctaveGenerator detail;
    private volatile long seed;
    private final ConcurrentHashMap<Long, Island> cache = new ConcurrentHashMap<>();

    public synchronized void ensure(long s) {
        if (detail != null) return;
        seed = s;
        SimplexOctaveGenerator d = new SimplexOctaveGenerator(s, 3);
        d.setScale(1 / 36.0);
        detail = d;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    /** The island of a 72x72 cell, or null. */
    public Island islandInCell(int cellX, int cellZ) {
        long key = (((long) cellX) << 32) ^ (cellZ & 0xffffffffL);
        Island i = cache.computeIfAbsent(key, k -> compute(cellX, cellZ));
        return i == NONE ? null : i;
    }

    private Island compute(int cellX, int cellZ) {
        long h = mix(seed ^ (cellX * 341873128712L) ^ (cellZ * 132897987541L));
        if ((h & 0xFF) >= 215) return NONE;
        int ox = (int) ((h >>> 8) & 31) - 16;
        int oz = (int) ((h >>> 13) & 31) - 16;
        int cx = cellX * CELL + CELL / 2 + ox;
        int cz = cellZ * CELL + CELL / 2 + oz;
        int r = 11 + (int) ((h >>> 18) & 15);
        Region reg = ((h >>> 22) & 1) == 0 ? Region.GARDENS : Region.CLOUDS;
        int cy = reg == Region.GARDENS ? 95 + (int) ((h >>> 23) & 31) : 70 + (int) ((h >>> 23) & 63);
        if (Math.hypot(cx, cz) < PALACE_R + r + 14) return NONE;
        if (Math.hypot(cx - ARRIVAL_X, cz - ARRIVAL_Z) < ARRIVAL_R + r + 30) return NONE;
        return new Island(cx, cy, cz, r, 7 + r / 2, reg, h);
    }

    /** {top, bottom, regionOrdinal} of the island column at x,z, or null for void. */
    public int[] column(int x, int z) {
        double dp = Math.hypot(x, z);
        if (dp < PALACE_R) {
            double d = dp / PALACE_R;
            return new int[]{PALACE_Y, PALACE_Y - (int) Math.round(38 * (1 - d * d)) - 1, Region.PALACE.ordinal()};
        }
        double da = Math.hypot(x - ARRIVAL_X, z - ARRIVAL_Z);
        if (da < ARRIVAL_R) {
            double d = da / ARRIVAL_R;
            return new int[]{ARRIVAL_Y, ARRIVAL_Y - (int) Math.round(14 * (1 - d * d)) - 1, Region.ARRIVAL.ordinal()};
        }
        int cellX = Math.floorDiv(x, CELL), cellZ = Math.floorDiv(z, CELL);
        int[] best = null;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                Island is = islandInCell(cellX + i, cellZ + j);
                if (is == null) continue;
                double d = Math.hypot(x - is.cx(), z - is.cz()) / is.r();
                if (d >= 1) continue;
                int top = is.cy() + (int) Math.round(detail.noise(x, z, 2.0, 0.5, true) * 1.3);
                int bottom = top - (int) Math.round(is.depth() * (1 - d * d)) - 1;
                if (best == null || top > best[0]) best = new int[]{top, bottom, is.region().ordinal()};
            }
        }
        return best;
    }

    /** Coarse region for gravity / biome / elytra rules. */
    public Region regionAt(int x, int z) {
        if (Math.hypot(x, z) < 95) return Region.PALACE;
        if (Math.hypot(x - ARRIVAL_X, z - ARRIVAL_Z) < 30) return Region.ARRIVAL;
        Island is = islandInCell(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
        return is == null ? Region.CLOUDS : is.region();
    }

    @Override
    public void generateNoise(WorldInfo wi, Random rnd, int cx, int cz, ChunkData data) {
        ensure(wi.getSeed());
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int x = (cx << 4) + lx, z = (cz << 4) + lz;
                int[] c = column(x, z);
                if (c == null) continue;
                Region reg = Region.values()[c[2]];
                for (int y = c[1]; y <= c[0]; y++) {
                    int dft = c[0] - y;
                    Material m;
                    switch (reg) {
                        case GARDENS -> m = dft == 0 ? Material.GRASS_BLOCK : dft <= 3 ? Material.DIRT : Material.CALCITE;
                        case CLOUDS -> m = dft <= 3 ? Material.WHITE_WOOL
                                : (rnd.nextInt(45) == 0 ? Material.AMETHYST_BLOCK : Material.LIGHT_GRAY_WOOL);
                        case PALACE -> {
                            if (dft == 0) {
                                boolean inlay = Math.floorMod(x, 16) == 0 || Math.floorMod(z, 16) == 0;
                                m = inlay ? Material.YELLOW_CONCRETE : Material.SMOOTH_QUARTZ;
                            } else {
                                m = dft <= 3 ? Material.QUARTZ_BLOCK : Material.CALCITE;
                            }
                        }
                        default -> m = dft == 0 ? Material.SMOOTH_QUARTZ : dft <= 3 ? Material.QUARTZ_BLOCK : Material.CALCITE;
                    }
                    data.setBlock(lx, y, lz, m);
                }
            }
        }
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, ARRIVAL_X + 0.5, ARRIVAL_Y + 1, ARRIVAL_Z + 0.5);
    }

    @Override public boolean shouldGenerateNoise() { return false; }
    @Override public boolean shouldGenerateSurface() { return false; }
    @Override public boolean shouldGenerateCaves() { return false; }
    @Override public boolean shouldGenerateDecorations() { return false; }
    @Override public boolean shouldGenerateMobs() { return false; }
    @Override public boolean shouldGenerateStructures() { return false; }

    public static final class Biomes extends BiomeProvider {
        @Override
        public Biome getBiome(WorldInfo wi, int x, int y, int z) {
            return Biome.WARM_OCEAN;
        }

        @Override
        public List<Biome> getBiomes(WorldInfo wi) {
            return List.of(Biome.WARM_OCEAN);
        }
    }
}
