package io.github.raulmontero45.vs2port.block;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** A click puts an iron block on it that can turn. From VS2's TestHingeBlock. */
final class HingeBlock extends DebugBlocks.Facing {

    HingeBlock() {
        super(Material.IRON);
        DebugBlocks.setUp(this, "test_hinge", SoundType.METAL, 10, 1200);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
    }

    @Override
    AxisAlignedBB shape(EnumFacing facing) {
        return switch (facing) {
            case DOWN -> new AxisAlignedBB(0, 0.5, 0, 1, 1, 1);
            case NORTH -> new AxisAlignedBB(0, 0, 0.5, 1, 1, 1);
            case SOUTH -> new AxisAlignedBB(0, 0, 0, 1, 1, 0.5);
            case WEST -> new AxisAlignedBB(0.5, 0, 0, 1, 1, 1);
            case EAST -> new AxisAlignedBB(0, 0, 0, 0.5, 1, 1);
            case UP -> new AxisAlignedBB(0, 0, 0, 1, 0.5, 1);
        };
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof HingeTile hinge) hinge.attach((WorldServer) world);
        return true;
    }

    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) { return new HingeTile(); }
}
