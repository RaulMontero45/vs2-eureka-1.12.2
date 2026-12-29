package io.github.raulmontero45.vs2port.block;

import io.github.raulmontero45.vs2port.ShipItems;
import io.github.raulmontero45.vs2port.mixin.BlockAccessor;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

/** VS2's blocks for trying out its features, translated from the classes in its block folder. */
public final class DebugBlocks {

    public static final Block CHAIR = new ChairBlock();
    public static final Block HINGE = new HingeBlock();
    public static final Block FLAP = new WingBlocks("test_flap", 0);
    public static final Block WING = new WingBlocks("test_wing", Math.toRadians(10));
    public static final Block THRUSTER = new ThrusterBlock();
    public static final Block ANTIGRAV = new AntigravBlock();
    private static final List<Block> ALL = List.of(CHAIR, HINGE, FLAP, WING, THRUSTER, ANTIGRAV);

    private DebugBlocks() { }

    public static void register() {
        MinecraftForge.EVENT_BUS.register(DebugBlocks.class);
        GameRegistry.registerTileEntity(HingeTile.class, new ResourceLocation("vs2port", "test_hinge"));
        GameRegistry.registerTileEntity(ThrusterTile.class, new ResourceLocation("vs2port", "test_thruster"));
        GameRegistry.registerTileEntity(AntigravTile.class, new ResourceLocation("vs2port", "test_antigrav"));
    }

    @SubscribeEvent
    public static void onBlocks(RegistryEvent.Register<Block> event) { ALL.forEach(event.getRegistry()::register); }

    @SubscribeEvent
    public static void onItems(RegistryEvent.Register<Item> event) {
        for (Block block : ALL) {
            Item item = new ItemBlock(block).setRegistryName(block.getRegistryName());
            event.getRegistry().register(item);
            ShipItems.ALL.add(item);
        }
    }

    /** Resistance as VS2 states it. This game version multiplies what it is given by 3/5. */
    static void setUp(Block block, String name, SoundType sound, float hardness, float resistance) {
        block.setHardness(hardness);
        block.setResistance(resistance * 5 / 3);
        block.setCreativeTab(ShipItems.TAB);
        block.setRegistryName("vs2port", name);
        block.setTranslationKey("vs2port." + name);
        ((BlockAccessor) (Object) block).vs2port$setSound(sound);
    }

    /** A block with a front, and a shape that depends on it. */
    abstract static class Facing extends Block {

        static final PropertyDirection FACING = PropertyDirection.create("facing");

        Facing(Material material) { super(material); }

        abstract AxisAlignedBB shape(EnumFacing facing);

        @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
        @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getIndex(); }
        @Override @SuppressWarnings("deprecation") public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.byIndex(meta)); }
        @Override public int damageDropped(IBlockState state) { return 0; }
        @Override @SuppressWarnings("deprecation") public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return shape(state.getValue(FACING)); }
        @Override @SuppressWarnings("deprecation") public boolean isOpaqueCube(IBlockState state) { return false; }
        @Override @SuppressWarnings("deprecation") public boolean isFullCube(IBlockState state) { return false; }
        @Override @SuppressWarnings("deprecation") public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) { return BlockFaceShape.UNDEFINED; }

        @Override
        public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x, float y, float z, int meta, EntityLivingBase placer, EnumHand hand) {
            return getDefaultState().withProperty(FACING, EnumFacing.getDirectionFromEntityLiving(pos, placer));
        }
    }
}
