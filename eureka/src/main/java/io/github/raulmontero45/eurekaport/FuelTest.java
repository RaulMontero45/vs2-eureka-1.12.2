package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockHopper;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.valkyrienskies.core.api.ships.ServerShip;

/** Engines on a ship that get their fuel from hoppers, and from tanks as other mods' pipes would do it. */
public final class FuelTest implements AutoTest.Step {

    private static final BlockPos AT = new BlockPos(-340, 190, -340);
    /** Each has a hopper below it. The first two also have one above, and the third one next to it. */
    private static final BlockPos LAVA = new BlockPos(-3, 2, 0);
    private static final BlockPos COAL = new BlockPos(0, 2, 0);
    private static final BlockPos SIDE = new BlockPos(3, 2, 0);
    private static final BlockPos LIQUID = new BlockPos(0, 2, 3);

    private final Minecraft mc = Minecraft.getMinecraft();
    private volatile Boolean result;
    private volatile boolean busy;
    private int ticks;
    private boolean bad;
    private BlockPos deck;
    private int liquidAtFirst;
    private long filledAt;

    @Override
    public Boolean tick() {
        if (result != null || busy) return result;
        busy = true;
        mc.getIntegratedServer().addScheduledTask(() -> {
            try {
                run(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0));
            } catch (Exception e) {
                VS2Port.LOGGER.error("[fuel test] FAILED", e);
                result = false;
            } finally {
                busy = false;
            }
        });
        return null;
    }

    private void run(WorldServer world, EntityPlayerMP player) {
        ticks++;
        if (ticks == 1) build(world, player);
        if (ticks == 40) {
            fuel(world);
            liquid(world);
        }
        // Hoppers move an item every 8 ticks
        if (ticks < 240) return;
        check(world);
        VS2Port.LOGGER.info("[fuel test] {}", bad ? "FAILED" : "PASSED");
        result = !bad;
    }

    private void build(WorldServer world, EntityPlayerMP player) {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(-4, 0, -4), AT.add(4, 0, 4))) {
            world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
            all.add(pos.toImmutable());
        }
        for (BlockPos engine : new BlockPos[] {LAVA, COAL, SIDE, LIQUID}) {
            world.setBlockState(AT.add(engine), EngineBlock.INSTANCE.getDefaultState());
            hopper(world, AT.add(engine).down(), EnumFacing.DOWN);
            all.add(AT.add(engine));
            all.add(AT.add(engine).down());
        }
        for (BlockPos engine : new BlockPos[] {LAVA, COAL}) {
            hopper(world, AT.add(engine).up(), EnumFacing.DOWN);
            all.add(AT.add(engine).up());
        }
        hopper(world, AT.add(SIDE).east(), EnumFacing.WEST);
        all.add(AT.add(SIDE).east());
        ServerShip ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(AT.getX() + 0.5, AT.getY() + 6, AT.getZ() + 8.5, 180, 30);
    }

    private static void hopper(WorldServer world, BlockPos pos, EnumFacing to) { world.setBlockState(pos, Blocks.HOPPER.getDefaultState().withProperty(BlockHopper.FACING, to)); }

    private EngineTile engine(WorldServer world, BlockPos at) { return (EngineTile) world.getTileEntity(deck.add(at)); }
    private IInventory items(WorldServer world, BlockPos at) { return (IInventory) world.getTileEntity(deck.add(at)); }

    private void fuel(WorldServer world) {
        items(world, LAVA.up()).setInventorySlotContents(0, new ItemStack(Items.LAVA_BUCKET));
        items(world, LAVA.up()).setInventorySlotContents(1, new ItemStack(Items.LAVA_BUCKET));
        items(world, COAL.up()).setInventorySlotContents(0, new ItemStack(Blocks.STONE, 5));
        items(world, COAL.up()).setInventorySlotContents(1, new ItemStack(Items.COAL, 10));
        items(world, SIDE.east()).setInventorySlotContents(0, new ItemStack(Items.COAL, 10));
    }

    private void liquid(WorldServer world) {
        EngineTile engine = engine(world, LIQUID);
        IFluidHandler pipe = engine.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, EnumFacing.NORTH);
        FluidStack lava = new FluidStack(FluidRegistry.LAVA, 1000);
        FluidStack special = new FluidStack(FluidRegistry.LAVA, 1000, new NBTTagCompound());
        FluidStack water = new FluidStack(FluidRegistry.WATER, 1000);
        // As long as the bucket, which burns for 20000 ticks
        int fits = (int) (EurekaConfig.engineMinCapacity / (20 * EurekaConfig.engineFuelMultiplier));
        say(pipe.fill(water, true) == 0 && pipe.fill(special, true) == 0, "takes no water and no special lava");
        say(pipe.getTankProperties()[0].canFillFluidType(lava) && !pipe.getTankProperties()[0].canFillFluidType(water), "tells pipes that lava fits, but water doesn't");
        say(pipe.fill(lava, false) == fits && engine.getFuelLeft() == 0, "says that " + pipe.fill(lava, false) + " of " + fits + " mB lava fit, without taking them");
        FluidTank tank = new FluidTank(lava, 1000);
        FluidUtil.tryFluidTransfer(pipe, tank, 1000, true);
        liquidAtFirst = engine.getFuelLeft();
        filledAt = world.getTotalWorldTime();
        say(tank.getFluidAmount() == 1000 - fits, "a tank with 1000 mB has " + tank.getFluidAmount() + " left");
        say(liquidAtFirst == EurekaConfig.engineMinCapacity, "that burns for " + liquidAtFirst + " ticks");
        say(pipe.fill(lava, true) == 0, "a full engine takes no more");
        say(pipe.drain(1000, true) == null, "nothing comes out again");
    }

    private void check(WorldServer world) {
        int bucket = (int) (20000 * EurekaConfig.engineFuelMultiplier);
        EngineTile lava = engine(world, LAVA);
        long passed = world.getTotalWorldTime() - filledAt;
        say(lava.getFuelLeft() >= bucket - passed - 1 && lava.getFuelLeft() < bucket, "a lava bucket from the hopper above burns, " + lava.getFuelLeft() + " of " + bucket + " ticks left");
        say(count(items(world, LAVA.down()), Items.BUCKET) == 1, "the empty bucket is in the hopper below");
        say(count(lava, Items.LAVA_BUCKET) == 1 && count(items(world, LAVA.down()), Items.LAVA_BUCKET) == 0, "the second lava bucket waits in the engine");

        EngineTile coal = engine(world, COAL);
        say(count(coal, Items.COAL) == 9 && coal.getFuelLeft() > 0, "coal from the hopper above: " + count(coal, Items.COAL) + " wait, " + coal.getFuelLeft() + " ticks left");
        say(count(items(world, COAL.up()), Item.getItemFromBlock(Blocks.STONE)) == 5, "stone stays in the hopper above");
        say(items(world, COAL.down()).isEmpty(), "the hopper below takes no coal");

        EngineTile side = engine(world, SIDE);
        say(count(side, Items.COAL) == 9 && side.getFuelLeft() > 0, "coal from the hopper at the side: " + count(side, Items.COAL) + " wait, " + side.getFuelLeft() + " ticks left");

        EngineTile liquid = engine(world, LIQUID);
        int burned = liquidAtFirst - liquid.getFuelLeft();
        // This can run before or after the engine in a tick
        say(Math.abs(burned - passed) <= 1, "liquid lava burned for " + burned + " ticks in " + passed);
        for (EngineTile engine : new EngineTile[] {lava, coal, side, liquid}) say(engine.getHeatLevel() > 0, "the engine is hot: " + engine.getHeat());
    }

    private static int count(IInventory from, Item item) {
        int found = 0;
        for (int slot = 0; slot < from.getSizeInventory(); slot++) if (from.getStackInSlot(slot).getItem() == item) found += from.getStackInSlot(slot).getCount();
        return found;
    }

    private void say(boolean good, String what) {
        VS2Port.LOGGER.info("[fuel test] {}: {}", good ? "ok" : "WRONG", what);
        bad |= !good;
    }
}
