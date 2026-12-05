package dev.celestialkingdom;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** All custom items, identification (PDC) and recipes. */
public final class Items implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    public enum Id {
        HALO_OF_ASCENSION(Material.GOLDEN_HELMET, "<!italic><gradient:#fff6b0:#ffc400>Halo of Ascension</gradient>", true,
                "<!italic><dark_gray>\"Not everyone who reaches the heavens is worthy of staying.\"",
                "",
                "<!italic><gray>Right-click (in hand): <gold>Ascension",
                "<!italic><dark_gray>Opens a golden portal to the Celestial Kingdom."),
        CELESTIAL_FRAGMENT(Material.AMETHYST_SHARD, "<!italic><light_purple>Celestial Fragment", true,
                "<!italic><gray>A key to the Celestial Gates.",
                "<!italic><dark_gray>Consumed when you leave the Celestial Kingdom."),
        CELESTIAL_SHARD(Material.PRISMARINE_CRYSTALS, "<!italic><aqua>Celestial Shard", false,
                "<!italic><gray>Used to craft celestial equipment."),
        DIVINE_ESSENCE(Material.NETHER_STAR, "<!italic><gold>Divine Essence", true,
                "<!italic><gray>Found in the Fallen Temples.",
                "<!italic><dark_gray>Awakens the Halo of Ascension."),
        HEAVENLY_TEAR(Material.GHAST_TEAR, "<!italic><white>Heavenly Tear", true,
                "<!italic><gray>Right-click to drink. Restores health."),
        WING_FRAGMENT(Material.FEATHER, "<!italic><yellow>Wing Fragment", true,
                "<!italic><gray>Used to create movement items."),
        DIVINE_FRAGMENT(Material.GLOWSTONE_DUST, "<!italic><gold>Divine Fragment", true,
                "<!italic><gray>The last light of someone who fell.",
                "<!italic><dark_gray>Right-click to absorb it."),
        CROWN_OF_ASCENSION(Material.GOLDEN_HELMET, "<!italic><gradient:#ffffff:#ffb300>Crown of Ascension</gradient>", true,
                "<!italic><dark_gray>\"The heavens do not choose their rulers. Their rulers choose themselves.\"",
                "",
                "<!italic><gold>Divine Protection <gray>(worn)",
                "<!italic><gold>Heavenly Wrath <gray>(sneak + right-click, worn)",
                "<!italic><dark_gray>Only one can exist."),
        CELESTIAL_BLADE(Material.DIAMOND_SWORD, "<!italic><gradient:#9be7ff:#ffffff>Celestial Blade</gradient>", true,
                "<!italic><gray>Forged from Celestial Shards and Divine Essence."),
        CLOUDSTEP_BOOTS(Material.GOLDEN_BOOTS, "<!italic><gradient:#ffffff:#ffe27a>Cloudstep Boots</gradient>", true,
                "<!italic><gray>Light as a wing. Jump Boost while in the Celestial Kingdom."),
        WING_OF_DAWN(Material.FEATHER, "<!italic><gradient:#ffffff:#ffd700>Wing of Dawn</gradient>", true,
                "<!italic><gray>Right-click: <gold>Dash <gray>(6 s cooldown)");

        final Material material;
        final String name;
        final boolean glint;
        final String[] lore;

        Id(Material material, String name, boolean glint, String... lore) {
            this.material = material;
            this.name = name;
            this.glint = glint;
            this.lore = lore;
        }

        public String plainName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final String[] FIRST_GUARDIAN = {
            "We were created to watch over them. We were told to protect their world. But when they needed us most, we turned away.",
            "The throne has been empty longer than the oldest of us can remember. No one will say who sat there last.",
            "Something happened in heaven. We do not speak of it. We only pour the light a little brighter each morning.",
            "The ones below built a fire to hold what we feared. We built a sky to hide what they could not destroy.",
            "If you find the crown, understand that it is not a reward. It is a door that was left open on purpose.",
            "I watched the last of us leave through the Original Gate. He did not look back. He was carrying something that was not his.",
            "Not everyone who reaches the heavens is worthy of staying. I wrote that on the gate myself. I no longer believe it was meant for them."
    };

