# The Celestial Kingdom (Paper 1.21.11)

A heaven dimension plugin built from the "Celestial Kingdom" design doc. Companion to the Infernal Wastes plugin (separate jar, no dependency between them).

## Build
Java 21 + Maven:

    mvn clean package

Drop `target/CelestialKingdom-1.0.0.jar` into `plugins/`. On first start it creates the void world `celestial_kingdom` and builds the Gates of Heaven, the arrival platform and the Divine Palace (a few seconds). Keep `plugins/CelestialKingdom/data.yml` together with the world folder.

## Admin
    /celestial give <player> halo_of_ascension     (also: celestial_fragment, celestial_shard, divine_essence, heavenly_tear, wing_fragment, divine_fragment, crown_of_ascension, celestial_blade, cloudstep_boots, wing_of_dawn)
    /celestial tp
    /celestial rebuild         rebuild structures; resets the altar puzzle and puts a fresh Crown in the vault
    /celestial crown restore   put a fresh Crown in the vault chest
Permission `celestialkingdom.admin` (op by default). Config: `config.yml`.

## Implemented
- **Halo of Ascension** (golden helmet): right-click in hand. Golden beam, white/gold particles, slow rise through forming clouds, a golden portal ring opens under you after 5 s -> teleport to the Gates of Heaven (two giant golden doors slide open, light pours out, you are pulled through) -> land on the floating marble platform with the title. 120 s cooldown. Awakened with a Divine Essence (shapeless craft): 3 s, 60 s cooldown.
- **Dimension**: void world of floating islands. Golden Gardens (golden trees, flowers, glowing ponds, peaceful Celestial Wisps/Hares), Cloudlands (cloud islands, low gravity, embedded amethyst = Celestial Shards, bridges of light), Divine Palace (huge island at y=200 with the empty throne hall, towers, altars, vault). Fallen Temples hold Divine Essence.
- **Mechanics**: eternal noon, golden light falling, reduced gravity + fall damage in the Cloudlands/palace area, bridges of light that fade in as you approach and fade out when you leave, drifting cloud islets that carry you, no hostile/natural spawns.
- **Divine Judgment**: ~every 45 s half a heart; netherite armor adds +0.5 per piece ("reduced protection"). No portals (Nether/End) unless wearing the Crown. Light's Punishment: hitting celestial creatures gives Weakness II 5 s. Death drops a Divine Fragment.
- **Items**: Celestial Shard (mine amethyst on cloud islands), Divine Essence (Fallen Temples), Heavenly Tear (golden blossoms in the Gardens, right-click to heal), Wing Fragment (temples / palace chests), Celestial Fragment (exit key; temples, palace, rare vanilla treasure chests). Crafts: Halo, Celestial Blade, Cloudstep Boots (Jump Boost), Wing of Dawn (dash).
- **Crown of Ascension**: sealed in the palace vault behind four altars (Shard, Essence, Tear, Wing Fragment). Worn: immune to Judgment/Light's Punishment, portals work, elytra works in the restricted palace airspace, permanent Slow Falling. **Heavenly Wrath**: sneak + right-click while worn (45 s). True Guardian: hidden palace doors and sealed-temple doors open for the wearer, special chests glow through walls, the Original Gate (palace entrance) works for the wearer without a Celestial Fragment.
- **First Guardian** lore books in temples and palace chests.

## Interpretation notes
- The doc says "four major regions" but lists three; the plugin has the three listed (plus the arrival platform).
- Leaving through any Celestial Gate (arrival platform, island shrines) consumes a Celestial Fragment (`ascension.exit-requires-fragment`); entering optionally does (`entry-requires-fragment`, default off).
- Right-clicking a helmet equips it in vanilla: the Halo is cancelled-equip and activated by right-click; the Crown's ability needs sneak + right-click while worn.
- Sky "bright white and gold" can't be recoloured server-side: the plugin locks noon, uses a bright biome and golden particles (use a resource pack for the sky). Glowing water: ponds sit on sea lanterns.
- "Some islands move": the large islands are static; moving cloud islets carry players.
- Divine Fragment use (Absorption + Speed) is my placeholder; the doc only says others can collect it.
