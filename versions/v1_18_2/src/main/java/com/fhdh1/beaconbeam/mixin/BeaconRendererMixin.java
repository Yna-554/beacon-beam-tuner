package com.fhdh1.beaconbeam.mixin;

import com.fhdh1.beaconbeam.BeaconBeamBillboard;
import com.fhdh1.beaconbeam.BeaconBeamConfig;
import com.fhdh1.beaconbeam.BeaconBeamMode;
import com.fhdh1.beaconbeam.BeaconBeamPolicy;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks BeaconRenderer.render(BeaconBlockEntity, float, PoseStack, MultiBufferSource, int, int) at HEAD:
 *  - Tier 1 (vanilla): do nothing, full vanilla rendering runs untouched.
 *  - Tier 4 (off), or tiers 2/3 beyond the 64 block cutoff: cancel the render call entirely.
 *  - Tiers 2/3 within range: submit one camera-facing billboard quad (4 vertices, solid layer only) and cancel vanilla.
 *
 * The public static renderBeaconBeam(...) used by TheEndGatewayRenderer / TheEndPortalRenderer is not patched.
 */
@Mixin(value = BeaconRenderer.class, priority = 500)
public abstract class BeaconRendererMixin {
    @Inject(
            method = "render(Lnet/minecraft/world/level/block/entity/BeaconBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void beaconbeam$onRenderHead(BeaconBlockEntity beacon, float partialTick, PoseStack poseStack,
                                          MultiBufferSource bufferSource, int packedLight, int packedOverlay,
                                          CallbackInfo ci) {
        if (beacon == null || beacon.getLevel() == null) {
            return; // incomplete state: let vanilla handle it
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.gameRenderer == null || minecraft.gameRenderer.getMainCamera() == null) {
            return;
        }
        Vec3 cameraPos = minecraft.gameRenderer.getMainCamera().getPosition();
        if (cameraPos == null) {
            return;
        }
        BeaconBeamMode mode = BeaconBeamConfig.getMode();
        BeaconBeamPolicy.Decision decision = BeaconBeamPolicy.decide(
                mode,
                beacon.getBlockPos().getX() + 0.5, beacon.getBlockPos().getZ() + 0.5,
                cameraPos.x, cameraPos.z);
        if (decision.skipAll()) {
            ci.cancel();
            return;
        }
        if (decision.billboard()) {
            BeaconBeamBillboard.render(beacon, partialTick, poseStack, bufferSource, decision.animated(), decision.maxHeight());
            ci.cancel();
        }
    }
}