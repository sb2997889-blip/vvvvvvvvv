package pulse;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class MainMenu extends Screen {
    private static final String NAME = "HealVisuals";
    private static final int GREEN = 0xFF00FF66;
    private static final Identifier LOGO = Identifier.of("healvisuals", "textures/gui/logo.png");

    public MainMenu() { super(Text.literal(NAME)); }

    @Override protected void init() {
        int x = width/2 - 100, y = height/2 - 30;
        add(x, y, "Одиночное выживание", () -> client.setScreen(new SelectWorldScreen(this)));
        add(x, y+26, "Мультиплеер", () -> client.setScreen(new MultiplayerScreen(this)));
        add(x, y+52, "Настройки", () -> client.setScreen(new OptionsScreen(this, client.options)));
        add(x, y+78, "Выход", () -> client.scheduleStop());
    }
    private void add(int x, int y, String text, Runnable action) {
        addDrawableChild(new BlackButton(x, y, Text.literal(text), action));
    }
    @Override public void renderBackground(DrawContext g, int mx, int my, float d) {
        g.fill(0, 0, width, height, 0xFF000000);
    }
    @Override public void render(DrawContext g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        // логотип 720x200, уменьшается под размер окна
        int w = Math.max(90, Math.min(280, Math.min(width - 20, (height/2 - 38) * 18 / 5)));
        int h = w * 5 / 18;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, (width - w)/2, height/2 - 34 - h, 0f, 0f, w, h, 720, 200, 720, 200);
    }
    @Override public boolean shouldCloseOnEsc() { return false; }

    private class BlackButton extends ButtonWidget {
        BlackButton(int x, int y, net.minecraft.text.Text text, Runnable action) {
            super(x, y, 200, 20, text, b -> action.run(), DEFAULT_NARRATION_SUPPLIER);
        }
        @Override protected void drawIcon(DrawContext g, int mx, int my, float delta) {
            g.fill(getX(), getY(), getX()+width, getY()+height, isSelected() ? GREEN : 0xFF2A2A2A);
            g.fill(getX()+1, getY()+1, getX()+width-1, getY()+height-1, 0xFF000000);
            g.drawCenteredTextWithShadow(MainMenu.this.textRenderer, getMessage(), getX()+width/2, getY()+6, 0xFFFFFFFF);
        }
    }
}
