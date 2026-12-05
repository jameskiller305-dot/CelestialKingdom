package dev.celestialkingdom;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.plugin.java.JavaPlugin;

public final class CelestialKingdomPlugin extends JavaPlugin {
    private World world;
    private CelestialGenerator generator;
    private Layout layout;
    private Items items;
    private DataStore data;
    private WorldBuilder builder;
    private Ascension ascension;
    private Realm realm;
    private CrownManager crown;
    private NamespacedKey celestialKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        celestialKey = new NamespacedKey(this, "celestial_creature");
        items = new Items(this);
        data = new DataStore(this);
        generator = new CelestialGenerator();
        layout = new Layout(generator);

        String name = getConfig().getString("world-name", "celestial_kingdom");
        WorldCreator wc = new WorldCreator(name)
                .environment(World.Environment.NORMAL)
                .generator(generator)
                .biomeProvider(new CelestialGenerator.Biomes())
                .generateStructures(false);
        world = wc.createWorld();
        if (world == null) {
            getLogger().severe("Could not create the Celestial Kingdom world - disabling.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        generator.ensure(world.getSeed());
        world.setSpawnLocation(Consts.ARRIVAL_X, Consts.ARRIVAL_Y + 1, Consts.ARRIVAL_Z);
        world.setTime(6000);

        builder = new WorldBuilder(this);
        ascension = new Ascension(this);
        realm = new Realm(this);
        crown = new CrownManager(this);

        items.registerRecipes();
        Bukkit.getPluginManager().registerEvents(items, this);
        Bukkit.getPluginManager().registerEvents(new CelestialListener(this), this);

        CelestialCommand cmd = new CelestialCommand(this);
        getCommand("celestial").setExecutor(cmd);
        getCommand("celestial").setTabCompleter(cmd);

        realm.start();
        crown.start();

        if (!data.built()) {
            getLogger().info("First start: building the Celestial Kingdom structures...");
            builder.buildAll();
        }
        getLogger().info("The Celestial Kingdom is open.");
    }

    @Override
    public void onDisable() {
        if (realm != null) realm.stop();
        if (crown != null) crown.stop();
        if (items != null) items.unregisterRecipes();
        if (data != null) data.save();
    }

    public World world() { return world; }
    public CelestialGenerator generator() { return generator; }
    public Layout layout() { return layout; }
    public Items items() { return items; }
    public DataStore data() { return data; }
    public WorldBuilder builder() { return builder; }
    public Ascension ascension() { return ascension; }
    public Realm realm() { return realm; }
    public CrownManager crown() { return crown; }
    public NamespacedKey celestialKey() { return celestialKey; }
}
