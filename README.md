# More Vanilla(ish) Enchants

New enchantments for Minecraft, on **Fabric and NeoForge**, that feel like they could have been in vanilla. They are useful, fun and balanced, with no new items, no UI and no magic systems.

| Enchantment | Levels | Goes on | Where to find it |
|---|---|---|---|
| **Prospector** | I–V | Pickaxes | Treasure only (loot chests, MineColonies Enchanter), very rare |
| **Mark of the Hunter** | I–III | Bows, crossbows | Enchanting table, books, villagers |
| **Vorpal** | I–III | Swords, axes | Enchanting table, books, villagers (rare) |
| **Horseman's Edge** | I–III | Melee weapons | Enchanting table, books, villagers |
| **Double Jump** | I–III | Boots | Enchanting table, books, villagers (rare) |

Supported versions: **1.21.1, 1.21.11, 26.3, 26.4 and 26.4.1** (NeoForge 26.4 is itself still in beta).

## The enchantments

### Prospector (I–V)
Mining an ore also mines every connected ore **of the same kind**. Coal pulls in coal and deepslate coal, but never the copper next to it.
- All drops and experience appear in the middle of the block you broke, so nothing scatters into lava or gets stuck in walls.
- **Sneak** to mine a single block.
- Extra durability per extra ore: **2×** at I, **1×** at II, **0.5×** at III, **0.25×** at IV and V. Level V also doubles the experience.
- It stops before your pickaxe would break, and Unbreaking still applies.
- At most 64 extra ores per break (configurable), and it respects claim/protection mods.

### Mark of the Hunter (I–III)
| Level | Effect |
|---|---|
| I | Targets you hit glow for a few seconds |
| II | + 5% chance of a critical hit, 10% against glowing targets |
| III | + 15% chance of a critical hit, 45% against glowing targets |

**Glowing helps everyone:** anyone who hits a glowing target gets +4% crit chance (configurable), and it stacks with everything else. That covers players, archers, colony guards and even mobs, so even level I marks targets for the whole group.

A critical hit is vanilla's: ×1.5 damage with the familiar crit sound and sparks. There's no other bonus damage.

### Vorpal (I–III)
A blade that finds the neck.

| Level | Critical-hit chance | Head chance on a critical killing blow |
|---|---|---|
| I | 5% | 2% |
| II | 10% | 8% |
| III | 25% | 20% |

- Its crits are real vanilla critical hits, the same as a jump attack. The glowing bonus stacks on top.
- **Heads only come off with a critical killing blow.** A normal hit that kills never drops one. Vorpal's own crits, glowing targets and jump attacks all count, so timing a jump attack for the final blow pays off.
- **On top of the normal head drop.** A wither skeleton keeps its vanilla skull chance (2.5%, +1% per Looting level), and Vorpal adds its own roll. Vorpal is never worse than vanilla, and it works together with Looting.
- **A mob never drops more than one head**, whatever dropped it.

Wither skulls with Looting III + Vorpal III: about 10% per kill with normal swings, or about 24% if every killing blow is a jump attack. That's roughly 12–30 kills for the 3 skulls of a Wither instead of about 55.
- Heads: zombie, skeleton, wither skeleton, creeper, piglin and ender dragon by default (configurable, so modded mobs with head items can be added). A killed player drops their own head.

### Horseman's Edge (I–III)
+1.5 damage per level while you're riding. A reason to fight from horseback.

### Double Jump (I–III)
| Level | Effect |
|---|---|
| I | Jump once more in mid-air |
| II | A higher first jump, and a higher second jump with a small forward push |
| III | Adds a tiny third jump that halves the fall distance so far, if timed well |

- The second jump doesn't cancel fall damage.
- Each extra jump costs the boots 1 durability (Unbreaking helps). An optional cooldown can start when you land.
- It can't be combined with Feather Falling.
- Modpacks can block it for very heavy armor with the item tag `more_vanillaish_enchants:prevents_double_jump`.

