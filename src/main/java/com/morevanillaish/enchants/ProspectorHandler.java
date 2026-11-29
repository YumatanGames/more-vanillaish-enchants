package com.morevanillaish.enchants;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Prospector: mining an ore also mines the connected ores OF THE SAME KIND (touching on a side, edge or corner;
 * at most max_vein_size). "Same kind" = the same block, or sharing an ore-type tag such as c:ores/coal, so coal ore
 * and deepslate coal ore count together but copper next to coal is left alone. Which blocks count as ore at all is
 * the config list (default #c:ores, #forge:ores). Sneaking mines a single block.
 * The pickaxe pays durability per extra ore: I = 2x, II = 1x, III = 0.5x, IV/V = 0.25x; V doubles the experience.
 * All drops and experience appear in the middle of the block you broke, without scattering.
 */
@EventBusSubscriber(modid = MoreVanillaishEnchants.MOD_ID)
public final class ProspectorHandler {
    /** Set while we break the extra ores, so our own break events don't start another vein. */
    private static boolean mining;

    private ProspectorHandler() {
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (mining || event.isCanceled()) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isShiftKeyDown() || player.isSpectator()) {
            return;
        }
        BlockState origin = event.getState();
        if (!Config.isProspectorBlock(origin)) {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        int enchantLevel = ModEnchantments.level(level, ModEnchantments.PROSPECTOR, tool);
        if (enchantLevel <= 0 || !player.hasCorrectToolForDrops(origin)) {
            return;
        }

        double costPerOre = switch (enchantLevel) {
            case 1 -> 2.0;
            case 2 -> 1.0;
            case 3 -> 0.5;
            default -> 0.25;
        };
        int maxOres = Config.PROSPECTOR_MAX_VEIN.get();
        boolean paysDurability = tool.isDamageableItem() && !player.getAbilities().instabuild;
        if (paysDurability) {
            // Keep 1 durability for the ore the player is breaking right now and 1 spare, so the pickaxe never breaks mid-vein.
            int spare = tool.getMaxDamage() - tool.getDamageValue() - 2;
            maxOres = Math.min(maxOres, (int) Math.floor(spare / costPerOre));
        }
        if (maxOres <= 0) {
            return;
        }

        Predicate<BlockState> sameOre = sameOreAs(origin);
        BlockPos start = event.getPos();
        List<BlockPos> vein = findVein(level, start, maxOres, sameOre);
        if (vein.isEmpty()) {
            return;
        }

        Vec3 dropPoint = Vec3.atCenterOf(start);
        mining = true;
        try {
            int mined = 0;
            int experience = 0;
            for (BlockPos pos : vein) {
                BlockState state = level.getBlockState(pos);
                if (!sameOre.test(state) || !player.hasCorrectToolForDrops(state)) {
                    continue;
                }
                // Let claim/protection mods and other mods cancel each extra ore like a normal break.
                if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) {
                    continue;
                }
                BlockEntity blockEntity = level.getBlockEntity(pos);
                for (ItemStack drop : Block.getDrops(state, level, pos, blockEntity, player, tool)) {
                    ItemEntity item = new ItemEntity(level, dropPoint.x, dropPoint.y, dropPoint.z, drop, 0.0, 0.0, 0.0);
                    item.setDefaultPickUpDelay();
                    level.addFreshEntity(item);
                }
                experience += state.getExpDrop(level, pos, blockEntity, player, tool);
                state.spawnAfterBreak(level, pos, tool, false);
                level.levelEvent(2001, pos, Block.getId(state)); // break particles and sound
                level.removeBlock(pos, false);
                mined++;
            }
            if (experience > 0) {
                ExperienceOrb.award(level, dropPoint, enchantLevel >= 5 ? experience * 2 : experience);
            }
            if (mined > 0) {
                player.causeFoodExhaustion(0.005F * mined);
                if (paysDurability) {
                    double cost = mined * costPerOre;
                    int damage = (int) Math.floor(cost);
                    if (player.getRandom().nextDouble() < cost - damage) {
                        damage++; // fractional costs (0.25x, 0.5x) average out correctly
                    }
                    if (damage > 0) {
                        tool.hurtAndBreak(damage, player, EquipmentSlot.MAINHAND); // Unbreaking still applies
                    }
                }
            }
        } finally {
            mining = false;
        }
    }

    /**
     * Blocks of the same ore as the origin: the same block, or a block sharing one of the origin's ore-type tags
     * (c:ores/coal, forge:ores/coal...). Never the broad c:ores tag itself, which would mix different ores.
     */
    private static Predicate<BlockState> sameOreAs(BlockState origin) {
        Block originBlock = origin.getBlock();
        List<TagKey<Block>> oreTypes = origin.getTags()
                .filter(tag -> {
                    String namespace = tag.location().getNamespace();
                    String path = tag.location().getPath();
                    return (namespace.equals("c") || namespace.equals("forge")) && path.startsWith("ores/");
                })
                .toList();
        return state -> {
            if (state.is(originBlock)) {
                return true;
            }
            if (!Config.isProspectorBlock(state)) {
                return false;
            }
            for (TagKey<Block> type : oreTypes) {
                if (state.is(type)) {
                    return true;
                }
            }
            return false;
        };
    }

    /** Breadth-first search for matching blocks touching the start block (26 neighbours), nearest first, start excluded. */
    private static List<BlockPos> findVein(ServerLevel level, BlockPos start, int limit, Predicate<BlockState> sameOre) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && found.size() < limit) {
            BlockPos current = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        BlockPos next = current.offset(dx, dy, dz);
                        if (!seen.add(next) || !level.isLoaded(next)) {
                            continue;
                        }
                        if (sameOre.test(level.getBlockState(next))) {
                            found.add(next);
                            queue.add(next);
                            if (found.size() >= limit) {
                                return found;
                            }
                        }
                    }
                }
            }
        }
        return found;
    }
}
