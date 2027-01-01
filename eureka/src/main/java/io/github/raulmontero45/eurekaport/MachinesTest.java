package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCauldron;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.BlockShulkerBox;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.item.EntityMinecartEmpty;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.PhysLevel;
import org.valkyrienskies.core.internal.ships.VsiServerShip;

/** What pushes, pulls and carries on a turned ship: shulker boxes, pistons, fishing rods and boats. */
public final class MachinesTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-700, 200, 700);
    private static final int LENGTH = 15;

    private final List<Entity> made = new ArrayList<>();
    private ServerShip ship;
    private BlockPos deck;
    private volatile boolean sailing;
    private EntityPig beside;
    private EntityPig pushed;
    private EntityPig launched;
    private EntityChicken bird;
    private EntityMinecart cart;
    private EntityBoat boat;
    private EntityFishHook hook;
    private Vec3d hookAt;
    private Vec3d boatAt;
    private int lifts;

    public MachinesTest() {
        super("machines test");
        ShipApi.onPhysicsTick(this::sail);
        steps.add(() -> { hover(AT.getX() + 7, AT.getY() + 5, AT.getZ() - 6, 0, 35); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { build(); return true; });
        steps.add(() -> waited > 30);
        steps.add(() -> { machines(); return true; });
        steps.add(() -> waited > 10);

        // Shulker boxes
        steps.add(() -> { beside = pig(3.5, 1, 1.5); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> { open(2, 1); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { near(beside, 3.95, 1, 1.5, 0.5, "a shulker box pushes a pig"); close(2, 1); stand(2.5, 2, 4.5); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { near(player, 2.5, 2, 4.5, 0.3, "the player stands on another"); open(2, 4); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { near(player, 2.5, 2.5, 4.5, 0.3, "and it lifts them"); close(2, 4); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { near(player, 2.5, 2, 4.5, 0.3, "and lets them down"); return true; });

        // A cauldron
        steps.add(() -> {
            world.setBlockState(deck.add(13, 1, 1), Blocks.CAULDRON.getDefaultState().withProperty(BlockCauldron.LEVEL, 3));
            bird = put(new EntityChicken(world), 13.5, 1.35, 1.5);
            bird.setEntityInvulnerable(true);
            bird.setFire(20);
            return true;
        });
        steps.add(() -> waited > 5);
        steps.add(() -> {
            int level = world.getBlockState(deck.add(13, 1, 1)).getValue(BlockCauldron.LEVEL);
            say(!bird.isBurning() && level == 2, "a cauldron puts out a burning chicken at " + inShip(bird) + ", and has less water: " + level);
            return true;
        });

        // Pistons
        steps.add(() -> { pushed = pig(7.5, 1, 1.5); launched = pig(10.6, 1, 6.5); stand(6.5, 3, 4.5); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { near(player, 6.5, 3, 4.5, 0.3, "the player stands on a piston's block"); power(5, 1); return true; });
        steps.add(() -> waited > 15);
        steps.add(() -> { near(pushed, 8.45, 1, 1.5, 0.5, "a piston pushes a pig"); return true; });
        steps.add(() -> {
            // Every other time, the player's game stands still and gets everything at once
            if (lifts % 2 == 1) Minecraft.getMinecraft().addScheduledTask(() -> {
                try { Thread.sleep(400); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            });
            power(5, 4);
            return true;
        });
        steps.add(() -> waited > 15);
        steps.add(() -> { near(player, 6.5, 4, 4.5, 0.3, "a piston lifts the player"); world.setBlockToAir(deck.add(5, 1, 4)); return true; });
        steps.add(() -> waited > 15);
        steps.add(() -> {
            near(player, 6.5, 3, 4.5, 0.3, "and lets them down");
            if (++lifts < Integer.getInteger("vs2port.lifts", 6)) step -= 5;
            return true;
        });
        steps.add(() -> { power(7, 6); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            Vec3d at = inShip(launched);
            say(at.x > 12.5 && Math.abs(at.z - 6.5) < 0.8 && at.y > -60, "a piston with slime throws a pig along the ship, to " + at);
            return true;
        });

        // Fishing rods and boats
        steps.add(() -> { stand(1.5, 1, 6.5); load(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { near(player, 1.5, 1, 6.5, 0.3, "the player stands on deck"); return true; });
        steps.add(() -> { sailing = true; ship.setStatic(false); return true; });
        // On a busy computer there are ticks in which the physics, and so the ship, stands still
        steps.add(() -> waited > 40 && ShipEntities.speedToWorld(ship, new Vec3d(deck).add(5, 3, 7.5), 0, 0, 0).length() > 0.1 || waited > 200);
        steps.add(() -> { cast(); return true; });
        steps.add(() -> waited > 25);
        steps.add(() -> { hookAt = inShip(hook); boatAt = inShip(boat); say(!hook.isDead && hookAt.y > 0.5 && hookAt.y < 1.5, "a fishing hook lands on deck at " + hookAt + ", the player is at " + inShip(player)); return true; });
        steps.add(() -> waited > 60);
        steps.add(() -> { carried(); return true; });
        steps.add(() -> waited > 5);
        steps.add(() -> { catchCart(); return true; });
        steps.add(() -> hook.caughtEntity != null || waited > 15);
        steps.add(() -> waited > 3);
        steps.add(() -> { reel(); return true; });
        steps.add(() -> waited > 10);
        steps.add(() -> {
            Vec3d at = inShip(cart);
            say(ShipyardEntities.isThere(cart) && at.x < 8.3 && at.x > 2 && Math.abs(at.z - 5.5) < 2, "and comes closer: " + at);
            for (Entity one : made) one.setDead();
            sailing = false;
            ship.setStatic(true);
            ShipBuilder.land(CoreManager.ships(), world, ship);
            return true;
        });
        steps.add(() -> waited > 45);
    }

    private static Entity seen(Entity entity) { return Minecraft.getMinecraft().world.getEntityByID(entity.getEntityId()); }
    private Vec3d inShip(Entity entity) { return ShipyardEntities.isThere(entity) ? entity.getPositionVector().subtract(new Vec3d(deck)) : ShipApi.toShip(ship, entity.getPositionVector()).subtract(new Vec3d(deck)); }
    private Vec3d world(double x, double y, double z) { return ShipApi.toWorld(ship, new Vec3d(deck).add(x, y, z)); }

    private void near(Entity entity, double x, double y, double z, double most, String what) {
        Vec3d at = inShip(entity);
        // A turned pig or player touches a block a bit earlier than one that stands in line with it
        say(Math.abs(at.x - x) < most && Math.abs(at.y - y) < 0.2 && Math.abs(at.z - z) < most, what + ": at " + at + ", expected " + new Vec3d(x, y, z));
    }

    private void build() {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(LENGTH - 1, 0, 8))) {
            world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
            all.add(pos.toImmutable());
        }
        ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
        ((VsiServerShip) ship).unsafeSetKinematics(CoreManager.core().newBodyKinematics(new Vector3d(), new Vector3d(), CoreManager.core().newBodyTransform(
            new Vector3d(ship.getTransform().getPositionInWorld()), new Quaterniond().rotateY(Math.toRadians(30)), new Vector3d(1), new Vector3d(ship.getTransform().getPositionInShip()))));
    }

    /** Three blocks per second, and it turns. Runs in the physics. */
    private void sail(PhysLevel level) {
        PhysShip there = sailing ? level.getShipById(ship.getId()) : null;
        if (there == null) return;
        there.applyInvariantForce(new Vector3d(3, 0, 0).sub(there.getVelocity()).mul(4).add(0, 10, 0).mul(there.getMass()));
        there.applyWorldTorque(there.getMomentOfInertia().transform(new Vector3d(0, 0.1, 0).sub(there.getAngularVelocity()).mul(4)));
    }

    private void machines() {
        for (int z : new int[] {1, 4}) world.setBlockState(deck.add(2, 1, z), Blocks.PURPLE_SHULKER_BOX.getDefaultState().withProperty(BlockShulkerBox.FACING, z == 1 ? EnumFacing.EAST : EnumFacing.UP));
        piston(Blocks.PISTON, 6, 1, EnumFacing.EAST);
        piston(Blocks.STICKY_PISTON, 6, 4, EnumFacing.UP);
        world.setBlockState(deck.add(6, 2, 4), Blocks.PLANKS.getDefaultState());
        piston(Blocks.PISTON, 8, 6, EnumFacing.EAST);
        world.setBlockState(deck.add(9, 1, 6), Blocks.SLIME_BLOCK.getDefaultState());
    }

    private void piston(Block block, int x, int z, EnumFacing facing) { world.setBlockState(deck.add(x, 1, z), block.getDefaultState().withProperty(BlockDirectional.FACING, facing)); }
    private void power(int x, int z) { world.setBlockState(deck.add(x, 1, z), Blocks.REDSTONE_BLOCK.getDefaultState()); }
    private void open(int x, int z) { ((TileEntityShulkerBox) world.getTileEntity(deck.add(x, 1, z))).openInventory(player); }
    private void close(int x, int z) { ((TileEntityShulkerBox) world.getTileEntity(deck.add(x, 1, z))).closeInventory(player); }

    private EntityPig pig(double x, double y, double z) {
        EntityPig pig = new EntityPig(world);
        pig.tasks.taskEntries.clear();
        pig.setEntityInvulnerable(true);
        return put(pig, x, y, z);
    }

    private <T extends Entity> T put(T entity, double x, double y, double z) {
        Vec3d at = world(x, y + 0.02, z);
        entity.setPosition(at.x, at.y, at.z);
        world.spawnEntity(entity);
        made.add(entity);
        return entity;
    }

    private void stand(double x, double y, double z) {
        stopHovering();
        player.capabilities.isFlying = false;
        player.sendPlayerAbilities();
        Vec3d at = world(x, y + 0.05, z);
        player.connection.setPlayerLocation(at.x, at.y, at.z, 0, 30);
    }

    private void load() {
        cart = new EntityMinecartEmpty(world, deck.getX() + 8.5, deck.getY() + 1.1, deck.getZ() + 5.5);
        world.spawnEntity(cart);
        made.add(cart);
        boat = put(new EntityBoat(world), 12.5, 1.5, 3);
    }

    private EntityFishHook hook(double x, double y, double z) {
        player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.FISHING_ROD));
        EntityFishHook made = new EntityFishHook(world, player);
        Vec3d at = world(x, y, z);
        made.setPosition(at.x, at.y, at.z);
        made.motionX = made.motionY = made.motionZ = 0;
        this.made.add(made);
        return made;
    }

    private void cast() {
        hook = hook(5, 3, 7.5);
        Vector3d moves = ShipEntities.speedToWorld(ship, new Vec3d(deck).add(5, 3, 7.5), 0, 0, 0);
        world.spawnEntity(hook);
        say(ShipRider.shipOf(player) != null && moves.length() > 0.1 && moves.distance(hook.motionX, hook.motionY, hook.motionZ) < 0.02,
            "a hook thrown on a moving ship has its speed: " + new Vec3d(hook.motionX, hook.motionY, hook.motionZ) + ", expected " + moves);
    }

    private void carried() {
        say(!hook.isDead && inShip(hook).distanceTo(hookAt) < 0.1, "and the ship carries it: moved " + inShip(hook).distanceTo(hookAt));
        say(inShip(boat).distanceTo(boatAt) < 0.1 && boatAt.y > 0.9, "and a boat on deck too: at " + boatAt + " moved " + inShip(boat).distanceTo(boatAt));
        Entity drawn = seen(hook);
        Ship there = ShipApi.shipAt(Minecraft.getMinecraft().world, deck);
        Vec3d at = drawn == null || there == null ? null : ShipApi.toShip(there, drawn.getPositionVector()).subtract(new Vec3d(deck));
        say(at != null && at.distanceTo(hookAt) < 0.4, "and on the player's screen it is at " + at);
        hook.setDead();
    }

    private void catchCart() {
        Vec3d at = inShip(cart);
        say(ShipyardEntities.isThere(cart), "a minecart lives on the ship at " + at);
        // From inside the minecart's box, the game wouldn't find it
        hook = hook(at.x, at.y + 2.3, at.z);
        hook.motionY = -0.6;
        world.spawnEntity(hook);
    }

    private void reel() {
        say(hook.caughtEntity == cart, "a fishing hook catches the minecart: " + hook.caughtEntity);
        say(!ShipyardEntities.isThere(hook) && inShip(hook).distanceTo(inShip(cart)) < 1.5, "and hangs on it: at " + hook.getPositionVector());
        hook.handleHookRetraction();
        say(Math.abs(cart.motionX) < 3 && Math.abs(cart.motionY) < 3 && Math.abs(cart.motionZ) < 3 && cart.motionX < -0.1, "and pulls: " + new Vec3d(cart.motionX, cart.motionY, cart.motionZ));
    }
}
