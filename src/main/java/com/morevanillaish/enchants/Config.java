package com.morevanillaish.enchants;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
//? if neoforge
import net.neoforged.neoforge.common.ModConfigSpec;
//? if fabric
//import com.morevanillaish.enchants.fabric.FabricConfig;

/**
 * config/more_vanillaish_enchants-common.toml
 * Enchantment toggles and the Mending option are read when a world (datapacks) loads, so changing them needs a
 * restart of the world/server. The Prospector block list and the Enchanter chances apply right away.
 */
public final class Config {
    //? if neoforge {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLE_PROSPECTOR;
    public static final ModConfigSpec.BooleanValue ENABLE_HUNTERS_MARK;
    public static final ModConfigSpec.BooleanValue ENABLE_HORSEMANS_EDGE;
    public static final ModConfigSpec.BooleanValue ENABLE_DOUBLE_JUMP;
    public static final ModConfigSpec.BooleanValue ENABLE_VORPAL;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> VORPAL_HEADS;
    public static final ModConfigSpec.BooleanValue VORPAL_MOB_HEADS;

    public static final ModConfigSpec.ConfigValue<List<? extends String>> PROSPECTOR_BLOCKS;
    public static final ModConfigSpec.IntValue PROSPECTOR_MAX_VEIN;

    public static final ModConfigSpec.BooleanValue HUNTERS_MARK_EXCLUDES_MENDING;
    public static final ModConfigSpec.DoubleValue GLOWING_CRIT_BONUS;
    public static final ModConfigSpec.IntValue DOUBLE_JUMP_DURABILITY;
    public static final ModConfigSpec.IntValue DOUBLE_JUMP_COOLDOWN;

    public static final ModConfigSpec.ConfigValue<List<? extends Double>> ENCHANTER_EXTRA_BOOK_CHANCE;

