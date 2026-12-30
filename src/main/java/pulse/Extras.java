package pulse;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** Дополнительные функции. Всё видно только на этом клиенте. */
public class Extras {
    private record Mark(String name, Vec3d pos, long born) {}
    private record Dot(Vec3d pos, long time) {}
    private record Burst(Vec3d pos, long born) {}

    private static final Map<UUID, Long> attacked = new HashMap<>();
    private static final Map<UUID, Deque<Dot>> arrows = new HashMap<>();
    private static final List<Burst> bursts = new ArrayList<>();
    private static Mark deathMark;
    private static Object world;
    private static boolean wasDead, duraWarned, foodWarned;
    private static long stopStart = -1, stopSaved;
    private static KeyBinding copy, stopwatch;

    static void init() {
        copy = KeyBindingHelper.registerKeyBinding(new KeyBinding("Копировать координаты", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, Pulse.KEYS));
        stopwatch = KeyBindingHelper.registerKeyBinding(new KeyBinding("Секундомер", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, Pulse.KEYS));
    }

    static void attacked(Entity e) { attacked.put(e.getUuid(), System.currentTimeMillis()); }

    static void tick(MinecraftClient mc) {
        var p = mc.player;
        long now = System.currentTimeMillis();
        if (world != mc.world) {
            world = mc.world;
            arrows.clear(); bursts.clear(); attacked.clear(); deathMark = null;
        }

        while (copy.wasPressed()) if (Config.Mod.COPYPOS.on) {
            String s = p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ();
            mc.keyboard.setClipboard(s);
            p.sendMessage(Text.literal("Скопировано: " + s), true);
        }
        while (stopwatch.wasPressed()) if (Config.Mod.STOPWATCH.on) {
            if (stopStart >= 0) { stopSaved = now - stopStart; stopStart = -1; }
            else { stopStart = now; stopSaved = 0; }
        }

        boolean dead = p.getHealth() <= 0;
        if (dead && !wasDead && Config.Mod.DEATH.on) {
            deathMark = new Mark("Смерть", p.getEntityPos(), now);
            p.sendMessage(Text.literal("§cМесто смерти: " + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ()), false);
        }
        wasDead = dead;
        if (deathMark != null && !dead && now - deathMark.born > 5000 && p.getEntityPos().distanceTo(deathMark.pos) < 4) deathMark = null;
        Set<UUID> flying = new HashSet<>();
        for (var e : mc.world.getEntities()) {
            if (Config.Mod.ARROWS.on && e instanceof ProjectileEntity && e.squaredDistanceTo(p) < 64 * 64) {
                var path = arrows.computeIfAbsent(e.getUuid(), k -> new ArrayDeque<>());
                flying.add(e.getUuid());
                if (path.isEmpty() || path.peekFirst().pos.squaredDistanceTo(e.getEntityPos()) > 0.01) path.addFirst(new Dot(e.getEntityPos(), now));
            }
            if (Config.Mod.KILLFX.on && e instanceof LivingEntity l && l.getHealth() <= 0) {
                Long t = attacked.remove(l.getUuid());
                if (t != null && now - t < 5000) bursts.add(new Burst(l.getEntityPos(), now));
            }
        }
        arrows.values().forEach(path -> { while (!path.isEmpty() && now - path.peekLast().time > 900) path.removeLast(); });
        arrows.entrySet().removeIf(a -> a.getValue().isEmpty() && !flying.contains(a.getKey()));
        attacked.values().removeIf(t -> now - t > 5000);

        boolean low = false;
        for (var slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var st = p.getEquippedStack(slot);
            if (st.isDamageable() && st.getMaxDamage() - st.getDamage() <= st.getMaxDamage() / 10) low = true;
        }
        if (Config.Mod.DURA.on && low && !duraWarned) {
            p.sendMessage(Text.literal("§cПредмет скоро сломается!"), true);
            p.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 0.5f);
        }
        duraWarned = low;
        boolean hungry = p.getHungerManager().getFoodLevel() <= 6;
        if (Config.Mod.FOOD.on && hungry && !foodWarned) p.sendMessage(Text.literal("§eПора поесть!"), true);
        foodWarned = hungry;
    }

    static void render(WorldRenderContext c, MinecraftClient mc, MatrixStack ms, float td) {
        var p = mc.player;
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        long now = System.currentTimeMillis();
        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ms.peek().getPositionMatrix();
        VertexConsumer v = c.consumers().getBuffer(RenderLayers.debugQuads());

        if (Config.Mod.BLOCKBOX.on && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            var b = hit.getBlockPos();
            box(v, m, b.getX() - 0.003, b.getY() - 0.003, b.getZ() - 0.003, 1.006, Config.Mod.BLOCKBOX.paint(0, 60));
        }
        if (Config.Mod.REACH.on) ring(Config.Mod.REACH, v, m, p.getLerpedPos(td).add(0, 0.05, 0), 3.0, 0.06*Config.Mod.REACH.mul(), 150);
        if (Config.Mod.ARROWS.on) for (var path : arrows.values()) {
            Dot prev = null;
            for (var d : path) {
                if (prev != null) {
                    int col = Config.Mod.ARROWS.paint(0, (int) (200 * Math.max(0, 1 - (now - d.time) / 900f)));
                    quad(v, m, prev.pos.add(0, 0.05, 0), d.pos.add(0, 0.05, 0), d.pos.add(0, -0.05, 0), prev.pos.add(0, -0.05, 0), col);
                }
                prev = d;
            }
        }
        for (var it = bursts.iterator(); it.hasNext();) {
            var b = it.next();
            float t = (now - b.born) / 1200f;
            if (t >= 1) { it.remove(); continue; }
            for (int i = 0; i < 4; i++) ring(Config.Mod.KILLFX, v, m, b.pos.add(0, t * 2.5 + i * 0.3, 0), (0.3 + t * 0.9) * Config.Mod.KILLFX.mul(), 0.08, (int) (220 * (1 - t)));
        }
        ms.pop();

        if (Config.Mod.DEATH.on && deathMark != null) label(c, mc, ms, deathMark.pos.add(0, 1.5, 0), "✖ Смерть", 0xFFFF5566);
    }

    /** Метка, видимая сквозь стены, с расстоянием в блоках. */
    private static void label(WorldRenderContext c, MinecraftClient mc, MatrixStack ms, Vec3d at, String name, int color) {
        Vec3d d = at.subtract(mc.gameRenderer.getCamera().getCameraPos());
        double dist = d.length();
        if (dist > 12) d = d.multiply(12 / dist);
        ms.push();
        ms.translate(d.x, d.y, d.z);
        ms.multiply(mc.gameRenderer.getCamera().getRotation());
        ms.scale(0.03f, -0.03f, 0.03f);
        String s = name + "  " + (int) dist + " бл.";
        mc.textRenderer.draw(s, -mc.textRenderer.getWidth(s) / 2f, 0, color, false, ms.peek().getPositionMatrix(), c.consumers(),
                TextRenderer.TextLayerType.SEE_THROUGH, 0x80000000, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        ms.pop();
    }

    private static int row(DrawContext g, MinecraftClient mc, String s, int y) {
        int w = mc.textRenderer.getWidth(s) + 12, x = g.getScaledWindowWidth() / 2;
        Hud.round(g, x - w / 2, y, w, 14, 4, 0x90101018);
        g.drawCenteredTextWithShadow(mc.textRenderer, s, x, y + 3, 0xFFFFFFFF);
        return y + 16;
    }

    private static String arrow(MinecraftClient mc, Vec3d to) {
        var p = mc.player;
        double rel = MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(-(to.x - p.getX()), to.z - p.getZ())) - p.getYaw());
        return Math.abs(rel) < 30 ? "↑" : Math.abs(rel) > 150 ? "↓" : rel > 0 ? "→" : "←";
    }

    static void hud(DrawContext g, MinecraftClient mc) {
        var p = mc.player;
        int y = g.getScaledWindowHeight() / 2 + 60;
        if (Config.Mod.DEATH.on && deathMark != null)
            y = row(g, mc, "§c" + arrow(mc, deathMark.pos) + " Смерть: " + (int) p.getEntityPos().distanceTo(deathMark.pos) + " бл.", y);
        if (Config.Mod.STOPWATCH.on && (stopStart >= 0 || stopSaved > 0)) {
            long t = stopStart >= 0 ? System.currentTimeMillis() - stopStart : stopSaved;
            row(g, mc, String.format("%d:%02d.%d", t / 60000, t / 1000 % 60, t / 100 % 10), y);
        }
    }

    private static void ring(Config.Mod mod, VertexConsumer v, Matrix4f m, Vec3d c, double r, double w, int alpha) {
        for (int i = 0; i < 64; i++) {
            double a = i / 64.0 * Math.PI * 2, b = (i + 1) / 64.0 * Math.PI * 2;
            quad(v, m, c.add(Math.cos(a) * (r - w), 0, Math.sin(a) * (r - w)), c.add(Math.cos(b) * (r - w), 0, Math.sin(b) * (r - w)),
                    c.add(Math.cos(b) * r, 0, Math.sin(b) * r), c.add(Math.cos(a) * r, 0, Math.sin(a) * r), mod.paint(i / 64f, alpha));
        }
    }

    private static void box(VertexConsumer v, Matrix4f m, double x, double y, double z, double s, int col) {
        Vec3d a = new Vec3d(x, y, z), b = a.add(s, 0, 0), c = a.add(s, 0, s), d = a.add(0, 0, s), up = new Vec3d(0, s, 0);
        quad(v, m, a, b, c, d, col);
        quad(v, m, a.add(up), b.add(up), c.add(up), d.add(up), col);
        quad(v, m, a, b, b.add(up), a.add(up), col);
        quad(v, m, b, c, c.add(up), b.add(up), col);
        quad(v, m, c, d, d.add(up), c.add(up), col);
        quad(v, m, d, a, a.add(up), d.add(up), col);
    }

    private static void quad(VertexConsumer v, Matrix4f m, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int col) {
        for (var p : new Vec3d[]{a, b, c, d}) v.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(col);
    }
}
