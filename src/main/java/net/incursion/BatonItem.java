package net.incursion;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Prune Baton: a struck creature is erased from the timeline. Bosses resist. */
public class BatonItem extends Item {
    public BatonItem(Properties properties) {
        super(properties);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!(target.level() instanceof ServerLevel level) || target instanceof ServerPlayer
                || target instanceof MawEntity || target.getType() == EntityType.ENDER_DRAGON
                || target.getType() == EntityType.WITHER) {
            return;
        }
        level.sendParticles(new DustParticleOptions(0xFF9A1F, 1.6f),
                target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(),
                90, target.getBbWidth() / 2, target.getBbHeight() / 2, target.getBbWidth() / 2, 0);
        Fx.sound(level, target.getX(), target.getY(), target.getZ(), IncursionMod.JUMP_SOUND, 1f, 1.8f);
        target.discard();
        stack.hurtAndBreak(1, attacker, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }
}