## Mob heads for every mob
Vanilla only has heads for six mobs. This mod adds a **Mob Head** for every other mob, vanilla or modded, without shipping a single texture. Each head is drawn live from the mob's own model and texture, so it always matches the mob and follows resource packs.
- **Variants carry over:** a red sheep drops a red-wool head, and a desert librarian keeps their clothes and headband. Glowing eyes, drowned and stray overlays and similar layers are kept too.
- **Use them like vanilla skulls:** place them on the floor in 16 directions or hang them on walls, wear them, or show them on armor stands. They're waterloggable: place them underwater, or fill and empty them with a bucket. Lava flows around placed heads, like vanilla heads. Dropped heads burn in lava, except heads of fire-immune mobs (blaze, magma cube, strider, ghast, wither skeleton, modded fire mobs…), which are lava-proof like netherite. The name follows the mob ("Cow Head", "Wolf Head"…).
- **On a note block they play the mob's own sound,** just like vanilla heads, modded mobs included (ambient sound, or hurt/death sound for normally silent mobs).
- **How to get them:** with **Vorpal**. Creative players also get a *Mob Heads* tab with every mob that has a spawn egg.
- **Mobs without a separate head** (fish, slimes, squid, ghasts…) or with a custom renderer get a small trophy of the whole mob instead.

## Bonus: waterloggable vanilla heads
Vanilla heads (skeleton, wither skeleton, zombie, creeper, piglin, dragon and player heads, on floors and walls) can be waterlogged too: placed underwater they stay underwater, and buckets fill and empty them. Removing the mod later is safe; waterlogged heads just become normal heads.

## Configuration
NeoForge: `config/more_vanillaish_enchants-common.toml`. Fabric: `config/more_vanillaish_enchants.json`, with the same section and option names; restart after changing it.

| Option | Default | What it does |
|---|---|---|
| `[enchantments] prospector / hunters_mark / vorpal / horsemans_edge / double_jump` | `true` | Turn single enchantments off. A disabled enchantment is removed from the game completely (restart needed). |
| `[double_jump] durability_cost` | `1` | Durability each extra jump costs the boots (0 = none). |
| `[double_jump] cooldown_ticks` | `0` | Cooldown that starts when you land after double jumping (20 = 1 second). |
| `[vorpal] heads` | vanilla heads | Which head each mob drops, as `entity_id=item_id`. |
| `[vorpal] mob_heads_for_all_mobs` | `true` | Every other mob drops this mod's Mob Head. |
| `[prospector] blocks` | `["#c:ores", "#forge:ores"]` | Blocks Prospector treats as ore: block ids or `#tags`. |
| `[prospector] max_vein_size` | `64` | Most extra blocks per break. |
| `[hunters_mark] incompatible_with_mending` | `false` | Mark of the Hunter and Mending can't be combined (restart needed). |
| `[hunters_mark] glowing_crit_bonus` | `0.04` | Extra crit chance for anyone hitting a glowing target. |
| `[minecolonies] enchanter_extra_book_chance` | `[0.0, 0.05, 0.1, 0.15, 0.2]` | See below. |

## MineColonies (NeoForge 1.21.1 only)
The MineColonies Enchanter normally makes books from fixed lists of vanilla enchantments only. With this mod, each book has a chance to become something else instead (set per Enchanter level in the config):
- any **treasure** enchantment (Mending, Frost Walker, Soul Speed, Swift Sneak, modded ones…);
- or one of this mod's enchantments.

The book's level grows with the Enchanter's level, and curses are never chosen. Datapacks can change the pool through the enchantment tag `more_vanillaish_enchants:minecolonies_enchanter_extras`.

## Installation
Put the jar for your Minecraft version and loader in the `mods` folder. Fabric also needs [Fabric API](https://modrinth.com/mod/fabric-api). Install it on **both the client and the server**; Double Jump needs both.

## Building
Use Java 25, then run `./gradlew build` (or `gradlew.bat build` on Windows). This builds every version and loader ([Stonecutter](https://stonecutter.kikugie.dev/)); the jars end up in `versions/<version>-<loader>/build/libs/`. Shared code is in the main package, loader-specific code in its `neoforge` and `fabric` packages.

## License
[LGPL-3.0](LICENSE) (the LGPL builds on the [GPL-3.0](COPYING)). You're welcome to use this mod in modpacks.
