package com.moonlightc.limen.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ThreeStagePistonHeadBlock extends ThreeStagePistonPartBlock {
    public ThreeStagePistonHeadBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        VoxelShape plate = switch (facing) {
            case DOWN -> Block.box(0.0D, 0.0D, 0.0D, 16.0D, 4.0D, 16.0D);
            case UP -> Block.box(0.0D, 12.0D, 0.0D, 16.0D, 16.0D, 16.0D);
            case NORTH -> Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 4.0D);
            case SOUTH -> Block.box(0.0D, 0.0D, 12.0D, 16.0D, 16.0D, 16.0D);
            case WEST -> Block.box(0.0D, 0.0D, 0.0D, 4.0D, 16.0D, 16.0D);
            case EAST -> Block.box(12.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);
        };
        return Shapes.or(plate, shaftShape(facing));
    }
}
