package net.incursion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Nexus events. Ten mob kills or one boss puts you on the agency's list.
 * First capture lands you in a headquarters cell. A second one prunes you to the Hollow.
 */
public class Nexus extends SavedData {
    public static final ResourceKey<Level> HQ = ResourceKey.create(Registries.DIMENSION, IncursionMod.id("headquarters"));
    public static final ResourceKey<Level> HOLLOW = ResourceKey.create(Registries.DIMENSION, IncursionMod.id("hollow"));
    private static final int KILL_LIMIT = 10;
    private static final int SQUAD_EVERY = 20 * 90;

    private final Map<String, Integer> kills = new HashMap<>();
    private final Map<String, Integer> wanted = new HashMap<>();
    private final Map<String, Integer> arrests = new HashMap<>();

    /** Present once enlisted; the value counts variants reported. */
    private final Map<String, Integer> service = new HashMap<>();
    private static final String[] RANKS = {"Recruit", "Field Agent", "Warden", "Magistrate"};
    private static final int[] NEEDED = {0, 3, 8, 15};

    public static final Codec<Nexus> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("kills").forGetter(n -> n.kills),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("wanted").forGetter(n -> n.wanted),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("arrests").forGetter(n -> n.arrests),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("service", Map.of()).forGetter(n -> n.service)
    ).apply(i, Nexus::new));

    private static final SavedDataType<Nexus> TYPE = new SavedDataType<>(
            "incursion_nexus", Nexus::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    public Nexus() {}

    private Nexus(Map<String, Integer> kills, Map<String, Integer> wanted, Map<String, Integer> arrests,
                  Map<String, Integer> service) {
        this.service.putAll(service);
        this.kills.putAll(kills);
        this.wanted.putAll(wanted);
        this.arrests.putAll(arrests);
    }

    private static Nexus get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static boolean isWanted(ServerPlayer p) {
        return get(p.level().getServer()).wanted.containsKey(p.getStringUUID());
    }

    private static int rankOf(int points) {
        int rank = 0;
        for (int i = 0; i < NEEDED.length; i++) {
            if (points >= NEEDED[i]) rank = i;
        }
        return rank;
    }

    /** -1 for civilians, otherwise 0 (Recruit) to 3 (Magistrate). */
    public static int rank(ServerPlayer p) {
        Integer points = get(p.level().getServer()).service.get(p.getStringUUID());
        return points == null ? -1 : rankOf(points);
    }

    /** Enlists, or records a report. Returns the message to show. */
    public static String serve(ServerPlayer p, boolean report) {
        Nexus n = get(p.level().getServer());
        String id = p.getStringUUID();
        if (!n.service.containsKey(id)) {
            if (!p.level().dimension().equals(HQ)) return "Enlist at headquarters";
            n.service.put(id, 0);
            n.wanted.remove(id);
            n.setDirty();
            return "Enlisted. Your record is cleared, Recruit.";
        }
        int points = n.service.merge(id, report ? 1 : 0, Integer::sum);
        n.setDirty();
        int rank = rankOf(points);
        return RANKS[rank] + ", " + points + " variants reported"
                + (rank < 3 ? ", next rank at " + NEEDED[rank + 1] : "");
    }

    public static void onDeath(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer p) || victim instanceof AgentEntity || p.isCreative()) {
            return;
        }
        Nexus n = get(p.level().getServer());
        String id = p.getStringUUID();
        boolean boss = victim.getType() == EntityType.ENDER_DRAGON || victim.getType() == EntityType.WITHER;
        int count = n.kills.merge(id, 1, Integer::sum);
        n.setDirty();
        boolean history = victim.level().dimension().equals(Realms.PRIMORDIAL);
        // Field Agents and above are licensed to act in the present, never in the past.
        if ((history || boss || count >= KILL_LIMIT) && (history || rank(p) < 1) && !n.wanted.containsKey(id)) {
            n.wanted.put(id, 0);
            n.kills.put(id, 0);
            p.displayClientMessage(Component.literal("NEXUS EVENT DETECTED. Agents are coming."), false);
            Fx.sound(p.level(), p.getX(), p.getY(), p.getZ(), IncursionMod.ALARM_SOUND, 1f, 1.5f);
        }
    }

    /** Sends a squad to each wanted player now and then. Call every server tick. */
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        Nexus n = get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Integer timer = n.wanted.get(p.getStringUUID());
            if (timer == null || p.isCreative() || p.isSpectator() || p.level().dimension().equals(HOLLOW)) {
                continue;
            }
            if (timer % SQUAD_EVERY == 0) {
                squad(p);
            }
            n.wanted.put(p.getStringUUID(), timer + 20);
            n.setDirty();
        }
    }

    private static void squad(ServerPlayer p) {
        ServerLevel level = p.level();
        for (int i = 0; i < 3; i++) {
            int x = p.getBlockX() + level.getRandom().nextInt(17) - 8;
            int z = p.getBlockZ() + level.getRandom().nextInt(17) - 8;
            BlockPos pos = level.dimension().equals(HQ) ? p.blockPosition()
                    : new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            AgentEntity agent = IncursionMod.AGENT.spawn(level, pos, EntitySpawnReason.EVENT);
            if (agent != null) {
                agent.setTarget(p);
                Fx.jump(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            }
        }
    }

    public static void capture(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        Nexus n = get(server);
        String id = p.getStringUUID();
        int times = n.arrests.merge(id, 1, Integer::sum);
        n.wanted.remove(id);
        n.setDirty();
        ServerLevel target = server.getLevel(times >= 2 ? HOLLOW : HQ);
        if (target == null) {
            return;
        }
        Fx.jump(p.level(), p.getX(), p.getY(), p.getZ());
        if (times >= 2) {
            target.getChunk(0, 0);
            int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8);
            p.teleportTo(target, 8.5, y + 1, 8.5, Set.of(), 0, 0, true);
            p.displayClientMessage(Component.literal("You have been pruned."), false);
        } else {
            // the holding cell built by HqFeature in the chunk at 0,0
            target.getChunk(0, 0);
            p.teleportTo(target, 3.5, HqFeature.BASE_Y + 1, 3.5, Set.of(), 0, 0, true);
            p.displayClientMessage(Component.literal("Arrested. Find a way out, and do not get caught again."), false);
        }
        p.setHealth(p.getMaxHealth());
        p.fallDistance = 0;
    }
}
