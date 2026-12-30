package pulse;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** ReSkin: вместо своего скина рисуется снеговик или Дед Мороз. Видно только тебе. */
public class Skins {
    private static final int[][] FACES = {{0,1,3,2},{4,5,7,6},{0,2,6,4},{1,3,7,5},{2,3,7,6},{0,1,5,4}};
    private static final float[] SHADE = {0.9f, 0.75f, 0.82f, 0.72f, 1.0f, 0.55f};

    /** true, когда обычную модель игрока нужно спрятать. */
    public static boolean replaces(int entityId) {
        var mc = MinecraftClient.getInstance();
        var p = mc.player;
        return p != null && p.getId() == entityId && !(mc.currentScreen instanceof HandledScreen<?>) && active(mc);
    }
    private static boolean active(MinecraftClient mc) {
        var p = mc.player;
        return Config.Mod.RESKIN.on && !p.isInvisible() && !p.isSpectator()
                && (p.isInPose(EntityPose.STANDING) || p.isInPose(EntityPose.CROUCHING));
    }

    static void render(WorldRenderContext c, MinecraftClient mc, MatrixStack ms, float td) {
        if (!active(mc) || !mc.gameRenderer.getCamera().isThirdPerson()) return;
        var p = mc.player;
        boolean snow = Config.skinType == 0;
        float[][][] parts = snow ? SkinModels.SNOWMAN : SkinModels.SANTA;
        float[][] pivots = snow ? SkinModels.SNOWMAN_PIVOT : SkinModels.SANTA_PIVOT;

        float body = MathHelper.lerpAngleDegrees(td, p.lastBodyYaw, p.bodyYaw);
        float headYaw = MathHelper.wrapDegrees(MathHelper.lerpAngleDegrees(td, p.lastHeadYaw, p.headYaw) - body);
        float phase = p.limbAnimator.getAnimationProgress(td) * 0.6662f;
        float amp = Math.min(1f, p.limbAnimator.getAmplitude(td));
        float s = MathHelper.sin(phase) * amp, cs = MathHelper.cos(phase) * amp;
        float bob = Math.abs(s) * 0.8f;
        float idle = MathHelper.sin((p.age + td) * 0.07f) * 0.05f;
        float swing = MathHelper.sin(p.getHandSwingProgress(td) * (float)Math.PI);
        float k = snow ? 0.6f : 0.8f;
        boolean sneak = p.isInSneakingPose();

        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        Vec3d pos = p.getLerpedPos(td).subtract(cam);
        float scale = Config.Mod.RESKIN.mul() / 16f;
        Matrix4f root = new Matrix4f(ms.peek().getPositionMatrix())
                .translate((float)pos.x, (float)pos.y, (float)pos.z)
                .rotateY((float)Math.toRadians(180 - body))
                .scale(scale);
        float light = 0.35f + 0.65f * mc.world.getLightLevel(BlockPos.ofFloored(p.getEyePos())) / 15f;
        VertexConsumer v = c.consumers().getBuffer(RenderLayers.debugQuads());

        Matrix4f torso = null, skull = null;
        // порядок: тело, голова, правая рука, левая рука, правая нога, левая нога
        for (int i = 0; i < parts.length; i++) {
            float rx = 0, ry = 0, rz = 0, up = i < 4 ? bob : 0, forward = 0;
            switch (i) {
                case 0 -> { rz = s * 0.07f; if (sneak) rx = -0.3f; }
                case 1 -> {
                    ry = (float)Math.toRadians(-headYaw);
                    rx = (float)Math.toRadians(-p.getPitch(td)) + Math.abs(s) * 0.05f;
                    rz = -s * 0.05f;
                    if (sneak) forward = -3;
                }
                case 2 -> { rx = -cs * k + swing * 1.4f; rz = idle; if (sneak) forward = -2.5f; }
                case 3 -> { rx = cs * k; rz = -idle; if (sneak) forward = -2.5f; }
                case 4 -> rx = cs * k;
                case 5 -> rx = -cs * k;
                case 6 -> { rx = snow ? Math.abs(cs) * 0.18f + idle : Math.abs(s) * 0.12f; rz = s * 0.05f; up = 0; }
                case 7 -> { rz = MathHelper.sin(phase - 1) * amp * (snow ? 0.05f : 0.14f) + idle * 0.5f; up = 0; }
            }
            if (sneak && i < 4) up -= 1.5f;
            float[] o = pivots[i];
            Matrix4f m = new Matrix4f(i == 6 ? torso : i == 7 ? skull : root)
                    .translate(o[0], o[1] + up, o[2] + forward)
                    .rotateZ(rz).rotateY(ry).rotateX(rx)
                    .translate(-o[0], -o[1], -o[2]);
            if (i == 0) torso = m;
            if (i == 1) skull = m;
            for (float[] b : parts[i]) box(v, m, b, light);
        }
    }

    private static void box(VertexConsumer v, Matrix4f m, float[] b, float light) {
        Vector3f[] pts = new Vector3f[8];
        for (int i = 0; i < 8; i++)
            pts[i] = m.transformPosition(new Vector3f(b[0] + b[3]*(i&1), b[1] + b[4]*(i>>1&1), b[2] + b[5]*(i>>2&1)));
        int rgb = (int)b[6];
        for (int f = 0; f < 6; f++) {
            float sh = SHADE[f] * light;
            int color = 0xFF000000 | (int)((rgb>>16&255)*sh)<<16 | (int)((rgb>>8&255)*sh)<<8 | (int)((rgb&255)*sh);
            for (int i : FACES[f]) v.vertex(pts[i].x, pts[i].y, pts[i].z).color(color);
        }
    }
}
