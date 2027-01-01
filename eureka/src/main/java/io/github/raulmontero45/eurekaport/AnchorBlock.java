package io.github.raulmontero45.eurekaport;

import net.minecraft.entity.player.EntityPlayer;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Holds the ship in its place while it has a redstone signal. Translated from Eureka's AnchorBlock (Apache-2.0). */
public class AnchorBlock extends BlockHorizontal {

    public static final PropertyBool POWERED = PropertyBool.create("powered");
    public static final AnchorBlock INSTANCE = new AnchorBlock();

    private AnchorBlock() { this("eurekaport", "anchor"); }

    /** For addons with their own kind. Register it yourself. */
    protected AnchorBlock(String mod, String name) {
        super(Material.IRON);
        setHardness(5);
        // The same strength against explosions as in Eureka, because this game version counts it differently
        setResistance(10);
        setSoundType(SoundType.ANVIL);
        setCreativeTab(EurekaPort.TAB);
        setRegistryName(mod, name);
        setTranslationKey(mod + "." + name);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(POWERED, false));
    }

    static int count(IBlockState state) { return state.getBlock() instanceof AnchorBlock ? 1 : 0; }
    static int countActive(IBlockState state) { return state.getBlock() instanceof AnchorBlock && state.getValue(POWERED) ? 1 : 0; }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (world.isRemote) return;
        boolean powered = world.isBlockPowered(pos);
        if (powered != state.getValue(POWERED)) world.setBlockState(pos, state.withProperty(POWERED, powered), 11);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite()).withProperty(POWERED, world.isBlockPowered(pos));
    }

    /** Given in sixteenths of a block for an anchor that faces north. */
    private static AxisAlignedBB box(EnumFacing facing, double minX, double minY, double maxX, double maxY) {
        double near = 14 / 16.0;
        return switch (facing) {
            case SOUTH -> new AxisAlignedBB(1 - maxX / 16, minY / 16, 0, 1 - minX / 16, maxY / 16, 1 - near);
            case EAST -> new AxisAlignedBB(0, minY / 16, minX / 16, 1 - near, maxY / 16, maxX / 16);
            case WEST -> new AxisAlignedBB(near, minY / 16, 1 - maxX / 16, 1, maxY / 16, 1 - minX / 16);
            default -> new AxisAlignedBB(minX / 16, minY / 16, near, maxX / 16, maxY / 16, 1);
        };
    }

    @Override
    @SuppressWarnings("deprecation")
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB area, List<AxisAlignedBB> boxes, Entity entity, boolean actual) {
        addCollisionBoxToList(pos, area, boxes, box(state.getValue(FACING), 2, 2, 14, 4));
        addCollisionBoxToList(pos, area, boxes, box(state.getValue(FACING), 7, 2, 9, 24));
    }

    @Override @SuppressWarnings("deprecation") public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return box(state.getValue(FACING), 2, 2, 14, 24); }
    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, POWERED); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getHorizontalIndex() | (state.getValue(POWERED) ? 4 : 0); }
    @Override @SuppressWarnings("deprecation") public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3)).withProperty(POWERED, (meta & 4) != 0); }
    @Override @SuppressWarnings("deprecation") public IBlockState withRotation(IBlockState state, Rotation turn) { return state.withProperty(FACING, turn.rotate(state.getValue(FACING))); }
    @Override @SuppressWarnings("deprecation") public IBlockState withMirror(IBlockState state, Mirror mirror) { return state.withProperty(FACING, mirror.mirror(state.getValue(FACING))); }
    @Override @SuppressWarnings("deprecation") public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override @SuppressWarnings("deprecation") public boolean isFullCube(IBlockState state) { return false; }
    @Override @SuppressWarnings("deprecation") public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) { return BlockFaceShape.UNDEFINED; }

    /** Also by hand, like in Eureka. */
    @Override public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) { return true; }
}
