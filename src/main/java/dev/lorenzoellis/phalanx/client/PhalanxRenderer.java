package dev.lorenzoellis.phalanx.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.lorenzoellis.phalanx.block.PhalanxBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Hand-built geometry, no model library and no GeckoLib.
 *
 * <p>The whole turret is modelled at a nominal 1-block scale and then drawn at {@link #SCALE}, so the
 * silhouette stands about 1.6 blocks tall and 1.6 wide while the block itself stays 1x1 for
 * placement, collision and redstone reasons. Four animated stages: turret yaw, gun elevation,
 * barrel-cluster spin, per-shot recoil, plus a two-plate muzzle flash.
 *
 * @author Lorenzo Oliver Ellis
 */
public class PhalanxRenderer implements BlockEntityRenderer<PhalanxBlockEntity> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("phalanx", "textures/entity/phalanx.png");

    private static final float SCALE = 1.75F;
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float TEX = 1.0F / 64.0F;

    private static final float[] RADOME = {0.0F, 0.0F, 16.0F, 16.0F};
    private static final float[] BARREL = {16.0F, 0.0F, 32.0F, 16.0F};
    private static final float[] STEEL  = {32.0F, 0.0F, 48.0F, 16.0F};
    private static final float[] DARK   = {48.0F, 0.0F, 64.0F, 16.0F};
    private static final float[] WARN   = {0.0F, 16.0F, 16.0F, 32.0F};
    private static final float[] GRATE  = {16.0F, 16.0F, 32.0F, 32.0F};
    private static final float[] GLASS  = {32.0F, 16.0F, 48.0F, 32.0F};

    private static final float GUN_PIVOT_Y = 0.44F;
    private static final float GUN_PIVOT_Z = 0.345F;
    private static final float BARREL_LENGTH = 0.56F;

    public PhalanxRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(PhalanxBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        float yaw = be.yaw(partialTick);
        float elev = be.elevation(partialTick);
        float recoil = be.recoil();
        float spin = be.spin(partialTick);
        int l = packedLight;
        int o = OverlayTexture.NO_OVERLAY;

        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        pose.scale(SCALE, SCALE, SCALE);

        // ---- pedestal -------------------------------------------------------
        octY(pose, vc, 0.0000F, 0.0480F, 0.4600F, DARK, l, o);
        octY(pose, vc, 0.0480F, 0.1500F, 0.3850F, DARK, l, o);
        octY(pose, vc, 0.1500F, 0.2350F, 0.3350F, STEEL, l, o);
        box(pose, vc, 0.3783F, 0.0480F, 0.1456F, 0.4163F, 0.0900F, 0.1836F, STEEL, l, o);
        box(pose, vc, 0.1456F, 0.0480F, 0.3783F, 0.1836F, 0.0900F, 0.4163F, STEEL, l, o);
        box(pose, vc, -0.1836F, 0.0480F, 0.3783F, -0.1456F, 0.0900F, 0.4163F, STEEL, l, o);
        box(pose, vc, -0.4163F, 0.0480F, 0.1456F, -0.3783F, 0.0900F, 0.1836F, STEEL, l, o);
        box(pose, vc, -0.4163F, 0.0480F, -0.1836F, -0.3783F, 0.0900F, -0.1456F, STEEL, l, o);
        box(pose, vc, -0.1836F, 0.0480F, -0.4163F, -0.1456F, 0.0900F, -0.3783F, STEEL, l, o);
        box(pose, vc, 0.1456F, 0.0480F, -0.4163F, 0.1836F, 0.0900F, -0.3783F, STEEL, l, o);
        box(pose, vc, 0.3783F, 0.0480F, -0.1836F, 0.4163F, 0.0900F, -0.1456F, STEEL, l, o);

        // ---- turret: gun housing, drums, radome -----------------------------
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));

        octY(pose, vc, 0.2350F, 0.2650F, 0.3200F, DARK, l, o);
        octY(pose, vc, 0.2650F, 0.5200F, 0.3000F, STEEL, l, o);
        box(pose, vc, -0.2000F, 0.3300F, 0.2550F, 0.2000F, 0.4700F, 0.3350F, STEEL, l, o);
        box(pose, vc, 0.1900F, 0.3300F, 0.2580F, 0.2050F, 0.4650F, 0.3300F, GRATE, l, o);
        box(pose, vc, -0.2050F, 0.3300F, 0.2580F, -0.1900F, 0.4650F, 0.3300F, GRATE, l, o);
        box(pose, vc, -0.2150F, 0.3000F, 0.3350F, 0.2150F, 0.4900F, 0.3520F, STEEL, l, o);
        box(pose, vc, -0.2150F, 0.3000F, 0.3530F, 0.2150F, 0.3450F, 0.3680F, WARN, l, o);
        box(pose, vc, 0.3000F, 0.2800F, -0.1000F, 0.3650F, 0.4700F, 0.1050F, DARK, l, o);
        box(pose, vc, 0.3650F, 0.2950F, -0.0880F, 0.4100F, 0.4550F, 0.0930F, DARK, l, o);
        box(pose, vc, 0.4100F, 0.3300F, -0.0600F, 0.4320F, 0.4200F, 0.0650F, DARK, l, o);
        box(pose, vc, 0.3180F, 0.2750F, -0.1060F, 0.3310F, 0.4750F, 0.1110F, STEEL, l, o);
        box(pose, vc, 0.3780F, 0.2800F, -0.0950F, 0.3910F, 0.4700F, 0.1000F, STEEL, l, o);
        box(pose, vc, 0.2580F, 0.3450F, -0.0300F, 0.3050F, 0.4300F, 0.0900F, STEEL, l, o);
        box(pose, vc, -0.3000F, 0.2800F, -0.1000F, -0.3650F, 0.4700F, 0.1050F, DARK, l, o);
        box(pose, vc, -0.3650F, 0.2950F, -0.0880F, -0.4100F, 0.4550F, 0.0930F, DARK, l, o);
        box(pose, vc, -0.4100F, 0.3300F, -0.0600F, -0.4320F, 0.4200F, 0.0650F, DARK, l, o);
        box(pose, vc, -0.3180F, 0.2750F, -0.1060F, -0.3310F, 0.4750F, 0.1110F, STEEL, l, o);
        box(pose, vc, -0.3780F, 0.2800F, -0.0950F, -0.3910F, 0.4700F, 0.1000F, STEEL, l, o);
        box(pose, vc, -0.2580F, 0.3450F, -0.0300F, -0.3050F, 0.4300F, 0.0900F, STEEL, l, o);
        octY(pose, vc, 0.5200F, 0.5750F, 0.3150F, DARK, l, o);
        octY(pose, vc, 0.5750F, 0.7000F, 0.2760F, RADOME, l, o);
        octY(pose, vc, 0.7000F, 0.7900F, 0.2720F, RADOME, l, o);
        octY(pose, vc, 0.7900F, 0.8450F, 0.2380F, RADOME, l, o);
        octY(pose, vc, 0.8450F, 0.8800F, 0.1780F, RADOME, l, o);
        octY(pose, vc, 0.8800F, 0.9000F, 0.1050F, RADOME, l, o);
        octY(pose, vc, 0.9000F, 0.9140F, 0.0580F, RADOME, l, o);
        box(pose, vc, -0.1700F, 0.6300F, 0.2720F, 0.1700F, 0.7000F, 0.2820F, GLASS, l, o);
        box(pose, vc, -0.1700F, 0.6300F, -0.2820F, 0.1700F, 0.7000F, -0.2720F, GLASS, l, o);
        box(pose, vc, 0.2720F, 0.6300F, -0.1700F, 0.2820F, 0.7000F, 0.1700F, GLASS, l, o);
        box(pose, vc, -0.2820F, 0.6300F, -0.1700F, -0.2720F, 0.7000F, 0.1700F, GLASS, l, o);
        box(pose, vc, 0.0220F, 0.9140F, -0.0420F, 0.0440F, 1.0100F, -0.0200F, STEEL, l, o);
        box(pose, vc, 0.0040F, 0.9680F, -0.0480F, 0.0620F, 0.9800F, -0.0140F, DARK, l, o);

        // ---- gun cluster: elevation + recoil ---------------------------------
        pose.pushPose();
        pose.translate(0.0D, GUN_PIVOT_Y, GUN_PIVOT_Z);
        pose.mulPose(Axis.XP.rotationDegrees(-elev));
        pose.translate(0.0D, 0.0D, -recoil * 0.07D);

        octZ(pose, vc, 0.0000F, 0.1350F, 0.1050F, STEEL, l, o);
        octZ(pose, vc, 0.0550F, 0.1400F, 0.1180F, DARK, l, o);

        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(spin));
        for (int i = 0; i < 6; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(i * 60.0F));
            box(pose, vc, -0.021F, 0.049F, 0.0F, 0.021F, 0.091F, BARREL_LENGTH, BARREL, l, o);
            box(pose, vc, -0.026F, 0.044F, 0.50F, 0.026F, 0.096F, 0.58F, DARK, l, o);
            pose.popPose();
        }
        pose.popPose();

        if (be.flashing()) {
            float roll = (float) (be.shots() % 3) * 60.0F;
            float flame = 0.10F;
            pose.pushPose();
            pose.translate(0.0D, 0.0D, 0.58D);
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            box(pose, vc, -flame, -0.018F, -0.02F, flame, 0.018F, 0.06F, WARN, FULL_BRIGHT, o);
            pose.popPose();
            pose.pushPose();
            pose.translate(0.0D, 0.0D, 0.58D);
            pose.mulPose(Axis.ZP.rotationDegrees(roll + 90.0F));
            box(pose, vc, -flame, -0.018F, -0.02F, flame, 0.018F, 0.06F, WARN, FULL_BRIGHT, o);
            pose.popPose();
        }

        pose.popPose(); // gun cluster
        pose.popPose(); // turret
        pose.popPose(); // block
    }

    /* -------------------------------------------------------------- helpers */

    private static void octY(PoseStack pose, VertexConsumer vc, float y0, float y1, float radius,
                             float[] uv, int light, int overlay) {
        float a = radius * 0.98F;
        box(pose, vc, -a, y0, -a, a, y1, a, uv, light, overlay);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(45.0F));
        float b = a * 0.80F;
        box(pose, vc, -b, y0, -b, b, y1, b, uv, light, overlay);
        pose.popPose();
    }

    private static void octZ(PoseStack pose, VertexConsumer vc, float z0, float z1, float radius,
                             float[] uv, int light, int overlay) {
        float a = radius * 0.98F;
        box(pose, vc, -a, -a, z0, a, a, z1, uv, light, overlay);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
        float b = a * 0.80F;
        box(pose, vc, -b, -b, z0, b, b, z1, uv, light, overlay);
        pose.popPose();
    }

    private static void box(PoseStack pose, VertexConsumer vc,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            float[] uv, int light, int overlay) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();

        float u0 = uv[0] * TEX;
        float v0 = uv[1] * TEX;
        float u1 = uv[2] * TEX;
        float v1 = uv[3] * TEX;

        quad(vc, m, n, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, u0, v1, u1, v0, light, overlay);
        quad(vc, m, n, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, u0, v1, u1, v0, light, overlay);
        quad(vc, m, n, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, u0, v1, u1, v0, light, overlay);
        quad(vc, m, n, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, u0, v1, u1, v0, light, overlay);
        quad(vc, m, n, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, u0, v1, u1, v0, light, overlay);
        quad(vc, m, n, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, u0, v1, u1, v0, light, overlay);
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float nx, float ny, float nz,
                             float u0, float v1, float u1, float v0,
                             int light, int overlay) {
        vertex(vc, m, n, ax, ay, az, u0, v1, nx, ny, nz, light, overlay);
        vertex(vc, m, n, bx, by, bz, u1, v1, nx, ny, nz, light, overlay);
        vertex(vc, m, n, cx, cy, cz, u1, v0, nx, ny, nz, light, overlay);
        vertex(vc, m, n, dx, dy, dz, u0, v0, nx, ny, nz, light, overlay);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int light, int overlay) {
        vc.vertex(m, x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(n, nx, ny, nz)
                .endVertex();
    }
}
