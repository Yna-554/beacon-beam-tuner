package com.fhdh1.beaconbeam;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.state.BeaconRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Ultra-cheap beacon beam replacement for tiers 2 and 3: instead of vanilla's per-section diamond tube
 * (4 quads x 2 layers = 32 vertices per section, submitted as two custom geometry batches, plus the
 * translucent glow pass), the whole beam is a single camera-facing textured quad (4 vertices, one solid-phase
 * submission) using the vanilla beam texture, colour, radius scale and UV scroll formula.
 */
public final class BeaconBeamBillboard {
    /** Full-bright lightmap value used by vanilla's BeaconRenderer.addVertex (0xF000F0). */
    private static final int FULL_BRIGHT = 0xF000F0;

    private BeaconBeamBillboard() {
    }

    public static void submit(BeaconRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                              CameraRenderState camera, boolean animated, int maxHeight) {
        List<BeaconRenderState.Section> sections = state.sections;
        if (sections == null || sections.isEmpty()) {
            return; // vanilla would not submit anything either
        }
        Vec3 cameraPos = camera.pos;
        int color = sections.get(0).color();
        float radiusScale = state.beamRadiusScale > 0.0F ? state.beamRadiusScale : 1.0F;
        float radius = BeaconRenderer.SOLID_BEAM_RADIUS * radiusScale;
        float height = maxHeight;

        // Same UV scroll as vanilla solid layer; frozen at animationTime 0 for the static tier.
        float animationTime = animated ? state.animationTime : 0.0F;
        float vOffset = Mth.frac(animationTime * 0.2F - (float) Mth.floor(animationTime * 0.1F));
        float v0 = -1.0F + vOffset;
        float v1 = v0 + height * (0.5F / radius);

        // Yaw so that local +Z points from the beam axis towards the camera (horizontal billboard facing the viewer).
        double dx = cameraPos.x - (state.blockPos.getX() + 0.5);
        double dz = cameraPos.z - (state.blockPos.getZ() + 0.5);
        float yawDegrees = (float) Math.toDegrees(Math.atan2(dx, dz));

        RenderType renderType = RenderTypes.beaconBeam(BeaconRenderer.BEAM_LOCATION, false);

        poseStack.pushPose();
        try {
            poseStack.translate(0.5F, 0.0F, 0.5F);
            poseStack.mulPose(Axis.YP.rotationDegrees(yawDegrees));
            collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
                consumer.addVertex(pose, -radius, 0.0F, 0.0F)
                        .setColor(color).setUv(0.0F, v0).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
                consumer.addVertex(pose, radius, 0.0F, 0.0F)
                        .setColor(color).setUv(1.0F, v0).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
                consumer.addVertex(pose, radius, height, 0.0F)
                        .setColor(color).setUv(1.0F, v1).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
                consumer.addVertex(pose, -radius, height, 0.0F)
                        .setColor(color).setUv(0.0F, v1).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
            });
        } finally {
            poseStack.popPose();
        }
    }
}