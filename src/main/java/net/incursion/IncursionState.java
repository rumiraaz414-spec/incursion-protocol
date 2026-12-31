package net.incursion;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public class IncursionState extends SavedData {
    /** Index into Realms.EARTHS, or -1. */
    public int earth = -1;
    public int ticksLeft;
    public int idleTicks;
    public int destroyed;
    public boolean primeLost;
    public boolean heartless;
    public boolean patchwork;

    public boolean isDestroyed(int i) {
        return (destroyed & 1 << i) != 0;
    }

    private static IncursionState load(CompoundTag tag) {
        IncursionState s = new IncursionState();
        s.earth = tag.getInt("earth");
        s.ticksLeft = tag.getInt("ticksLeft");
        s.idleTicks = tag.getInt("idleTicks");
        s.destroyed = tag.getInt("destroyed");
        s.primeLost = tag.getBoolean("primeLost");
        s.heartless = tag.getBoolean("heartless");
        s.patchwork = tag.getBoolean("patchwork");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("earth", earth);
        tag.putInt("ticksLeft", ticksLeft);
        tag.putInt("idleTicks", idleTicks);
        tag.putInt("destroyed", destroyed);
        tag.putBoolean("primeLost", primeLost);
        tag.putBoolean("heartless", heartless);
        tag.putBoolean("patchwork", patchwork);
        return tag;
    }

    public static IncursionState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(IncursionState::load, IncursionState::new, "incursion_state");
    }
}
