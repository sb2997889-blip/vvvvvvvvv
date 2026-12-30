package pulse;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import java.util.Locale;

public class Hud {
    static void round(DrawContext g, int x, int y, int w, int h, int r, int color) {
        for (int i = 0; i < r; i++) {
            int in = r - (int)Math.round(Math.sqrt(r*r - (r-i-0.5)*(r-i-0.5)));
            g.fill(x+in, y+i, x+w-in, y+i+1, color);
            g.fill(x+in, y+h-i-1, x+w-in, y+h-i, color);
        }
        g.fill(x, y+r, x+w, y+h-r, color);
    }
    private static void panel(DrawContext g, int x, int y, int w, int h) {
        round(g, x, y, w, h, 5, 0x80101018);
        g.fill(x+5, y, x+w-5, y+1, Config.flow(x*0.002f, 255));
    }
    private static void text(DrawContext g, MinecraftClient mc, String s, int x, int y) {
        g.drawText(mc.textRenderer, s, x, y, 0xFFFFFFFF, true);
    }
    private static final java.util.ArrayDeque<Long> clicks = new java.util.ArrayDeque<>();
    private static boolean wasAttack;
    private static double lastX, lastZ, speed;
    private static long lastTime;

    private static int chip(DrawContext g, MinecraftClient mc, String s, int y) {
        int w = mc.textRenderer.getWidth(s)+14;
        panel(g, 6, y, w, 18);
        text(g, mc, s, 13, y+5);
        return y+21;
    }

    static void render(DrawContext g, MinecraftClient mc) {
        var p = mc.player;
        if (p == null || mc.options.hudHidden) return;
        int W = g.getScaledWindowWidth(), H = g.getScaledWindowHeight();

        if (Config.Mod.INFO.on) {
            var e = mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
            String s = "HealVisuals  |  " + mc.getCurrentFps() + " FPS  |  " + (e == null ? 0 : e.getLatency()) + " ms";
            panel(g, 6, 6, mc.textRenderer.getWidth(s)+14, 18);
            text(g, mc, s, 13, 11);
        }
        Extras.hud(g, mc);
        long now = System.currentTimeMillis();
        boolean attack = mc.options.attackKey.isPressed();
        if (attack && !wasAttack) clicks.add(now);
        wasAttack = attack;
        while (!clicks.isEmpty() && now - clicks.peek() > 1000) clicks.poll();
        if (now - lastTime >= 250) {
            speed = Math.hypot(p.getX()-lastX, p.getZ()-lastZ) * 1000 / (now-lastTime);
            lastX = p.getX(); lastZ = p.getZ(); lastTime = now;
        }
        int cy = 27;
        if (Config.Mod.CPS.on) cy = chip(g, mc, "CPS " + clicks.size(), cy);
        if (Config.Mod.SPEED.on) cy = chip(g, mc, String.format(Locale.US, "%.1f бл/с", speed), cy);
        if (Config.Mod.CLOCK.on) chip(g, mc, java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")), cy);
        if (Config.Mod.EFFECTS.on) {
            int y = 6;
            for (var e : p.getStatusEffects()) {
                String time = e.isInfinite() ? "∞" : String.format("%d:%02d", e.getDuration()/1200, e.getDuration()/20%60);
                String s = e.getEffectType().value().getName().getString() + " " + (e.getAmplifier()+1) + "  " + time;
                int w = mc.textRenderer.getWidth(s)+14;
                panel(g, W-w-6, y, w, 18);
                text(g, mc, s, W-w+1, y+5);
                y += 21;
            }
        }
        if (Config.Mod.CROSSHAIR.on) { int s = 3+Config.Mod.CROSSHAIR.size*2; round(g, W/2-s/2, H/2-s/2, s, s, s/2, Config.Mod.CROSSHAIR.paint(0, 230)); }
        if (Config.Mod.LOWHP.on && p.getHealth() <= 8) {
            int a = (int)(90 + 50*Math.sin(now/180.0));
            g.fillGradient(0, 0, W, H/4, a<<24 | 0xFF0000, 0x00FF0000);
            g.fillGradient(0, H*3/4, W, H, 0x00FF0000, a<<24 | 0xFF0000);
        }
        if (Config.Mod.COORDS.on) {
            String s = String.format(Locale.US, "XYZ %.0f %.0f %.0f  [%s]", p.getX(), p.getY(), p.getZ(), p.getHorizontalFacing().asString());
            panel(g, 6, H-24, mc.textRenderer.getWidth(s)+14, 18);
            text(g, mc, s, 13, H-19);
        }
        if (Config.Mod.TARGET_HUD.on && mc.targetedEntity instanceof LivingEntity t) {
            int x = W/2+20, y = H/2+15+(Config.Mod.TARGET_HUD.size-1)*40;
            panel(g, x, y, 130, 38);
            text(g, mc, mc.textRenderer.trimToWidth(t.getName().getString(), 116), x+7, y+6);
            text(g, mc, String.format(Locale.US, "%.1f HP  •  %.1f м", t.getHealth()+t.getAbsorptionAmount(), p.distanceTo(t)), x+7, y+18);
            round(g, x+7, y+30, 116, 4, 2, 0x60000000);
            int bw = (int)(116*Math.min(1, t.getHealth()/t.getMaxHealth()));
            if (bw > 3) round(g, x+7, y+30, bw, 4, 2, Config.flow(0, 255));
        }
        if (Config.Mod.ARMOR.on) {
            int y = H/2-40;
            for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var s = p.getEquippedStack(slot);
                if (!s.isEmpty()) {
                    panel(g, 6, y, s.isDamageable() ? 52 : 22, 20);
                    g.drawItem(s, 9, y+2);
                    if (s.isDamageable()) text(g, mc, ""+(s.getMaxDamage()-s.getDamage()), 29, y+6);
                }
                y += 23;
            }
        }
        if (Config.Mod.KEYS.on) {
            var o = mc.options; int x = W-72, y = H-72;
            key(g, mc, o.forwardKey, "W", x+22, y, 20);
            key(g, mc, o.leftKey, "A", x, y+22, 20);
            key(g, mc, o.backKey, "S", x+22, y+22, 20);
            key(g, mc, o.rightKey, "D", x+44, y+22, 20);
            key(g, mc, o.jumpKey, "—", x, y+44, 64);
        }
    }
    private static void key(DrawContext g, MinecraftClient mc, KeyBinding k, String s, int x, int y, int w) {
        round(g, x, y, w, 20, 4, k.isPressed() ? Config.flow(x*0.004f, 190) : 0x80101018);
        g.drawCenteredTextWithShadow(mc.textRenderer, s, x+w/2, y+6, 0xFFFFFFFF);
    }
}
