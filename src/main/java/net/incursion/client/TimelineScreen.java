package net.incursion.client;

import net.incursion.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The sacred line with every branch curving away from it. */
public class TimelineScreen extends Screen {
    private int selected = -1;
    private Button visit, prune;

    TimelineScreen() {
        super(Component.literal("Timeline Monitor"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        visit = addRenderableWidget(Button.builder(Component.literal("Visit branch"), b -> act(0))
                .bounds(width / 2 - 105, height - 30, 100, 20).build());
        prune = addRenderableWidget(Button.builder(Component.literal("Prune (Magistrate)"), b -> act(1))
                .bounds(width / 2 + 5, height - 30, 100, 20).build());
    }

    private void act(int action) {
        if (selected >= 0) Net.toServer(new Net.Act(selected, action));
        onClose();
    }

    private int endX(int index, int count) {
        return width / 2 - width / 3 + (width * 2 / 3) * (index + 1) / (count + 1);
    }

    private int endY(int index, Net.Line line) {
        int reach = 30 + Math.min(line.age() / 160, Math.max(10, height / 2 - 75));
        return height / 2 + (index % 2 == 0 ? -reach : reach);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0xF0080612);
        long t = System.currentTimeMillis();
        for (int i = 0; i < 90; i++) {
            int x = (int) ((i * 97 + t / (40 + i % 5 * 15)) % Math.max(1, width));
            g.fill(x, (i * 53) % Math.max(1, height), x + 1, (i * 53) % Math.max(1, height) + 1, 0x70FFFFFF);
        }
        g.drawCenteredString(font, "THE SACRED LINE", width / 2, 10, 0xFFF0C75E);
        var lines = ClientState.lines();
        g.drawCenteredString(font, lines.size() + " active branch(es)   " + ClientState.pruned() + " pruned", width / 2, 22, 0xFF8FA8B8);
        int mid = height / 2;
        for (int x = 0; x < width; x += 2) {
            int wave = (int) (Math.sin(x * 0.03 + t / 300.0) * 3);
            g.fill(x, mid + wave - 4, x + 2, mid + wave + 5, 0x3045F0FF);
            g.fill(x, mid + wave - 1, x + 2, mid + wave + 2, 0xFFEFFFFF);
        }
        for (int i = 0; i < lines.size(); i++) {
            Net.Line line = lines.get(i);
            int ex = endX(i, lines.size()), ey = endY(i, line);
            int sx = ex - 60;
            int color = line.state() == 0 ? 0xFF45F0FF : line.state() == 1 ? 0xFFFF9A30 : 0xFFFF2448;
            for (int s = 0; s <= 80; s++) {
                float f = s / 80f;
                float ease = f * f * (3 - 2 * f);
                int x = (int) (sx + (ex - sx) * f);
                int y = (int) (mid + (ey - mid) * ease + Math.sin(f * 14 + t / 200.0 + i) * 2 * f);
                g.fill(x - 2, y - 2, x + 3, y + 3, color & 0x00FFFFFF | 0x28000000);
                g.fill(x, y, x + 2, y + 2, color);
            }
            int r = line.id() == selected ? 6 : 4;
            g.fill(ex - r, ey - r, ex + r, ey + r, color);
            g.fill(ex - r + 2, ey - r + 2, ex + r - 2, ey + r - 2, 0xFF080612);
            g.drawCenteredString(font, "#" + line.id(), ex, ey + (ey < mid ? -16 : 9), color);
        }
        for (Net.Line line : lines) {
            if (line.id() != selected) continue;
            g.drawCenteredString(font, "#" + line.id() + "  " + line.cause(), width / 2, height - 66, 0xFFFFFFFF);
            g.drawCenteredString(font, line.who() + "  |  " + line.where() + "  |  " + line.age() / 1200 + "m old  |  "
                    + new String[]{"growing", "CRITICAL", "DIVERGED"}[line.state()], width / 2, height - 52, 0xFF8FA8B8);
        }
        if (lines.isEmpty()) g.drawCenteredString(font, "The timeline is whole.", width / 2, mid - 30, 0xFF3FE0C5);
        visit.active = prune.active = lines.stream().anyMatch(l -> l.id() == selected);
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        var lines = ClientState.lines();
        for (int i = 0; i < lines.size(); i++) {
            if (Math.abs(mx - endX(i, lines.size())) < 10 && Math.abs(my - endY(i, lines.get(i))) < 10) {
                selected = lines.get(i).id();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    void selectFirst() {
        if (!ClientState.lines().isEmpty()) selected = ClientState.lines().get(0).id();
    }
}
