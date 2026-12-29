package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.block.SphereEntity;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.connectivity.ConnectionStatus;

/** VS2's tools for creative mode, translated from the classes in its item folder. */
public final class ShipItems {

    /** Of the area assembler, so that two clicks far apart don't stop the game. VS2 has no limit. */
    private static final int MAX_SIZE = 256;

    public static final List<Item> ALL = new ArrayList<>();

    public static final CreativeTabs TAB = new CreativeTabs("vs2port") {
        @Override public ItemStack createIcon() { return new ItemStack(SHIP_CREATOR); }
    };

    public static final Item SHIP_CREATOR = new Tool("ship_creator") {
        @Override void use(EntityPlayer player, WorldServer world, BlockPos pos, ItemStack stack) { make(player, world, List.of(pos), 1, VS2Config.minScaling); }
    };
    public static final Item SHIP_CREATOR_SMALLER = new Tool("ship_creator_smaller") {
        @Override void use(EntityPlayer player, WorldServer world, BlockPos pos, ItemStack stack) { make(player, world, List.of(pos), VS2Config.miniShipSize, VS2Config.minScaling); }
    };
    /** Takes a flat square of 7 by 7 blocks. */
    public static final Item SHIP_ASSEMBLER = new Tool("ship_assembler") {
        @Override void use(EntityPlayer player, WorldServer world, BlockPos pos, ItemStack stack) {
            if (CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4)) player.sendMessage(new TextComponentString("That chunk is already part of a ship!"));
            else make(player, world, box(pos.add(-3, 0, -3), pos.add(3, 0, 3)), 1, 0);
        }
    };
    public static final Item AREA_ASSEMBLER = new AreaAssembler("area_assembler");
    /** VS2 has two, which do the same in different ways. Here they are the same. */
    public static final Item CLASSIC_AREA_ASSEMBLER = new AreaAssembler("classic_area_assembler");
    public static final Item PHYSICS_ENTITY_CREATOR = new Tool("physics_entity_creator") {
        @Override
        public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (world.isRemote) return EnumActionResult.SUCCESS;
            // The ball touches the block where it was clicked
            Vec3d place = new Vec3d(pos).add(x + side.getXOffset() * 0.5, y + side.getYOffset() * 0.5, z + side.getZOffset() * 0.5);
            Ship ship = Ships.owning(world, pos);
            if (ship != null) place = Ships.transform(ship.getShipToWorld(), place);
            world.spawnEntity(new SphereEntity(world, new Vector3d(place.x, place.y, place.z)));
            return EnumActionResult.SUCCESS;
        }
    };
    public static final Item CONNECTION_CHECKER = new ConnectionChecker();
    /** While sneaking, the ship's blocks drop as items. */
    public static final Item SHIP_REMOVER = new Tool("ship_remover") {
        @Override void use(EntityPlayer player, WorldServer world, BlockPos pos, ItemStack stack) {
            Ship ship = Ships.owning(world, pos);
            if (ship == null) {
                player.sendMessage(new TextComponentTranslation("command.valkyrienskies.get_ship.fail"));
                return;
            }
            String name = ship.getSlug();
            ShipBuilder.delete(CoreManager.ships(), world, (ServerShip) ship, true, player.isSneaking());
            player.sendMessage(new TextComponentTranslation("command.valkyrienskies.delete.success_one", name));
        }
    };

    private ShipItems() { }

    static void register() { MinecraftForge.EVENT_BUS.register(ShipItems.class); }

    @SubscribeEvent
    public static void onItems(RegistryEvent.Register<Item> event) { ALL.forEach(event.getRegistry()::register); }

    private static List<BlockPos> box(BlockPos a, BlockPos b) {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(a, b)) all.add(pos.toImmutable());
        return all;
    }

    private static void make(EntityPlayer player, WorldServer world, List<BlockPos> blocks, double scale, double minScale) {
        try {
            ServerShip ship = ShipBuilder.build(CoreManager.ships().getShips(), world, blocks, scale, minScale);
            if (ship != null) player.sendMessage(new TextComponentTranslation("command.valkyrienskies.shipify.success_one", ship.getSlug()));
        } catch (IllegalArgumentException e) {
            player.sendMessage(new TextComponentString(e.getMessage()));
        }
    }

    private static BlockPos first(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null || !tag.hasKey("firstPosX") ? null : new BlockPos(tag.getInteger("firstPosX"), tag.getInteger("firstPosY"), tag.getInteger("firstPosZ"));
    }

    private static BlockPos takeFirst(ItemStack stack) {
        BlockPos first = first(stack);
        if (first != null) for (String key : new String[] {"firstPosX", "firstPosY", "firstPosZ"}) stack.getTagCompound().removeTag(key);
        return first;
    }

    private static void keepFirst(ItemStack stack, BlockPos pos) {
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound().setInteger("firstPosX", pos.getX());
        stack.getTagCompound().setInteger("firstPosY", pos.getY());
        stack.getTagCompound().setInteger("firstPosZ", pos.getZ());
    }

    private abstract static class Tool extends Item {

        Tool(String name) {
            setRegistryName("vs2port", name);
            setTranslationKey("vs2port." + name);
            setCreativeTab(TAB);
            ALL.add(this);
        }

        void use(EntityPlayer player, WorldServer world, BlockPos pos, ItemStack stack) { }

        @Override public boolean hasEffect(ItemStack stack) { return true; }

        @Override
        public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (!world.isRemote && !world.isAirBlock(pos)) use(player, (WorldServer) world, pos.toImmutable(), player.getHeldItem(hand));
            return EnumActionResult.SUCCESS;
        }
    }

    private static final class AreaAssembler extends Tool {

        AreaAssembler(String name) { super(name); }

        @Override void use(EntityPlayer player, WorldServer world, BlockPos pos, ItemStack stack) {
            BlockPos first = takeFirst(stack);
            if (first != null) {
                // Before collecting the blocks, because between the world and a ship there are millions
                Ship one = Ships.owning(world, first);
                Ship other = Ships.owning(world, pos);
                BlockPos size = first.subtract(pos);
                if ((one == null) != (other == null)) player.sendMessage(new TextComponentString("Cannot assemble between ship and world!"));
                else if (one != null && one.getId() != other.getId()) player.sendMessage(new TextComponentString("Cannot assemble something between two ships!"));
                else if (Math.max(Math.abs(size.getX()), Math.abs(size.getZ())) >= MAX_SIZE) player.sendMessage(new TextComponentString("The blocks are too far apart"));
                else make(player, world, box(first, pos), 1, 0);
            } else {
                keepFirst(stack, pos);
                player.sendMessage(new TextComponentString("First block selected: (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")"));
            }
        }
    }

    /** Tells whether two blocks of a ship hold together. Both sides answer, because each of them has its own idea. */
    private static final class ConnectionChecker extends Tool {

        ConnectionChecker() { super("connection_checker"); }

        @Override
        public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
            BlockPos first = world.isRemote ? first(stack) : null;
            if (first != null) particles(world, first, EnumParticleTypes.SMOKE_NORMAL, 0, 0, 0);
        }

        @Override
        public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing side, float x, float y, float z) {
            if (world.isAirBlock(pos) || Ships.owning(world, pos) == null || Ships.world(world) == null) return EnumActionResult.PASS;
            ItemStack stack = player.getHeldItem(hand);
            BlockPos first = takeFirst(stack);
            if (first == null) {
                keepFirst(stack, pos);
                if (!world.isRemote) {
                    TextComponentString text = new TextComponentString("First block selected: (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")");
                    text.getStyle().setItalic(true);
                    player.sendMessage(text);
                }
                return EnumActionResult.SUCCESS;
            }
            ConnectionStatus status = Ships.world(world).isConnectedBySolid(pos.getX(), pos.getY(), pos.getZ(), first.getX(), first.getY(), first.getZ(),
                "minecraft:dimension:" + world.provider.getDimension());
            boolean yes = status == ConnectionStatus.CONNECTED;
            boolean no = status == ConnectionStatus.DISCONNECTED;
            player.sendMessage(new TextComponentString((world.isRemote ? TextFormatting.GOLD + "[CLIENTSIDE] " : TextFormatting.LIGHT_PURPLE + "[SERVERSIDE] ")
                + TextFormatting.RESET + "Connected: " + (yes ? TextFormatting.GREEN : no ? TextFormatting.RED : TextFormatting.YELLOW) + status));
            // Redstone dust takes its color from the speed, and no red at all means red
            if (world.isRemote) particles(world, pos, EnumParticleTypes.REDSTONE, yes ? 0.001 : 1, no ? 0 : 1, 0);
            return EnumActionResult.SUCCESS;
        }

        private static void particles(World world, BlockPos at, EnumParticleTypes type, double red, double green, double blue) {
            for (BlockPos pos : BlockPos.getAllInBox(-1, -1, -1, 1, 1, 1)) {
                world.spawnParticle(type, true, at.getX() + 0.5 + pos.getX() * 0.5, at.getY() + 0.5 + pos.getY() * 0.5, at.getZ() + 0.5 + pos.getZ() * 0.5, red, green, blue);
            }
        }
    }
}
