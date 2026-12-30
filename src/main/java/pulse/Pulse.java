package pulse;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.ActionResult;
import org.lwjgl.glfw.GLFW;

public class Pulse implements ClientModInitializer {
    static final KeyBinding.Category KEYS = KeyBinding.Category.create(net.minecraft.util.Identifier.of("healvisuals", "main"));
    private static boolean wasGround = true, brightApplied;

    @Override public void onInitializeClient() {
        Config.load();
        Extras.init();
        BadgeClient.init();
        var key = KeyBindingHelper.registerKeyBinding(new KeyBinding("HealVisuals меню", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KEYS));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.wasPressed()) mc.setScreen(new Menu());
            boolean title = mc.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen;
            // без регистрации дальше не пускаем
            if (!Config.validNick(Config.nick)) {
                if (!(mc.currentScreen instanceof RegisterScreen) && (title || mc.currentScreen instanceof MainMenu || mc.player != null))
                    mc.setScreen(new RegisterScreen());
            } else if (title) mc.setScreen(new MainMenu());
            var p = mc.player;
            if (p == null) { brightApplied = false; return; }
            if (wasGround && !p.isOnGround() && p.getVelocity().y > 0) World3D.ring(p.getEntityPos(), 1.6f, 700);
            wasGround = p.isOnGround();
            World3D.tick(mc);
            Extras.tick(mc);
            if (Config.Mod.RESPAWN.on && mc.currentScreen instanceof net.minecraft.client.gui.screen.DeathScreen) { p.requestRespawn(); mc.setScreen(null); }
            if (Config.Mod.SPRINT.on && mc.options.forwardKey.isPressed()) mc.options.sprintKey.setPressed(true);
            var nv = p.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (Config.Mod.BRIGHT.on && nv == null) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, StatusEffectInstance.INFINITE, 0, false, false, false));
                brightApplied = true;
            } else if (!Config.Mod.BRIGHT.on && brightApplied) {
                p.removeStatusEffect(StatusEffects.NIGHT_VISION);
                brightApplied = false;
            }
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) { Extras.attacked(entity); }
            if (world.isClient() && Config.Mod.HIT.on)
                World3D.hitRing(entity.getEntityPos().add(0, entity.getHeight()/2, 0));
            return ActionResult.PASS;
        });
        WorldRenderEvents.AFTER_ENTITIES.register(World3D::render);
        HudRenderCallback.EVENT.register((ctx, tick) -> Hud.render(ctx, MinecraftClient.getInstance()));
    }
}
