package dev.celestialkingdom;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class DataStore {
    private final CelestialKingdomPlugin plugin;
    private final File file;
    private final YamlConfiguration cfg;

    public DataStore(CelestialKingdomPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data.yml");
        plugin.getDataFolder().mkdirs();
        this.cfg = YamlConfiguration.loadConfiguration(file);
    }

    public boolean built() { return cfg.getBoolean("built", false); }
    public void setBuilt(boolean v) { cfg.set("built", v); }

    public boolean pedestal(int i) {
        List<Boolean> l = cfg.getBooleanList("pedestals");
        return i < l.size() && l.get(i);
    }

    public void setPedestal(int i, boolean v) {
        List<Boolean> l = new ArrayList<>(cfg.getBooleanList("pedestals"));
        while (l.size() < 4) l.add(false);
        l.set(i, v);
        cfg.set("pedestals", l);
    }

    public boolean allPedestals() {
        for (int i = 0; i < 4; i++) if (!pedestal(i)) return false;
        return true;
    }

    public boolean doorOpen() { return cfg.getBoolean("door-open", false); }
    public void setDoorOpen(boolean v) { cfg.set("door-open", v); }
    public boolean crownPlaced() { return cfg.getBoolean("crown-placed", false); }
    public void setCrownPlaced(boolean v) { cfg.set("crown-placed", v); }

    public List<String> activePieces() { return new ArrayList<>(cfg.getStringList("bridge-pieces")); }
    public void setActivePieces(Collection<String> c) { cfg.set("bridge-pieces", new ArrayList<>(c)); }

    public int drifterPos(int i) { return cfg.getInt("drifter." + i, -1); }
    public void setDrifterPos(int i, int pos) { cfg.set("drifter." + i, pos); }

    public void resetPuzzle() {
        cfg.set("pedestals", null);
        cfg.set("door-open", false);
        cfg.set("crown-placed", false);
    }

    public void save() {
        try {
            cfg.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save data.yml: " + e.getMessage());
        }
    }
}
