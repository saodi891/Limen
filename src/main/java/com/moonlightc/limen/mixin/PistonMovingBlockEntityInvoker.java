package com.moonlightc.limen.mixin;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PistonMovingBlockEntity.class)
public interface PistonMovingBlockEntityInvoker {
    @Invoker("moveCollidedEntities")
    static void limen$moveCollidedEntities(Level level, BlockPos pos, float nextProgress,
                                            PistonMovingBlockEntity movingPiston) {
        throw new AssertionError();
    }
}
