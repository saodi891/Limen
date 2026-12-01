package com.moonlightc.limen.block.entity;

import com.moonlightc.limen.block.ThreeStagePistonBlock;
import com.moonlightc.limen.mixin.PistonMovingBlockEntityInvoker;
import com.moonlightc.limen.mixin.PistonMovingBlockEntityAccessor;
import com.moonlightc.limen.registry.ModBlockEntities;
import com.moonlightc.limen.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.MovingPistonBlock;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.properties.PistonType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class ThreeStagePistonBlockEntity extends BlockEntity {
    private int currentStroke;
    private int targetStroke;
    private int segmentFrom;
    private int segmentTo;
    private float progress;
    private float previousProgress;
    private boolean moving;
    private boolean updatingStructure;

    public ThreeStagePistonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.THREE_STAGE_PISTON.get(), pos, state);
        this.currentStroke = state.getValue(ThreeStagePistonBlock.STROKE);
        this.targetStroke = this.currentStroke;
        this.segmentFrom = this.currentStroke;
        this.segmentTo = this.currentStroke;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ThreeStagePistonBlockEntity piston) {
        if (level.isClientSide) {
            piston.previousProgress = piston.progress;
            if (piston.moving) {
                piston.progress = Math.min(1.0F, piston.progress + 0.5F);
            }
            return;
        }

        if (!piston.moving && piston.currentStroke != piston.targetStroke) {
            piston.beginNextSegment((ServerLevel) level, pos, state);
            return;
        }
        if (!piston.moving) return;

        piston.previousProgress = piston.progress;
        piston.progress = Math.min(1.0F, piston.progress + 0.5F);
        piston.moveEntitiesWithHead((ServerLevel) level, pos, state);
        if (piston.progress >= 1.0F) {
            piston.currentStroke = piston.segmentTo;
            piston.moving = false;
            BlockState updated = state.setValue(ThreeStagePistonBlock.STROKE, piston.currentStroke);
            level.setBlock(pos, updated, 3);
            piston.setUpdatingStructure(true);
            ThreeStagePistonBlock.placeExtension(level, pos, updated.getValue(ThreeStagePistonBlock.FACING),
                    piston.currentStroke);
            piston.setUpdatingStructure(false);
        }
        piston.sync();
    }

    /**
     * Delegate moving-head entity collisions to vanilla's piston implementation.
     * The temporary moving-piston BE supplies vanilla with this segment's direction,
     * progress, and the three-stage head's collision shape.
     */
    private void moveEntitiesWithHead(ServerLevel level, BlockPos basePos, BlockState baseState) {
        if (this.progress <= this.previousProgress) {
            return;
        }

        Direction facing = baseState.getValue(ThreeStagePistonBlock.FACING);
        boolean extending = this.segmentTo > this.segmentFrom;
        BlockPos movingBlockPos = basePos.relative(facing,
                extending ? this.segmentTo : this.segmentFrom - 1);
        BlockState headState = ModBlocks.THREE_STAGE_PISTON_HEAD.get()
                .defaultBlockState()
                .setValue(com.moonlightc.limen.block.ThreeStagePistonPartBlock.FACING, facing);
        BlockState movingPistonState = Blocks.MOVING_PISTON.defaultBlockState()
                .setValue(MovingPistonBlock.FACING, facing)
                .setValue(MovingPistonBlock.TYPE, PistonType.DEFAULT);
        PistonMovingBlockEntity vanillaCollision = new PistonMovingBlockEntity(
                movingBlockPos, movingPistonState, headState, facing, extending, false);
        ((PistonMovingBlockEntityAccessor) (Object) vanillaCollision).limen$setProgress(this.previousProgress);
        PistonMovingBlockEntityInvoker.limen$moveCollidedEntities(
                level, movingBlockPos, this.progress, vanillaCollision);
    }

    public void setTargetStroke(int target) {
        target = Math.max(0, Math.min(3, target));
        if (this.targetStroke != target) {
            this.targetStroke = target;
            this.setChanged();
            if (this.level != null) {
                this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
            }
        }
    }

    private void beginNextSegment(ServerLevel level, BlockPos pos, BlockState state) {
        if (this.currentStroke == this.targetStroke) return;
        Direction facing = state.getValue(ThreeStagePistonBlock.FACING);
        int nextStroke = this.currentStroke + Integer.signum(this.targetStroke - this.currentStroke);
        this.updatingStructure = true;
        ThreeStagePistonBlock.clearExtension(level, pos, facing);
        this.updatingStructure = false;
        if (nextStroke > this.currentStroke
                && !ThreeStagePistonBlock.pushOneBlock(level, pos, facing, this.currentStroke)) {
            this.targetStroke = this.currentStroke;
            this.updatingStructure = true;
            ThreeStagePistonBlock.placeExtension(level, pos, facing, this.currentStroke);
            this.updatingStructure = false;
            this.sync();
            return;
        }
        this.segmentFrom = this.currentStroke;
        this.segmentTo = nextStroke;
        this.progress = 0.0F;
        this.previousProgress = 0.0F;
        this.moving = true;
        level.playSound(null, pos,
                nextStroke > this.currentStroke ? SoundEvents.PISTON_EXTEND : SoundEvents.PISTON_CONTRACT,
                SoundSource.BLOCKS, 0.5F, 0.9F + level.random.nextFloat() * 0.2F);
        if (nextStroke > 0 && state.getValue(ThreeStagePistonBlock.STROKE) == 0) {
            level.setBlock(pos, state.setValue(ThreeStagePistonBlock.STROKE, 1), 3);
        }
        this.sync();
    }

    private void sync() {
        this.setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    public float getRenderedStroke(float partialTick) {
        float p = this.getRenderedProgress(partialTick);
        return this.moving ? net.minecraft.util.Mth.lerp(p, this.segmentFrom, this.segmentTo) : this.currentStroke;
    }

    public float getRenderedProgress(float partialTick) {
        return this.moving
                ? net.minecraft.util.Mth.lerp(partialTick, this.previousProgress, this.progress)
                : 1.0F;
    }

    public int getCurrentStroke() {
        return this.currentStroke;
    }

    public boolean isMoving() {
        return this.moving;
    }

    public boolean isUpdatingStructure() {
        return this.updatingStructure;
    }

    public void setUpdatingStructure(boolean updatingStructure) {
        this.updatingStructure = updatingStructure;
    }

    public int getSegmentFrom() {
        return this.segmentFrom;
    }

    public int getSegmentTo() {
        return this.segmentTo;
    }

    @Override
    public AABB getRenderBoundingBox() {
        Direction facing = this.getBlockState().getValue(ThreeStagePistonBlock.FACING);
        BlockPos end = this.worldPosition.relative(facing, 4);
        return new AABB(this.worldPosition, end).inflate(1.0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("CurrentStroke", this.currentStroke);
        tag.putInt("TargetStroke", this.targetStroke);
        tag.putInt("SegmentFrom", this.segmentFrom);
        tag.putInt("SegmentTo", this.segmentTo);
        tag.putFloat("Progress", this.progress);
        tag.putFloat("PreviousProgress", this.previousProgress);
        tag.putBoolean("Moving", this.moving);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.currentStroke = tag.getInt("CurrentStroke");
        this.targetStroke = tag.getInt("TargetStroke");
        this.segmentFrom = tag.getInt("SegmentFrom");
        this.segmentTo = tag.getInt("SegmentTo");
        this.progress = tag.getFloat("Progress");
        this.previousProgress = tag.getFloat("PreviousProgress");
        this.moving = tag.getBoolean("Moving");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
