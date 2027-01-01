package io.github.raulmontero45.eurekaport;

import java.util.Random;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Burns fuel to make the ship faster. Translated from Eureka's EngineBlock (Apache-2.0). */
public class EngineBlock extends BlockHorizontal {

    /** Blocks can only keep 16 states in this game version, too few for this and the direction, so the {@link EngineTile} knows it. */
    private static final PropertyInteger HEAT = PropertyInteger.create("heat", 0, 4);
    public static final EngineBlock INSTANCE = new EngineBlock();

    private EngineBlock() { this("eurekaport", "engine"); }

    /** For addons with their own kind. Register it yourself. */
    protected EngineBlock(String mod, String name) {
        super(Material.ROCK);
        setHardness(3.5F);
        setHarvestLevel("pickaxe", 0);
        setSoundType(SoundType.STONE);
        setCreativeTab(EurekaPort.TAB);
        setRegistryName(mod, name);
        setTranslationKey(mod + "." + name);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(HEAT, 0));
    }

    private static int heat(IBlockAccess world, BlockPos pos) { return world.getTileEntity(pos) instanceof EngineTile engine ? engine.getHeatLevel() : 0; }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (!world.isRemote) player.openGui(EurekaPort.instance, EurekaGui.ENGINE, world, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    @Override
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        int heat = heat(world, pos);
        if (heat == 0) return;
        double x = pos.getX() + 0.5;
        double y = pos.getY();
        double z = pos.getZ() + 0.5;
        if (random.nextDouble() < 0.04 * heat) world.playSound(x, y, z, SoundEvents.BLOCK_FURNACE_FIRE_CRACKLE, SoundCategory.BLOCKS, 1, 1, false);
        if (random.nextDouble() > 0.2 * heat) return;
        EnumFacing facing = state.getValue(FACING);
        double along = random.nextDouble() * 0.6 - 0.3;
        x += facing.getAxis() == EnumFacing.Axis.X ? facing.getXOffset() * 0.52 : along;
        y += random.nextDouble() * 4 / 16;
        z += facing.getAxis() == EnumFacing.Axis.Z ? facing.getZOffset() * 0.52 : along;
        world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0, 0, 0);
        world.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 0, 0, 0);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (world.getTileEntity(pos) instanceof EngineTile engine) InventoryHelper.dropInventoryItems(world, pos, engine);
        super.breakBlock(world, pos, state);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        int heat = heat(world, pos);
        return heat > 0 ? heat + 9 : 0;
    }

    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) { return new EngineTile(); }
    @Override @SuppressWarnings("deprecation") public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) { return state.withProperty(HEAT, heat(world, pos)); }
    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, HEAT); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getHorizontalIndex(); }
    @Override @SuppressWarnings("deprecation") public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta)); }
    @Override @SuppressWarnings("deprecation") public IBlockState withRotation(IBlockState state, Rotation turn) { return state.withProperty(FACING, turn.rotate(state.getValue(FACING))); }
    @Override @SuppressWarnings("deprecation") public IBlockState withMirror(IBlockState state, Mirror mirror) { return state.withProperty(FACING, mirror.mirror(state.getValue(FACING))); }
}
