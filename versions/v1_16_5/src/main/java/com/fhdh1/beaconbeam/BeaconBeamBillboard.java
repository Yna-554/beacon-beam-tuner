package com.fhdh1.beaconbeam;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Ultra-cheap beacon beam replacement for tiers 2 and 3 on 1.16.5: instead of vanilla's per-section
 * diamond tube (4 quads x 2 layers = 32 vertices per section, plus the translucent glow layer),
 * the whole beam is a single camera-facing textured quad (4 vertices, solid layer only) that reuses the
 * vanilla beam texture, colour, radius and UV scroll formula.
 */
public final class BeaconBeamBillboard {
    /** Full-bright lightmap value used by vanilla's BeaconRenderer.addVertex (0xF000F0). */
    private static final int FULL_BRIGHT = 0xF000F0;
    /** Vanilla solid-layer beam radius (BeaconRenderer.renderBeaconBeam uses h = 0.2f). */
    private static final float SOLID_BEAM_RADIUS = 0.2F;

    private BeaconBeamBillboard() {
    }

    public static void render(BeaconBlockEntity beacon, float partialTick, PoseStack poseStack,
                              MultiBufferSource bufferSource, boolean animated, int maxHeight) {
        if (beacon.getLevel() == null) {
            return;
        }
        List<BeaconBlockEntity.BeaconBeamSection> sections = beacon.getBeamSections();
        if (sections == null || sections.isEmpty()) {
            return; // vanilla would not render anything either
        }
        Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (cameraPos == null) {
            return;
        }
        float[] color = sections.get(0).getColor();
        float red = color[0];
        float green = color[1];
        float blue = color[2];
        float radius = SOLID_BEAM_RADIUS;
        float height = maxHeight;

        // Same UV scroll as vanilla's solid layer; frozen (o = 0) for the static tier.
        long gameTime = beacon.getLevel().getGameTime();
        float o = animated ? -((float) Math.floorMod(gameTime, 40L) + partialTick) : 0.0F;
        float vOffset = Mth.frac(o * 0.2F - (float) Mth.floor(o * 0.1F));
        float v0 = -1.0F + vOffset;
        float v1 = v0 + height * (0.5F / radius);

        // Yaw so that local +Z points from the beam axis towards the camera (horizontal billboard facing the viewer).
        double dx = cameraPos.x - (beacon.getBlockPos().getX() + 0.5);
        double dz = cameraPos.z - (beacon.getBlockPos().getZ() + 0.5);
        float yawDegrees = (float) Math.toDegrees(Math.atan2(dx, dz));

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.beaconBeam(BeaconRenderer.BEAM_LOCATION, false));

        poseStack.pushPose();
        try {
            poseStack.translate(0.5, 0.0, 0.5);
            poseStack.mulPose(Vector3f.YP.rotationDegrees(yawDegrees));
            PoseStack.Pose pose = poseStack.last();
            Matrix4f matrix4f = pose.pose();
            Matrix3f matrix3f = pose.normal();
            addVertex(consumer, matrix4f, matrix3f, -radius, 0.0F, 0.0F, red, green, blue, 1.0F, 0.0F, v0);
            addVertex(consumer, matrix4f, matrix3f, radius, 0.0F, 0.0F, red, green, blue, 1.0F, 1.0F, v0);
            addVertex(consumer, matrix4f, matrix3f, radius, height, 0.0F, red, green, blue, 1.0F, 1.0F, v1);
            addVertex(consumer, matrix4f, matrix3f, -radius, height, 0.0F, red, green, blue, 1.0F, 0.0F, v1);
        } finally {
            poseStack.popPose();
        }
    }

    private static void addVertex(VertexConsumer consumer, Matrix4f matrix4f, Matrix3f matrix3f,
                                  float x, float y, float z, float red, float green, float blue, float alpha,
                                  float u, float v) {
        consumer.vertex(matrix4f, x, y, z)
                .color(red, green, blue, alpha)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(FULL_BRIGHT)
                .normal(matrix3f, 0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}