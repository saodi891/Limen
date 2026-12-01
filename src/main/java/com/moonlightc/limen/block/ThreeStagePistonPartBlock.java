package com.moonlightc.limen.block;

import com.moonlightc.limen.block.entity.ThreeStagePistonBlockEntity;
import com.moonlightc.limen.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Shared behavior for the non-item piston head and telescoping arm blocks. */
public abstract class ThreeStagePistonPartBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    protected ThreeStagePistonPartBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            destroyConnectedBase(level, pos, state.getValue(FACING), !player.isCreative(), player);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock())) {
            destroyConnectedBase(level, pos, state.getValue(FACING), true, null);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    private static void destroyConnectedBase(Level level, BlockPos partPos, Direction facing,
                                             boolean drop, Player player) {
        for (int distance = 1; distance <= 3; distance++) {
            BlockPos basePos = partPos.relative(facing.getOpposite(), distance);
            BlockState baseState = level.getBlockState(basePos);
            if (!baseState.is(ModBlocks.THREE_STAGE_PISTON.get())
                    || baseState.getValue(ThreeStagePistonBlock.FACING) != facing) {
                continue;
            }
            if (level.getBlockEntity(basePos) instanceof ThreeStagePistonBlockEntity piston
                    && piston.isUpdatingStructure()) {
                return;
            }
            level.destroyBlock(basePos, drop, player);
            return;
        }
    }

    protected static VoxelShape shaftShape(Direction facing) {
        return switch (facing.getAxis()) {
            case X -> Block.box(0.0D, 6.0D, 6.0D, 16.0D, 10.0D, 10.0D);
            case Y -> Block.box(6.0D, 0.0D, 6.0D, 10.0D, 16.0D, 10.0D);
            case Z -> Block.box(6.0D, 6.0D, 0.0D, 10.0D, 10.0D, 16.0D);
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shaftShape(state.getValue(FACING));
    }
}
