package io.github.raulmontero45.vs2port.block;

import io.github.raulmontero45.vs2port.api.ShipApi;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Who sits here steers the ship. From VS2's TestChairBlock. It only works on ships, because ours has no use elsewhere. */
final class ChairBlock extends DebugBlocks.Facing {

    ChairBlock() {
        super(Material.CLOTH);
        DebugBlocks.setUp(this, "test_chair", SoundType.CLOTH, 1, 120);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    @Override AxisAlignedBB shape(EnumFacing facing) { return new AxisAlignedBB(0, 0, 0, 1, 0.5, 1); }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (!world.isRemote) ShipApi.sit(player, pos, new Vec3d(pos).add(0.5, 0, 0.5), state.getValue(FACING));
        return true;
    }
}
