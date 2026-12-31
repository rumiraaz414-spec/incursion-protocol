package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.ForgeTier;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The bulk of the mod's resources, gear, devices, blocks and creatures. */
public final class Content {
    public static final Map<String, RegistryObject<Item>> ITEMS = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Block>> BLOCKS = new LinkedHashMap<>();
    public static final Map<BeastKind, RegistryObject<EntityType<Beast>>> BEASTS = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<SimpleParticleType>> PARTICLES = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<SoundEvent>> MUSIC = new LinkedHashMap<>();
    public static RegistryObject<EntityType<GrenadeEntity>> THROWN;

    public static final String[] MATERIALS = {"raw_chronite", "chronite_ingot", "chronite_nugget", "temporal_circuit",
            "flux_coil", "antimatter_dust", "stabilizer_core", "void_scrap", "void_alloy", "rift_shard", "timeline_thread",
            "anomaly_residue", "maw_essence", "drone_chip", "agent_insignia", "raptor_claw", "golem_core", "wraith_ash",
            "stalker_fang", "branch_sap", "phase_crystal", "paradox_pearl", "keeper_thread", "pulse_bolt"};
    public static final String[] TRACKS = {"earth_verdant", "earth_ashen", "earth_frost", "headquarters", "hollow",
            "space", "times_end", "primordial", "branch", "patchwork", "incursion"};
    public static final String[] PARTICLE_NAMES = {"chrono_spark", "rift_shard", "prune_ember", "void_smoke",
            "antimatter_mote", "heart_glow", "timeline_thread"};

    private Content() {}

    public static Item get(String name) {
        return ITEMS.get(name).get();
    }

    public static Block block(String name) {
        return BLOCKS.get(name).get();
    }

    public static SimpleParticleType particle(String name) {
        return PARTICLES.get(name).get();
    }

    private static void item(String name, java.util.function.Supplier<Item> supplier) {
        ITEMS.put(name, IncursionMod.item(name, supplier));
    }

    private static void cube(String name, BlockBehaviour.Properties props) {
        BLOCKS.put(name, IncursionMod.block(name, () -> new Block(props)));
    }

    private static BlockBehaviour.Properties stone(float strength, int light) {
        return BlockBehaviour.Properties.of().strength(strength, strength * 2).requiresCorrectToolForDrops()
                .lightLevel(s -> light).sound(SoundType.STONE);
    }

    static void init() {
        for (String m : MATERIALS) item(m, () -> new Item(new Item.Properties()));

        food("ration_pack", 6, 0.8f);
        food("chrono_fruit", 4, 0.6f);
        food("raptor_meat", 3, 0.3f);
        food("cooked_raptor_meat", 9, 0.9f);

        for (Device.Kind kind : Device.Kind.values()) {
            String id = kind.name().toLowerCase(java.util.Locale.ROOT);
            item(id, () -> new Device(kind, new Item.Properties().stacksTo(kind.consumed ? 16 : 1)));
        }

        Tier chronite = new ForgeTier(3, 900, 8f, 3f, 18, BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(get("chronite_ingot")));
        Tier voidforged = new ForgeTier(4, 2200, 10f, 4f, 22, BlockTags.NEEDS_DIAMOND_TOOL, () -> Ingredient.of(get("void_alloy")));
        tools("chronite", chronite);
        tools("voidforged", voidforged);
        item("chrono_staff", () -> new Arms.Staff(new Item.Properties().durability(600)));
        item("pulse_carbine", () -> new Arms.Carbine(new Item.Properties().durability(900)));
        item("void_blade", () -> new Arms.VoidBlade(voidforged, new Item.Properties().fireResistant()));
        item("entropy_edge", () -> new SwordItem(voidforged, 7, -2.2f, new Item.Properties().fireResistant()));

        for (Armor material : Armor.values()) {
            for (ArmorItem.Type type : ArmorItem.Type.values()) {
                String piece = switch (type) {
                    case HELMET -> "helmet";
                    case CHESTPLATE -> "chestplate";
                    case LEGGINGS -> "leggings";
                    case BOOTS -> "boots";
                };
                item(material.id + "_" + piece, () -> new ArmorItem(material, type, new Item.Properties()));
            }
        }

        cube("chronite_ore", stone(3f, 4));
        cube("deepslate_chronite_ore", stone(4.5f, 4));
        cube("chronite_block", stone(5f, 6));
        cube("void_alloy_block", stone(8f, 3));
        cube("antimatter_block", stone(5f, 12));
        cube("anomaly_crystal", BlockBehaviour.Properties.of().strength(1.5f).lightLevel(s -> 13).sound(SoundType.AMETHYST));
        cube("citadel_bricks", stone(3f, 0));
        cube("citadel_tiles", stone(3f, 0));
        cube("citadel_lantern", stone(2f, 15));
        cube("wreck_plating", stone(4f, 0));
        cube("ashen_sand", BlockBehaviour.Properties.of().strength(0.6f).sound(SoundType.SAND));
        BLOCKS.put("rift_glass", IncursionMod.block("rift_glass", () -> new net.minecraft.world.level.block.GlassBlock(
                BlockBehaviour.Properties.of().strength(1f).lightLevel(s -> 8).sound(SoundType.GLASS).noOcclusion()
                        .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false))));
        special("timeline_console", Use.CONSOLE, 10);
        special("branch_stabilizer", Use.STABILIZER, 9);
        special("checkpoint_gate", Use.GATE, 6);
        special("interrogation_chair", Use.CHAIR, 0);

