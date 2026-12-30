package net.incursion;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.GenerationStep;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class IncursionMod implements ModInitializer {
    public static final String MOD_ID = "incursion";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final List<Item> TAB_ITEMS = new ArrayList<>();

    public static final DataComponentType<GlobalPos> LINK = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE, id("link"),
            DataComponentType.<GlobalPos>builder().persistent(GlobalPos.CODEC)
                    .networkSynchronized(GlobalPos.STREAM_CODEC).build());
    public static final DataComponentType<Integer> TARGET = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE, id("target"),
            DataComponentType.<Integer>builder().persistent(com.mojang.serialization.Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final Block ANTIMATTER_ORE = block("antimatter_ore", Block::new,
            BlockBehaviour.Properties.of().strength(5f, 6f).requiresCorrectToolForDrops()
                    .lightLevel(s -> 7).sound(SoundType.DEEPSLATE));
    public static final Block BOMB = block("incursion_bomb", BombBlock::new,
            BlockBehaviour.Properties.of().strength(2f, 1200f).noOcclusion()
                    .lightLevel(s -> s.getValue(BombBlock.ARMED) ? 10 : 3).sound(SoundType.METAL));
    public static final Block CANNON = block("world_cannon", CannonBlock::new,
            BlockBehaviour.Properties.of().strength(8f, 1200f).noOcclusion()
                    .lightLevel(s -> s.getValue(CannonBlock.CHARGE) * 3).sound(SoundType.NETHERITE_BLOCK));

    public static final Block HQ_PANEL = block("hq_panel", Block::new, decor(0));
    public static final Block HQ_FLOOR = block("hq_floor", Block::new, decor(0));
    public static final Block HQ_TRIM = block("hq_trim", Block::new, decor(0));
    public static final Block HQ_LAMP = block("hq_lamp", Block::new, decor(15));
    public static final Block MONITOR = block("monitor", Block::new, decor(9));

    public static final Item BATON = item("prune_baton", BatonItem::new, new Item.Properties().durability(128));
    public static final Item SALVAGE_CORE = item("salvage_core", Item::new, new Item.Properties());
    public static final Item PAD = item("variance_pad", p -> new PadItem(p, false), new Item.Properties().stacksTo(1));
    public static final Item SALVAGE_PAD = item("salvage_pad", p -> new PadItem(p, true), new Item.Properties().stacksTo(1));

    public static final EntityType<AgentEntity> AGENT = entity("agent",
            EntityType.Builder.of(AgentEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f));
    public static final EntityType<MawEntity> MAW = entity("null_maw",
            EntityType.Builder.of(MawEntity::new, MobCategory.MONSTER).sized(3f, 3f).clientTrackingRange(10));

    public static final Block TIMELINE_BOUGH = block("timeline_bough", Block::new, decor(15));
    public static final Block KEEPER_STATUE = block("keeper_statue", StatueBlock::new,
            BlockBehaviour.Properties.of().strength(-1f, 3600000f).noOcclusion().sound(SoundType.WOOD));
    public static final Item WORLD_HEART = item("world_heart", Item::new, new Item.Properties().stacksTo(1).fireResistant());
    public static final Item VARIANT_TOKEN = item("variant_token", Item::new, new Item.Properties());
    public static final Item SHIP_KIT = item("ship_kit", Gadgets.ShipKit::new, new Item.Properties().stacksTo(1));
    public static final Item CHRONO_DIAL = item("chrono_dial", Gadgets.ChronoDial::new, new Item.Properties().stacksTo(1));
    public static final Item BADGE = item("officer_badge", Gadgets.Badge::new, new Item.Properties().stacksTo(1));
    public static final Item RESET_CHARGE = item("reset_charge", Gadgets.ResetCharge::new, new Item.Properties().stacksTo(16));
    public static final Item SCANNER = item("temporal_scanner", Gadgets.Scanner::new, new Item.Properties().stacksTo(1));

    public static final EntityType<ShipEntity> SHIP = entity("ship",
            EntityType.Builder.of(ShipEntity::new, MobCategory.MISC).sized(2.5f, 1f).clientTrackingRange(10));
    public static final EntityType<VariantEntity> VARIANT = entity("variant",
            EntityType.Builder.of(VariantEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f));
    public static final EntityType<KeeperEntity> KEEPER = entity("keeper",
            EntityType.Builder.of(KeeperEntity::new, MobCategory.MISC).sized(0.6f, 1.95f));

    public static final Item RAW_ANTIMATTER = item("raw_antimatter", Item::new, new Item.Properties());
    public static final Item ANTIMATTER_CELL = item("antimatter_cell", Item::new, new Item.Properties().stacksTo(16));
    public static final Item DETONATOR = item("detonator", DetonatorItem::new, new Item.Properties().stacksTo(1));
    public static final Item JUMPER = item("rift_jumper", JumperItem::new, new Item.Properties().stacksTo(1));

    public static final SoundEvent ALARM_SOUND = sound("alarm");
    public static final SoundEvent RUMBLE_SOUND = sound("rumble");
    public static final SoundEvent JUMP_SOUND = sound("jump");
    public static final SoundEvent CHARGE_SOUND = sound("charge");
    public static final SoundEvent FIRE_SOUND = sound("cannon_fire");
    public static final SoundEvent COLLAPSE_SOUND = sound("collapse");

    private static BlockBehaviour.Properties decor(int light) {
        return BlockBehaviour.Properties.of().strength(3f, 9f).lightLevel(s -> light).sound(SoundType.METAL);
    }

    private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
        TAB_ITEMS.add(item);
        return item;
    }

    private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory,
                               BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
        item(name, p -> new BlockItem(block, p), new Item.Properties().useBlockDescriptionPrefix());
        return block;
    }

    private static SoundEvent sound(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name),
                SoundEvent.createVariableRangeEvent(id(name)));
    }

    @Override
    public void onInitialize() {
        Config.load();
        FabricDefaultAttributeRegistry.register(AGENT, AgentEntity.attributes());
        FabricDefaultAttributeRegistry.register(MAW, MawEntity.attributes());
        Registry.register(BuiltInRegistries.FEATURE, id("headquarters"), new HqFeature());
        Registry.register(BuiltInRegistries.FEATURE, id("ruins"), new RuinFeature());
        FabricDefaultAttributeRegistry.register(SHIP, net.minecraft.world.entity.Mob.createMobAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 60));
        FabricDefaultAttributeRegistry.register(VARIANT, VariantEntity.attributes());
        FabricDefaultAttributeRegistry.register(KEEPER, KeeperEntity.attributes());
        Registry.register(BuiltInRegistries.FEATURE, id("space"), new SpaceFeature());
        Registry.register(BuiltInRegistries.FEATURE, id("times_end"), new TimesEndFeature());
        Registry.register(BuiltInRegistries.FEATURE, id("outpost"), new OutpostFeature());
        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.SURFACE_STRUCTURES,
                ResourceKey.create(Registries.PLACED_FEATURE, id("outpost")));
        ServerLivingEntityEvents.AFTER_DEATH.register(Nexus::onDeath);
        ServerTickEvents.END_SERVER_TICK.register(Nexus::tick);
        PayloadTypeRegistry.playS2C().register(SyncPayload.TYPE, SyncPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(IncursionManager::tick);

        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.incursion"))
                .icon(() -> new ItemStack(BOMB))
                .displayItems((params, out) -> TAB_ITEMS.forEach(out::accept))
                .build());

        BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), GenerationStep.Decoration.UNDERGROUND_ORES,
                ResourceKey.create(Registries.PLACED_FEATURE, id("antimatter_ore")));

        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                Commands.literal("incursion")
                        .then(Commands.literal("status").executes(c -> status(c.getSource())))
                        .then(Commands.literal("start")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(c -> {
                                    boolean ok = IncursionManager.start(c.getSource().getServer());
                                    reply(c.getSource(), ok ? "Incursion started"
                                            : "Cannot start: one is running, or nothing is left. Try /incursion reset");
                                    return ok ? 1 : 0;
                                }))
                        .then(Commands.literal("skip")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("minutes", IntegerArgumentType.integer(1))
                                        .executes(c -> {
                                            IncursionState s = IncursionState.get(c.getSource().getServer());
                                            if (s.earth < 0) {
                                                reply(c.getSource(), "No incursion running");
                                                return 0;
                                            }
                                            int ticks = IntegerArgumentType.getInteger(c, "minutes") * 1200;
                                            s.ticksLeft = Math.max(20, s.ticksLeft - ticks);
                                            s.ticksLeft -= s.ticksLeft % 20;
                                            s.setDirty();
                                            return status(c.getSource());
                                        })))
                        .then(Commands.literal("reset")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(c -> {
                                    IncursionManager.reset(c.getSource().getServer());
                                    reply(c.getSource(), "All universes restored");
                                    return 1;
                                }))));
    }

    private static int status(CommandSourceStack source) {
        IncursionState s = IncursionState.get(source.getServer());
        reply(source, s.earth < 0
                ? (s.primeLost ? "Earth Prime was lost" : "No incursion")
                : Earths.ALL.get(s.earth).title() + " collides in " + IncursionManager.clock(s.ticksLeft));
        return 1;
    }

    private static void reply(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }
}
