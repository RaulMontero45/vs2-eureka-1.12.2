package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Ship;

/** The wheel of a ship. Its front is where the player sits. Translated from Eureka's ShipHelmBlock (Apache-2.0). */
public final class HelmBlock extends BlockHorizontal {

    /** Eureka's crimson and warped ones need wood that this game version doesn't have. */
    public static final List<HelmBlock> ALL = Stream.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak").map(HelmBlock::new).toList();
    public static final HelmBlock OAK = ALL.get(0);
    private static final AxisAlignedBB BOX = new AxisAlignedBB(0.125, 0, 0.125, 0.875, 0.8125, 0.875);
    private static final AxisAlignedBB BASE = new AxisAlignedBB(0.125, 0, 0.125, 0.875, 0.125, 0.875);

    private HelmBlock(String wood) {
        super(Material.WOOD);
        setHardness(2.5F);
        setSoundType(SoundType.WOOD);
        setCreativeTab(EurekaPort.TAB);
        setRegistryName("eurekaport", wood + "_ship_helm");
        setTranslationKey("eurekaport." + wood + "_ship_helm");
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (world.isRemote) return true;
        Ship ship = ShipApi.shipAt(world, pos);
        // Also for who already steers, so that they can turn the ship back into blocks
        if (ship == null || player.isSneaking() || ShipApi.shipRiddenBy(player) == ship) {
            player.openGui(EurekaPort.instance, EurekaGui.HELM, world, pos.getX(), pos.getY(), pos.getZ());
            return true;
        }
        if (player.isRiding()) return true;
        EnumFacing front = state.getValue(FACING);
        Vec3d seat = seat(world, pos, front);
        // Eureka tells a chair from an empty place in the same way: only on a chair, the player is closer to the helm
        boolean chair = Math.abs(seat.x + seat.z - pos.getX() - pos.getZ() - 1 - front.getXOffset() - front.getZOffset()) > 0.05;
        ShipApi.sit(player, pos, seat, front.getOpposite(), !chair);
        return true;
    }

    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) { return new HelmTile(); }

    /** One block in front of the helm, at the height of what is there to sit on. */
    private static Vec3d seat(World world, BlockPos helm, EnumFacing front) {
        BlockPos pos = helm.offset(front);
        IBlockState there = world.getBlockState(pos);
        double height = 0;
        if (there.getMaterial() != Material.AIR) {
            boolean stair = there.getBlock() instanceof BlockStairs && there.getValue(BlockStairs.HALF) == BlockStairs.EnumHalf.BOTTOM;
            height = stair ? 0.5 : there.getBoundingBox(world, pos).maxY;
        } else {
            double below = world.getBlockState(pos.down()).getBoundingBox(world, pos.down()).maxY;
            if (below >= 0.5 && below < 1) height = below - 1;
        }
        // On a chair, a bit closer to the helm
        if (height > 0.15) return new Vec3d(pos).add(0.5 - front.getXOffset() * 0.1, height - 0.5, 0.5 - front.getZOffset() * 0.1);
        return new Vec3d(pos).add(0.5, height + 0.1, 0.5);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB area, List<AxisAlignedBB> boxes, Entity entity, boolean actual) {
        // From 5 to 13 sixteenths, counted from the front
        double near = 0.3125;
        double far = 0.1875;
        AxisAlignedBB pole = switch (state.getValue(FACING)) {
            case SOUTH -> new AxisAlignedBB(0.25, 0.125, far, 0.75, 0.8125, 1 - near);
            case WEST -> new AxisAlignedBB(near, 0.125, 0.25, 1 - far, 0.8125, 0.75);
            case EAST -> new AxisAlignedBB(far, 0.125, 0.25, 1 - near, 0.8125, 0.75);
            default -> new AxisAlignedBB(0.25, 0.125, near, 0.75, 0.8125, 1 - far);
        };
        addCollisionBoxToList(pos, area, boxes, BASE);
        addCollisionBoxToList(pos, area, boxes, pole);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getHorizontalIndex(); }
    @Override @SuppressWarnings("deprecation") public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta)); }
    @Override @SuppressWarnings("deprecation") public IBlockState withRotation(IBlockState state, Rotation turn) { return state.withProperty(FACING, turn.rotate(state.getValue(FACING))); }
    @Override @SuppressWarnings("deprecation") public IBlockState withMirror(IBlockState state, Mirror mirror) { return state.withProperty(FACING, mirror.mirror(state.getValue(FACING))); }
    @Override @SuppressWarnings("deprecation") public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override @SuppressWarnings("deprecation") public boolean isFullCube(IBlockState state) { return false; }
    @Override @SuppressWarnings("deprecation") public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return BOX; }
    @Override @SuppressWarnings("deprecation") public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) { return BlockFaceShape.UNDEFINED; }
}
