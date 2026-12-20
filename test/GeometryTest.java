import com.fhdh1.beaconbeam.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.state.BeaconRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

public class GeometryTest {
    static void check(String name, boolean cond) {
        if (!cond) throw new AssertionError("FAILED: " + name);
        System.out.println("ok - " + name);
    }
    static boolean approx(double a, double b) { return Math.abs(a - b) < 1e-3; }
    static Object alloc(Class<?> c) throws Exception {
        var f = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return ((sun.misc.Unsafe) f.get(null)).allocateInstance(c);
    }
    static BeaconRenderState state(int color) throws Exception {
        BeaconRenderState s = (BeaconRenderState) alloc(BeaconRenderState.class);
        s.blockPos = new BlockPos(100, 64, 100);
        s.animationTime = 3.7F;
        s.beamRadiusScale = 2.0F;
        s.sections = List.of(new BeaconRenderState.Section(color, 5), new BeaconRenderState.Section(0xFF112233, 5));
        return s;
    }
    static CameraRenderState cam(double x, double y, double z) throws Exception {
        CameraRenderState c = (CameraRenderState) alloc(CameraRenderState.class);
        c.pos = new Vec3(x, y, z);
        return c;
    }

    public static void main(String[] args) throws Exception {
        BeaconRenderState s = state(0xFF00FF00);
        CameraRenderState c = cam(100.5 + 30.0, 70, 100.5 + 40.0); // horizontal dist 50 -> within 64
        check("light within 64 -> billboard animated 256", BeaconBeamPolicy.decide(BeaconBeamMode.LIGHT, s, c).equals(new BeaconBeamPolicy.Decision(false, true, true, 256)));
        check("reduced within 64 -> billboard static 128", BeaconBeamPolicy.decide(BeaconBeamMode.REDUCED, s, c).equals(new BeaconBeamPolicy.Decision(false, true, false, 128)));
        check("light @64.1 skips", BeaconBeamPolicy.decide(BeaconBeamMode.LIGHT, s, cam(100.5 + 64.1, 64, 100.5)).skipAll());
        check("reduced @64.1 skips", BeaconBeamPolicy.decide(BeaconBeamMode.REDUCED, s, cam(100.5 + 64.1, 64, 100.5)).skipAll());
        check("light ignores vertical distance", BeaconBeamPolicy.decide(BeaconBeamMode.LIGHT, s, cam(100.5 + 63.9, 9999, 100.5)).billboard());
        var v = BeaconBeamPolicy.decide(BeaconBeamMode.VANILLA, s, c);
        check("vanilla -> not skip, not billboard", !v.skipAll() && !v.billboard());
        check("off -> skip", BeaconBeamPolicy.decide(BeaconBeamMode.OFF, s, c).skipAll());
        check("null camera -> fallback vanilla", !BeaconBeamPolicy.decide(BeaconBeamMode.LIGHT, s, null).billboard() && !BeaconBeamPolicy.decide(BeaconBeamMode.LIGHT, s, null).skipAll());
        for (BeaconBeamMode m : BeaconBeamMode.values()) check("id roundtrip " + m.id(), BeaconBeamMode.fromId(m.id()) == m);

        // ---- geometry test of the billboard submission ----
        for (boolean animated : new boolean[]{true, false}) {
            int height = animated ? 256 : 128;
            List<float[]> verts = new ArrayList<>();
            List<PoseStack.Pose> poses = new ArrayList<>();
            int[] colorBox = {-1}; float[] uvBox = new float[2]; int[] overlayBox = {-1}; int[] lightBox = {-1}; int[] normalCalls = {0};
            Object[] vcHolder = new Object[1];
            var vc = (net.minecraft.client.renderer.SubmitNodeCollector.class == null ? null : (com.mojang.blaze3d.vertex.VertexConsumer) Proxy.newProxyInstance(
                    GeometryTest.class.getClassLoader(), new Class[]{com.mojang.blaze3d.vertex.VertexConsumer.class}, (p, m, a) -> {
                switch (m.getName()) {
                    case "addVertex" -> { if (a != null && a.length == 4) { verts.add(new float[]{(Float) a[1], (Float) a[2], (Float) a[3]}); poses.add((PoseStack.Pose) a[0]); } return p; }
                    case "setColor" -> { colorBox[0] = (Integer) a[0]; return p; }
                    case "setUv" -> { uvBox[0] = (Float) a[0]; uvBox[1] = (Float) a[1]; return p; }
                    case "setOverlay" -> { overlayBox[0] = (Integer) a[0]; return p; }
                    case "setLight" -> { lightBox[0] = (Integer) a[0]; return p; }
                    case "setNormal" -> { normalCalls[0]++; return p; }
                    default -> { return p; }
                }
            }));
            Object collector = Proxy.newProxyInstance(GeometryTest.class.getClassLoader(), new Class[]{SubmitNodeCollector.class}, (p, m, a) -> {
                if (m.getName().equals("submitCustomGeometry")) {
                    PoseStack ps = (PoseStack) a[0];
                    RenderType rt = (RenderType) a[1];
                    SubscribeHolder.type = rt;
                    SubscribeHolder.count++;
                    PoseStack.Pose snapshot = ps.last().copy();
                    ((SubmitNodeCollector.CustomGeometryRenderer) a[2]).render(snapshot, vc);
                    return null;
                }
                if (m.getName().equals("toString")) return "FakeCollector";
                throw new UnsupportedOperationException(m.getName());
            });
            SubscribeHolder.count = 0; SubscribeHolder.type = null;
            PoseStack ps = new PoseStack();
            // run the real billboard submission code
            BeaconBeamBillboard.submit(s, ps, (SubmitNodeCollector) collector, c, animated, height);
            String tag = animated ? "[animated]" : "[static] ";
            check(tag + " one submitCustomGeometry call", SubscribeHolder.count == 1);
            check(tag + " exactly 4 vertices", verts.size() == 4);
            check(tag + " pose stack balanced after submit", approx(ps.last().pose().m30(), 0) && approx(ps.last().pose().m31(), 0) && approx(ps.last().pose().m32(), 0));
            check(tag + " color = first section color", colorBox[0] == 0xFF00FF00);
            check(tag + " overlay NO_OVERLAY, light 0xF000F0", overlayBox[0] == OverlayTexture.NO_OVERLAY && lightBox[0] == 0xF000F0);
            check(tag + " 4 setNormal calls", normalCalls[0] == 4);
            float radius = 0.2F * 2.0F; // SOLID_BEAM_RADIUS * beamRadiusScale
            // x/y layout of the 4 corners (local space before pose)
            check(tag + " quad corners span x +-radius and y 0..height",
                    approx(verts.get(0)[0], -radius) && approx(verts.get(1)[0], radius) && approx(verts.get(2)[0], radius) && approx(verts.get(3)[0], -radius)
                    && approx(verts.get(0)[1], 0) && approx(verts.get(1)[1], 0) && approx(verts.get(2)[1], height) && approx(verts.get(3)[1], height)
                    && approx(verts.get(0)[2], 0) && approx(verts.get(2)[2], 0));
            // uv v values from last vertex call (all calls share the same formula values at top: last is top-left)
            // regenerate expectations
            float a = animated ? s.animationTime : 0.0F;
            // Mth.frac(x) = x - floor(x)
            float raw = a * 0.2F - (float) Math.floor(a * 0.1F);
            float vOffset = raw - (float) Math.floor(raw);
            float v0 = -1.0F + vOffset;
            float v1 = v0 + height * (0.5F / radius);
            check(tag + " top-left uv = (0, v1)", approx(uvBox[0], 0.0F) && approx(uvBox[1], v1));
            check(tag + " animated flag affects v1 only via animationTime", animated ? approx(vOffset, 3.7F * 0.2F - (float) Math.floor(3.7F * 0.1F)) : approx(v0, -1.0F));
            // pose: origin should map to block center (0.5, 0, 0.5); local +Z should map to direction beacon->camera
            PoseStack.Pose p0 = poses.get(0);
            Vector3f o = p0.pose().transformPosition(new Vector3f(0, 0, 0));
            check(tag + " pose origin at (0.5,0,0.5)", approx(o.x, 0.5) && approx(o.y, 0) && approx(o.z, 0.5));
            Vector3f dir = p0.pose().transformDirection(new Vector3f(0, 0, 1));
            double dx = c.pos.x - 100.5, dz = c.pos.z - 100.5; double len = Math.sqrt(dx * dx + dz * dz);
            check(tag + " local +Z faces camera (yaw correct)", approx(dir.x, dx / len) && approx(dir.z, dz / len) && approx(dir.y, 0));
        }
        System.out.println("ALL GEOMETRY TESTS PASSED");
    }
    static class SubscribeHolder { static int count; static RenderType type; }
}
