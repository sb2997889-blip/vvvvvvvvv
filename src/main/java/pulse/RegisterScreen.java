package pulse;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class RegisterScreen extends Screen {
    private static final Identifier LOGO = Identifier.of("healvisuals", "textures/gui/logo.png");
    private static final int GREEN = 0xFF00FF66;
    private String nick = "", error = "";

    public RegisterScreen() { super(Text.literal("Регистрация HealVisuals")); }

    @Override public void renderBackground(DrawContext g, int mx, int my, float d) {
        g.fill(0, 0, width, height, 0xFF000000);
    }

    @Override public void render(DrawContext g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        int cx = width/2, y = height/2 - 70;
        Hud.round(g, cx-121, y-1, 242, 152, 11, 0xFF1F5C39);
        Hud.round(g, cx-120, y, 240, 150, 10, 0xFF0B0B0F);
        g.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, cx-72, y+8, 0f, 0f, 144, 40, 720, 200, 720, 200);
        g.drawCenteredTextWithShadow(textRenderer, "Регистрация: впиши свой ник", cx, y+52, 0xFFFFFFFF);

        Hud.round(g, cx-101, y+65, 202, 22, 7, GREEN);
        Hud.round(g, cx-100, y+66, 200, 20, 6, 0xFF101015);
        String caret = System.currentTimeMillis()/500 % 2 == 0 ? "_" : "";
        g.drawCenteredTextWithShadow(textRenderer, nick.isEmpty() ? "от 3 до 16 символов" : nick+caret, cx, y+72, nick.isEmpty() ? 0xFF6C6C7A : 0xFFFFFFFF);

        button(g, mx, my, y+94, "Войти", 0xFF12803F);
        button(g, mx, my, y+118, "Выйти из игры", 0xFF25252E);
        g.drawCenteredTextWithShadow(textRenderer, error.isEmpty() ? "Без ника игра закроется" : error, cx, y+140, error.isEmpty() ? 0xFF8A8A99 : 0xFFFF5566);
    }
    private void button(DrawContext g, int mx, int my, int by, String text, int color) {
        Hud.round(g, width/2-100, by, 200, 19, 6, over(mx, my, by) ? 0xFF00B357 : color);
        g.drawCenteredTextWithShadow(textRenderer, text, width/2, by+6, 0xFFFFFFFF);
    }
    private boolean over(double mx, double my, int by) {
        return mx >= width/2-100 && mx < width/2+100 && my >= by && my < by+19;
    }

    private void submit() {
        if (nick.isEmpty()) { client.scheduleStop(); return; } // ник не вписан: игра закрывается
        if (!Config.validNick(nick)) { error = "Ник: 3-16 букв, цифр или _"; return; }
        Config.nick = nick;
        Config.save();
        client.setScreen(client.world == null ? new MainMenu() : null);
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return true;
        int y = height/2 - 70;
        if (over(click.x(), click.y(), y+94)) submit();
        else if (over(click.x(), click.y(), y+118)) client.scheduleStop();
        return true;
    }
    @Override public boolean charTyped(CharInput input) {
        String s = input.asString();
        if (nick.length() < 16 && s.matches("[A-Za-zА-Яа-яЁё0-9_]+")) { nick += s; error = ""; }
        return true;
    }
    @Override public boolean keyPressed(KeyInput input) {
        if (input.key() == 259 && !nick.isEmpty()) nick = nick.substring(0, nick.length()-1);
        else if (input.key() == 257 || input.key() == 335) submit();
        else if (input.key() == 256) client.scheduleStop();
        return true;
    }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean shouldPause() { return false; }
}
