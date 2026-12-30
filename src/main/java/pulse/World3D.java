package pulse;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import java.util.*;

public class World3D {
    private record Ring(Config.Mod mod, Vec3d pos, float radius, long life, long born) {}
    private record Point(Vec3d pos, long time) {}
    private static final List<Ring> rings = new ArrayList<>();
    private static final Deque<Point> trail = new ArrayDeque<>();
    private static final long TRAIL_MS = 650;
    private static Object lastWorld;

    static void ring(Vec3d p, float r, long life) {
        if (Config.Mod.JUMP.on) rings.add(new Ring(Config.Mod.JUMP, p.add(0,0.03,0), r*Config.Mod.JUMP.mul(), life, System.currentTimeMillis()));
    }
    static void hitRing(Vec3d p) { rings.add(new Ring(Config.Mod.HIT, p, 1.1f*Config.Mod.HIT.mul(), 400, System.currentTimeMillis())); }

    private record Dmg(Vec3d pos, float amount, long born) {}
    private static final List<Dmg> damages = new ArrayList<>();
    private static final Map<LivingEntity, Float> health = new WeakHashMap<>();

    static void tick(MinecraftClient mc) {
        for (var ent : mc.world.getEntities()) {
            if (!(ent instanceof LivingEntity e) || e == mc.player || e.squaredDistanceTo(mc.player) > 1024) continue;
            Float old = health.put(e, e.getHealth());
            if (Config.Mod.DAMAGE.on && old != null && old - e.getHealth() > 0.05f && !e.isInvisibleTo(mc.player))
                damages.add(new Dmg(e.getEntityPos().add((Math.random()-0.5)*0.8, e.getHeight()*0.8, (Math.random()-0.5)*0.8), old - e.getHealth(), System.currentTimeMillis()));
        }
    }

