package net.incursion;

import net.minecraft.advancements.Advancement;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Cinematic title cards, earned advancements and the rules of a lost home world. */
public final class Story {
    private Story() {}

    public static void cinematic(MinecraftServer server, String title, String subtitle, int color) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.to(p, new Net.Cine(title, subtitle, color));
        }
    }

    /** Grants a story advancement (one whose only criterion is "done") to everyone online. */
    public static void award(MinecraftServer server, String name) {
        Advancement advancement = server.getAdvancements().getAdvancement(IncursionMod.id(name));
        if (advancement == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.getAdvancements().award(advancement, "done");
        }
    }

    static void arrived(ServerPlayer p) {
        if (p.level().dimension().equals(Level.OVERWORLD) && !p.isCreative() && IncursionState.get(p.server).primeLost) {
            p.sendSystemMessage(Component.literal("There is nothing left of your home. You drift on."));
            Realms.send(p, Realms.HOLLOW);
        }
    }
}