    static {
        BUILDER.comment("Turn single enchantments off. A disabled enchantment is removed from the game completely",
                "(enchanting table, loot, villagers, the MineColonies Enchanter). Items that had it lose it.",
                "Needs a world/server restart.").push("enchantments");
        ENABLE_PROSPECTOR = BUILDER.define("prospector", true);
        ENABLE_HUNTERS_MARK = BUILDER.define("hunters_mark", true);
        ENABLE_HORSEMANS_EDGE = BUILDER.define("horsemans_edge", true);
        ENABLE_DOUBLE_JUMP = BUILDER.define("double_jump", true);
        ENABLE_VORPAL = BUILDER.define("vorpal", true);
        BUILDER.pop();

        BUILDER.push("vorpal");
        VORPAL_HEADS = BUILDER.comment("Which head each mob drops with Vorpal, as \"entity_id=item_id\". Killed players always drop their own head.",
                        "Add modded mobs that have head items here.")
                .defineListAllowEmpty("heads", List.of(
                        "minecraft:zombie=minecraft:zombie_head",
                        "minecraft:skeleton=minecraft:skeleton_skull",
                        "minecraft:wither_skeleton=minecraft:wither_skeleton_skull",
                        "minecraft:creeper=minecraft:creeper_head",
                        "minecraft:piglin=minecraft:piglin_head",
                        "minecraft:ender_dragon=minecraft:dragon_head"),
                        () -> "minecraft:zombie=minecraft:zombie_head",
                        o -> o instanceof String s && s.indexOf('=') > 0);
        VORPAL_MOB_HEADS = BUILDER.comment("Mobs not in the list above drop this mod's Mob Head, drawn from the mob's own model (works for modded mobs too).")
                .define("mob_heads_for_all_mobs", true);
        BUILDER.pop();

        BUILDER.push("prospector");
        PROSPECTOR_BLOCKS = BUILDER.comment("Blocks Prospector mines as one vein. Block ids (\"minecraft:iron_ore\") or block tags (\"#c:ores\").",
                        "The defaults cover vanilla and almost every modded ore. Only connected blocks of the SAME kind are mined.",
                        "Examples to add: \"minecraft:gilded_blackstone\", \"minecraft:glowstone\", \"minecraft:amethyst_cluster\".")
                .defineListAllowEmpty("blocks", List.of("#c:ores", "#forge:ores"), () -> "#c:ores",
                        o -> o instanceof String s && !s.isBlank());
        PROSPECTOR_MAX_VEIN = BUILDER.comment("Most extra blocks mined by one break (protects the server from giant veins).")
                .defineInRange("max_vein_size", 64, 1, 512);
        BUILDER.pop();

        BUILDER.push("hunters_mark");
        HUNTERS_MARK_EXCLUDES_MENDING = BUILDER.comment("Mark of the Hunter.",
                        "If true, Mark of the Hunter and Mending can't be on the same bow or crossbow. Needs a world/server restart.")
                .define("incompatible_with_mending", false);
        GLOWING_CRIT_BONUS = BUILDER.comment("Extra critical-hit chance for ANYONE hitting a glowing target (players, archers, guards, mobs).",
                        "Stacks with Mark of the Hunter and Vorpal. 0.04 = 4%.")
                .defineInRange("glowing_crit_bonus", 0.04, 0.0, 1.0);
        BUILDER.pop();

        BUILDER.push("double_jump");
        DOUBLE_JUMP_DURABILITY = BUILDER.comment("Durability each extra jump costs the boots (Unbreaking still applies). 0 = no wear.")
                .defineInRange("durability_cost", 1, 0, 20);
        DOUBLE_JUMP_COOLDOWN = BUILDER.comment("Cooldown in ticks (20 = 1 second) that starts when you land after double jumping;",
                        "until it is over, jumps are normal jumps only. 0 = none. Set the same value on the server and every client.")
                .defineInRange("cooldown_ticks", 0, 0, 200);
        BUILDER.pop();

        BUILDER.comment("MineColonies compatibility (ignored without MineColonies).").push("minecolonies");
        ENCHANTER_EXTRA_BOOK_CHANCE = BUILDER.comment(
                        "Chance that a book made by the MineColonies Enchanter becomes a treasure enchantment instead",
                        "(Mending, Frost Walker, Soul Speed, Swift Sneak, Prospector, modded treasure enchantments...)",
                        "or one of this mod's enchantments. One value per Enchanter building level 1-5, from 0.0 to 1.0.",
                        "The pool is the enchantment tag more_vanillaish_enchants:minecolonies_enchanter_extras (curses are skipped).")
                .defineList("enchanter_extra_book_chance", List.of(0.0, 0.05, 0.10, 0.15, 0.20), () -> 0.0,
                        o -> o instanceof Double d && d >= 0.0 && d <= 1.0);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();
    //?} else {
    /*public static final FabricConfig.Value<Boolean> ENABLE_PROSPECTOR = FabricConfig.value("enchantments", "prospector", true);
    public static final FabricConfig.Value<Boolean> ENABLE_HUNTERS_MARK = FabricConfig.value("enchantments", "hunters_mark", true);
    public static final FabricConfig.Value<Boolean> ENABLE_HORSEMANS_EDGE = FabricConfig.value("enchantments", "horsemans_edge", true);
    public static final FabricConfig.Value<Boolean> ENABLE_DOUBLE_JUMP = FabricConfig.value("enchantments", "double_jump", true);
    public static final FabricConfig.Value<Boolean> ENABLE_VORPAL = FabricConfig.value("enchantments", "vorpal", true);
    public static final FabricConfig.Value<List<String>> VORPAL_HEADS = FabricConfig.value("vorpal", "heads", List.of(
            "minecraft:zombie=minecraft:zombie_head", "minecraft:skeleton=minecraft:skeleton_skull",
            "minecraft:wither_skeleton=minecraft:wither_skeleton_skull", "minecraft:creeper=minecraft:creeper_head",
            "minecraft:piglin=minecraft:piglin_head", "minecraft:ender_dragon=minecraft:dragon_head"));
    public static final FabricConfig.Value<Boolean> VORPAL_MOB_HEADS = FabricConfig.value("vorpal", "mob_heads_for_all_mobs", true);
    public static final FabricConfig.Value<List<String>> PROSPECTOR_BLOCKS = FabricConfig.value("prospector", "blocks", List.of("#c:ores", "#forge:ores"));
    public static final FabricConfig.Value<Integer> PROSPECTOR_MAX_VEIN = FabricConfig.value("prospector", "max_vein_size", 64);
    public static final FabricConfig.Value<Boolean> HUNTERS_MARK_EXCLUDES_MENDING = FabricConfig.value("hunters_mark", "incompatible_with_mending", false);
    public static final FabricConfig.Value<Double> GLOWING_CRIT_BONUS = FabricConfig.value("hunters_mark", "glowing_crit_bonus", 0.04);
    public static final FabricConfig.Value<Integer> DOUBLE_JUMP_DURABILITY = FabricConfig.value("double_jump", "durability_cost", 1);
    public static final FabricConfig.Value<Integer> DOUBLE_JUMP_COOLDOWN = FabricConfig.value("double_jump", "cooldown_ticks", 0);
    *///?}

    private Config() {
    }

    public static boolean isEnabled(String enchantment) {
        return switch (enchantment) {
            case "prospector" -> ENABLE_PROSPECTOR.get();
            case "hunters_mark" -> ENABLE_HUNTERS_MARK.get();
            case "horsemans_edge" -> ENABLE_HORSEMANS_EDGE.get();
            case "double_jump" -> ENABLE_DOUBLE_JUMP.get();
            case "vorpal" -> ENABLE_VORPAL.get();
            default -> true;
        };
    }

    //? if neoforge {
    public static double enchanterChance(int buildingLevel) {
        List<? extends Double> chances = ENCHANTER_EXTRA_BOOK_CHANCE.get();
        if (buildingLevel < 1 || buildingLevel > chances.size()) {
            return 0.0;
        }
        return chances.get(buildingLevel - 1);
    }
    //?}

    // ---- Prospector block list, parsed once and re-parsed when the config changes ----

    private static List<? extends String> parsedFrom;
    private static List<TagKey<Block>> prospectorTags = List.of();
    private static Set<Block> prospectorBlocks = Set.of();

    public static boolean isProspectorBlock(BlockState state) {
        List<? extends String> raw = PROSPECTOR_BLOCKS.get();
        if (raw != parsedFrom) {
            parseProspectorBlocks(raw);
        }
        if (prospectorBlocks.contains(state.getBlock())) {
            return true;
        }
        for (TagKey<Block> tag : prospectorTags) {
            if (state.is(tag)) {
                return true;
            }
        }
        return false;
    }

    private static synchronized void parseProspectorBlocks(List<? extends String> raw) {
        List<TagKey<Block>> tags = new ArrayList<>();
        Set<Block> blocks = new HashSet<>();
        for (String entry : raw) {
            String s = entry.trim();
            if (s.startsWith("#")) {
                ResourceLocation id = ResourceLocation.tryParse(s.substring(1));
                if (id != null) {
                    tags.add(TagKey.create(Registries.BLOCK, id));
                }
            } else {
                ResourceLocation id = ResourceLocation.tryParse(s);
                if (id != null) {
                    BuiltInRegistries.BLOCK.getOptional(id).ifPresent(blocks::add);
                }
            }
        }
        prospectorTags = List.copyOf(tags);
        prospectorBlocks = Set.copyOf(blocks);
        parsedFrom = raw;
    }
}
