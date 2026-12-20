package com.fhdh1.beaconbeam.mixin;

import com.fhdh1.beaconbeam.BeaconBeamBillboard;
import com.fhdh1.beaconbeam.BeaconBeamConfig;
import com.fhdh1.beaconbeam.BeaconBeamMode;
import com.fhdh1.beaconbeam.BeaconBeamPolicy;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.state.BeaconRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks the 26.2 BeaconRenderer.submit(...) at HEAD:
 *  - Tier 1 (vanilla): do nothing, full vanilla rendering runs untouched.
 *  - Tier 4 (off), or tiers 2/3 beyond the 64 block cutoff: cancel the submission entirely.
 *  - Tiers 2/3 within range: submit one camera-facing billboard quad (4 vertices, solid phase only) and cancel vanilla.
 *
 * Only BeaconRenderer.submit is patched, so TheEndGatewayRenderer (which calls the public static
 * submitBeaconBeam directly for end gateway / portal beams) is never affected.
 *
 * Priority 500 (< Sodium Extra's 999) keeps ordering consistent with Sodium Extra's HEAD cancellation.
 */
@Mixin(value = BeaconRenderer.class, priority = 500)
public abstract class BeaconRendererMixin {
    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/blockentity/state/BeaconRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void beaconbeam$onSubmitHead(BeaconRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                                          CameraRenderState camera, CallbackInfo ci) {
        if (state == null || camera == null || state.blockPos == null || camera.pos == null) {
            return; // incomplete render state: let vanilla handle it
        }
        BeaconBeamMode mode = BeaconBeamConfig.getMode();
        BeaconBeamPolicy.Decision decision = BeaconBeamPolicy.decide(
                mode,
                state.blockPos.getX() + 0.5, state.blockPos.getZ() + 0.5,
                camera.pos.x, camera.pos.z);
        if (decision.skipAll()) {
            ci.cancel();
            return;
        }
        if (decision.billboard()) {
            BeaconBeamBillboard.submit(state, poseStack, collector, camera, decision.animated(), decision.maxHeight());
            ci.cancel();
        }
    }
}