        for (String p : PARTICLE_NAMES) {
            PARTICLES.put(p, IncursionMod.PARTICLES.register(p, () -> new SimpleParticleType(false)));
        }
        for (String t : TRACKS) MUSIC.put(t, IncursionMod.sound("music_" + t));

        for (BeastKind kind : BeastKind.values()) {
            String id = kind.id();
            RegistryObject<EntityType<Beast>> type = IncursionMod.entity(id, EntityType.Builder.of(Beast::new,
                    kind.passive ? MobCategory.CREATURE : MobCategory.MONSTER).sized(kind.width, kind.height).clientTrackingRange(10));
            BEASTS.put(kind, type);
            item(id + "_spawn_egg", () -> new ForgeSpawnEggItem(type, kind.primary, kind.secondary, new Item.Properties()));
        }
        THROWN = IncursionMod.entity("thrown_charge", EntityType.Builder.<GrenadeEntity>of(GrenadeEntity::new, MobCategory.MISC)
                .sized(0.3f, 0.3f).clientTrackingRange(8).updateInterval(2));
    }

    private static void food(String name, int nutrition, float saturation) {
        item(name, () -> new Item(new Item.Properties().food(
                new FoodProperties.Builder().nutrition(nutrition).saturationMod(saturation).build())));
    }

    private static void tools(String name, Tier tier) {
        item(name + "_sword", () -> new SwordItem(tier, 3, -2.4f, new Item.Properties()));
        item(name + "_pickaxe", () -> new PickaxeItem(tier, 1, -2.8f, new Item.Properties()));
        item(name + "_axe", () -> new AxeItem(tier, 5f, -3f, new Item.Properties()));
        item(name + "_shovel", () -> new ShovelItem(tier, 1.5f, -3f, new Item.Properties()));
        item(name + "_hoe", () -> new HoeItem(tier, -3, 0f, new Item.Properties()));
    }

    public enum Armor implements ArmorMaterial {
        CHRONITE("chronite", 33, new int[]{3, 6, 8, 3}, 2f),
        VOIDFORGED("voidforged", 40, new int[]{3, 6, 8, 3}, 3f),
        ANTIMATTER("antimatter", 45, new int[]{4, 7, 9, 4}, 4f);

        public final String id;
        private final int durability;
        private final int[] defense;
        private final float toughness;

        Armor(String id, int durability, int[] defense, float toughness) {
            this.id = id;
            this.durability = durability;
            this.defense = defense;
            this.toughness = toughness;
        }

        public int getDurabilityForType(ArmorItem.Type type) { return durability * 12; }
        public int getDefenseForType(ArmorItem.Type type) {
            return defense[switch (type) { case BOOTS -> 0; case LEGGINGS -> 1; case CHESTPLATE -> 2; case HELMET -> 3; }];
        }
        public int getEnchantmentValue() { return 18; }
        public SoundEvent getEquipSound() { return net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE; }
        public Ingredient getRepairIngredient() {
            return Ingredient.of(get(this == CHRONITE ? "chronite_ingot" : this == VOIDFORGED ? "void_alloy" : "stabilizer_core"));
        }
        public String getName() { return "incursion:" + id; }
        public float getToughness() { return toughness; }
        public float getKnockbackResistance() { return 0.1f; }
    }

    private enum Use { CONSOLE, STABILIZER, GATE, CHAIR }

    private static void special(String name, Use use, int light) {
        BLOCKS.put(name, IncursionMod.block(name, () -> new Block(BlockBehaviour.Properties.of().strength(3f, 9f)
                .lightLevel(s -> light).sound(SoundType.METAL).noOcclusion()) {
            @Override
            public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
                if (player instanceof ServerPlayer p && level instanceof ServerLevel server) interact(use, server, pos, p);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }));
    }

    private static void interact(Use use, ServerLevel level, BlockPos pos, ServerPlayer p) {
        switch (use) {
            case CONSOLE -> Timelines.open(p);
            case STABILIZER -> {
                int pruned = Timelines.prune(level, pos, 64, p);
                p.displayClientMessage(Component.literal(pruned > 0 ? "Stabilizer pruned " + pruned + " branch(es)"
                        : "Timeline is stable within 64 blocks"), true);
            }
            case GATE -> {
                if (Nexus.rank(p) < 0 && !p.isCreative()) {
                    p.displayClientMessage(Component.literal("ACCESS DENIED. Agency personnel only."), true);
                    Fx.sound(level, pos.getX(), pos.getY(), pos.getZ(), IncursionMod.ALARM.get(), 0.4f, 1.8f);
                    return;
                }
                var dir = p.getDirection();
                BlockPos to = pos.relative(dir, 2);
                p.teleportTo(to.getX() + 0.5, pos.getY(), to.getZ() + 0.5);
                Fx.spawn(level, particle("chrono_spark"), to.getX() + 0.5, pos.getY() + 1, to.getZ() + 0.5, 30, 0.4, 0.05);
            }
            case CHAIR -> {
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60));
                if (Nexus.rank(p) >= 1 && Nexus.pardon(p)) {
                    p.sendSystemMessage(Component.literal("Statement recorded. Your nexus record is closed."));
                } else {
                    p.sendSystemMessage(Component.literal("Interrogation log: " + Nexus.record(p)));
                }
            }
        }
    }
}
