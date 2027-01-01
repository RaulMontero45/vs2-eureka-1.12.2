package io.github.raulmontero45.eurekaport;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Makes a ship float higher, less with a redstone signal. Translated from Eureka's FloaterBlock (Apache-2.0). */
public class FloaterBlock extends Block implements EurekaApi.SignalControlled {

    private static final PropertyInteger POWER = BlockRedstoneWire.POWER;
    public static final FloaterBlock INSTANCE = new FloaterBlock();

    private FloaterBlock() { this("eurekaport", "floater"); }

    /** For addons with their own kind. Register it yourself. */
    protected FloaterBlock(String mod, String name) {
        super(Material.WOOD);
        setHardness(1);
        // The same strength against explosions as in Eureka, because this game version counts it differently
        setResistance(10 / 3F);
        setSoundType(SoundType.CLOTH);
        setCreativeTab(EurekaPort.TAB);
        setRegistryName(mod, name);
        setTranslationKey(mod + "." + name);
        setDefaultState(blockState.getBaseState().withProperty(POWER, 0));
    }

    static int strength(IBlockState state) { return state.getBlock() instanceof FloaterBlock ? 15 - state.getValue(POWER) : 0; }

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
}
