package io.github.raulmontero45.vs2port.block;

import io.github.raulmontero45.vs2port.api.WingBlock;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Wing;

/** From VS2's TestWingBlock and TestFlapBlock, which only differ in the angle. */
final class WingBlocks extends DebugBlocks.Facing implements WingBlock {

    private final double camber;

    WingBlocks(String name, double camber) {
        super(Material.IRON);
        this.camber = camber;
        DebugBlocks.setUp(this, name, SoundType.METAL, 10, 1200);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP));
    }

    @Override
    AxisAlignedBB shape(EnumFacing facing) {
        return switch (facing.getAxis()) {
            case X -> new AxisAlignedBB(0.25, 0, 0, 0.75, 1, 1);
            case Y -> new AxisAlignedBB(0, 0.25, 0, 1, 0.75, 1);
            case Z -> new AxisAlignedBB(0, 0, 0.25, 1, 1, 0.75);
        };
    }

    @Override
    public Wing getWing(World world, BlockPos pos, IBlockState state) {
        EnumFacing facing = state.getValue(FACING);
        return new Wing(new Vector3d(facing.getXOffset(), facing.getYOffset(), facing.getZOffset()), 150, 30, null, camber);
    }
}
