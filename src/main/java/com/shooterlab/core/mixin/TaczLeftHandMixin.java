package com.shooterlab.core.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.shooterlab.core.client.TacSprint;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The gun's own left hand is not drawn while the support arm is freed (tactical sprint, first person). Optional: never crashes. */
@Mixin(targets = "com.tacz.guns.client.model.functional.LeftHandRender", remap = false)
public abstract class TaczLeftHandMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void shootercore$freeTheLeftHand(PoseStack poseStack, VertexConsumer buffer, ItemDisplayContext context, int light, int overlay, CallbackInfo callback) {
        if (TacSprint.leftHandFree()) callback.cancel();
    }
}
