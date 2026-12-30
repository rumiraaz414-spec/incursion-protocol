package net.incursion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/** Saved with the world, so a countdown survives a restart. */
public class IncursionState extends SavedData {
    /** Index into Earths.ALL, or -1 when no incursion is running. */
    public int earth = -1;
    public int ticksLeft;
    public int idleTicks;
    public boolean primeLost;
    /** The Keeper is dead: incursions keep coming. */
    public boolean heartless;
    public final List<String> destroyed = new ArrayList<>();

    public static final Codec<IncursionState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("earth").forGetter(s -> s.earth),
            Codec.INT.fieldOf("ticksLeft").forGetter(s -> s.ticksLeft),
            Codec.INT.fieldOf("idleTicks").forGetter(s -> s.idleTicks),
            Codec.BOOL.fieldOf("primeLost").forGetter(s -> s.primeLost),
            Codec.STRING.listOf().fieldOf("destroyed").forGetter(s -> s.destroyed),
            Codec.BOOL.optionalFieldOf("heartless", false).forGetter(s -> s.heartless)
    ).apply(i, IncursionState::new));

    private static final SavedDataType<IncursionState> TYPE = new SavedDataType<>(
            "incursion_state", IncursionState::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    public IncursionState() {}

    private IncursionState(int earth, int ticksLeft, int idleTicks, boolean primeLost, List<String> destroyed,
                           boolean heartless) {
        this.heartless = heartless;
        this.earth = earth;
        this.ticksLeft = ticksLeft;
        this.idleTicks = idleTicks;
        this.primeLost = primeLost;
        this.destroyed.addAll(destroyed);
    }

    public static IncursionState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }
}
