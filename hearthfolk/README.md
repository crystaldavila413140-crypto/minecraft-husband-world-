# Hearthfolk  (Fabric, Minecraft 1.21.1)

A cozy family mod in the style of Mojang's biome drops (Cherry Grove, Pale Garden...).

## What's in it
**Maple Hollow biome** - an autumn forest with orange maple trees, olive grass, drifting falling-leaf particles,
foxes, wolves and pigs. Maple Log / Planks / Leaves / Sapling (saplings grow into real maple trees).

**Hearthfolk Hamlet** - a small village found in Maple Hollows: three cottages (brick, spruce and acacia roofs),
a **Hearth Shrine** temple with an offering barrel (contains a free **Wedding Ring**), a fenced farm, and a campfire plaza
with a shared **larder chest**. Four Hearthmen live there.

**Hearthmen (the new mob, 5 types)**
| Type | What he does |
|---|---|
| Woodcutter | Finds real trees, fells them log by log, collects the logs, replants saplings |
| Gardener | Harvests ripe wheat / carrots / potatoes / beetroot and replants |
| Hunter | Hunts adult pigs (only while 4+ adult pigs are nearby, so the herd never dies out), collects the pork |
| Cook | Takes raw food from the larder chest, cooks it at a lit campfire, puts it back |
| Little One | Children: follow you around and grow up after 5 days into one of the four jobs |

Everyone carries what they gather to the nearest chest, sleeps in beds at night and goes home in storms.

**Courting and marriage**
1. Right-click a Hearthman with food or flowers. Each has favourites (shown when you right-click with an empty hand) worth double. 5 hearts = he adores you.
2. Right-click with a **Wedding Ring** (3 gold ingots + 1 amethyst shard) to propose. Fireworks, hearts, and a server announcement.
3. Married husbands: right-click empty-handed to toggle **follow me / stay and work**, sneak + right-click to take what he's gathered, he never attacks you, defends you and your home from monsters, gives you a daily gift, and gives you Luck while you're near.
4. After a few days (with a bed nearby) a **Little One** arrives, up to three.

Extra items: Maple Syrup (log + sugar), Hearth Stew (bowl + cooked porkchop + carrot + baked potato; gives regeneration).

## Installing the finished mod
1. Install the Fabric loader for Minecraft 1.21.1 (fabricmc.net/use) and put **Fabric API** in your `mods` folder.
2. Put `hearthfolk-1.0.0.jar` in the `mods` folder. TerraBlender is bundled inside, nothing else needed.
3. Create a new world (the biome only appears in new terrain) and look for orange forests, or use `/locate biome hearthfolk:maple_hollow` and `/locate structure hearthfolk:hamlet`.

## Building the jar
You need Java 21.
```
./gradlew build            (Windows: gradlew.bat build)
```
The jar is `build/libs/hearthfolk-1.0.0.jar` (use that one, not the `-sources` one).

No Java? Push this folder to a GitHub repo - the included Actions workflow builds the jar and attaches it as a download.

## Layout
- `src/main/java/.../entity` - the Hearthman and his AI goals (`entity/goal`)
- `src/main/java/.../world` - biome region (TerraBlender) and the code-built hamlet
- `src/main/resources/data/hearthfolk` - biome, trees, structure, loot, recipes
- `src/main/resources/assets/hearthfolk` - models, lang, pixel-art textures