    static void render(WorldRenderContext c) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || c.matrices() == null || c.consumers() == null) return;
        if (lastWorld != mc.world) { trail.clear(); rings.clear(); damages.clear(); health.clear(); lastWorld = mc.world; }
        float td = mc.getRenderTickCounter().getTickProgress(false);
        var camera = mc.gameRenderer.getCamera();
        Vec3d cam = camera.getCameraPos();
        MatrixStack ms = c.matrices();
        long now = System.currentTimeMillis();
        var me = mc.player;
        Vec3d pos = me.getLerpedPos(td);

        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ms.peek().getPositionMatrix();
        VertexConsumer v = c.consumers().getBuffer(RenderLayers.debugQuads());

        for (var it = rings.iterator(); it.hasNext();) {
            Ring r = it.next();
            float t = (now - r.born) / (float) r.life;
            if (t >= 1) { it.remove(); continue; }
            float rad = r.radius * (1 - (1-t)*(1-t)*(1-t));
            glowRing(r.mod, v, m, r.pos, rad, 0.22f, (int)(230*(1-t)));
        }

        // Трейл: вертикальная лента по центру спины
        double yaw = Math.toRadians(me.bodyYaw);
        Vec3d back = pos.add(Math.sin(yaw)*0.25, 0, -Math.cos(yaw)*0.25);
        if (Config.Mod.TRAIL.on && !me.isInvisible()) {
            Point last = trail.peekFirst();
            if (last == null || last.pos.squaredDistanceTo(back) > 0.0009) trail.addFirst(new Point(back, now));
        } else trail.clear();
        while (!trail.isEmpty() && now - trail.peekLast().time > TRAIL_MS) trail.removeLast();
        if (camera.isThirdPerson()) {
            Point prev = null; int i = 0;
            for (Point p : trail) {
                if (prev != null) {
                    float a = 1 - (now - prev.time)/(float)TRAIL_MS, b = 1 - (now - p.time)/(float)TRAIL_MS;
                    double h = me.getHeight()/1.8, half = 0.35*Config.Mod.TRAIL.mul();
                    int ca = Config.Mod.TRAIL.paint(i*0.02f, (int)(150*Math.max(0,a))), cb = Config.Mod.TRAIL.paint((i+1)*0.02f, (int)(150*Math.max(0,b)));
                    quad(v, m, prev.pos.add(0,(1-half)*h,0), ca, p.pos.add(0,(1-half)*h,0), cb, p.pos.add(0,(1+half)*h,0), cb, prev.pos.add(0,(1+half)*h,0), ca);
                }
                prev = p; i++;
            }
        }

        // China Hat
        if (Config.Mod.HAT.on && camera.isThirdPerson() && !me.isInvisible()) {
            Vec3d base = pos.add(0, me.getHeight() - 0.02, 0), top = base.add(0, 0.3, 0);
            for (int i = 0; i < 64; i++) {
                Vec3d a = circle(base, 0.58f*Config.Mod.HAT.mul(), i/64f), b = circle(base, 0.58f*Config.Mod.HAT.mul(), (i+1)/64f);
                int ca = Config.Mod.HAT.paint(i/64f, 120), cb = Config.Mod.HAT.paint((i+1)/64f, 120);
                int ct = Config.Mod.HAT.paint(0,190);
                quad(v, m, top, ct, top, ct, b, cb, a, ca);
                quad(v, m, a, ca|0xFF000000, b, cb|0xFF000000, circle(base,0.6f*Config.Mod.HAT.mul(),(i+1)/64f), cb|0xFF000000, circle(base,0.6f*Config.Mod.HAT.mul(),i/64f), ca|0xFF000000);
            }
        }

        if (Config.Mod.HALO.on && camera.isThirdPerson() && !me.isInvisible())
            glowRing(Config.Mod.HALO, v, m, pos.add(0, me.getHeight()+0.45+Math.sin(now/400.0)*0.04, 0), 0.32f*Config.Mod.HALO.mul(), 0.09f, 240);
        // Орбиты: объёмные шары со свечением и хвостом, только вид от 3 лица
        if (Config.Mod.ORBS.on && camera.isThirdPerson() && !me.isInvisible()) {
            var orb = Config.Mod.ORBS;
            int n = Config.ORB_COUNTS[Config.orbCount];
            long period = new long[]{5200, 3000, 1700}[Config.orbSpeed];
            double base = (now % period)/(double)period;
            float size = 0.085f*orb.mul();
            for (int k = 0; k < n; k++) {
                double phase = k/(double)n;
                int col = orb.paint((float)phase, 255);
                for (int i = 10; i >= 1; i--) { // хвост
                    float f = 1 - i/11f;
                    sphere(v, m, orbit(pos, base + phase - i*0.014, k), size*(0.25f+0.6f*f), col, (int)(150*f), 5, 8, false);
                }
                Vec3d o = orbit(pos, base + phase, k);
                sphere(v, m, o, size, col, 255, 10, 16, true);
                float pulse = 1 + 0.12f*(float)Math.sin(now/180.0 + k);
                sphere(v, m, o, size*1.55f*pulse, col, 60, 8, 14, false);
                sphere(v, m, o, size*2.3f*pulse, col, 24, 8, 14, false);
            }
        }

        // Кольцо на цели
        if (Config.Mod.TARGET_RING.on && mc.targetedEntity instanceof LivingEntity e) {
            double wave = Math.sin(now/300.0)*0.5+0.5;
            glowRing(Config.Mod.TARGET_RING, v, m, e.getLerpedPos(td).add(0, e.getHeight()*wave, 0), e.getWidth()*0.9f, 0.1f*Config.Mod.TARGET_RING.mul(), 210);
        }
        ms.pop();

        for (var it = damages.iterator(); it.hasNext();) {
            Dmg d = it.next();
            float t = (now - d.born)/900f;
            if (t >= 1) { it.remove(); continue; }
            Vec3d p = d.pos.subtract(cam);
            ms.push();
            ms.translate(p.x, p.y + t*0.8, p.z);
            ms.multiply(camera.getRotation());
            float k = 0.03f*Config.Mod.DAMAGE.mul();
            ms.scale(k, -k, k);
            String s = String.format(Locale.US, "-%.1f HP", d.amount);
            mc.textRenderer.draw(s, -mc.textRenderer.getWidth(s)/2f, 0, ((int)(255*(1-t*0.8f))<<24) | 0xFF5566, true,
                    ms.peek().getPositionMatrix(), c.consumers(), TextRenderer.TextLayerType.NORMAL, 0, LightmapTextureManager.MAX_LIGHT_COORDINATE);
            ms.pop();
        }

        Skins.render(c, mc, ms, td);
        Extras.render(c, mc, ms, td);
        if (!Config.Mod.HP_BAR.on) return;
        for (var ent : mc.world.getEntities()) {
            if (!(ent instanceof LivingEntity e) || e == me || !e.isAlive() || e.isInvisibleTo(me)
                    || e.squaredDistanceTo(me) > 32*32 || !me.canSee(e)) continue;
            label(c, mc, ms, e, e.getLerpedPos(td).subtract(cam));
        }
    }

    private static void label(WorldRenderContext c, MinecraftClient mc, MatrixStack ms, LivingEntity e, Vec3d p) {
        float hp = e.getHealth() + e.getAbsorptionAmount();
        float frac = Math.min(1, e.getHealth()/e.getMaxHealth());
        String s = String.format(Locale.US, "%.1f / %.0f HP", hp, e.getMaxHealth());
        ms.push();
        // выше ника, чтобы не перекрывать его
        ms.translate(p.x, p.y + e.getHeight() + (e.isPlayer() || e.hasCustomName() ? 0.9 : 0.55), p.z);
        ms.multiply(mc.gameRenderer.getCamera().getRotation());
        float k = 0.025f*Config.Mod.HP_BAR.mul();
        ms.scale(k, -k, k);
        Matrix4f m = ms.peek().getPositionMatrix();
        VertexConsumer v = c.consumers().getBuffer(RenderLayers.debugQuads());
        int col = 0xFF000000 | (int)(255*Math.min(1,2-2*frac))<<16 | (int)(255*Math.min(1,2*frac))<<8 | 60;
        float split = -25 + 50*frac;
        rect(v, m, -25, 10, split, 14, col);
        rect(v, m, split, 10, 25, 14, 0x90101018);
        TextRenderer tr = mc.textRenderer;
        tr.draw(s, -tr.getWidth(s)/2f, 0, 0xFFFFFFFF, false, m, c.consumers(),
                TextRenderer.TextLayerType.NORMAL, 0x70000000, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        ms.pop();
    }

    private static Vec3d orbit(Vec3d feet, double t, int k) {
        double a = t*Math.PI*2;
        return feet.add(Math.cos(a)*0.85, 0.95 + Math.sin(a*2 + k*1.7)*0.45, Math.sin(a)*0.85);
    }

    /** Шар из четырёхугольников; shaded = свет сверху и белый блик. */
    private static void sphere(VertexConsumer v, Matrix4f m, Vec3d c, float r, int color, int alpha, int stacks, int slices, boolean shaded) {
        int a = alpha*(color>>>24)/255;
        for (int i = 0; i < stacks; i++) for (int j = 0; j < slices; j++) {
            double[][] q = {{i, j}, {i+1, j}, {i+1, j+1}, {i, j+1}};
            for (double[] p : q) {
                double lat = Math.PI*p[0]/stacks - Math.PI/2, lon = Math.PI*2*p[1]/slices;
                double nx = Math.cos(lat)*Math.cos(lon), ny = Math.sin(lat), nz = Math.cos(lat)*Math.sin(lon);
                int rgb = color & 0xFFFFFF;
                if (shaded) {
                    double light = Math.max(0, nx*0.37 + ny*0.84 + nz*0.4);
                    double k = 0.5 + 0.5*light, white = Math.pow(light, 6)*0.85;
                    int out = 0;
                    for (int shift = 16; shift >= 0; shift -= 8) {
                        double ch = (rgb>>shift & 255)*k;
                        out |= (int)(ch + (255-ch)*white) << shift;
                    }
                    rgb = out;
                }
                vert(v, m, c.add(nx*r, ny*r, nz*r), a<<24 | rgb);
            }
        }
    }

    private static Vec3d circle(Vec3d c, float r, float t) {
        double a = t*Math.PI*2;
        return c.add(Math.cos(a)*r, 0, Math.sin(a)*r);
    }
    private static void glowRing(Config.Mod mod, VertexConsumer v, Matrix4f m, Vec3d c, float r, float w, int alpha) {
        for (int i = 0; i < 72; i++) {
            float a = i/72f, b = (i+1)/72f, in = Math.max(0, r-w);
            int ca = mod.paint(a, alpha), cb = mod.paint(b, alpha), za = ca & 0xFFFFFF, zb = cb & 0xFFFFFF;
            quad(v, m, circle(c,in,a), za, circle(c,in,b), zb, circle(c,r,b), cb, circle(c,r,a), ca);
            quad(v, m, circle(c,r,a), ca, circle(c,r,b), cb, circle(c,r+w/2,b), zb, circle(c,r+w/2,a), za);
        }
    }
    private static void quad(VertexConsumer v, Matrix4f m, Vec3d a, int ca, Vec3d b, int cb, Vec3d c, int cc, Vec3d d, int cd) {
        vert(v,m,a,ca); vert(v,m,b,cb); vert(v,m,c,cc); vert(v,m,d,cd);
    }
    private static void vert(VertexConsumer v, Matrix4f m, Vec3d p, int c) {
        v.vertex(m, (float)p.x, (float)p.y, (float)p.z).color(c);
    }
    private static void rect(VertexConsumer v, Matrix4f m, float x1, float y1, float x2, float y2, int c) {
        v.vertex(m,x1,y1,0).color(c); v.vertex(m,x1,y2,0).color(c);
        v.vertex(m,x2,y2,0).color(c); v.vertex(m,x2,y1,0).color(c);
    }
}
