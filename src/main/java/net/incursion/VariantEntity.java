package net.incursion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Another you. Gear and powers depend on the Earth. An emerald can win one over. */
public class VariantEntity extends Monster {
    private boolean ally;

    public VariantEntity(EntityType<? extends VariantEntity> type, Level level) {
        super(type, level);
        int earth = earthIndex(level);
        ItemStack weapon = new ItemStack(earth == 0 ? Items.BOW : earth == 1 ? Items.GOLDEN_AXE : Items.IRON_SWORD);
        setItemSlot(EquipmentSlot.MAINHAND, earth == 0 ? new ItemStack(Items.STONE_SWORD) : weapon);
    }

    private static int earthIndex(Level level) {
        for (int i = 0; i < Earths.ALL.size(); i++) {
            if (level.dimension().equals(Earths.ALL.get(i).key())) return i;
        }
        return 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                (target, level) -> !ally));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
                (target, level) -> ally && !(target instanceof VariantEntity) && !(target instanceof AgentEntity)));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() || tickCount % 40 != 0) return;
        if (!hasCustomName()) {
            Player near = level().getNearestPlayer(this, 32);
            if (near != null) {
                setCustomName(Component.literal("Variant " + near.getName().getString()));
            }
        }
        if (earthIndex(level()) == 0) heal(2); // Verdant variants regrow
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity victim) {
            int earth = earthIndex(level);
            if (earth == 1) victim.igniteForSeconds(4);
            if (earth == 2) victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 1));
        }
        return hit;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.EMERALD) || ally) return InteractionResult.PASS;
        if (!level().isClientSide()) {
            ally = true;
            setTarget((LivingEntity) null);
            setPersistenceRequired();
            stack.consume(1, player);
            player.displayClientMessage(Component.literal("This variant is now on your side"), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Ally", ally);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        ally = input.getBooleanOr("Ally", false);
    }
}
