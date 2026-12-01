package com.moonlightc.limen.registry;

import com.moonlightc.limen.Limen;
import com.moonlightc.limen.block.ArtisanBoxBlock;
import com.moonlightc.limen.block.StructureVoidBlock;
import com.moonlightc.limen.block.TableSawBlock;
import com.moonlightc.limen.block.RedstoneRheostatBlock;
import com.moonlightc.limen.block.ThreeStagePistonBlock;
import com.moonlightc.limen.block.ThreeStagePistonArmBlock;
import com.moonlightc.limen.block.ThreeStagePistonHeadBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Limen.MODID);

    public static final RegistryObject<Block> AUTONOMOUS_SPIDER_REMAINS = BLOCKS.register(
            "autonomous_spider_remains",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK)
                    .strength(4.0F, 6.0F)
                    .sound(SoundType.METAL))
    );

    public static final RegistryObject<Block> STRUCTURE_VOID_BLOCK = BLOCKS.register(
            "structure_void_block",
            () -> new StructureVoidBlock(BlockBehaviour.Properties.copy(Blocks.STRUCTURE_VOID)
                    .noCollission()
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.GLASS))
    );

    public static final RegistryObject<Block> ARTISAN_BOX = BLOCKS.register(
            "artisan_box",
            // Blackstone's hardness and blast resistance. Deliberately not requiresCorrectToolForDrops:
            // a pickaxe mines it faster (via the mineable/pickaxe tag) but bare hands still drop it.
            () -> new ArtisanBoxBlock(BlockBehaviour.Properties.copy(Blocks.SHULKER_BOX)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .dynamicShape())
    );

    public static final RegistryObject<Block> TABLE_SAW = BLOCKS.register(
            "table_saw",
            () -> new TableSawBlock(BlockBehaviour.Properties.copy(Blocks.STONECUTTER)
                    .pushReaction(PushReaction.NORMAL))
    );

    public static final RegistryObject<Block> REDSTONE_RHEOSTAT = BLOCKS.register(
            "redstone_rheostat",
            () -> new RedstoneRheostatBlock(BlockBehaviour.Properties.copy(Blocks.REPEATER)
                    .strength(0.0F)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> THREE_STAGE_PISTON = BLOCKS.register(
            "three_stage_piston",
            () -> new ThreeStagePistonBlock(BlockBehaviour.Properties.copy(Blocks.PISTON)
                    .pushReaction(PushReaction.BLOCK))
    );

    // Structural parts only: deliberately have no BlockItem and never enter a creative tab.
    public static final RegistryObject<Block> THREE_STAGE_PISTON_HEAD = BLOCKS.register(
            "three_stage_piston_head",
            () -> new ThreeStagePistonHeadBlock(BlockBehaviour.Properties.copy(Blocks.PISTON_HEAD)
                    .pushReaction(PushReaction.BLOCK))
    );

    public static final RegistryObject<Block> THREE_STAGE_PISTON_ARM = BLOCKS.register(
            "three_stage_piston_arm",
            () -> new ThreeStagePistonArmBlock(BlockBehaviour.Properties.copy(Blocks.PISTON_HEAD)
                    .pushReaction(PushReaction.BLOCK))
    );

    private ModBlocks() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
