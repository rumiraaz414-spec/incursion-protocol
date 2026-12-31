package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Branching timelines. A nexus event splits a branch off the sacred line. It grows, turns critical,
 * then diverges. Enough diverged branches tear universes into each other.
 */
public class Timelines extends SavedData {
    public static final int GROWING = 0, CRITICAL = 1, DIVERGED = 2;
    private static final int MAX = 12;

    public static class Branch {
        public int id, age;
        public String cause, who, dim;
        public long pos;

        public int state() {
            int limit = Config.divergeMinutes * 1200;
            return age >= limit ? DIVERGED : age >= limit / 2 ? CRITICAL : GROWING;
        }
    }

    public final List<Branch> branches = new ArrayList<>();
    private int nextId = 1;
    public int totalPruned;
    /** Per player: ores taken from other universes, and seconds spent in one. */
    private final Map<String, Integer> taken = new HashMap<>();
    private final Map<String, Integer> stayed = new HashMap<>();
    private static final Map<String, Long> COOLDOWN = new HashMap<>();

    public static Timelines get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Timelines::load, Timelines::new, "incursion_timelines");
    }

    private static Timelines load(CompoundTag tag) {
        Timelines t = new Timelines();
        t.nextId = Math.max(1, tag.getInt("next"));
        t.totalPruned = tag.getInt("pruned");
        for (Tag raw : tag.getList("branches", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) raw;
            Branch b = new Branch();
            b.id = c.getInt("id");
            b.age = c.getInt("age");
            b.cause = c.getString("cause");
            b.who = c.getString("who");
            b.dim = c.getString("dim");
            b.pos = c.getLong("pos");
            t.branches.add(b);
        }
        return t;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("next", nextId);
        tag.putInt("pruned", totalPruned);
        ListTag list = new ListTag();
        for (Branch b : branches) {
            CompoundTag c = new CompoundTag();
            c.putInt("id", b.id);
            c.putInt("age", b.age);
            c.putString("cause", b.cause);
            c.putString("who", b.who);
            c.putString("dim", b.dim);
            c.putLong("pos", b.pos);
            list.add(c);
        }
        tag.put("branches", list);
        return tag;
    }

    /** A nexus event caused by a player; rate limited so one spree is one branch. */
    public static boolean create(ServerLevel level, BlockPos pos, String cause, ServerPlayer p) {
        String key = p.getStringUUID() + cause;
        long now = level.getServer().getTickCount();
        Long last = COOLDOWN.get(key);
        if (last != null && now >= last && now - last < 1200) return false;
        COOLDOWN.put(key, now);
        return force(level, pos, cause, p.getGameProfile().getName());
    }

    public static boolean force(ServerLevel level, BlockPos pos, String cause, String who) {
        MinecraftServer server = level.getServer();
        Timelines t = get(server);
        if (t.branches.size() >= MAX) return false;
        Branch b = new Branch();
        b.id = t.nextId++;
        b.cause = cause;
        b.who = who;
        b.dim = level.dimension().location().toString();
        b.pos = pos.asLong();
        t.branches.add(b);
        t.setDirty();
        Story.cinematic(server, "NEXUS EVENT", "Branch " + b.id + ": " + cause, 0xFFB040);
        Effects.ring(level, Vec3.atCenterOf(pos), 3, "timeline_thread");
        Effects.burst(level, Vec3.atCenterOf(pos), "rift_shard", 60);
        Fx.sound(level, pos.getX(), pos.getY(), pos.getZ(), IncursionMod.ALARM.get(), 1f, 0.8f);
        Story.award(server, "nexus");
        sync(server, t);
        return true;
    }

    /** Removes branches rooted near this spot. Inside a branch world, removes that branch. */
    public static int prune(ServerLevel level, BlockPos pos, int radius, ServerPlayer by) {
        Timelines t = get(level.getServer());
        String dim = level.dimension().location().toString();
        int inside = level.dimension().equals(Realms.BRANCH) ? Math.round(pos.getX() / 8192f) : -1;
        int before = t.branches.size();
        t.branches.removeIf(b -> b.id == inside
                || b.dim.equals(dim) && BlockPos.of(b.pos).closerThan(pos, radius));
        int removed = before - t.branches.size();
        if (removed > 0) t.pruned(level.getServer(), removed, by);
        return removed;
    }

    private void pruned(MinecraftServer server, int count, ServerPlayer by) {
        totalPruned += count;
        setDirty();
        by.sendSystemMessage(Component.literal("Timeline restored. " + count + " branch(es) pruned."));
        Fx.sound(server.overworld(), by.getX(), by.getY(), by.getZ(), IncursionMod.CHARGE.get(), 1f, 1.9f);
        Story.award(server, "pruner");
        sync(server, this);
    }

    public static String nearest(ServerPlayer p) {
        String dim = p.level().dimension().location().toString();
        Branch best = null;
        double distance = Double.MAX_VALUE;
        for (Branch b : get(p.server).branches) {
            double d = BlockPos.of(b.pos).distSqr(p.blockPosition());
            if (b.dim.equals(dim) && d < distance) {
                best = b;
                distance = d;
            }
        }
        if (best == null) return "No branch in this world";
        BlockPos at = BlockPos.of(best.pos);
        return "Branch " + best.id + " " + (int) Math.sqrt(distance) + "m away at " + at.getX() + " " + at.getY() + " " + at.getZ();
    }

    /** A request from the timeline screen: 0 visits a branch, 1 prunes it remotely. */
    public static void act(ServerPlayer p, int id, int action) {
        Timelines t = get(p.server);
        Branch branch = t.branches.stream().filter(b -> b.id == id).findFirst().orElse(null);
        if (branch == null || !hasMonitor(p)) return;
        if (action == 0) {
            ServerLevel world = p.server.getLevel(Realms.BRANCH);
            if (world == null) return;
            int x = branch.id * 8192;
            world.getChunk(x >> 4, 0);
            int y = world.getHeight(Heightmap.Types.MOTION_BLOCKING, x, 0);
            Realms.travel(p, Realms.BRANCH, x + 0.5, Math.max(y + 1, 90), 0.5);
            p.sendSystemMessage(Component.literal("Inside branch " + branch.id + ". Use a Branch Pruner here to erase it."));
        } else if (Nexus.rank(p) >= 3 || p.isCreative()) {
            t.branches.remove(branch);
            t.pruned(p.server, 1, p);
        } else {
            p.sendSystemMessage(Component.literal("Remote pruning requires Magistrate rank."));
        }
    }

    private static boolean hasMonitor(ServerPlayer p) {
        if (p.isCreative() || p.getInventory().contains(new net.minecraft.world.item.ItemStack(Content.get("holo_monitor")))) return true;
        BlockPos at = p.blockPosition();
        return BlockPos.betweenClosedStream(at.offset(-6, -3, -6), at.offset(6, 3, 6))
                .anyMatch(b -> p.level().getBlockState(b).is(Content.block("timeline_console")));
    }

    public static void open(ServerPlayer p) {
        Net.to(p, snapshot(get(p.server), true));
    }

    private static Net.Branches snapshot(Timelines t, boolean open) {
        List<Net.Line> lines = new ArrayList<>();
        for (Branch b : t.branches) {
            BlockPos at = BlockPos.of(b.pos);
            String where = new ResourceLocation(b.dim).getPath() + " " + at.getX() + " " + at.getY() + " " + at.getZ();
            lines.add(new Net.Line(b.id, b.cause, b.who, where, b.age, b.state()));
        }
        return new Net.Branches(lines, t.totalPruned, open);
    }

    private static void sync(MinecraftServer server, Timelines t) {
        Net.Branches msg = snapshot(t, false);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) Net.to(p, msg);
    }

    static void onBreak(Player player, BlockState state, BlockPos pos) {
        if (!(player instanceof ServerPlayer p) || p.isCreative() || !state.is(Tags.Blocks.ORES)) return;
        if (!Realms.EARTHS.contains(p.level().dimension())) return;
        Timelines t = get(p.server);
        int total = t.taken.merge(p.getStringUUID(), 1, Integer::sum);
        t.setDirty();
        if (total >= 16) {
            t.taken.put(p.getStringUUID(), 0);
            create(p.serverLevel(), pos, "Matter was taken from another universe", p);
        }
    }

    static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        Timelines t = get(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isCreative() || p.isSpectator() || !Realms.EARTHS.contains(p.level().dimension())) continue;
            int seconds = t.stayed.merge(p.getStringUUID(), 1, Integer::sum);
            t.setDirty();
            if (seconds >= 600) {
                t.stayed.put(p.getStringUUID(), 0);
                create(p.serverLevel(), p.blockPosition(), "You stayed too long outside your universe", p);
            }
        }
        if (t.branches.isEmpty()) {
            if (server.getTickCount() % 100 == 0) sync(server, t);
            return;
        }
        for (Branch b : t.branches) {
            int before = b.state();
            b.age += 20;
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(b.dim)));
            if (b.state() != before) {
                String text = "Branch " + b.id + (b.state() == CRITICAL ? " has gone red" : " has diverged");
                Story.cinematic(server, b.state() == CRITICAL ? "RED LINE" : "DIVERGENCE", text, 0xFF2448);
            }
            BlockPos at = BlockPos.of(b.pos);
            if (level == null || !level.isLoaded(at)) continue;
            String particle = b.state() == GROWING ? "timeline_thread" : "rift_shard";
            for (int i = 0; i < 10; i++) {
                level.sendParticles(Content.particle(particle), at.getX() + 0.5 + Math.sin(i * 0.9 + b.age * 0.01), at.getY() + i * 0.7,
                        at.getZ() + 0.5 + Math.cos(i * 0.9 + b.age * 0.01), 2, 0.1, 0.2, 0.1, 0);
            }
            if (b.state() != GROWING && level.random.nextInt(60) == 0
                    && level.getEntitiesOfClass(Beast.class, new net.minecraft.world.phys.AABB(at).inflate(24)).size() < 3) {
                Content.BEASTS.get(BeastKind.ANOMALY).get().spawn(level, at.above(3), MobSpawnType.EVENT);
            }
        }
        t.setDirty();
        List<Branch> diverged = t.branches.stream().filter(b -> b.state() == DIVERGED).toList();
        if (diverged.size() >= Config.branchesForIncursion && IncursionManager.start(server)) {
            t.branches.removeAll(diverged);
        }
        if (server.getTickCount() % 100 == 0) sync(server, t);
    }
}
