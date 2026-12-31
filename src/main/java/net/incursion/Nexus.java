package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * Nexus events. Ten mob kills or one boss puts you on the agency's list.
 * First capture lands you in a headquarters cell. A second one prunes you to the Hollow.
 */
public class Nexus extends SavedData {
    private static final int KILL_LIMIT = 10;
    private static final int SQUAD_EVERY = 20 * 90;

    private final Map<String, Integer> kills = new HashMap<>();
    private final Map<String, Integer> wanted = new HashMap<>();
    private final Map<String, Integer> arrests = new HashMap<>();

    /** Present once enlisted; the value counts variants reported. */
    private final Map<String, Integer> service = new HashMap<>();
    private static final String[] RANKS = {"Recruit", "Field Agent", "Warden", "Magistrate"};
    private static final int[] NEEDED = {0, 3, 8, 15};

    private Map<String, Map<String, Integer>> maps() {
        return Map.of("kills", kills, "wanted", wanted, "arrests", arrests, "service", service);
    }

    private static Nexus load(CompoundTag tag) {
        Nexus n = new Nexus();
        n.maps().forEach((name, map) -> {
            CompoundTag t = tag.getCompound(name);
            for (String key : t.getAllKeys()) map.put(key, t.getInt(key));
        });
        return n;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        maps().forEach((name, map) -> {
            CompoundTag t = new CompoundTag();
            map.forEach(t::putInt);
            tag.put(name, t);
        });
        return tag;
    }

    private static Nexus get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Nexus::load, Nexus::new, "incursion_nexus");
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
        Integer points = get(p.server).service.get(p.getStringUUID());
        return points == null ? -1 : rankOf(points);
    }

    /** Enlists, or records a report. Returns the message to show. */
    public static String serve(ServerPlayer p, boolean report) {
        Nexus n = get(p.server);
        String id = p.getStringUUID();
        if (!n.service.containsKey(id)) {
            if (!p.level().dimension().equals(Realms.HQ)) return "Enlist at headquarters";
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

    public static boolean isWanted(ServerPlayer p) {
        return get(p.server).wanted.containsKey(p.getStringUUID());
    }

    /** Clears an open record. True if there was one. */
    public static boolean pardon(ServerPlayer p) {
        Nexus n = get(p.server);
        boolean had = n.wanted.remove(p.getStringUUID()) != null;
        if (had) n.setDirty();
        return had;
    }

    public static String record(ServerPlayer p) {
        Nexus n = get(p.server);
        String id = p.getStringUUID();
        return n.kills.getOrDefault(id, 0) + "/" + KILL_LIMIT + " incidents, " + n.arrests.getOrDefault(id, 0)
                + " prior arrests, " + (n.wanted.containsKey(id) ? "WANTED" : "clear");
    }

    public static void onDeath(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer p) || victim instanceof AgentEntity || p.isCreative()) {
            return;
        }
        if (victim instanceof VariantEntity || victim instanceof Beast b && b.kind().variant) {
            Timelines.create(p.serverLevel(), victim.blockPosition(), "A variant was erased", p);
        }
        Nexus n = get(p.server);
        String id = p.getStringUUID();
        boolean boss = victim.getType() == EntityType.ENDER_DRAGON || victim.getType() == EntityType.WITHER;
        int count = n.kills.merge(id, 1, Integer::sum);
        n.setDirty();
        boolean history = victim.level().dimension().equals(Realms.PRIMORDIAL);
        // Field Agents and above are licensed to act in the present, never in the past.
        if (history || boss || count >= KILL_LIMIT) {
            Timelines.create(p.serverLevel(), victim.blockPosition(),
                    history ? "History was rewritten" : boss ? "A titan fell too soon" : "Too many lives ended", p);
            n.kills.put(id, 0);
        }
        if ((history || boss || count >= KILL_LIMIT) && (history || rank(p) < 1) && !n.wanted.containsKey(id)) {
            n.wanted.put(id, 0);
            n.kills.put(id, 0);
            p.displayClientMessage(Component.literal("NEXUS EVENT DETECTED. Agents are coming."), false);
            Fx.sound(p.serverLevel(), p.getX(), p.getY(), p.getZ(), IncursionMod.ALARM.get(), 1f, 1.5f);
        }
    }

    /** Breaking a First Monolith in the past rewrites history. */
    public static void onBreak(Player player, BlockState state) {
        if (player instanceof ServerPlayer p && !p.isCreative() && state.is(IncursionMod.MONOLITH.get())) {
            Nexus n = get(p.server);
            n.wanted.putIfAbsent(p.getStringUUID(), 0);
            n.setDirty();
            p.displayClientMessage(Component.literal("HISTORY ALTERED. Agents are coming."), false);
            Timelines.create(p.serverLevel(), p.blockPosition(), "A monolith was broken", p);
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
            if (timer == null || p.isCreative() || p.isSpectator() || p.level().dimension().equals(Realms.HOLLOW)) {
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
        ServerLevel level = p.serverLevel();
        // repeat offenders get a Judge as well
        if (get(p.server).arrests.getOrDefault(p.getStringUUID(), 0) > 0
                && level.getEntitiesOfClass(Beast.class, p.getBoundingBox().inflate(64), b -> b.kind() == BeastKind.JUDGE).isEmpty()) {
            Content.BEASTS.get(BeastKind.JUDGE).get().spawn(level, p.blockPosition().offset(6, 0, 6), MobSpawnType.EVENT);
        }
        for (int i = 0; i < 3; i++) {
            int x = p.getBlockX() + level.random.nextInt(17) - 8;
            int z = p.getBlockZ() + level.random.nextInt(17) - 8;
            BlockPos pos = level.dimension().equals(Realms.HQ) ? p.blockPosition()
                    : new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            net.minecraft.world.entity.Mob agent = i == 0 ? Content.BEASTS.get(BeastKind.HUNTER).get().spawn(level, pos, MobSpawnType.EVENT)
                    : IncursionMod.AGENT.get().spawn(level, pos, MobSpawnType.EVENT);
            if (agent != null) {
                agent.setTarget(p);
                Fx.jump(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            }
        }
    }

    public static void capture(ServerPlayer p) {
        MinecraftServer server = p.server;
        Nexus n = get(server);
        String id = p.getStringUUID();
        int times = n.arrests.merge(id, 1, Integer::sum);
        n.wanted.remove(id);
        n.setDirty();
        ServerLevel target = server.getLevel(times >= 2 ? Realms.HOLLOW : Realms.HQ);
        if (target == null) {
            return;
        }
        Fx.jump(p.serverLevel(), p.getX(), p.getY(), p.getZ());
        if (times >= 2) {
            target.getChunk(0, 0);
            int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING, 8, 8);
            p.teleportTo(target, 8.5, y + 1, 8.5, 0, 0);
            p.displayClientMessage(Component.literal("You have been pruned."), false);
        } else {
            // the holding cell built by HqFeature in the chunk at 0,0
            target.getChunk(0, 0);
            p.teleportTo(target, 3.5, HqFeature.BASE_Y + 1, 3.5, 0, 0);
            p.displayClientMessage(Component.literal("Arrested. Find a way out, and do not get caught again."), false);
        }
        p.setHealth(p.getMaxHealth());
        p.fallDistance = 0;
    }
}
