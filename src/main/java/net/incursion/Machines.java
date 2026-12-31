package net.incursion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Every block that does something when used. */
public final class Machines {
    private Machines() {}

    private static void say(Player p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }

    public static class Bomb extends Block {
        public static final BooleanProperty ARMED = BlockStateProperties.LIT;

        public Bomb(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(ARMED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(ARMED);
        }

        @Override
        public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return Block.box(2, 0, 2, 14, 15, 14);
        }
    }

    public static class Cannon extends Block {
        public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 4);

        public Cannon(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(CHARGE, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(CHARGE);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            int charge = state.getValue(CHARGE);
            if (stack.is(IncursionMod.ANTIMATTER_CELL.get()) && charge < 4) {
                server.setBlock(pos, state.setValue(CHARGE, charge + 1), 3);
                stack.shrink(1);
                Fx.sound(server, pos.getX(), pos.getY(), pos.getZ(), IncursionMod.CHARGE.get(), 2f, 0.7f + charge * 0.2f);
                say(player, "Cannon charge " + (charge + 1) + "/4");
                return InteractionResult.SUCCESS;
            }
            IncursionState s = IncursionState.get(server.getServer());
            String problem = !level.dimension().equals(Level.OVERWORLD) ? "World Cannons only work on Earth Prime"
                    : charge < 4 ? "Needs " + (4 - charge) + " more Antimatter Cells"
                    : !server.canSeeSky(pos.above()) ? "The barrel needs open sky"
                    : s.earth < 0 ? "No incursion to repel"
                    : !IncursionManager.cannonReady(s) ? "Too far to hit. Wait for the cannon window" : null;
            if (problem != null) {
                say(player, problem);
                return InteractionResult.SUCCESS;
            }
            server.setBlock(pos, state.setValue(CHARGE, 0), 3);
            BeamEntity.spawn(server, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5, BeamEntity.CANNON);
            Fx.sound(server, pos.getX(), pos.getY(), pos.getZ(), IncursionMod.FIRE.get(), 8f, 1f);
            IncursionManager.repel(server.getServer());
            return InteractionResult.SUCCESS;
        }
    }

    /** Feed it raw antimatter; a minute later each one comes out as a cell. */
    public static class Refinery extends BaseEntityBlock {
        public Refinery(Properties p) {
            super(p);
        }

        @Override
        public RenderShape getRenderShape(BlockState s) {
            return RenderShape.MODEL;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new RefineryEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return level.isClientSide ? null : createTickerHelper(type, IncursionMod.REFINERY_BE.get(), RefineryEntity::tick);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide || !(level.getBlockEntity(pos) instanceof RefineryEntity machine)) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            if (stack.is(IncursionMod.RAW_ANTIMATTER.get())) {
                machine.input++;
                stack.shrink(1);
            } else if (machine.output > 0) {
                Block.popResource(level, pos.above(), new ItemStack(IncursionMod.ANTIMATTER_CELL.get(), machine.output));
                machine.output = 0;
            }
            machine.setChanged();
            say(player, "Queued " + machine.input + "  Ready " + machine.output + "  " + machine.progress / 12 + "%");
            return InteractionResult.SUCCESS;
        }
    }

    public static class RefineryEntity extends BlockEntity {
        int input, output, progress;

        public RefineryEntity(BlockPos pos, BlockState state) {
            super(IncursionMod.REFINERY_BE.get(), pos, state);
        }

        static void tick(Level level, BlockPos pos, BlockState state, RefineryEntity machine) {
            if (machine.input <= 0 || machine.output >= 16) return;
            if (++machine.progress >= 1200) {
                machine.progress = 0;
                machine.input--;
                machine.output++;
            }
            if (machine.progress % 5 == 0 && level instanceof ServerLevel server) {
                Fx.spawn(server, Fx.dust(0x9B4DFF, 1.2f), pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.2, 0);
            }
            machine.setChanged();
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putInt("input", input);
            tag.putInt("output", output);
            tag.putInt("progress", progress);
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            input = tag.getInt("input");
            output = tag.getInt("output");
            progress = tag.getInt("progress");
        }
    }

    /** Safe storage for up to four cells. Blast proof. */
    public static class Tank extends Block {
        public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 4);

        public Tank(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FILL, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FILL);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            ItemStack stack = player.getItemInHand(hand);
            int fill = state.getValue(FILL);
            if (stack.is(IncursionMod.ANTIMATTER_CELL.get()) && fill < 4) {
                stack.shrink(1);
                level.setBlock(pos, state.setValue(FILL, fill + 1), 3);
            } else if (fill > 0) {
                Block.popResource(level, pos.above(), new ItemStack(IncursionMod.ANTIMATTER_CELL.get()));
                level.setBlock(pos, state.setValue(FILL, fill - 1), 3);
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Agency computer: reports the state of the timelines. */
    public static class Terminal extends Block {
        public Terminal(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level instanceof ServerLevel server) {
                IncursionState s = IncursionState.get(server.getServer());
                player.sendSystemMessage(Component.literal("== TIMELINE MONITOR =="));
                for (int i = 0; i < Realms.EARTHS.size(); i++) {
                    player.sendSystemMessage(Component.literal(Realms.EARTH_NAMES[i] + ": "
                            + (s.isDestroyed(i) ? "DESTROYED" : s.earth == i ? "COLLIDING" : "stable")));
                }
                player.sendSystemMessage(Component.literal(IncursionManager.status(server.getServer())));
                player.sendSystemMessage(Component.literal("Keeper: " + (s.heartless ? "SILENT" : "holding")));
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Transit system: step on and use to ride 64 blocks the way you face. */
    public static class Transit extends Block {
        public Transit(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (level instanceof ServerLevel server) {
                var dir = player.getDirection();
                BlockPos to = pos.relative(dir, 64);
                server.getChunk(to);
                Fx.jump(server, player.getX(), player.getY(), player.getZ());
                player.teleportTo(to.getX() + 0.5, to.getY() + 1, to.getZ() + 0.5);
                Fx.jump(server, to.getX() + 0.5, to.getY() + 1, to.getZ() + 0.5);
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static class Statue extends Block {
        public Statue(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.is(IncursionMod.WORLD_HEART.get())) return InteractionResult.PASS;
            if (level instanceof ServerLevel server) {
                stack.shrink(1);
                server.removeBlock(pos, false);
                KeeperEntity keeper = IncursionMod.KEEPER.get().create(server);
                if (keeper != null) {
                    keeper.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                    server.addFreshEntity(keeper);
                }
                IncursionState.get(server.getServer()).heartless = false;
                IncursionManager.reset(server.getServer());
                Fx.cataclysm(server, pos.getX(), pos.getY(), pos.getZ());
                Story.cinematic(server.getServer(), "THE KEEPER WAKES", "Every timeline is restored", 0x3FE0C5);
                Story.award(server.getServer(), "restored");
                server.getServer().getPlayerList().broadcastSystemMessage(
                        Component.literal("The Keeper wakes. Every timeline is restored, and he trusts you."), false);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
