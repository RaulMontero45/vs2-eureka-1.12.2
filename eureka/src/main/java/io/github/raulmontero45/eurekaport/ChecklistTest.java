package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.api.AssemblyListener;
import io.github.raulmontero45.vs2port.api.CopyableBlock;
import io.github.raulmontero45.vs2port.ship.FileErrors;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipyardChunk;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.valkyrienskies.core.api.ships.ServerShip;

/** What docs/roadmap-1.0.md promises and no other test looks at. */
public final class ChecklistTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-1300, 200, 1500);

    /** A chest of a broken mod that fails when it goes away. */
    public static final class Sticky extends TileEntityChest {
        static volatile boolean failing;
        @Override public void invalidate() {
            if (failing) throw new IllegalStateException("This test's chest doesn't want to go");
            super.invalidate();
        }
    }

    private static volatile boolean old;
    static {
        ShipApi.onAssembly(new AssemblyListener() {
            @Override public void beforePaste(WorldServer world, ServerShip from, ServerShip to, CopyableBlock.Centers centers, Map<String, NBTTagCompound> data) {
                if (old) throw new StackOverflowError("This test's addon fails badly");
            }
        });
    }

    private ServerShip sturdy;
    private BlockPos sturdyHome;
    private ServerShip deckShip;
    private BlockPos deck;
    private Entity ride;
    private ServerShip parts;
    private BlockPos partsHome;
    private ServerShip empty;
    private ServerShip inWater;
    private ServerShip inMercury;
    private ServerShip travel;
    private ServerShip longShip;

    public ChecklistTest() {
        super("checklist test");
        steps.add(() -> { up(); return true; });
        steps.add(() -> waited > 40);

        // Blocks that never become part of a ship
        steps.add(() -> {
            BlockPos at = AT.add(-10, 0, 0);
            put(at, Blocks.PLANKS); put(at.east(), Blocks.GLASS); put(at.east(2), Blocks.PLANKS);
            VS2Config.assembleBlacklist = new String[] {"minecraft:glass"};
            ServerShip ship = (ServerShip) ShipApi.makeShip(world, List.of(at, at.east(), at.east(2)));
            VS2Config.assembleBlacklist = new String[0];
            say(ship != null && world.getBlockState(at.east()).getBlock() == Blocks.GLASS && world.isAirBlock(at), "VS2's setting keeps glass out of a ship");
            if (ship != null) delete(ship);
            world.setBlockToAir(at.east());
            put(at, HelmBlock.OAK); put(at.east(), Blocks.PLANKS); put(at.east(2), Blocks.GOLD_BLOCK);
            EurekaConfig.assembleBlacklist = new String[] {"minecraft:gold_block"};
            boolean without = !ShipBlocks.connectedTo(world, at).contains(at.east(2));
            EurekaConfig.assembleBlacklist = new String[0];
            say(without && ShipBlocks.connectedTo(world, at).contains(at.east(2)), "Eureka's setting keeps gold out of a ship, and only while it is set");
            for (int i = 0; i < 3; i++) world.setBlockToAir(at.east(i));
            return true;
        });

        // Weights, an addon's balloon, and parts that are counted again
        steps.add(() -> {
            List<BlockPos> all = new ArrayList<>();
            for (int i = 0; i < 4; i++) { put(AT.add(-10, 0, i), BalloonBlock.ALL.get(i)); all.add(AT.add(-10, 0, i)); }
            parts = (ServerShip) ShipApi.makeShip(world, all);
            parts.setStatic(true);
            near(mass(parts), 2000, "the weight of four balloons");
            partsHome = new BlockPos(ShipApi.toShip(parts, new Vec3d(AT).add(-9.5, 0.5, 0.5)));
            world.setBlockState(partsHome.up(), TestBlocks.balloon.getDefaultState());
            world.setBlockState(partsHome.up().south(), HelmBlock.OAK.getDefaultState());
            EurekaControl control = EurekaApi.getShipControl(world, partsHome);
            say(control != null && control.balloons == 5 && control.helms == 1, "an addon's balloon counts like Eureka's: " + (control == null ? null : control.balloons));
            if (control == null) return true;
            control.balloons = 99;
            control.helms = 0;
            return true;
        });
        steps.add(() -> {
            List<BlockPos> all = new ArrayList<>();
            for (int i = 0; i < 3; i++) { put(AT.add(-14, 0, i), Blocks.STONE); all.add(AT.add(-14, 0, i)); }
            empty = (ServerShip) ShipApi.makeShip(world, all);
            empty.setStatic(true);
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> {
            // As if the file with its blocks was gone
            empty.getActiveChunksSet().forEach((x, z) -> {
                Chunk chunk = world.getChunk(x, z);
                ExtendedBlockStorage[] storages = chunk.getBlockStorageArray();
                for (int i = 0; i < storages.length; i++) storages[i] = Chunk.NULL_BLOCK_STORAGE;
            });
            CoreManager.ships().checkShipsAgain();
            return true;
        });
        steps.add(() -> waited > 60);
        steps.add(() -> {
            EurekaControl control = EurekaApi.getShipControl(world, partsHome);
            say(control != null && control.balloons == 5 && control.helms == 1, "wrong numbers of Eureka's parts are corrected: " + (control == null ? null : control.balloons + " balloons, " + control.helms + " helms"));
            say(CoreManager.ships().getShips().getAllShips().getById(empty.getId()) == null, "a ship without blocks is removed");
            say(CoreManager.ships().getShips().getAllShips().getById(parts.getId()) != null, "and the others stay");
            delete(parts);
            return true;
        });

        // Errors that no mod should make
        steps.add(() -> {
            BlockPos at = AT.add(-10, 0, 0);
            List<BlockPos> all = List.of(at, at.east(), at.east(2), at.up());
            GameRegistry.registerTileEntity(Sticky.class, new ResourceLocation("eurekaport", "test_sticky"));
            for (int i = 0; i < 3; i++) put(at.east(i), Blocks.PLANKS);
            put(at.up(), Blocks.CHEST);
            world.setTileEntity(at.up(), new Sticky());
            ((Sticky) world.getTileEntity(at.up())).setInventorySlotContents(3, new ItemStack(Items.DIAMOND, 5));
            long ships = shipCount();
            old = true;
            boolean failed = false;
            try { ShipApi.makeShip(world, all); } catch (StackOverflowError e) { failed = true; }
            say(failed && shipCount() == ships && all.stream().noneMatch(world::isAirBlock), "an addon that fails badly leaves the blocks where they were");
            old = false;
            Sticky.failing = true;
            sturdy = (ServerShip) ShipApi.makeShip(world, all);
            Sticky.failing = false;
            sturdy.setStatic(true);
            sturdyHome = new BlockPos(ShipApi.toShip(sturdy, new Vec3d(at).add(0.5, 0.5, 0.5)));
            say(all.stream().allMatch(world::isAirBlock) && world.getTileEntity(at.up()) == null, "a chest that fails while it goes is gone from the world");
            say(diamonds(sturdyHome.up()) == 5, "and is on the ship with its contents, " + diamonds(sturdyHome.up()));
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            old = true;
            boolean failed = false;
            try { ShipBuilder.land(CoreManager.ships(), world, sturdy); } catch (StackOverflowError e) { failed = true; }
            old = false;
            say(failed, "landing fails badly");
            return true;
        });
        steps.add(() -> waited > 60);
        steps.add(() -> {
            say(CoreManager.ships().getShips().getAllShips().getById(sturdy.getId()) != null && diamonds(sturdyHome.up()) == 5, "and the ship stays, with its chest");
            // As if its file could not be read
            ExtendedBlockStorage[] storages = world.getChunk(sturdyHome).getBlockStorageArray();
            saved = storages.clone();
            java.util.Arrays.fill(storages, Chunk.NULL_BLOCK_STORAGE);
            ((ShipyardChunk) world.getChunk(sturdyHome)).vs2port$setNew(true);
            CoreManager.ships().checkShipsAgain();
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> {
            say(CoreManager.ships().getShips().getAllShips().getById(sturdy.getId()) != null && Math.abs(mass(sturdy) - 1500) < 5000 && mass(sturdy) > 1000, "a ship whose blocks could not be loaded is kept, " + mass(sturdy) + " kg");
            String refused = "nothing";
            try { ShipBuilder.land(CoreManager.ships(), world, sturdy); } catch (IllegalArgumentException e) { refused = e.getMessage(); }
            say(refused.contains("could not be loaded"), "and can't land: " + refused);
            System.arraycopy(saved, 0, world.getChunk(sturdyHome).getBlockStorageArray(), 0, saved.length);
            ((ShipyardChunk) world.getChunk(sturdyHome)).vs2port$setNew(false);
            CoreManager.ships().checkShipsAgain();
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> {
            FileErrors.pretend = true;
            ShipBuilder.land(CoreManager.ships(), world, sturdy);
            return true;
        });
        steps.add(() -> waited > 30);
        steps.add(() -> { say(!CoreManager.ships().saver().isDone(), "with a full disk, the move waits to be saved"); FileErrors.pretend = false; return true; });
        steps.add(() -> waited > 130);
        steps.add(() -> {
            say(CoreManager.ships().saver().isDone(), "and is saved once there is room again");
            say(diamonds(AT.add(-10, 1, 0)) == 5, "the chest is back in the world with its contents");
            for (BlockPos pos : List.of(AT.add(-10, 1, 0), AT.add(-10, 0, 0), AT.add(-9, 0, 0), AT.add(-8, 0, 0))) { world.removeTileEntity(pos); world.setBlockToAir(pos); }
            return true;
        });

        // Iron sinks in water and floats on another mod's mercury
        steps.add(() -> {
            pool(AT.add(-10, -8, 0), Blocks.WATER);
            pool(AT.add(-18, -8, 0), TestBlocks.mercury);
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> { inWater = iron(AT.add(-8, -3, 2)); inMercury = iron(AT.add(-16, -3, 2)); return true; });
        steps.add(() -> waited > 160);
        steps.add(() -> {
            double water = y(inWater) - AT.getY() + 8;
            double mercury = y(inMercury) - AT.getY() + 8;
            say(water < 1.8, "iron sinks to the ground in water, " + water);
            say(mercury > 3, "and floats on mercury from another mod, " + mercury);
            delete(inWater);
            delete(inMercury);
            for (BlockPos pos : BlockPos.getAllInBox(AT.add(-18, -8, 0), AT.add(-6, -4, 4))) world.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            return true;
        });

        // The server kicks who flies, but not who rides on a high ship
        steps.add(() -> {
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(8, 0, 8))) { put(pos, Blocks.PLANKS); all.add(pos.toImmutable()); }
            deckShip = (ServerShip) ShipApi.makeShip(world, all);
            deckShip.setStatic(true);
            deck = new BlockPos(ShipApi.toShip(deckShip, new Vec3d(AT).add(0.5, 0.5, 0.5)));
            return true;
        });
        for (boolean boat : new boolean[] {false, true}) {
            String what = boat ? "a boat" : "a pig";
            steps.add(() -> waited > 20);
            steps.add(() -> {
                stopHovering();
                Vec3d at = ShipApi.toWorld(deckShip, new Vec3d(deck).add(4.5, 1.05, 4.5));
                player.setGameType(GameType.SURVIVAL);
                player.connection.setPlayerLocation(at.x, at.y, at.z - 1.5, 0, 0);
                if (boat) ride = new EntityBoat(world, at.x, at.y, at.z);
                else {
                    EntityPig pig = new EntityPig(world);
                    pig.tasks.taskEntries.clear();
                    pig.setSaddled(true);
                    pig.enablePersistence();
                    ride = pig;
                    ride.setPosition(at.x, at.y, at.z);
                }
                world.spawnEntity(ride);
                return true;
            });
            steps.add(() -> waited > 10);
            steps.add(() -> player.startRiding(ride) || waited > 20);
            steps.add(() -> { world.getMinecraftServer().setAllowFlight(false); return true; });
            steps.add(() -> waited > 140 || player.hasDisconnected());
            steps.add(() -> {
                say(!player.hasDisconnected() && player.getRidingEntity() == ride, "who rides " + what + " on a high ship isn't kicked");
                double y = ShipApi.toShip(deckShip, ride.getPositionVector()).y - deck.getY();
                say(Math.abs(y - 1) < 0.15, what + " stays on deck, at " + y);
                world.getMinecraftServer().setAllowFlight(true);
                player.dismountRidingEntity();
                ride.setDead();
                player.setGameType(GameType.CREATIVE);
                up();
                return true;
            });
        }

        // Another dimension in the very moment a ship is made
        steps.add(() -> waited > 20);
        steps.add(() -> {
            stopHovering();
            delete(deckShip);
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(2, 0, 2))) { put(pos, Blocks.PLANKS); all.add(pos.toImmutable()); }
            travel = (ServerShip) ShipApi.makeShip(world, all);
            travel.setStatic(true);
            deck = new BlockPos(ShipApi.toShip(travel, new Vec3d(AT).add(0.5, 0.5, 0.5)));
            player.changeDimension(-1, above(120));
            return true;
        });
        steps.add(() -> waited > 100);
        steps.add(() -> {
            say(player.dimension == -1, "the player is in the nether");
            BlockPos here = new BlockPos(player.getPositionVector()).down(2);
            player.world.setBlockState(here, Blocks.GOLD_BLOCK.getDefaultState());
            seen = here;
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            say(client(seen) == Blocks.GOLD_BLOCK, "and sees blocks change there");
            player.changeDimension(0, above(AT.getY() + 5));
            return true;
        });
        steps.add(() -> waited > 10);
        steps.add(() -> { up(); return true; });
        steps.add(() -> waited > 80);
        steps.add(() -> {
            say(client(deck) == Blocks.PLANKS, "after coming back, the player's game has the ship's blocks: " + client(deck));
            say(client(AT) == Blocks.AIR, "and not the old ones: " + client(AT));
            put(AT.down(3), Blocks.GOLD_BLOCK);
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            say(client(AT.down(3)) == Blocks.GOLD_BLOCK, "and blocks still change near the ship");
            world.setBlockToAir(AT.down(3));
            delete(travel);
            return true;
        });

        // The far end of a long ship
        steps.add(() -> {
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(2, 0, 110))) { put(pos, pos.getZ() / 10 % 2 == 0 ? Blocks.PLANKS : Blocks.QUARTZ_BLOCK); all.add(pos.toImmutable()); }
            for (BlockPos pos : BlockPos.getAllInBox(AT.add(0, 1, 110), AT.add(2, 12, 110))) { put(pos, Blocks.GOLD_BLOCK); all.add(pos.toImmutable()); }
            longShip = (ServerShip) ShipApi.makeShip(world, all);
            longShip.setStatic(true);
            hover(AT.getX() + 1.5, AT.getY() + 6, AT.getZ() - 12, 0, 8);
            return true;
        });
        steps.add(() -> waited > 100);
        steps.add(() -> {
            Minecraft mc = Minecraft.getMinecraft();
            mc.addScheduledTask(() -> { ScreenShotHelper.saveScreenshot(mc.gameDir, "checklist-long.png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer()); });
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> { delete(longShip); return true; });
        steps.add(() -> waited > 45);
    }

    private BlockPos seen;
    private ExtendedBlockStorage[] saved;

    private int diamonds(BlockPos chest) { return world.getTileEntity(chest) instanceof TileEntityChest one ? one.getStackInSlot(3).getCount() : -1; }

    private void up() { hover(AT.getX() - 4, AT.getY() + 5, AT.getZ() - 8, 0, 35); }
    private void put(BlockPos pos, Block block) { world.setBlockState(pos, block.getDefaultState(), 2); }
    private void delete(ServerShip ship) { ShipBuilder.delete(CoreManager.ships(), world, ship, true, false); }
    private static double y(ServerShip ship) { return ship.getTransform().getPositionInWorld().y(); }
    private static Block client(BlockPos pos) { return Minecraft.getMinecraft().world.getBlockState(pos).getBlock(); }

    /** Five by five, with four blocks of liquid on a floor. */
    private void pool(BlockPos corner, Block liquid) {
        for (BlockPos pos : BlockPos.getAllInBox(corner, corner.add(4, 4, 4))) {
            boolean wall = pos.getY() == corner.getY() || pos.getX() == corner.getX() || pos.getX() == corner.getX() + 4 || pos.getZ() == corner.getZ() || pos.getZ() == corner.getZ() + 4;
            put(pos, wall ? Blocks.GLASS : liquid);
        }
    }

    private ServerShip iron(BlockPos pos) {
        put(pos, Blocks.IRON_BLOCK);
        return (ServerShip) ShipApi.makeShip(world, List.of(pos));
    }

    private static ITeleporter above(int y) {
        return new ITeleporter() {
            @Override public void placeEntity(World world, Entity entity, float yaw) {
                entity.setLocationAndAngles(world.provider.getDimension() == 0 ? AT.getX() - 4 : 20, y, world.provider.getDimension() == 0 ? AT.getZ() - 8 : 20, 0, 35);
                entity.motionX = entity.motionY = entity.motionZ = 0;
            }
        };
    }
}
