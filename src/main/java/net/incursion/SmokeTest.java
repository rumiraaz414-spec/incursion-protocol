package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/** Run by CI with INCURSION_SMOKE set: exercises every world, creature, device and data file, then stops. */
final class SmokeTest {
    private static final org.apache.logging.log4j.Logger LOG = org.apache.logging.log4j.LogManager.getLogger("incursion-smoke");

    private SmokeTest() {}

    static void run(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        List<String> failures = new ArrayList<>();
        List<ResourceKey<Level>> worlds = new ArrayList<>(Realms.DESTINATIONS);
        worlds.addAll(List.of(Realms.HOLLOW, Realms.SPACE, Realms.BRANCH));
        for (ResourceKey<Level> key : worlds) {
            step(failures, "world " + key.location(), () -> {
                ServerLevel level = server.getLevel(key);
                if (level == null) throw new IllegalStateException("dimension missing");
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) level.getChunk(x, z);
                }
            });
        }
        ServerLevel overworld = server.overworld();
        BlockPos at = new BlockPos(8, 120, 8);
        overworld.getChunk(at);
        for (RegistryObject<?> type : Content.BEASTS.values()) {
            step(failures, "spawn " + type.getId(), () -> {
                var mob = ((EntityType<?>) type.get()).spawn(overworld, at, MobSpawnType.COMMAND);
                if (mob == null) throw new IllegalStateException("did not spawn");
                for (int i = 0; i < 100; i++) mob.tick();
                mob.discard();
            });
        }
        var player = FakePlayerFactory.getMinecraft(overworld);
        player.setPos(8.5, 120, 8.5);
        Content.ITEMS.forEach((name, item) -> step(failures, "use " + name, () -> {
            if (name.equals("incursion_beacon") || name.equals("door_remote")) return;
            ItemStack stack = new ItemStack(item.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.use(overworld, player, InteractionHand.MAIN_HAND);
        }));
        List<String> ids = new ArrayList<>();
        ids.addAll(List.of("antimatter_cell", "incursion_bomb", "detonator", "world_cannon", "temporal_pad", "holo_monitor",
                "matter_device", "chronite_sword", "voidforged_chestplate", "antimatter_helmet", "branch_pruner"));
        for (String id : ids) {
            step(failures, "recipe " + id, () -> {
                if (server.getRecipeManager().byKey(IncursionMod.id(id)).isEmpty()) throw new IllegalStateException("not loaded");
            });
        }
        for (String id : List.of("root", "repelled", "destroyer", "nexus", "pruner", "patchwork", "restored", "betrayer")) {
            step(failures, "advancement " + id, () -> {
                if (server.getAdvancements().getAdvancement(IncursionMod.id(id)) == null) throw new IllegalStateException("not loaded");
            });
        }
        step(failures, "incursion", () -> {
            IncursionManager.reset(server);
            if (!IncursionManager.start(server)) throw new IllegalStateException("did not start");
            IncursionManager.skip(server, 29);
            for (int i = 0; i < 1300; i++) IncursionManager.tick(server);
            IncursionManager.reset(server);
        });
        step(failures, "branches", () -> {
            Timelines t = Timelines.get(server);
            t.branches.clear();
            for (int i = 0; i < 3; i++) Timelines.force(overworld, at, "smoke test", "ci");
            if (t.branches.size() != 3) throw new IllegalStateException("branches not recorded");
            if (Timelines.prune(overworld, at, 8, player) != 3) throw new IllegalStateException("prune failed");
        });
        failures.forEach(f -> LOG.error("SMOKE FAIL {}", f));
        LOG.info(failures.isEmpty() ? "SMOKE PASS" : "SMOKE FAILED " + failures.size());
        server.halt(false);
    }

    private interface Step {
        void run() throws Exception;
    }

    private static void step(List<String> failures, String name, Step step) {
        try {
            step.run();
        } catch (Throwable e) {
            failures.add(name + ": " + e);
            LOG.error("smoke step " + name, e);
        }
    }
}
