package pulse;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import java.util.*;

public class Menu extends Screen {
    private static final String[] CATS = {"Визуалы","Combat","Skin","HUD","Утилиты"};
    private static final Item[] CAT_ICONS = {Items.AMETHYST_SHARD, Items.DIAMOND_SWORD, Items.ARMOR_STAND, Items.PAINTING, Items.COMPASS};
    private static final int[] COLORS = {-1, 0xFFFFFF, 0xFF4D5E, 0xFF9F2E, 0xFFE14D, 0x00FF66, 0x29D3FF, 0x4D7CFF, 0xA855F7, 0xFF5CC8};
    private static final int SIDE = 118, CARD_H = 66, GAP = 6, POP_W = 188;
    private static int tab, offX, offY;
    private static final Identifier LOGO = Identifier.of("healvisuals", "textures/gui/logo.png");

    private final Map<Config.Mod, Float> toggle = new EnumMap<>(Config.Mod.class), hover = new EnumMap<>(Config.Mod.class);
    private final long opened = System.currentTimeMillis();
    private String query = "";
    private float scroll, target, tabY = -1;
    private int x, y, w, h;

    private Config.Mod popup;
    private int popX, popY, popH;
    private long popTime, tabTime = System.currentTimeMillis();
    private boolean dragWindow, dragPopup, dragOpacity;

    public Menu() { super(Text.literal("HealVisuals")); }

    private static Item icon(Config.Mod m) {
        return switch (m) {
            case HP_BAR -> Items.GOLDEN_APPLE; case TRAIL -> Items.FEATHER; case HAT -> Items.LEATHER_HELMET; case HALO -> Items.GLOWSTONE_DUST;
            case ORBS -> Items.ENDER_PEARL; case JUMP -> Items.RABBIT_FOOT; case HIT -> Items.IRON_SWORD; case DAMAGE -> Items.REDSTONE;
            case TARGET_RING -> Items.TARGET; case TARGET_HUD -> Items.SPYGLASS; case INFO -> Items.BOOK; case COORDS -> Items.MAP;
            case ARMOR -> Items.DIAMOND_CHESTPLATE; case KEYS -> Items.LEVER; case CROSSHAIR -> Items.ARROW; case CPS -> Items.STONE_BUTTON;
            case SPEED -> Items.SUGAR; case CLOCK -> Items.CLOCK; case EFFECTS -> Items.POTION; case LOWHP -> Items.POPPY;
            case SPRINT -> Items.LEATHER_BOOTS; case BRIGHT -> Items.TORCH; case RESPAWN -> Items.TOTEM_OF_UNDYING;
            case BLOCKBOX -> Items.GLASS; case REACH -> Items.STICK; case ARROWS -> Items.SPECTRAL_ARROW; case KILLFX -> Items.BLAZE_ROD;
            case DEATH -> Items.SKELETON_SKULL; case DURA -> Items.ANVIL; case FOOD -> Items.BREAD; case COPYPOS -> Items.PAPER;
            case STOPWATCH -> Items.REPEATER; case DEATH_FX -> Items.SOUL_LANTERN; case RESKIN -> Items.CARVED_PUMPKIN;
        };
    }

