package net.incursion.client;

import net.incursion.IncursionMod;
import net.incursion.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;

/** Run by CI with INCURSION_SHOTS set: tours the mod and saves screenshots. */
@Mod.EventBusSubscriber(modid = IncursionMod.ID, value = Dist.CLIENT)
public final class ShotTest {
    private static final boolean ON = System.getenv("INCURSION_SHOTS") != null;
    private static final Deque<Object> STEPS = new ArrayDeque<>();
    private static int wait = 200;
    private static boolean planned;

    private ShotTest() {}

    private record Cmd(String text) {}
    private record Shot(String name) {}
    private record Pause(int ticks) {}

    private static void cmd(String... commands) {
        for (String c : commands) STEPS.add(new Cmd(c));
    }

    private static void shot(String name, int delay) {
        STEPS.add(new Pause(delay));
        STEPS.add(new Shot(name));
        STEPS.add(new Pause(10));
    }

    private static void world(String dim, String pos, String look, String name) {
        cmd("execute in " + dim + " run tp @p " + pos + " " + look);
        shot(name, 400);
    }

    private static void lineup(String name, String... mobs) {
        cmd("kill @e[type=!player]");
        for (int i = 0; i < mobs.length; i++) {
            double x = (i - (mobs.length - 1) / 2.0) * 2.6;
            cmd("summon incursion:" + mobs[i] + " " + x + " 101 7 {NoAI:1b,Rotation:[180f,0f]}");
        }
        cmd("tp @p 0 102 -1 0 5");
        shot(name, 60);
    }

    private static void plan() {
        cmd("gamemode creative @p", "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set 6000",
                "weather clear", "incursion reset", "tp @p 0 104 -1 0 5");
        STEPS.add(new Pause(200));
        cmd("fill -14 100 -4 14 100 16 incursion:citadel_tiles", "tp @p 0 102 -1 0 5");
        lineup("mobs_agency", "hunter", "enforcer", "judge", "clerk", "agent", "variant");
        lineup("mobs_wild", "primal_raptor", "temporal_hound", "brontoth", "scavenger", "revenant", "rift_stalker");
        lineup("mobs_strange", "void_wraith", "surveillance_drone", "anomaly", "chrono_golem", "citadel_warden");
        cmd("kill @e[type=!player]");
        String[] blocks = {"chronite_ore", "chronite_block", "antimatter_ore", "antimatter_block", "void_alloy_block",
                "timeline_console", "branch_stabilizer", "incursion_bomb", "world_cannon", "containment_tank",
                "antimatter_refinery", "rift_glass", "anomaly_crystal", "citadel_bricks", "keeper_statue"};
        for (int i = 0; i < blocks.length; i++) cmd("setblock " + (7 - i) + " 101 5 incursion:" + blocks[i]);
        cmd("tp @p 0 103 -2 0 20");
        shot("blocks", 60);
        cmd("incursion branch", "tp @p 0 101 3 0 0");
        cmd("incursion branch");
        shot("nexus_event", 20);
        cmd("incursion timeline");
        shot("timeline_screen", 40);
        STEPS.add("close");
        cmd("incursion start", "tp @p 0 110 0 0 -30");
        shot("incursion_early", 140);
        cmd("incursion skip 27");
        shot("incursion_late", 200);
        cmd("incursion reset");
        world("incursion:headquarters", "8.5 66 12.5", "180 5", "headquarters");
        world("incursion:hollow", "8 -35 8", "45 10", "hollow");
        world("incursion:space", "55 112 -75", "36 6", "space");
        world("incursion:times_end", "0.5 90 18", "0 -10", "times_end");
        world("incursion:verdant_204", "0 230 0", "30 35", "verdant");
        world("incursion:branch", "8192 230 0", "30 35", "branch");
        world("incursion:primordial", "0 200 0", "30 35", "primordial");
        world("incursion:times_end", "0.5 120 -50", "0 8", "times_end_outside");
        STEPS.add("pad");
        shot("travel_screen", 40);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (!ON || e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) {
            // click through the experimental world warnings
            if (screen != null && !(screen instanceof TitleScreen) && --wait <= 0) {
                wait = 100;
                screen.children().stream().filter(c -> c instanceof Button).map(c -> (Button) c).findFirst()
                        .ifPresent(Button::onPress);
            }
            return;
        }
        if (!planned) {
            planned = true;
            wait = 200;
            mc.options.hideGui = false;
            mc.options.pauseOnLostFocus = false;
            plan();
        }
        if (mc.player.getAbilities().mayfly && !mc.player.getAbilities().flying) {
            mc.player.getAbilities().flying = true;
            mc.player.onUpdateAbilities();
        }
        if (--wait > 0) return;
        Object step = STEPS.poll();
        if (step == null) {
            mc.stop();
        } else if (step instanceof Cmd c) {
            server.execute(() -> server.getCommands().performPrefixedCommand(
                    server.getPlayerList().getPlayers().get(0).createCommandSourceStack().withPermission(4).withSuppressedOutput(), c.text()));
            wait = 3;
        } else if (step instanceof Pause p) {
            wait = p.ticks();
        } else if (step instanceof Shot s) {
            mc.gui.getChat().clearMessages(true);
            Screenshot.grab(mc.gameDirectory, s.name() + ".png", mc.getMainRenderTarget(), m -> {});
            if (screen instanceof TimelineScreen t) t.selectFirst();
        } else if (step.equals("close")) {
            mc.setScreen(null);
        } else if (step.equals("pad")) {
            ClientState.openPad(255);
        }
    }
}