    private final CelestialKingdomPlugin plugin;
    public final NamespacedKey itemKey, tierKey, specialKey;
    private final List<NamespacedKey> recipeKeys = new ArrayList<>();

    public Items(CelestialKingdomPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "item");
        this.tierKey = new NamespacedKey(plugin, "tier");
        this.specialKey = new NamespacedKey(plugin, "special_chest");
    }

    public ItemStack create(Id id) { return create(id, 1); }

    public ItemStack create(Id id, int amount) {
        ItemStack stack = new ItemStack(id.material, amount);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(MM.deserialize(id.name));
        List<Component> lore = new ArrayList<>();
        for (String line : id.lore) lore.add(MM.deserialize(line));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id.name());
        if (id.glint) meta.setEnchantmentGlintOverride(true);
        switch (id) {
            case CROWN_OF_ASCENSION -> {
                meta.addEnchant(Enchantment.PROTECTION, 4, true);
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
                meta.setUnbreakable(true);
            }
            case CELESTIAL_BLADE -> {
                meta.addEnchant(Enchantment.SHARPNESS, 5, true);
                meta.addEnchant(Enchantment.SMITE, 5, true);
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
            }
            case CLOUDSTEP_BOOTS -> {
                meta.addEnchant(Enchantment.FEATHER_FALLING, 4, true);
                meta.addEnchant(Enchantment.UNBREAKING, 3, true);
            }
            default -> { }
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public ItemStack createHalo(int tier) {
        ItemStack stack = create(Id.HALO_OF_ASCENSION);
        if (tier <= 0) return stack;
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(MM.deserialize("<!italic><gradient:#ffffff:#ffae00>Halo of Ascension <gold>(Awakened)</gold></gradient>"));
        List<Component> lore = new ArrayList<>(meta.lore());
        lore.add(MM.deserialize("<!italic><gold>Awakened: <gray>faster ascension, shorter cooldown."));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(tierKey, PersistentDataType.INTEGER, tier);
        stack.setItemMeta(meta);
        return stack;
    }

    public ItemStack loreBook(int index) {
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        BookMeta meta = (BookMeta) book.getItemMeta();
        String[] r = {"I", "II", "III", "IV", "V", "VI", "VII"};
        int i = Math.floorMod(index, FIRST_GUARDIAN.length);
        meta.title(Component.text("The First Guardian, " + r[i]));
        meta.author(Component.text("The First Guardian"));
        meta.addPages(Component.text(FIRST_GUARDIAN[i]));
        book.setItemMeta(meta);
        return book;
    }

    public ItemStack randomLoreBook(Random r) { return loreBook(r.nextInt(FIRST_GUARDIAN.length)); }

    public Id idOf(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return null;
        String s = stack.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (s == null) return null;
        try {
            return Id.valueOf(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public int haloTier(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return 0;
        Integer t = stack.getItemMeta().getPersistentDataContainer().get(tierKey, PersistentDataType.INTEGER);
        return t == null ? 0 : t;
    }

    public boolean isCrown(ItemStack s) { return idOf(s) == Id.CROWN_OF_ASCENSION; }
    public boolean wearsCrown(Player p) { return isCrown(p.getInventory().getHelmet()); }

    public int count(Player p, Id id) {
        int have = 0;
        for (ItemStack s : p.getInventory().getContents()) if (idOf(s) == id) have += s.getAmount();
        return have;
    }

    public boolean consume(Player p, Id id, int amount) {
        PlayerInventory inv = p.getInventory();
        if (count(p, id) < amount) return false;
        int left = amount;
        for (int i = 0; i < inv.getSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (idOf(s) != id) continue;
            int take = Math.min(left, s.getAmount());
            s.setAmount(s.getAmount() - take);
            if (s.getAmount() <= 0) inv.setItem(i, null);
            left -= take;
        }
        return true;
    }

    // ------------------------------------------------------------------ recipes

    public void registerRecipes() {
        if (plugin.getConfig().getBoolean("recipes.halo", true)) {
            ShapedRecipe r = new ShapedRecipe(new NamespacedKey(plugin, "halo_of_ascension"), createHalo(0));
            r.shape(" N ", "BHB", " E ");
            r.setIngredient('N', Material.NETHER_STAR);
            r.setIngredient('B', Material.GOLD_BLOCK);
            r.setIngredient('H', Material.GOLDEN_HELMET);
            r.setIngredient('E', Material.ENDER_EYE);
            add(r);
        }

        ShapelessRecipe up = new ShapelessRecipe(new NamespacedKey(plugin, "halo_of_ascension_awakened"), createHalo(1));
        up.addIngredient(new RecipeChoice.ExactChoice(createHalo(0)));
        up.addIngredient(new RecipeChoice.ExactChoice(create(Id.DIVINE_ESSENCE)));
        add(up);

        ShapedRecipe blade = new ShapedRecipe(new NamespacedKey(plugin, "celestial_blade"), create(Id.CELESTIAL_BLADE));
        blade.shape("SES", " D ");
        blade.setIngredient('S', new RecipeChoice.ExactChoice(create(Id.CELESTIAL_SHARD)));
        blade.setIngredient('E', new RecipeChoice.ExactChoice(create(Id.DIVINE_ESSENCE)));
        blade.setIngredient('D', Material.DIAMOND_SWORD);
        add(blade);

        ShapedRecipe boots = new ShapedRecipe(new NamespacedKey(plugin, "cloudstep_boots"), create(Id.CLOUDSTEP_BOOTS));
        boots.shape("WSW", "WBW");
        boots.setIngredient('W', new RecipeChoice.ExactChoice(create(Id.WING_FRAGMENT)));
        boots.setIngredient('S', new RecipeChoice.ExactChoice(create(Id.CELESTIAL_SHARD)));
        boots.setIngredient('B', Material.GOLDEN_BOOTS);
        add(boots);

        ShapelessRecipe wing = new ShapelessRecipe(new NamespacedKey(plugin, "wing_of_dawn"), create(Id.WING_OF_DAWN));
        RecipeChoice.ExactChoice wf = new RecipeChoice.ExactChoice(create(Id.WING_FRAGMENT));
        wing.addIngredient(wf);
        wing.addIngredient(wf);
        wing.addIngredient(wf);
        wing.addIngredient(new RecipeChoice.ExactChoice(create(Id.CELESTIAL_SHARD)));
        add(wing);
    }

    private void add(Recipe recipe) {
        if (recipe instanceof Keyed k) {
            plugin.getServer().removeRecipe(k.getKey());
            recipeKeys.add(k.getKey());
        }
        plugin.getServer().addRecipe(recipe);
    }

    public void unregisterRecipes() {
        for (NamespacedKey k : recipeKeys) plugin.getServer().removeRecipe(k);
        recipeKeys.clear();
    }

    /** Custom items can never be ingredients in vanilla recipes (e.g. Divine Essence = Nether Star). */
    @EventHandler
    public void onPrepare(PrepareItemCraftEvent e) {
        Recipe r = e.getRecipe();
        if (r == null) return;
        if (r instanceof Keyed k && k.getKey().getNamespace().equals(plugin.getName().toLowerCase(Locale.ROOT))) return;
        for (ItemStack s : e.getInventory().getMatrix()) {
            if (idOf(s) != null) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onFuel(FurnaceBurnEvent e) {
        if (idOf(e.getFuel()) != null) e.setCancelled(true);
    }
}
