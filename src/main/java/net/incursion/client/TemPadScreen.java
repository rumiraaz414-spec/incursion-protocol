package net.incursion.client;

import net.incursion.Net;
import net.incursion.Realms;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Holographic destination list with scan lines and a rotating timeline dial. */
public class TemPadScreen extends Screen {
    private final int allowed;
    private int hovered = -1;

    TemPadScreen(int allowed) {
        super(Component.literal("Temporal Pad"));
        this.allowed = allowed;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = width / 2 - 140;
        int y = height / 2 - 106;
        long t = System.currentTimeMillis();
        g.fill(x - 4, y - 4, x + 284, y + 216, 0xFF6B4A24);
        g.fill(x, y, x + 280, y + 212, 0xEE071A16);
        for (int i = (int) (t / 60 % 4); i < 212; i += 4) g.fill(x, y + i, x + 280, y + i + 1, 0x2238FFB0);
        g.drawString(font, "TEMPORAL PAD // SELECT TIMELINE", x + 10, y + 8, 0xFFFFB040);
        hovered = -1;
        for (int i = 0; i < Realms.DESTINATION_NAMES.length; i++) {
            int row = y + 26 + i * 22;
            boolean open = (allowed & 1 << i) != 0;
            boolean over = open && mx >= x + 8 && mx <= x + 180 && my >= row && my < row + 19;
            if (over) hovered = i;
            g.fill(x + 8, row, x + 180, row + 19, over ? 0xCC1FA676 : 0x66103A2E);
            g.fill(x + 8, row, x + 11, row + 19, open ? 0xFFFFB040 : 0xFF552222);
            g.drawString(font, Realms.DESTINATION_NAMES[i], x + 17, row + 6, open ? 0xFFD8FFF0 : 0xFF5E6E68);
        }
        int cx = x + 230;
        int cy = y + 100;
        for (int ring = 0; ring < 3; ring++) {
            int dots = 24 + ring * 8;
            for (int i = 0; i < dots; i++) {
                double a = i * Math.PI * 2 / dots + t / (900.0 + ring * 400) * (ring % 2 == 0 ? 1 : -1);
                int r = 16 + ring * 12;
                int px = cx + (int) (Math.cos(a) * r);
                int py = cy + (int) (Math.sin(a) * r);
                g.fill(px, py, px + 2, py + 2, i % 5 == 0 ? 0xFFFFB040 : 0xFF38FFB0);
            }
        }
        if (hovered >= 0) g.drawCenteredString(font, "OPEN DOOR", cx, y + 160, 0xFFFFB040);
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (hovered >= 0) {
            Net.toServer(new Net.Travel(hovered));
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
