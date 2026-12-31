plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.21.1-neoforge"

stonecutter parameters {
    val (version, loader) = current.project.split('-', limit = 2)

    properties {
        tags(version, loader)
    }

    constants {
        match(loader, "fabric", "neoforge")
    }

    replacements {
        string(current.parsed >= "1.21.11") {
            replace("ResourceLocation", "Identifier")
            replace("net.minecraft.world.entity.projectile.AbstractArrow", "net.minecraft.world.entity.projectile.arrow.AbstractArrow")
            replace("broadcastAndSend(", "sendToTrackingPlayersAndSelf(")
        }
        string(current.parsed >= "26.1") {
            replace("net.minecraft.client.renderer.state.CameraRenderState", "net.minecraft.client.renderer.state.level.CameraRenderState")
        }
        string(current.parsed >= "26.3") {
            replace("EntityType.COW", "net.minecraft.world.entity.EntityTypes.COW")
            replace("PushReaction.DESTROY", "PushReaction.POPPED")
            replace("minecraft.screen != null", "minecraft.gui.screen() != null")
            replace("target.invulnerableTime", "target.getInvulnerableTime()")
            replace("origin.getTags()", "origin.typeHolder().tags()")
            replace("pose.mulPose(", "pose.rotate(")
            replace("BlockEvent.BreakEvent", "net.neoforged.neoforge.event.level.block.BreakBlockEvent")
            replace("ModConfig.Type.COMMON", "ModConfig.Type.LOCAL")
        }
        string(current.parsed >= "26.4") {
            replace("import net.minecraft.world.level.block.SoundType;", "import net.minecraft.world.level.block.sounds.BlockSoundSets;")
            replace(".sound(SoundType.WOOL)", ".sound(BlockSoundSets.WOOL)")
            replace("SoundEvents.WOOL_STEP", "SoundEvents.WOOL.stepSound().orElseThrow().value()")
            replace("state.spawnAfterBreak(level, pos, tool, false)", "state.spawnAfterBreak(level, pos, tool, false, player)")
            replace("state.spawnAfterBreak(level, pos, tool, true)", "state.spawnAfterBreak(level, pos, tool, true, player)")
            replace("Fluids.WATER.getSource(false)", "Fluids.WATER.getSource()")
            replace("test(net.minecraft.resources.RegistryOps.RegistryInfoLookup registries)", "test(net.minecraft.core.HolderGetter.Provider registries)")
            replace("getUpdateTag(HolderLookup.Provider registries)", "getUpdateTag(net.minecraft.core.HolderGetter.Provider registries)")
        }
    }
}
