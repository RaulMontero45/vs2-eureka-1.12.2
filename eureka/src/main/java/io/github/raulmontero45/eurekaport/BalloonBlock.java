package io.github.raulmontero45.eurekaport;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.IProjectile;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Lifts 5000 kg of ship. Translated from Eureka's BalloonBlock (Apache-2.0). */
public final class BalloonBlock extends Block {

    public static final BalloonBlock INSTANCE = new BalloonBlock();
    private static final float POP_SIDE_BALLOON_CHANCE = 0.3F;

    private BalloonBlock() {
        super(Material.CLOTH);
        setHardness(0.8F);
        setSoundType(SoundType.CLOTH);
        setCreativeTab(CreativeTabs.TRANSPORTATION);
        setRegistryName("eurekaport", "balloon");
        setTranslationKey("eurekaport.balloon");
    }

    @Override public void onFallenUpon(World world, BlockPos pos, Entity entity, float distance) { entity.fall(distance, 0.2F); }

    /** The game calls this for arrows that hit the block. */
    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (world.isRemote || !(entity instanceof IProjectile)) return;
        world.destroyBlock(pos, false);
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos next = pos.offset(side);
            if (world.getBlockState(next).getBlock() == this && world.rand.nextFloat() < POP_SIDE_BALLOON_CHANCE) world.destroyBlock(next, false);
        }
    }
}
