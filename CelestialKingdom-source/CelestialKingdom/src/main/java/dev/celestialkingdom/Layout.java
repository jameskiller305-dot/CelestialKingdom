package dev.celestialkingdom;

import dev.celestialkingdom.CelestialGenerator.Island;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.List;

import static dev.celestialkingdom.Consts.*;

/** Deterministic layout helpers: island features (temples, shrines, ponds) and bridges of light. Nothing here is stored. */
public final class Layout {
    public enum FeatureType { TEMPLE_OPEN, TEMPLE_SEALED, SHRINE, POND, NONE }

    public record Feature(FeatureType type, int x, int y, int z) { }

    public record Bridge(String id, int x1, int y1, int z1, int x2, int y2, int z2) {
        public double horiz() { return Math.hypot(x2 - x1, z2 - z1); }
        public int pieces() { return (int) Math.ceil(Math.ceil(horiz()) / 16.0); }
    }

    public static final int PIECE_LEN = 16;
    private final CelestialGenerator gen;

    public Layout(CelestialGenerator gen) {
        this.gen = gen;
    }

    // ------------------------------------------------------------------ island features

    public Feature featureFor(Island is) {
        int ax = Math.floorDiv(is.cx(), 16) * 16 + 8, az = Math.floorDiv(is.cz(), 16) * 16 + 8;
        Feature none = new Feature(FeatureType.NONE, ax, 0, az);
        if (Math.hypot(ax - is.cx(), az - is.cz()) > is.r() - 9) return none;
        int[] col = gen.column(ax, az);
        if (col == null) return none;
        int roll = (int) ((is.hash() >>> 30) & 0x7F) % 100;
        FeatureType t;
        if (roll < 22) t = FeatureType.TEMPLE_OPEN;
        else if (roll < 34) t = FeatureType.TEMPLE_SEALED;
        else if (roll < 60) t = FeatureType.SHRINE;
        else t = is.region() == CelestialGenerator.Region.GARDENS ? FeatureType.POND : FeatureType.NONE;
        return new Feature(t, ax, col[0], az);
    }

    /** All features within +-1 cell of the given block position. */
    public List<Feature> featuresNear(int x, int z) {
        List<Feature> out = new ArrayList<>();
        int cellX = Math.floorDiv(x, CELL), cellZ = Math.floorDiv(z, CELL);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                Island is = gen.islandInCell(cellX + i, cellZ + j);
                if (is == null) continue;
                Feature f = featureFor(is);
                if (f.type() != FeatureType.NONE) out.add(f);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ bridges

    private int topAt(int x, int z, int fallback) {
        int[] c = gen.column(x, z);
        return c == null ? fallback : c[0];
    }

    public Bridge grandBridge() {
        return new Bridge("grand", ARRIVAL_X, ARRIVAL_Y, ARRIVAL_Z + ARRIVAL_R - 2, 0, PALACE_Y, -PALACE_R + 2);
    }

    public Bridge gridBridge(int cellX, int cellZ, boolean east) {
        Island a = gen.islandInCell(cellX, cellZ);
        Island b = gen.islandInCell(east ? cellX + 1 : cellX, east ? cellZ : cellZ + 1);
        if (a == null || b == null) return null;
        if (Math.hypot(a.cx() - b.cx(), a.cz() - b.cz()) > 120) return null;
        return new Bridge("g:" + cellX + ":" + cellZ + ":" + (east ? "e" : "s"),
                a.cx(), topAt(a.cx(), a.cz(), a.cy()), a.cz(), b.cx(), topAt(b.cx(), b.cz(), b.cy()), b.cz());
    }

    public Bridge byId(String id) {
        if (id.equals("grand")) return grandBridge();
        String[] p = id.split(":");
        if (p.length != 4) return null;
        try {
            return gridBridge(Integer.parseInt(p[1]), Integer.parseInt(p[2]), p[3].equals("e"));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public List<Bridge> bridgesNear(int x, int z) {
        List<Bridge> out = new ArrayList<>();
        out.add(grandBridge());
        int cellX = Math.floorDiv(x, CELL), cellZ = Math.floorDiv(z, CELL);
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                Bridge e = gridBridge(cellX + i, cellZ + j, true);
                if (e != null) out.add(e);
                Bridge s = gridBridge(cellX + i, cellZ + j, false);
                if (s != null) out.add(s);
            }
        }
        return out;
    }

    /** Midpoint of a piece (x, y, z). */
    public double[] pieceMid(Bridge b, int k) {
        int n = (int) Math.ceil(b.horiz());
        double s = k * PIECE_LEN + Math.min(PIECE_LEN, n - k * PIECE_LEN) / 2.0;
        double t = n == 0 ? 0 : s / n;
        return new double[]{b.x1() + (b.x2() - b.x1()) * t, b.y1() + (b.y2() - b.y1()) * t, b.z1() + (b.z2() - b.z1()) * t};
    }

    /** Blocks of a piece as {x, y, z, materialIndex}: 0 edge glass, 1 centre glass, 2 sea lantern. */
    public List<int[]> pieceBlocks(Bridge b, int k) {
        List<int[]> out = new ArrayList<>();
        double hz = b.horiz();
        int n = (int) Math.ceil(hz);
        if (n == 0) return out;
        double px = -(b.z2() - b.z1()) / hz, pz = (b.x2() - b.x1()) / hz;
        for (int s = k * PIECE_LEN; s <= Math.min(n, (k + 1) * PIECE_LEN); s++) {
            double t = s / (double) n;
            double x = b.x1() + (b.x2() - b.x1()) * t;
            double y = b.y1() + (b.y2() - b.y1()) * t;
            double z = b.z1() + (b.z2() - b.z1()) * t;
            for (int w = -1; w <= 1; w++) {
                int mat = w == 0 ? (s % 6 == 0 ? 2 : 1) : 0;
                out.add(new int[]{(int) Math.round(x + px * w), (int) Math.round(y), (int) Math.round(z + pz * w), mat});
            }
        }
        return out;
    }

    public static Material bridgeMaterial(int idx) {
        return switch (idx) {
            case 2 -> Material.SEA_LANTERN;
            case 1 -> Material.WHITE_STAINED_GLASS;
            default -> Material.YELLOW_STAINED_GLASS;
        };
    }

    public static boolean isBridgeMaterial(Material m) {
        return m == Material.SEA_LANTERN || m == Material.WHITE_STAINED_GLASS || m == Material.YELLOW_STAINED_GLASS;
    }
}
