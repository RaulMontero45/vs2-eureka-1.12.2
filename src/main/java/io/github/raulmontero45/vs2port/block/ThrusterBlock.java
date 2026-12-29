package io.github.raulmontero45.vs2port.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Pushes the ship while it has a redstone signal. From VS2's TestThrusterBlock. */
public final class ThrusterBlock extends Block {

    public static final PropertyBool POWERED = PropertyBool.create("powered");

    ThrusterBlock() {
        super(Material.IRON);
        DebugBlocks.setUp(this, "test_thruster", SoundType.METAL, 10, 1200);
        setDefaultState(blockState.getBaseState().withProperty(POWERED, false).withProperty(BlockDirectional.FACING, EnumFacing.NORTH));
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(POWERED, world.isBlockPowered(pos))
            .withProperty(BlockDirectional.FACING, placer.isSneaking() ? EnumFacing.getDirectionFromEntityLiving(pos, placer) : placer.getHorizontalFacing());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (world.isRemote) return;
        boolean powered = world.isBlockPowered(pos);
        if (powered != state.getValue(POWERED)) world.setBlockState(pos, state.withProperty(POWERED, powered), 2);
        // VS2 looks at the state from before the change here, and only gets it right with the next one
        if (world.getTileEntity(pos) instanceof ThrusterTile thruster) thruster.read();
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, BlockDirectional.FACING, POWERED); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(BlockDirectional.FACING).getIndex() + (state.getValue(POWERED) ? 8 : 0); }
    @Override @SuppressWarnings("deprecation") public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(BlockDirectional.FACING, EnumFacing.byIndex(meta & 7)).withProperty(POWERED, meta >= 8);
    }
    @Override public int damageDropped(IBlockState state) { return 0; }
    @Override @SuppressWarnings("deprecation") public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override @SuppressWarnings("deprecation") public boolean isFullCube(IBlockState state) { return false; }
    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) { return new ThrusterTile(); }
}
