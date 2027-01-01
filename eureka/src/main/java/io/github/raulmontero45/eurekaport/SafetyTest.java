package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityMinecartEmpty;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameType;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;

/** What must never happen: kicked riders, lost players, half moved blocks, and addons that stop the physics. */
public final class SafetyTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-1300, 200, 900);

    /** Contents that can't be saved, like those of a broken mod. */
    public static final class Broken extends TileEntityChest {
        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) { throw new IllegalStateException("This test's chest can't be saved"); }
    }

    private static volatile boolean failing;
    static { ShipApi.onPhysicsTick(level -> { if (failing) throw new IllegalStateException("This test's addon fails"); }); }

    private final List<Entity> made = new ArrayList<>();
    private ServerShip ship;
    private ServerShip falling;
    private BlockPos deck;
    private EntityHorse horse;
    private EntityPig near;
    private EntityMinecartEmpty cart;
    private double height;
    private int oldPlayer;

    public SafetyTest() {
        super("safety test");
        steps.add(() -> { hover(AT.getX() + 6, AT.getY() + 5, AT.getZ() - 7, 0, 35); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { build(); return true; });
        steps.add(() -> waited > 20);

        // Nothing moves if something can't
        steps.add(() -> {
            BlockPos floor = AT.add(20, 0, 0);
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos pos : BlockPos.getAllInBox(floor, floor.add(2, 0, 2))) { world.setBlockState(pos, Blocks.STONE.getDefaultState()); all.add(pos.toImmutable()); }
            world.setBlockState(floor.up(), Blocks.CHEST.getDefaultState());
            ((IInventory) world.getTileEntity(floor.up())).setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 7));
            world.setBlockState(floor.add(2, 1, 2), Blocks.CHEST.getDefaultState());
            world.setTileEntity(floor.add(2, 1, 2), new Broken());
            all.add(floor.up());
            all.add(floor.add(2, 1, 2));
            long ships = shipCount();
            String refused = "nothing";
            try { ShipApi.makeShip(world, all); } catch (IllegalArgumentException e) { refused = e.getMessage(); }
            say(refused.contains("can't be moved"), "a broken chest is refused: " + refused);
            say(shipCount() == ships && all.stream().noneMatch(world::isAirBlock) && ((IInventory) world.getTileEntity(floor.up())).getStackInSlot(0).getCount() == 7, "and everything is where it was");
            for (BlockPos pos : all) { world.removeTileEntity(pos); world.setBlockToAir(pos); }

            world.setBlockState(deck.add(11, 1, 7), Blocks.CHEST.getDefaultState());
            world.setTileEntity(deck.add(11, 1, 7), new Broken());
            refused = "nothing";
            try { ShipBuilder.land(CoreManager.ships(), world, ship); } catch (IllegalArgumentException e) { refused = e.getMessage(); }
            say(refused.contains("can't be moved") || refused.contains("in the way"), "the ship with one can't land: " + refused);
            world.removeTileEntity(deck.add(11, 1, 7));
            world.setBlockToAir(deck.add(11, 1, 7));
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> { say(world.getBlockState(deck).getBlock() == Blocks.PLANKS && ShipApi.shipAt(world, deck) != null, "and stays a ship"); return true; });

        // Riding
        steps.add(() -> {
            world.getMinecraftServer().setAllowFlight(false);
            stopHovering();
            player.setGameType(GameType.SURVIVAL);
            horse = put(new EntityHorse(world), world(6.5, 1.05, 4.5));
            horse.setHorseTamed(true);
            horse.replaceItemInInventory(400, new ItemStack(Items.SADDLE));
            Vec3d at = world(6.5, 1.05, 3.5);
            player.connection.setPlayerLocation(at.x, at.y, at.z, 0, 0);
            return true;
        });
        steps.add(() -> waited > 10);
        steps.add(() -> player.startRiding(horse) || waited > 20);
        steps.add(() -> waited > 200 || player.hasDisconnected());
        steps.add(() -> {
            say(!player.hasDisconnected() && player.getRidingEntity() == horse, "a rider on a high ship isn't kicked for flying");
            Vec3d at = inShip(horse);
            say(Math.abs(at.y - 1) < 0.1, "the horse stands on deck, at " + at);
            player.dismountRidingEntity();
            horse.setDead();
            world.getMinecraftServer().setAllowFlight(true);
            return true;
        });

        // An explosion among the ship's blocks, a mob next to it in the world
        steps.add(() -> {
            near = put(new EntityPig(world), world(1.5, 1.05, 1.5));
            command("tp " + near.getUniqueID() + " " + (deck.getX() + 3) + " " + (deck.getY() + 1) + " " + (deck.getZ() + 2));
            Vec3d at = inShip(near);
            say(Math.abs(at.x - 3.5) < 1 && Math.abs(at.y - 1) < 0.3 && Math.abs(at.z - 2.5) < 1, "/tp brings a mob to a block of the ship, at " + at);
            world.newExplosion(null, deck.getX() + 4.5, deck.getY() + 2.5, deck.getZ() + 2.5, 2, false, false);
            say(near.getHealth() < near.getMaxHealth(), "an explosion on the ship hurts it, health " + near.getHealth());
            ShipBlocksNearby.RainHit rain = ShipBlocksNearby.rainHit(world, new BlockPos(world(6.5, 0.5, 6.5)).down(3));
            say(rain != null && Math.abs(rain.height() - world(6.5, 1, 6.5).y) < 0.01, "rain falls on the deck's real height: " + rain);
            world.setBlockState(deck.add(9, 2, 2), BalloonBlock.PLAIN.getDefaultState());
            EntitySnowball ball = new EntitySnowball(world);
            Vec3d from = world(9.5, 2.5, 5.5);
            Vec3d way = world(9.5, 2.5, 2.5).subtract(from).normalize();
            ball.setPosition(from.x, from.y, from.z);
            ball.shoot(way.x, way.y, way.z, 1, 0);
            world.spawnEntity(ball);
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> { say(world.isAirBlock(deck.add(9, 2, 2)), "a snowball pops a balloon"); return true; });

        // Dying and waking up in a bed on a deck that isn't at a whole height
        steps.add(() -> {
            BlockPos bed = deck.add(6, 1, 6);
            world.setBlockState(bed, Blocks.BED.getDefaultState().withProperty(net.minecraft.block.BlockBed.PART, net.minecraft.block.BlockBed.EnumPartType.FOOT).withProperty(net.minecraft.block.BlockBed.FACING, EnumFacing.EAST), 2);
            world.setBlockState(bed.east(), Blocks.BED.getDefaultState().withProperty(net.minecraft.block.BlockBed.PART, net.minecraft.block.BlockBed.EnumPartType.HEAD).withProperty(net.minecraft.block.BlockBed.FACING, EnumFacing.EAST), 2);
            player.setSpawnPoint(bed.east(), false);
            oldPlayer = System.identityHashCode(player);
            say(shows(), "the player gets the ship's chunks");
            player.setHealth(0);
            player.onDeath(net.minecraft.util.DamageSource.OUT_OF_WORLD);
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> { Minecraft.getMinecraft().addScheduledTask(() -> { Minecraft.getMinecraft().player.respawnPlayer(); Minecraft.getMinecraft().displayGuiScreen(null); }); return true; });
        steps.add(() -> System.identityHashCode(player) != oldPlayer || waited > 100);
        steps.add(() -> waited > 60);
        steps.add(() -> {
            say(System.identityHashCode(player) != oldPlayer, "the player is back");
            Vec3d at = inShip(player);
            say(at.y > 0.95 && at.y < 2 && at.x > 2 && at.x < 11 && at.z > 2 && at.z < 9.5, "and stands on deck next to the bed, at " + at);
            say(shows(), "and still gets the ship's chunks");
            player.setGameType(GameType.CREATIVE);
            hover(AT.getX() + 6, AT.getY() + 5, AT.getZ() - 7, 0, 35);
            return true;
        });

        // An addon that fails, and a ship that is gone under its rider
        steps.add(() -> {
            BlockPos floor = AT.add(-12, 10, 0);
            List<BlockPos> all = new ArrayList<>();
            for (BlockPos pos : BlockPos.getAllInBox(floor, floor.add(3, 0, 3))) { world.setBlockState(pos, Blocks.PLANKS.getDefaultState()); all.add(pos.toImmutable()); }
            failing = true;
            falling = (ServerShip) ShipApi.makeShip(world, all);
            height = falling.getTransform().getPositionInWorld().y();
            return true;
        });
        steps.add(() -> waited > 200 || falling.getTransform().getPositionInWorld().y() < height - 2);
        steps.add(() -> {
            say(falling.getTransform().getPositionInWorld().y() < height - 2, "ships move although an addon fails 60 times a second, from " + height + " to " + falling.getTransform().getPositionInWorld().y());
            failing = false;
            falling.setStatic(true);
            BlockPos home = new BlockPos(falling.getTransform().getPositionInShip().x(), falling.getTransform().getPositionInShip().y(), falling.getTransform().getPositionInShip().z());
            world.setBlockState(home.up(), Blocks.RAIL.getDefaultState());
            cart = new EntityMinecartEmpty(world, home.getX() + 0.5, home.getY() + 1.1, home.getZ() + 0.5);
            world.spawnEntity(cart);
            made.add(cart);
            stopHovering();
            player.startRiding(cart);
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            say(player.getRidingEntity() == cart, "the player sits in a minecart on it");
            ShipBuilder.delete(CoreManager.ships(), world, falling, true, false);
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            say((!player.isRiding() || player.getRidingEntity().getDistance(player) < 2) && player.getDistance(AT.getX() - 10, AT.getY(), AT.getZ() + 2) < 200, "when the ship is deleted, the player stays there, with the minecart or without, at " + player.getPositionVector());
            hover(AT.getX() + 6, AT.getY() + 5, AT.getZ() - 7, 0, 35);
            return true;
        });

        // How it looks: behind a seat of a tilted ship
        steps.add(() -> waited > 20);
        steps.add(() -> {
            stopHovering();
            Vector3d place = new Vector3d(ship.getTransform().getPositionInWorld());
            CoreManager.ships().getShips().teleportShip(ship, CoreManager.core().newShipTeleportData(place, new Quaterniond().rotateY(Math.toRadians(30)).rotateZ(Math.toRadians(25)), new Vector3d(), new Vector3d(), null, null, null));
            world.setBlockState(deck.add(6, 1, 1), HelmBlock.OAK.getDefaultState());
            world.setBlockState(deck.add(3, 1, 3), BalloonBlock.PLAIN.getDefaultState());
            return ShipApi.sit(player, deck.add(6, 1, 1), new Vec3d(deck).add(6.5, 1, 2.5), EnumFacing.NORTH);
        });
        steps.add(() -> waited > 20);
        steps.add(() -> { view(1); return true; });
        steps.add(() -> waited > 30);
        steps.add(() -> { picture("behind"); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { view(2); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { picture("front"); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> {
            view(0);
            player.dismountRidingEntity();
            return true;
        });
        steps.add(() -> waited > 10);
        steps.add(() -> {
            say(player.getDistance(AT.getX() + 6, AT.getY(), AT.getZ() + 4) < 30, "who leaves the seat is near the ship, at " + player.getPositionVector());
            say(AnchorBlock.INSTANCE.canHarvestBlock(world, deck, player) && BallastBlock.INSTANCE.canHarvestBlock(world, deck, player), "anchors and ballast drop by hand");
            hover(AT.getX() + 6, AT.getY() + 5, AT.getZ() - 7, 0, 35);
            made.forEach(Entity::setDead);
            ShipBuilder.delete(CoreManager.ships(), world, ship, true, false);
            return true;
        });
        steps.add(() -> waited > 45);
    }

    private static void view(int which) { Minecraft.getMinecraft().addScheduledTask(() -> { Minecraft.getMinecraft().gameSettings.thirdPersonView = which; }); }

    private static void picture(String name) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> { ScreenShotHelper.saveScreenshot(mc.gameDir, "safety-" + name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer()); });
    }

    private boolean shows() {
        PlayerChunkMapEntry entry = world.getPlayerChunkMap().getEntry(deck.getX() >> 4, deck.getZ() >> 4);
        return entry != null && entry.containsPlayer(player);
    }

    private Vec3d inShip(Entity entity) { return ShipApi.toShip(ship, entity.getPositionVector()).subtract(new Vec3d(deck)); }
    private Vec3d world(double x, double y, double z) { return ShipApi.toWorld(ship, new Vec3d(deck).add(x, y, z)); }

    private void build() {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(12, 0, 8))) {
            world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
            all.add(pos.toImmutable());
        }
        ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
        Vector3d place = new Vector3d(ship.getTransform().getPositionInWorld()).add(0, 0.4, 0);
        CoreManager.ships().getShips().teleportShip(ship, CoreManager.core().newShipTeleportData(place, new Quaterniond().rotateY(Math.toRadians(30)), new Vector3d(), new Vector3d(), null, null, null));
    }

    private <T extends EntityLiving> T put(T mob, Vec3d at) {
        mob.tasks.taskEntries.clear();
        mob.setPosition(at.x, at.y, at.z);
        mob.enablePersistence();
        world.spawnEntity(mob);
        made.add(mob);
        return mob;
    }
}
