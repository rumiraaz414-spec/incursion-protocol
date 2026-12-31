package net.incursion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** The Keeper: the variant of you who holds every timeline up from inside the tree. */
public class KeeperEntity extends PathfinderMob {
    public KeeperEntity(EntityType<? extends KeeperEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes()
                .add(Attributes.MAX_HEALTH, 300)
                .add(Attributes.MOVEMENT_SPEED, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 12f));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide) {
            player.displayClientMessage(Component.literal("\"I ran once. Now I hold them all.\""), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            level.setBlockAndUpdate(blockPosition(), IncursionMod.STATUE.get().defaultBlockState());
            IncursionState s = IncursionState.get(level.getServer());
            s.heartless = true;
            s.idleTicks = 0;
            s.setDirty();
            level.getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal("The timelines are dying. Return the World Heart to the statue."), false);
            Story.cinematic(level.getServer(), "THE TREE WITHERS", "Return the World Heart to the statue", 0xFF2448);
            Story.award(level.getServer(), "betrayer");
            discard();
        }
    }
}
