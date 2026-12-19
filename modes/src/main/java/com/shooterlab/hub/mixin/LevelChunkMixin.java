package com.shooterlab.hub.mixin;

import com.shooterlab.hub.match.MapReset;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Catch-all for the map reset journal: every block change of every mod goes through here. Optional: never crashes. */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Inject(method = "m_6978_", at = @At("HEAD"), remap = false, require = 0)
    private void shooterhub$journal(BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> cir) {
        MapReset.record((LevelChunk) (Object) this, pos, state);
    }
}
