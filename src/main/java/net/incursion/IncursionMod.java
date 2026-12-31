package net.incursion;

import net.minecraft.commands.Commands;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Mod(IncursionMod.ID)
public class IncursionMod {
    public static final String ID = "incursion";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, ID);
    static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final List<RegistryObject<Item>> TAB_ITEMS = new ArrayList<>();

    public static final RegistryObject<Block> ANTIMATTER_ORE = block("antimatter_ore", () -> new Block(
            BlockBehaviour.Properties.of().strength(5f, 6f).requiresCorrectToolForDrops().lightLevel(s -> 7).sound(SoundType.DEEPSLATE)));
    public static final RegistryObject<Block> BOMB = block("incursion_bomb", () -> new Machines.Bomb(
            BlockBehaviour.Properties.of().strength(2f, 1200f).noOcclusion().lightLevel(s -> s.getValue(Machines.Bomb.ARMED) ? 10 : 3).sound(SoundType.METAL)));
    public static final RegistryObject<Block> CANNON = block("world_cannon", () -> new Machines.Cannon(
            BlockBehaviour.Properties.of().strength(8f, 1200f).noOcclusion().lightLevel(s -> s.getValue(Machines.Cannon.CHARGE) * 3).sound(SoundType.NETHERITE_BLOCK)));
    public static final RegistryObject<Block> REFINERY = block("antimatter_refinery", () -> new Machines.Refinery(
            BlockBehaviour.Properties.of().strength(4f, 9f).noOcclusion().lightLevel(s -> 9).sound(SoundType.METAL)));
    public static final RegistryObject<Block> TANK = block("containment_tank", () -> new Machines.Tank(
            BlockBehaviour.Properties.of().strength(4f, 1200f).noOcclusion().lightLevel(s -> s.getValue(Machines.Tank.FILL) * 3).sound(SoundType.GLASS)));
    public static final RegistryObject<Block> TERMINAL = block("terminal", () -> new Machines.Terminal(decor(8).noOcclusion()));
    public static final RegistryObject<Block> STATUE = block("keeper_statue", () -> new Machines.Statue(
            BlockBehaviour.Properties.of().strength(-1f, 3600000f).noOcclusion().sound(SoundType.WOOD)));
    public static final RegistryObject<Block> HQ_PANEL = block("hq_panel", () -> new Block(decor(0)));
    public static final RegistryObject<Block> HQ_FLOOR = block("hq_floor", () -> new Block(decor(0)));
    public static final RegistryObject<Block> HQ_TRIM = block("hq_trim", () -> new Block(decor(0)));
    public static final RegistryObject<Block> HQ_LAMP = block("hq_lamp", () -> new Block(decor(15)));
    public static final RegistryObject<Block> MONITOR = block("monitor", () -> new Block(decor(9)));
    public static final RegistryObject<Block> PIPE = block("conduit", () -> new Block(decor(5)));
    public static final RegistryObject<Block> TRANSIT = block("transit_pad", () -> new Machines.Transit(decor(10)));
    public static final RegistryObject<Block> BOUGH = block("timeline_bough", () -> new Block(decor(15)));
    public static final RegistryObject<Block> VERDANT_ORE = block("verdant_bloom_ore", () -> new Block(decor(6).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> ASHEN_ORE = block("ember_iron_ore", () -> new Block(decor(6).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> FROST_ORE = block("rime_crystal_ore", () -> new Block(decor(6).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> MONOLITH = block("first_monolith", () -> new Block(decor(12)));

    public static final RegistryObject<Item> RAW_ANTIMATTER = simple("raw_antimatter");
    public static final RegistryObject<Item> ANTIMATTER_CELL = simple("antimatter_cell");
    public static final RegistryObject<Item> SALVAGE_CORE = simple("salvage_core");
    public static final RegistryObject<Item> VARIANT_TOKEN = simple("variant_token");
    public static final RegistryObject<Item> VERDANT_BLOOM = simple("verdant_bloom");
    public static final RegistryObject<Item> EMBER_IRON = simple("ember_iron");
    public static final RegistryObject<Item> RIME_CRYSTAL = simple("rime_crystal");
    public static final RegistryObject<Item> WORLD_HEART = item("world_heart", () -> new Arms.Heart(one().fireResistant()));
    public static final RegistryObject<Item> DETONATOR = item("detonator", () -> new Gadgets.Detonator(one()));
    public static final RegistryObject<Item> TEMPAD = item("temporal_pad", () -> new Gadgets.TemPad(one(), false));
    public static final RegistryObject<Item> SALVAGE_PAD = item("salvage_pad", () -> new Gadgets.TemPad(one(), true));
    public static final RegistryObject<Item> BATON = item("prune_baton", () -> new Gadgets.Baton(new Item.Properties().durability(128)));
    public static final RegistryObject<Item> SHIP_KIT = item("ship_kit", () -> new Gadgets.ShipKit(one()));
    public static final RegistryObject<Item> BADGE = item("officer_badge", () -> new Gadgets.Badge(one()));
    public static final RegistryObject<Item> RESET_CHARGE = item("reset_charge", () -> new Gadgets.ResetCharge(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> SCANNER = item("temporal_scanner", () -> new Gadgets.Scanner(one()));
    public static final RegistryObject<Item> HELMET = armor("variance_cap", ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> CHEST = armor("variance_jacket", ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> LEGS = armor("variance_trousers", ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> BOOTS = armor("variance_boots", ArmorItem.Type.BOOTS);

    public static final RegistryObject<EntityType<AgentEntity>> AGENT = entity("agent",
            EntityType.Builder.of(AgentEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f));
    public static final RegistryObject<EntityType<VariantEntity>> VARIANT = entity("variant",
            EntityType.Builder.of(VariantEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f));
    public static final RegistryObject<EntityType<KeeperEntity>> KEEPER = entity("keeper",
            EntityType.Builder.of(KeeperEntity::new, MobCategory.MISC).sized(0.6f, 1.95f));
    public static final RegistryObject<EntityType<MawEntity>> MAW = entity("null_maw",
            EntityType.Builder.of(MawEntity::new, MobCategory.MONSTER).sized(3f, 3f).clientTrackingRange(10));
    public static final RegistryObject<EntityType<ShipEntity>> SHIP = entity("ship",
            EntityType.Builder.of(ShipEntity::new, MobCategory.MISC).sized(2.5f, 1f).clientTrackingRange(10));
    public static final RegistryObject<EntityType<PortalEntity>> PORTAL = entity("time_portal",
            EntityType.Builder.<PortalEntity>of(PortalEntity::new, MobCategory.MISC).sized(1.6f, 2.8f).updateInterval(2));
    public static final RegistryObject<EntityType<BeamEntity>> BEAM = entity("energy_beam",
            EntityType.Builder.<BeamEntity>of(BeamEntity::new, MobCategory.MISC).sized(1f, 1f).clientTrackingRange(16));

    public static final RegistryObject<BlockEntityType<Machines.RefineryEntity>> REFINERY_BE = BLOCK_ENTITIES.register(
            "antimatter_refinery", () -> BlockEntityType.Builder.of(Machines.RefineryEntity::new, REFINERY.get()).build(null));

    public static final RegistryObject<SoundEvent> ALARM = sound("alarm");
    public static final RegistryObject<SoundEvent> RUMBLE = sound("rumble");
    public static final RegistryObject<SoundEvent> JUMP = sound("jump");
    public static final RegistryObject<SoundEvent> CHARGE = sound("charge");
    public static final RegistryObject<SoundEvent> FIRE = sound("cannon_fire");
    public static final RegistryObject<SoundEvent> COLLAPSE = sound("collapse");
    public static final List<RegistryObject<SoundEvent>> AMBIENT = List.of(sound("ambient_headquarters"),
            sound("ambient_hollow"), sound("ambient_space"), sound("ambient_times_end"));

    static {
        feature("headquarters", HqFeature::new);
        feature("ruins", RuinFeature::new);
        feature("space", SpaceFeature::new);
        feature("times_end", TimesEndFeature::new);
        feature("outpost", OutpostFeature::new);
    }

    public IncursionMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        Content.init();
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.incursion"))
                .icon(() -> new ItemStack(BOMB.get()))
                .displayItems((params, out) -> TAB_ITEMS.forEach(i -> out.accept(i.get())))
                .build());
        for (DeferredRegister<?> r : List.of(BLOCKS, ITEMS, ENTITIES, SOUNDS, FEATURES, BLOCK_ENTITIES, PARTICLES, TABS)) {
            r.register(bus);
        }
        bus.addListener(this::attributes);
        Config.load();
        Net.register();
        MinecraftForge.EVENT_BUS.addListener(this::serverTick);
        MinecraftForge.EVENT_BUS.addListener(this::death);
        MinecraftForge.EVENT_BUS.addListener(this::broke);
        MinecraftForge.EVENT_BUS.addListener(this::commands);
        MinecraftForge.EVENT_BUS.addListener(this::living);
        MinecraftForge.EVENT_BUS.addListener(this::arrived);
        if (System.getenv("INCURSION_SMOKE") != null) MinecraftForge.EVENT_BUS.addListener(SmokeTest::run);
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }

    private static BlockBehaviour.Properties decor(int light) {
        return BlockBehaviour.Properties.of().strength(3f, 9f).lightLevel(s -> light).sound(SoundType.METAL);
    }

    private static Item.Properties one() {
        return new Item.Properties().stacksTo(1);
    }

    static RegistryObject<Item> item(String name, Supplier<Item> supplier) {
        RegistryObject<Item> r = ITEMS.register(name, supplier);
        TAB_ITEMS.add(r);
        return r;
    }

    private static RegistryObject<Item> simple(String name) {
        return item(name, () -> new Item(new Item.Properties()));
    }

    private static RegistryObject<Item> armor(String name, ArmorItem.Type type) {
        return item(name, () -> new ArmorItem(Gadgets.Uniform.INSTANCE, type, new Item.Properties()));
    }

    static RegistryObject<Block> block(String name, Supplier<Block> supplier) {
        RegistryObject<Block> r = BLOCKS.register(name, supplier);
        item(name, () -> new BlockItem(r.get(), new Item.Properties()));
        return r;
    }

    static <T extends net.minecraft.world.entity.Entity> RegistryObject<EntityType<T>> entity(String name, EntityType.Builder<T> builder) {
        return ENTITIES.register(name, () -> builder.build(name));
    }

    static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id(name)));
    }

    private static void feature(String name, Supplier<Feature<NoneFeatureConfiguration>> supplier) {
        FEATURES.register(name, supplier);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(AGENT.get(), AgentEntity.attributes().build());
        event.put(VARIANT.get(), VariantEntity.attributes().build());
        event.put(KEEPER.get(), KeeperEntity.attributes().build());
        event.put(MAW.get(), MawEntity.attributes().build());
        Content.BEASTS.forEach((kind, type) -> event.put(type.get(), Beast.attributes(kind).build()));
        event.put(SHIP.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).build());
    }

    private void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            IncursionManager.tick(event.getServer());
            Nexus.tick(event.getServer());
            Timelines.tick(event.getServer());
            Effects.record(event.getServer());
            Spawner.tick(event.getServer());
        }
    }

    private void death(LivingDeathEvent event) {
        Nexus.onDeath(event.getEntity(), event.getSource());
    }

    private void broke(BlockEvent.BreakEvent event) {
        Nexus.onBreak(event.getPlayer(), event.getState());
        Timelines.onBreak(event.getPlayer(), event.getState(), event.getPos());
    }

    private void living(net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent event) {
        Effects.stasisTick(event.getEntity());
    }

    private void arrived(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) Story.arrived(p);
    }

    private void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("incursion")
                .then(Commands.literal("status").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal(IncursionManager.status(c.getSource().getServer())), false);
                    return 1;
                }))
                .then(Commands.literal("start").requires(s -> s.hasPermission(2))
                        .executes(c -> IncursionManager.start(c.getSource().getServer()) ? 1 : 0))
                .then(Commands.literal("skip").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1)).executes(c -> {
                            IncursionManager.skip(c.getSource().getServer(), IntegerArgumentType.getInteger(c, "minutes"));
                            return 1;
                        })))
                .then(Commands.literal("branch").requires(s -> s.hasPermission(2)).executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    Timelines.force(p.serverLevel(), p.blockPosition(), "Command", p.getGameProfile().getName());
                    return 1;
                }))
                .then(Commands.literal("timeline").executes(c -> {
                    Timelines.open(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2)).executes(c -> {
                    IncursionManager.reset(c.getSource().getServer());
                    return 1;
                })));
    }
}
