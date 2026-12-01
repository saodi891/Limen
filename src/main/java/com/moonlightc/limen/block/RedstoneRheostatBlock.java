package com.moonlightc.limen.block;

import com.moonlightc.limen.inventory.RedstoneRheostatMenu;
import com.moonlightc.limen.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/**
 * A repeater-like directional redstone device with an adjustable output strength.
 *
 * <p>It has no delay or side-locking behavior: any positive signal on the rear input
 * immediately enables the configured output strength in front.</p>
 */
public final class RedstoneRheostatBlock extends HorizontalDirectionalBlock {
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 15);
    public static final BooleanProperty POWERED = BooleanProperty.create("powered");
    private static final Component TITLE = Component.translatable("container.limen.redstone_rheostat");
    private static final VoxelShape NORTH_SOUTH_SHAPE = createShape(false);
    private static final VoxelShape EAST_WEST_SHAPE = createShape(true);
    // The four raised torch groups are visual details only. Keep physical
    // collision on the single base plate.
    private static final VoxelShape COLLISION_SHAPE = Block.box(0, 0, 0, 16, 2, 16);

    public RedstoneRheostatBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LEVEL, 0)
                .setValue(POWERED, false));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                BlockPos neighborPos, boolean moving) {
        if (!level.isClientSide) {
            this.refreshInput(state, level, pos);
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!level.isClientSide && !oldState.is(this)) {
            this.refreshInput(state, level, pos);
        }
    }

    private void refreshInput(BlockState state, Level level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos inputPos = pos.relative(facing);
        BlockState sourceState = level.getBlockState(inputPos);
        // Match vanilla diodes: FACING points toward the input block, and is also
        // the direction passed when querying that block's signal.
        int signal = level.getSignal(inputPos, facing);
        if (sourceState.is(Blocks.REDSTONE_WIRE)) {
            signal = Math.max(signal, sourceState.getValue(RedStoneWireBlock.POWER));
        }
        boolean powered = signal > 0;
        if (state.getValue(POWERED) != powered) {
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_ALL);
        }
    }

    /**
     * Re-checks the input and notifies adjacent redstone components on the output
     * side. The output block is physically at FACING's opposite.
     */
    public void recheckInputAndOutput(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(this)) {
            return;
        }
        this.refreshInput(state, level, pos);
        BlockState updatedState = level.getBlockState(pos);
        level.updateNeighborsAt(pos, this);
        level.updateNeighborsAt(pos.relative(updatedState.getValue(FACING).getOpposite()), this);
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        // Vanilla's signal-query direction points from this block toward the
        // receiving block's opposite face, so FACING outputs to FACING.opposite().
        if (direction != state.getValue(FACING) || !state.getValue(POWERED)) {
            return 0;
        }
        return Mth.clamp(state.getValue(LEVEL), 0, 15);
    }

    @Override
    public int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return this.getSignal(state, level, pos, direction);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeForFacing(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return COLLISION_SHAPE;
    }

    private static VoxelShape shapeForFacing(BlockState state) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z
                ? NORTH_SOUTH_SHAPE
                : EAST_WEST_SHAPE;
    }

    /**
     * Mirrors the model's base and four raised torch details. Each raised detail
     * is made from the same two intersecting cuboids used by the block model.
     */
    private static VoxelShape createShape(boolean rotateToEastWest) {
        VoxelShape shape = Block.box(0, 0, 0, 16, 2, 16);
        for (int z = 0; z < 16; z += 4) {
            shape = Shapes.or(shape, modelBox(6, 2, z + 1, 10, 8, z + 3, rotateToEastWest));
            shape = Shapes.or(shape, modelBox(7, 2, z, 9, 8, z + 4, rotateToEastWest));
        }
        return shape;
    }

    private static VoxelShape modelBox(double x1, double y1, double z1,
                                       double x2, double y2, double z2,
                                       boolean rotateToEastWest) {
        return rotateToEastWest
                ? Block.box(z1, y1, x1, z2, y2, x2)
                : Block.box(x1, y1, z1, x2, y2, z2);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            MenuProvider provider = this.getMenuProvider(state, level, pos);
            if (provider != null) {
                NetworkHooks.openScreen(serverPlayer, provider, pos);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        return new SimpleMenuProvider((containerId, inventory, player) ->
                new RedstoneRheostatMenu(containerId, inventory,
                        net.minecraft.world.inventory.ContainerLevelAccess.create(level, pos)), TITLE);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LEVEL, POWERED);
    }
}
