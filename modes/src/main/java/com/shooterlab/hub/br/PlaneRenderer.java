package com.shooterlab.hub.br;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * The Warzone carrier is a vanilla ender dragon with AI off. This renderer draws a transport plane for it
 * (and the normal dragon for any other dragon). Heading comes from the movement between ticks.
 */
public class PlaneRenderer extends EntityRenderer<EnderDragon> {
    private static final ResourceLocation WHITE = new ResourceLocation("minecraft", "textures/misc/white.png");
    private final EnderDragonRenderer vanilla;
    private final Map<Integer, Float> headings = new HashMap<>();

    public PlaneRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.vanilla = new EnderDragonRenderer(ctx);
    }

    public static boolean isCarrier(EnderDragon d) {
        return d.isNoAi() && d.isSilent();
    }

    @Override
    public boolean shouldRender(EnderDragon d, Frustum f, double x, double y, double z) {
        return isCarrier(d) ? true : vanilla.shouldRender(d, f, x, y, z);
    }

    @Override
    public void render(EnderDragon d, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        if (!isCarrier(d)) {
            vanilla.render(d, yaw, pt, ps, buf, light);
            return;
        }
        double dx = d.getX() - d.xo, dz = d.getZ() - d.zo;
        float heading = headings.getOrDefault(d.getId(), 0f);
        if (dx * dx + dz * dz > 1.0E-6) {
            heading = (float) Math.toDegrees(Math.atan2(dx, dz));
            headings.put(d.getId(), heading);
        }
        ps.pushPose();
        ps.translate(0, 5.0, 0);
        ps.mulPose(Axis.YP.rotationDegrees(heading));
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        PoseStack.Pose p = ps.last();
        Matrix4f m = p.pose();
        Matrix3f n = p.normal();
        int l = 0xF000F0;
        int[] body = {176, 184, 192}, dark = {70, 76, 84}, glass = {40, 80, 130}, accent = {200, 60, 40};
        box(vc, m, n, -2.4f, -2.6f, -16f, 2.4f, 3.0f, 16f, body, l);       // fuselage
        box(vc, m, n, -1.8f, -1.8f, 16f, 1.8f, 2.2f, 20f, body, l);        // nose
        box(vc, m, n, -1.7f, 1.2f, 15f, 1.7f, 2.4f, 19.4f, glass, l);      // cockpit glass
        box(vc, m, n, -1.6f, -1.4f, -21f, 1.6f, 2.4f, -16f, body, l);      // tail cone
        box(vc, m, n, -21f, -0.6f, -4f, 21f, 0.0f, 5f, body, l);           // wings
        box(vc, m, n, -21f, -0.62f, 3.6f, 21f, 0.02f, 5f, accent, l);      // wing leading stripe
        for (int s = -1; s <= 1; s += 2) {
            box(vc, m, n, s * 7f - 1.1f, -2.4f, -1.5f, s * 7f + 1.1f, -0.2f, 4.5f, dark, l);   // inner engines
            box(vc, m, n, s * 13f - 1.1f, -2.4f, -1.5f, s * 13f + 1.1f, -0.2f, 4.5f, dark, l); // outer engines
        }
        box(vc, m, n, -7f, 2.6f, -20f, 7f, 3.0f, -16f, body, l);            // tail plane
        box(vc, m, n, -0.35f, 3.0f, -21f, 0.35f, 10f, -15f, body, l);       // tail fin
        box(vc, m, n, -0.36f, 7f, -21f, 0.36f, 10f, -18f, accent, l);       // fin stripe
        box(vc, m, n, -1.2f, -3.0f, -6f, 1.2f, -2.6f, 6f, dark, l);         // belly
        ps.popPose();
    }

    private static void box(VertexConsumer vc, Matrix4f m, Matrix3f n, float x0, float y0, float z0, float x1, float y1, float z1, int[] c, int light) {
        quad(vc, m, n, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, c, light);      // front
        quad(vc, m, n, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, c, light);     // back
        quad(vc, m, n, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, c, light);      // right
        quad(vc, m, n, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, c, light);     // left
        quad(vc, m, n, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, c, light);      // top
        quad(vc, m, n, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, c, light);     // bottom
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny, float nz, int[] c, int light) {
        v(vc, m, n, ax, ay, az, 0, 1, nx, ny, nz, c, light);
        v(vc, m, n, bx, by, bz, 1, 1, nx, ny, nz, c, light);
        v(vc, m, n, cx, cy, cz, 1, 0, nx, ny, nz, c, light);
        v(vc, m, n, dx, dy, dz, 0, 0, nx, ny, nz, c, light);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float vv, float nx, float ny, float nz, int[] c, int light) {
        vc.vertex(m, x, y, z).color(c[0], c[1], c[2], 255).uv(u, vv).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, nx, ny, nz).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(EnderDragon d) {
        return WHITE;
    }
}
