package io.github.raulmontero45.eurekaport;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.IProjectile;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Lifts 5000 kg of ship. Translated from Eureka's BalloonBlock (Apache-2.0). */
public class BalloonBlock extends Block {

    /** The plain one first, then the colors. */
    public static final List<BalloonBlock> ALL = Stream.of("balloon", "white_balloon", "light_gray_balloon", "gray_balloon", "black_balloon",
        "red_balloon", "orange_balloon", "yellow_balloon", "lime_balloon", "green_balloon", "light_blue_balloon", "cyan_balloon", "blue_balloon",
        "purple_balloon", "magenta_balloon", "pink_balloon", "brown_balloon").map(BalloonBlock::new).toList();
    public static final BalloonBlock PLAIN = ALL.get(0);

    private BalloonBlock(String name) { this("eurekaport", name); }

    /** For addons with their own balloons. Register it yourself. */
    protected BalloonBlock(String mod, String name) {
        super(Material.CLOTH);
        setHardness(0.8F);
        setSoundType(SoundType.CLOTH);
        setCreativeTab(EurekaPort.TAB);
        setRegistryName(mod, name);
        setTranslationKey(mod + "." + name);
    }

    @Override public void onFallenUpon(World world, BlockPos pos, Entity entity, float distance) { entity.fall(distance, 0.2F); }

    /** The game calls this for arrows that hit the block. */
    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (!world.isRemote && entity instanceof IProjectile) pop(world, pos);
    }

    void pop(World world, BlockPos pos) {
        world.destroyBlock(pos, false);
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos next = pos.offset(side);
            if (world.getBlockState(next).getBlock() == this && world.rand.nextFloat() < EurekaConfig.popSideBalloonChance) world.destroyBlock(next, false);
        }
    }
}
