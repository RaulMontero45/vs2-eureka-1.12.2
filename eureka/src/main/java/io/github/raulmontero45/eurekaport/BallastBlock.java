package io.github.raulmontero45.eurekaport;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.IBlockAccess;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Heavy, and lighter with a redstone signal. Translated from Eureka's BallastBlock (Apache-2.0). */
public class BallastBlock extends Block implements EurekaApi.SignalControlled {

    private static final PropertyInteger POWER = BlockRedstoneWire.POWER;
    public static final BallastBlock INSTANCE = new BallastBlock();

    private BallastBlock() { this("eurekaport", "ballast"); }

    /** For addons with their own kind. Register it yourself. */
    protected BallastBlock(String mod, String name) {
        super(Material.ROCK);
        setHardness(1);
        setResistance(10 / 3F);
        setSoundType(SoundType.STONE);
        setCreativeTab(EurekaPort.TAB);
        setRegistryName(mod, name);
        setTranslationKey(mod + "." + name);
        setDefaultState(blockState.getBaseState().withProperty(POWER, 0));
    }

    static double weight(IBlockState state) { return EurekaConfig.ballastWeight + (EurekaConfig.ballastNoWeight - EurekaConfig.ballastWeight) * (state.getValue(POWER) + 1) / 16; }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!world.isRemote) updateSignal(state, world, pos);
    }

    @Override
    public void updateSignal(IBlockState state, World world, BlockPos pos) {
        int signal = EurekaApi.getSignal(world, pos);
        if (signal != state.getValue(POWER)) world.setBlockState(pos, state.withProperty(POWER, signal), 2);
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, POWER); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(POWER); }
    @Override @SuppressWarnings("deprecation") public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(POWER, meta); }
    @Override public int damageDropped(IBlockState state) { return 0; }

    /** Also by hand, like in Eureka. */
    @Override public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) { return true; }
}
