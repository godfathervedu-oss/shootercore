package com.shooterlab.core.mixin;

import com.shooterlab.core.client.TacSprint;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** TaCZ must not play its sprint pose under the tactical sprint hand animation. Optional: never crashes. */
@Mixin(targets = "com.tacz.guns.client.event.TickAnimationEvent", remap = false)
public abstract class TaczRunAnimationMixin {
    @Redirect(method = "lambda$tickAnimation$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;m_20142_()Z"), remap = false, require = 0)
    private static boolean shootercore$walkWhileTacSprinting(LocalPlayer player) {
        return TacSprint.taczSprinting(player);
    }
}
