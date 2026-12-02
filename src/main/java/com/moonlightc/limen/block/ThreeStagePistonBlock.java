package com.moonlightc.limen.block;

import com.moonlightc.limen.block.entity.ThreeStagePistonBlockEntity;
import com.moonlightc.limen.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

public class ThreeStagePistonBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final IntegerProperty STROKE = IntegerProperty.create("stroke", 0, 3);
    public static final IntegerProperty SIGNAL_TIER = IntegerProperty.create("signal_tier", 0, 3);
    private static final int MAX_PUSHED_BLOCKS = 12;

    public ThreeStagePistonBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(FACING, Direction.NORTH)
                .setValue(STROKE, 0)
                .setValue(SIGNAL_TIER, 0));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getNearestLookingDirection().getOpposite());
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
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STROKE, SIGNAL_TIER);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public ThreeStagePistonBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThreeStagePistonBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        return type == ModBlockEntities.THREE_STAGE_PISTON.get()
                ? (BlockEntityTicker<T>) (BlockEntityTicker<ThreeStagePistonBlockEntity>) ThreeStagePistonBlockEntity::tick
                : null;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                BlockPos neighborPos, boolean movedByPiston) {
        if (!level.isClientSide && !level.getBlockTicks().willTickThisTick(pos, this)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int wantedStroke = strokeForSignal(getReceivedSignal(level, pos, state.getValue(FACING)));
        if (state.getValue(SIGNAL_TIER) != wantedStroke) {
            state = state.setValue(SIGNAL_TIER, wantedStroke);
            level.setBlock(pos, state, 3);
        }
        if (level.getBlockEntity(pos) instanceof ThreeStagePistonBlockEntity piston) {
            piston.setTargetStroke(wantedStroke);
        }
    }

    public static boolean pushOneBlock(ServerLevel level, BlockPos pistonPos, Direction facing, int currentStroke) {
        // Treat the current end of the telescoping arm as the temporary piston base. This lets the
        // vanilla resolver retain its normal pushability, slime, destroyable-block and depth rules.
        BlockPos effectiveBase = pistonPos.relative(facing, currentStroke);
        PistonStructureResolver resolver = new PistonStructureResolver(level, effectiveBase, facing, true);
        if (!resolver.resolve() || resolver.getToPush().size() > MAX_PUSHED_BLOCKS) {
            return false;
        }

        var toPush = resolver.getToPush();
        var toDestroy = resolver.getToDestroy();
        java.util.Map<BlockPos, BlockState> movedStates = new java.util.LinkedHashMap<>();
        java.util.Set<BlockPos> sourcePositions = new java.util.HashSet<>(toPush);
        java.util.Set<BlockPos> destroyPositions = new java.util.HashSet<>(toDestroy);
        for (BlockPos source : toPush) {
            BlockState sourceState = level.getBlockState(source);
            if (!PistonBaseBlock.isPushable(sourceState, level, source, facing, false, facing)) {
                return false;
            }
            movedStates.put(source, sourceState);
        }
        for (BlockPos source : toPush) {
            BlockPos destination = source.relative(facing);
            BlockState existing = level.getBlockState(destination);
            if (!existing.isAir() && !sourcePositions.contains(destination) && !destroyPositions.contains(destination)) {
                return false;
            }
        }

        for (BlockPos broken : toDestroy) {
            BlockState brokenState = level.getBlockState(broken);
            Block.dropResources(brokenState, level, broken);
            level.addDestroyBlockEffect(broken, brokenState);
            level.setBlock(broken, Blocks.AIR.defaultBlockState(), 18);
        }

        // Remove all sources before creating the moving placeholders so chains of blocks do not
        // overwrite each other's origins.
        for (BlockPos source : toPush) {
            level.setBlock(source, Blocks.AIR.defaultBlockState(), 2);
        }
        for (int index = toPush.size() - 1; index >= 0; index--) {
            BlockPos source = toPush.get(index);
            BlockPos destination = source.relative(facing);
            BlockState movingState = Blocks.MOVING_PISTON.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.piston.MovingPistonBlock.FACING, facing)
                    .setValue(net.minecraft.world.level.block.piston.MovingPistonBlock.TYPE,
                            net.minecraft.world.level.block.state.properties.PistonType.DEFAULT);
            level.setBlock(destination, movingState, 68);
            level.setBlockEntity(net.minecraft.world.level.block.piston.MovingPistonBlock.newMovingBlockEntity(
                    destination, movingState, movedStates.get(source), facing, true, false));
        }

        for (BlockPos source : toPush) {
            level.updateNeighborsAt(source, Blocks.AIR);
            level.updateNeighborsAt(source.relative(facing), movedStates.get(source).getBlock());
        }
        return true;
    }

    public static void clearExtension(Level level, BlockPos pistonPos, Direction facing) {
        for (int distance = 1; distance <= 3; distance++) {
            BlockPos partPos = pistonPos.relative(facing, distance);
            BlockState partState = level.getBlockState(partPos);
            if ((partState.is(com.moonlightc.limen.registry.ModBlocks.THREE_STAGE_PISTON_ARM.get())
                    || partState.is(com.moonlightc.limen.registry.ModBlocks.THREE_STAGE_PISTON_HEAD.get()))
                    && partState.getValue(ThreeStagePistonPartBlock.FACING) == facing) {
                level.setBlock(partPos, Blocks.AIR.defaultBlockState(), 18);
            }
        }
    }

    public static void placeExtension(Level level, BlockPos pistonPos, Direction facing, int stroke) {
        if (stroke <= 0) return;
        for (int distance = 1; distance < stroke; distance++) {
            level.setBlock(pistonPos.relative(facing, distance),
                    com.moonlightc.limen.registry.ModBlocks.THREE_STAGE_PISTON_ARM.get().defaultBlockState()
                            .setValue(ThreeStagePistonPartBlock.FACING, facing)
                            .setValue(ThreeStagePistonArmBlock.SHORT, false), 3);
        }
        level.setBlock(pistonPos.relative(facing, stroke),
                com.moonlightc.limen.registry.ModBlocks.THREE_STAGE_PISTON_HEAD.get().defaultBlockState()
                        .setValue(ThreeStagePistonPartBlock.FACING, facing), 3);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())
                && level.getBlockEntity(pos) instanceof ThreeStagePistonBlockEntity piston) {
            piston.setUpdatingStructure(true);
            clearExtension(level, pos, state.getValue(FACING));
            piston.setUpdatingStructure(false);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    public static int getReceivedSignal(SignalGetter level, BlockPos pos, Direction facing) {
        int strongest = 0;
        for (Direction direction : Direction.values()) {
            if (direction == facing) continue;
            BlockPos neighbor = pos.relative(direction);
            strongest = Math.max(strongest, level.getSignal(neighbor, direction));
        }
        strongest = Math.max(strongest, level.getSignal(pos, Direction.DOWN));
        BlockPos above = pos.above();
        for (Direction direction : Direction.values()) {
            if (direction != Direction.DOWN) {
                strongest = Math.max(strongest, level.getSignal(above.relative(direction), direction));
            }
        }
        return strongest;
    }

    private static int strokeForSignal(int signal) {
        if (signal <= 0) return 0;
        if (signal <= 5) return 1;
        if (signal <= 10) return 2;
        return 3;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return baseShapeForStroke(state);
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return baseShapeForStroke(state);
    }

    private static VoxelShape baseShapeForStroke(BlockState state) {
        if (state.getValue(STROKE) == 0) {
            return Shapes.block();
        }

        // The extended base model has a 4-pixel recess on the side facing the piston head.
        // Match both physical collision and render occlusion to that recessed face.
        Direction facing = state.getValue(FACING);
        return switch (facing) {
            case NORTH -> Shapes.box(0.0D, 0.0D, 0.25D, 1.0D, 1.0D, 1.0D);
            case SOUTH -> Shapes.box(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 0.75D);
            case WEST -> Shapes.box(0.25D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
            case EAST -> Shapes.box(0.0D, 0.0D, 0.0D, 0.75D, 1.0D, 1.0D);
            case UP -> Shapes.box(0.0D, 0.0D, 0.0D, 1.0D, 0.75D, 1.0D);
            case DOWN -> Shapes.box(0.0D, 0.25D, 0.0D, 1.0D, 1.0D, 1.0D);
        };
    }
}