    // ---------- геометрия ----------
    private void layout() {
        w = Math.min(610, width-12); h = Math.min(340, height-12);
        x = (width-w)/2 + offX; y = (height-h)/2 + offY;
    }
    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x+w && my >= y && my < y+h;
    }
    private int listX() { return x+SIDE+8; }
    private int listY() { return y+40; }
    private int prevW() { return w >= 520 ? 124 : 0; }
    private int listW() { return w-SIDE-16-prevW(); }
    private int cols() { return listW() >= 320 ? 3 : 2; }
    private int listH() { return h-48; }
    private int cardW() { return (listW()-GAP*(cols()-1))/cols(); }
    private int cardX(int i) { return listX()+(i%cols())*(cardW()+GAP); }
    private int cardY(int i) { return listY()+(i/cols())*(CARD_H+GAP)-(int)scroll; }

    private List<Config.Mod> visible() {
        var list = new ArrayList<Config.Mod>();
        String q = query.toLowerCase(Locale.ROOT);
        for (var m : Config.Mod.values())
            if (q.isEmpty() ? m.category.equals(CATS[tab]) : m.title.toLowerCase(Locale.ROOT).contains(q)) list.add(m);
        return list;
    }
    private int cardAt(double mx, double my) {
        if (!in(mx, my, listX(), listY(), listW(), listH())) return -1;
        var list = visible();
        for (int i = 0; i < list.size(); i++) if (in(mx, my, cardX(i), cardY(i), cardW(), CARD_H)) return i;
        return -1;
    }
    private static int accent() { return Config.flow(0, 255); }
    private static int accent(int alpha) { return Config.flow(0, alpha); }

    // ---------- отрисовка ----------
    @Override public void renderBackground(DrawContext g, int mx, int my, float d) {
        g.fill(0, 0, width, height, 0x90000000);
    }

    @Override public void render(DrawContext g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        layout();
        float t = Math.min(1, (System.currentTimeMillis()-opened)/260f);
        y += (int)(24*Math.pow(1-t, 3));
        boolean overPopup = popup != null && in(mx, my, popX, popY, POP_W, popH);
        int hx = overPopup ? -1000 : mx, hy = overPopup ? -1000 : my;

        for (int i = 4; i > 0; i--) Hud.round(g, x-i, y-i, w+i*2, h+i*2, 12+i, accent(10));
        Hud.round(g, x-1, y-1, w+2, h+2, 12, 0xFF26262E);
        Hud.round(g, x, y, w, h, 11, 0xF20B0B0F);
        g.fill(x+SIDE, y+10, x+SIDE+1, y+h-10, 0xFF1D1D24);
        g.fillGradient(x+12, y+1, x+SIDE-12, y+3, accent(), accent(0));

        int lw = SIDE-14, lh = lw*5/18;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, x+7, y+8, 0f, 0f, lw, lh, 720, 200, 720, 200);

        drawSidebar(g, hx, hy);
        drawSearch(g);
        drawCards(g, hx, hy);
        if (prevW() > 0) drawPreview(g, hx, hy);
        int over = cardAt(hx, hy);
        if (popup == null && over >= 0) {
            var m = visible().get(over);
            int tw = textRenderer.getWidth(m.desc)+12;
            int tx = Math.min(mx+10, width-tw-4), ty = Math.min(my+12, height-20);
            g.createNewRootLayer();
            Hud.round(g, tx-1, ty-1, tw+2, 18, 6, accent(180));
            Hud.round(g, tx, ty, tw, 16, 5, 0xFF0E0E13);
            g.drawText(textRenderer, m.desc, tx+6, ty+4, 0xFFFFFFFF, false);
        }
        if (popup != null) {
            g.createNewRootLayer();
            drawPopup(g, mx, my);
        }
    }

    private void drawSidebar(DrawContext g, int mx, int my) {
        float want = y+44+tab*27;
        tabY = tabY < 0 || dragWindow ? want : tabY + (want-tabY)*0.3f;
        if (query.isEmpty()) {
            Hud.round(g, x+8, (int)tabY, SIDE-16, 24, 7, 0xFF1A1A22);
            Hud.round(g, x+8, (int)tabY+5, 3, 14, 1, accent());
        }
        for (int i = 0; i < CATS.length; i++) {
            int ry = y+44+i*27;
            if (in(mx, my, x+8, ry, SIDE-16, 24) && i != tab) Hud.round(g, x+8, ry, SIDE-16, 24, 7, 0xFF131319);
            g.drawItem(new ItemStack(CAT_ICONS[i]), x+15, ry+4);
            g.drawText(textRenderer, CATS[i], x+36, ry+8, i == tab && query.isEmpty() ? 0xFFFFFFFF : 0xFFA0A0AE, false);
        }
        for (int i = 0; i < Config.THEMES.length; i++) {
            int dx = x+11+i*16;
            if (i == Config.theme) Hud.round(g, dx-2, y+h-20, 14, 14, 7, 0xFFFFFFFF);
            Hud.round(g, dx, y+h-18, 10, 10, 5, 0xFF000000 | Config.THEMES[i][0]);
        }
        long on = Arrays.stream(Config.Mod.values()).filter(m -> m.on).count();
        if (h >= 230) g.drawText(textRenderer, "Включено: "+on+"/"+Config.Mod.values().length, x+12, y+h-34, 0xFF777788, false);
    }

    private void drawSearch(DrawContext g) {
        Hud.round(g, listX(), y+10, listW(), 22, 7, query.isEmpty() ? 0xFF222229 : accent(150));
        Hud.round(g, listX()+1, y+11, listW()-2, 20, 6, 0xFF101015);
        boolean caret = System.currentTimeMillis()/500 % 2 == 0;
        g.drawText(textRenderer, query.isEmpty() ? "Поиск: начни печатать..." : query+(caret ? "_" : ""),
                listX()+9, y+17, query.isEmpty() ? 0xFF6C6C7A : 0xFFFFFFFF, false);
    }

    private void drawCards(DrawContext g, int mx, int my) {
        var list = visible();
        int max = Math.max(0, (list.size()+cols()-1)/cols()*(CARD_H+GAP) - GAP - listH());
        target = Math.max(0, Math.min(max, target));
        scroll += (target-scroll)*0.3f;
        int over = cardAt(mx, my);

        g.enableScissor(listX(), listY(), listX()+listW(), listY()+listH());
        for (int i = 0; i < list.size(); i++) {
            var m = list.get(i);
            float in = Math.max(0, Math.min(1, (System.currentTimeMillis()-tabTime-i*28)/220f));
            int cx = cardX(i), cy = cardY(i) + (int)(18*(1-in)*(1-in)), cw = cardW();
            float a = toggle.getOrDefault(m, m.on ? 1f : 0f);
            a += ((m.on ? 1 : 0)-a)*0.22f;
            toggle.put(m, a);
            float l = hover.getOrDefault(m, 0f);
            l += ((i == over ? 1 : 0)-l)*0.25f;
            hover.put(m, l);

            int border = m == popup ? accent(230) : l > 0.05f ? accent((int)(110*l)+20) : 0xFF22222A;
            Hud.round(g, cx, cy, cw, CARD_H, 8, border);
            Hud.round(g, cx+1, cy+1, cw-2, CARD_H-2, 7, l > 0.5f ? 0xFF16161D : 0xFF111116);
            if (a > 0.05f) g.fillGradient(cx+4, cy+2, cx+cw-4, cy+30, accent((int)(55*a)), accent(0));
            Hud.round(g, cx+7, cy+7, 28, 28, 9, a > 0.5f ? accent(75) : 0xFF1C1C24);
            g.getMatrices().pushMatrix();
            g.getMatrices().translate((float)(cx+9), (float)(cy+9) - l*2);
            g.getMatrices().scale(1.5f, 1.5f);
            g.drawItem(new ItemStack(icon(m)), 0, 0);
            g.getMatrices().popMatrix();
            g.drawText(textRenderer, "•••", cx+cw-20, cy+8, in(mx,my,cx+cw-24,cy+4,20,16) ? accent() : 0xFF6C6C7A, false);
            g.drawText(textRenderer, textRenderer.trimToWidth(m.title, cw-12), cx+7, cy+39, 0xFFFFFFFF, true);
            g.drawText(textRenderer, m.on ? "ВКЛ" : "ВЫКЛ", cx+7, cy+52, m.on ? accent() : 0xFF6C6C7A, false);
            drawSwitch(g, cx+cw-29, cy+50, a);
        }
        g.disableScissor();

        if (list.isEmpty()) g.drawText(textRenderer, "Ничего не найдено", listX()+6, listY()+8, 0xFF8A8A99, false);
        if (max > 0) {
            int bar = Math.max(20, listH()*listH()/(listH()+max));
            int by = listY() + (int)((listH()-bar)*Math.min(1, Math.max(0, scroll/max)));
            Hud.round(g, x+w-6, by, 3, bar, 1, accent(180));
        }
    }

    private int prevX() { return x+w-prevW()+2; }

    private void drawPreview(DrawContext g, int mx, int my) {
        int px = prevX(), pw = prevW()-10, bottom = y+h-54;
        Hud.round(g, px, y+10, pw, bottom-y-10, 9, 0xFF22222A);
        Hud.round(g, px+1, y+11, pw-2, bottom-y-12, 8, 0xFF0F0F14);
        var p = client.player;
        if (p != null) {
            g.fillGradient(px+6, bottom-90, px+pw-6, bottom-20, accent(0), accent(45));
            InventoryScreen.drawEntity(g, px+4, y+18, px+pw-4, bottom-18, Math.min(62, (h-120)/2), 0.06f, (float)mx, (float)my, p);
            g.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(p.getName().getString(), pw-22)+" \uE000", px+pw/2, bottom-14, 0xFFFFFFFF);
        }
        String[] names = {"Включить всё", "Выключить всё"};
        for (int i = 0; i < 2; i++) {
            int by = y+h-48+i*20;
            Hud.round(g, px, by, pw, 17, 6, in(mx,my,px,by,pw,17) ? accent(110) : 0xFF191921);
            g.drawCenteredTextWithShadow(textRenderer, names[i], px+pw/2, by+5, 0xFFFFFFFF);
        }
    }

    private void drawSwitch(DrawContext g, int sx, int sy, float a) {
        Hud.round(g, sx, sy, 22, 11, 5, a > 0.5f ? accent() : 0xFF34343F);
        Hud.round(g, sx+1+(int)(11*a), sy+1, 9, 9, 4, 0xFFFFFFFF);
    }

    // ---------- окно настроек ----------
    private String[] options() {
        return switch (popup) {
            case DEATH_FX -> new String[]{"Эффект", "Скорость"};
            case ORBS -> new String[]{"Количество", "Скорость"};
            case RESKIN -> new String[]{"Скин"};
            case TARGET_HUD -> new String[]{"Позиция"};
            default -> new String[0];
        };
    }
    private String[] values(int row) {
        return switch (popup) {
            case DEATH_FX -> row == 0 ? new String[]{"Soul","Fire","Туман"} : new String[]{"Медл.","Обычно","Быстро"};
            case RESKIN -> new String[]{"Снеговик","Дед Мороз"};
            case ORBS -> row == 0 ? new String[]{"2","3","5","8"} : new String[]{"Медл.","Обычно","Быстро"};
            default -> new String[]{"Выше","Обычно","Ниже"};
        };
    }
    private int selected(int row) {
        return switch (popup) {
            case DEATH_FX -> row == 0 ? Config.deathType : Config.deathSpeed;
            case RESKIN -> Config.skinType;
            case ORBS -> row == 0 ? Config.orbCount : Config.orbSpeed;
            default -> popup.size;
        };
    }
    private void select(int row, int v) {
        switch (popup) {
            case DEATH_FX -> { if (row == 0) Config.deathType = v; else Config.deathSpeed = v; }
            case RESKIN -> Config.skinType = v;
            case ORBS -> { if (row == 0) Config.orbCount = v; else Config.orbSpeed = v; }
            default -> popup.size = v;
        }
    }

    // высоты блоков сверху вниз: шапка, вкл, варианты, размер, цвет+прозрачность, сброс
    private int optY() { return popY+50; }
    private int sizeY() { return optY()+options().length*30; }
    private int colorY() { return sizeY()+(popup.sizable() ? 30 : 0); }
    private int resetY() { return colorY()+(popup.colorable() ? 62 : 0); }

    private void openPopup(Config.Mod m, int mx, int my) {
        popup = m;
        popTime = System.currentTimeMillis();
        popH = 50 + options().length*30 + (m.sizable() ? 30 : 0) + (m.colorable() ? 62 : 0) + 24;
        popX = mx+8 + POP_W > width-4 ? mx-8-POP_W : mx+8;
        popY = my-12;
        clampPopup();
    }
    private void clampPopup() {
        popX = Math.max(4, Math.min(width-POP_W-4, popX));
        popY = Math.max(4, Math.min(height-popH-4, popY));
    }

    private void segments(DrawContext g, int mx, int my, int sy, String label, String[] names, int sel) {
        g.drawText(textRenderer, label, popX+10, sy, 0xFF8A8A99, false);
        int sw = (POP_W-20)/names.length;
        Hud.round(g, popX+10, sy+10, POP_W-20, 16, 5, 0xFF1C1C24);
        for (int i = 0; i < names.length; i++) {
            int sx = popX+10+i*sw;
            if (i == sel) Hud.round(g, sx+1, sy+11, sw-2, 14, 4, accent(200));
            else if (in(mx, my, sx, sy+10, sw, 16)) Hud.round(g, sx+1, sy+11, sw-2, 14, 4, 0xFF292933);
            g.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(names[i], sw-2), sx+sw/2, sy+14, 0xFFFFFFFF);
        }
    }

    private void drawPopup(DrawContext g, int mx, int my) {
        float t = Math.min(1, (System.currentTimeMillis()-popTime)/160f);
        int rise = (int)(8*(1-t)*(1-t));
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(0f, (float)rise);
        for (int i = 5; i > 0; i--) Hud.round(g, popX-i, popY-i+2, POP_W+i*2, popH+i*2, 10+i, 0x18000000);
        Hud.round(g, popX-1, popY-1, POP_W+2, popH+2, 10, accent(200));
        Hud.round(g, popX, popY, POP_W, popH, 9, 0xFF0E0E13);

        g.drawItem(new ItemStack(icon(popup)), popX+8, popY+5);
        g.drawText(textRenderer, textRenderer.trimToWidth(popup.title, POP_W-52), popX+28, popY+9, 0xFFFFFFFF, true);
        g.drawText(textRenderer, "×", popX+POP_W-14, popY+9, in(mx,my,popX+POP_W-20,popY+4,16,16) ? accent() : 0xFF8A8A99, false);
        g.fill(popX+8, popY+25, popX+POP_W-8, popY+26, 0xFF22222A);

        g.drawText(textRenderer, popup.on ? "Включено" : "Выключено", popX+10, popY+34, 0xFFFFFFFF, false);
        drawSwitch(g, popX+POP_W-32, popY+32, popup.on ? 1 : 0);

        var opts = options();
        for (int i = 0; i < opts.length; i++) segments(g, mx, my, optY()+i*30, opts[i], values(i), selected(i));
        if (popup.sizable()) segments(g, mx, my, sizeY(), "Размер", new String[]{"S","M","L"}, popup.size);

        if (popup.colorable()) {
            int cy = colorY();
            g.drawText(textRenderer, "Цвет  (первый: тема)", popX+10, cy, 0xFF8A8A99, false);
            for (int i = 0; i < COLORS.length; i++) {
                int sx = popX+10+i*17;
                if (popup.color == COLORS[i]) Hud.round(g, sx-1, cy+10, 16, 16, 8, 0xFFFFFFFF);
                Hud.round(g, sx+1, cy+12, 12, 12, 6, COLORS[i] < 0 ? accent() : 0xFF000000 | COLORS[i]);
            }
            g.drawText(textRenderer, "Непрозрачность: "+popup.opacity+"%", popX+10, cy+32, 0xFF8A8A99, false);
            int fill = (POP_W-20)*(popup.opacity-20)/80;
            Hud.round(g, popX+10, cy+46, POP_W-20, 4, 2, 0xFF2A2A34);
            if (fill > 3) Hud.round(g, popX+10, cy+46, fill, 4, 2, accent());
            Hud.round(g, popX+6+fill, cy+44, 8, 8, 4, 0xFFFFFFFF);
        }
        if (popup == Config.Mod.DEATH_FX)
            g.drawCenteredTextWithShadow(textRenderer, "Эффект пока не готов", popX+POP_W/2, resetY()+6, 0xFFFFC83D);
        else {
            boolean over = in(mx, my, popX+10, resetY()+2, POP_W-20, 16);
            Hud.round(g, popX+10, resetY()+2, POP_W-20, 16, 5, over ? 0xFF292933 : 0xFF17171E);
            g.drawCenteredTextWithShadow(textRenderer, "Сбросить", popX+POP_W/2, resetY()+6, 0xFFCCCCD6);
        }
        g.getMatrices().popMatrix();
    }

    private void popupClick(double mx, double my) {
        if (in(mx,my,popX+POP_W-20,popY+4,16,16)) { popup = null; return; }
        if (in(mx,my,popX,popY,POP_W,26)) { dragPopup = true; return; }
        if (in(mx,my,popX+8,popY+28,POP_W-16,18)) { popup.on = !popup.on; return; }
        var opts = options();
        for (int i = 0; i < opts.length; i++) {
            int n = values(i).length, sw = (POP_W-20)/n;
            for (int v = 0; v < n; v++) if (in(mx,my,popX+10+v*sw,optY()+i*30+10,sw,16)) { select(i, v); return; }
        }
        if (popup.sizable()) {
            int sw = (POP_W-20)/3;
            for (int v = 0; v < 3; v++) if (in(mx,my,popX+10+v*sw,sizeY()+10,sw,16)) { popup.size = v; return; }
        }
        if (popup.colorable()) {
            for (int i = 0; i < COLORS.length; i++)
                if (in(mx,my,popX+9+i*17,colorY()+10,16,16)) { popup.color = COLORS[i]; return; }
            if (in(mx,my,popX+6,colorY()+42,POP_W-12,12)) { dragOpacity = true; setOpacity(mx); return; }
        }
        if (popup != Config.Mod.DEATH_FX && in(mx,my,popX+10,resetY()+2,POP_W-20,16)) popup.reset();
    }
    private void setOpacity(double mx) {
        double f = Math.max(0, Math.min(1, (mx-popX-10)/(POP_W-20)));
        popup.opacity = 20 + (int)Math.round(f*80);
    }

    // ---------- ввод ----------
    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int button = click.button();
        layout();
        if (popup != null && in(mx,my,popX,popY,POP_W,popH)) {
            if (button == 0) popupClick(mx, my);
            return true;
        }
        int card = cardAt(mx, my);
        if (button == 1) {
            if (card >= 0) openPopup(visible().get(card), (int)mx, (int)my);
            else popup = null;
            return true;
        }
        if (button != 0) return false;
        popup = null;
        if (card >= 0 && in(mx,my,cardX(card)+cardW()-24,cardY(card)+4,20,16)) { openPopup(visible().get(card), (int)mx, (int)my); return true; }
        if (prevW() > 0) for (int i = 0; i < 2; i++)
            if (in(mx,my,prevX(),y+h-48+i*20,prevW()-10,17)) { for (var m : visible()) m.on = i == 0; return true; }
        if (card >= 0) { var m = visible().get(card); m.on = !m.on; return true; }
        for (int i = 0; i < CATS.length; i++)
            if (in(mx,my,x+8,y+44+i*27,SIDE-16,24)) { tab = i; query = ""; target = scroll = 0; tabTime = System.currentTimeMillis(); return true; }
        for (int i = 0; i < Config.THEMES.length; i++)
            if (in(mx,my,x+9+i*16,y+h-20,14,14)) { Config.theme = i; return true; }
        if (in(mx,my,x,y,SIDE,32)) { dragWindow = true; return true; }
        return false;
    }
    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragOpacity && popup != null) setOpacity(click.x());
        else if (dragPopup && popup != null) { popX += (int)dx; popY += (int)dy; clampPopup(); }
        else if (dragWindow) { offX += (int)dx; offY += (int)dy; }
        else return false;
        return true;
    }
    @Override public boolean mouseReleased(Click click) { dragWindow = dragPopup = dragOpacity = false; return true; }
    @Override public boolean mouseScrolled(double mx, double my, double hx, double v) {
        if (popup == null || !in(mx,my,popX,popY,POP_W,popH)) { popup = null; target -= (float)(v*28); }
        return true;
    }
    @Override public boolean charTyped(CharInput input) {
        if (query.length() < 24) { popup = null; query += input.asString(); target = scroll = 0; }
        return true;
    }
    @Override public boolean keyPressed(KeyInput input) {
        if (input.key() == 256 && popup != null) { popup = null; return true; }
        if (input.key() == 259 && !query.isEmpty()) { popup = null; query = query.substring(0, query.length()-1); return true; }
        return super.keyPressed(input);
    }
    @Override public void removed() { Config.save(); }
    @Override public boolean shouldPause() { return false; }
}
