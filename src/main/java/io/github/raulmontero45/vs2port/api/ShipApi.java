package io.github.raulmontero45.vs2port.api;

import java.util.Map;
import io.github.raulmontero45.vs2port.Guard;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.BlockPhysics;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.valkyrienskies.core.api.VsCoreApi;
import org.valkyrienskies.core.api.events.PhysTickEvent;
import org.valkyrienskies.core.api.ships.QueryableShipData;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.PhysLevel;

/** For addons. Early and still changing. An addon needs {@code required-after:vs2port} and may call this from preInit on. */
public final class ShipApi {

    public interface BlockListener {
        void changed(World world, Ship ship, BlockPos pos, IBlockState before, IBlockState after);
    }

    public interface SplitListener {
        /** @param blocks where they were on the old ship */
        void split(World world, Ship ship, Ship newShip, Collection<BlockPos> blocks);
    }

    private static final List<SplitListener> SPLIT_LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<ShipLoadListener> LOAD_LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<AssemblyListener> ASSEMBLY_LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<ShipDrawListener> DRAW_LISTENERS = new CopyOnWriteArrayList<>();
    private static final List<BlockListener> BLOCK_LISTENERS = new CopyOnWriteArrayList<>();

    private ShipApi() { }

    /** The ship whose blocks are kept at this place, or null. Works on both sides. */
    public static Ship shipAt(World world, BlockPos pos) { return Ships.owning(world, pos); }

    /** The ship with this {@link Ship#getId() number} in this world's dimension, or null. Works on both sides. */
    public static Ship ship(World world, long id) {
        QueryableShipData<? extends Ship> ships = Ships.of(world);
        Ship ship = ships == null ? null : ships.getById(id);
        return ship != null && ship.getChunkClaimDimension().equals(ShipServer.dimensionId(world)) ? ship : null;
    }

    /** The ships whose outer box touches this one, which is a place in the world. Works on both sides. */
    public static Iterable<? extends Ship> shipsTouching(World world, AxisAlignedBB box) { return Ships.touching(world, box); }

    /** The ship this entity steers or whose seat it sits on, or null. Works on both sides. */
    public static Ship shipRiddenBy(Entity entity) {
        Entity seat = entity.getRidingEntity();
        return seat instanceof ShipSeat ? ((ShipSeat) seat).getShip() : null;
    }

    /**
     * Where a place among the ship's own blocks is in the world, as of this tick, like in VS2. While drawing, use
     * {@code ((ClientShip) ship).getRenderTransform()} instead, which moves smoothly between ticks.
     */
    public static Vec3d toWorld(Ship ship, Vec3d place) { return Ships.transform(ship.getShipToWorld(), place); }

    /** Like the other one, for a place that may or may not be on a ship. If it isn't, it stays the same. */
    public static Vec3d toWorld(World world, Vec3d place) {
        Ship ship = shipAt(world, new BlockPos(place));
        return ship == null ? place : toWorld(ship, place);
    }

    /** The opposite of {@link #toWorld(Ship, Vec3d)}. */
    public static Vec3d toShip(Ship ship, Vec3d place) { return Ships.transform(ship.getWorldToShip(), place); }

    /**
     * Turns these blocks into one ship, except for air, bedrock, portals and the like. They don't have to touch each other, and may be
     * part of another ship, which then loses them. Server side.
     *
     * @return null if no blocks are left
     * @throws IllegalArgumentException if they are too far apart or not all on the same ship; the message is fit for players
     */
    public static Ship makeShip(World world, Collection<BlockPos> blocks) {
        return ShipBuilder.build(CoreManager.ships().getShips(), (WorldServer) world, blocks);
    }

    /**
     * Turns a ship back into blocks where it is, at the nearest quarter turn. Server side.
     *
     * @return how many blocks it had
     * @throws IllegalArgumentException if something is in the way, or the ship is tilted too far; the message is fit for players
     */
    public static int unmakeShip(World world, Ship ship) {
        if (!ship.getChunkClaimDimension().equals(ShipServer.dimensionId(world))) throw new IllegalArgumentException("That ship is in another dimension");
        return ShipBuilder.land(CoreManager.ships(), (WorldServer) world, (ServerShip) ship);
    }

    /** What vs-core itself offers addons, such as events and saving extra data with a ship. */
    public static VsCoreApi core() { return CoreManager.core(); }

    /** Every ship, in all dimensions. Server side; empty when no world is open. */
    public static Iterable<? extends Ship> allShips() {
        ShipServer ships = CoreManager.ships();
        return ships == null ? List.of() : ships.getShips().getAllShips();
    }

    /** Call before a world opens. Files in config/vs2port/vs_mass come first. */
    public static void setBlockWeight(Block block, double kilograms, double friction, double elasticity) {
        BlockPhysics.setWeight(block, kilograms, friction, elasticity);
    }

    /** Like the other one, for a block whose weight depends on its state. */
    public static void setBlockWeight(Block block, ToDoubleFunction<IBlockState> kilograms, double friction, double elasticity) {
        BlockPhysics.setWeight(block, kilograms, friction, elasticity);
    }

    /**
     * Whether entities of this kind stay among the ship's blocks, like an item frame, or move to where the ship appears, like
     * a dropped item. Whoever rides one that stays is in the world. Unless told otherwise, those with "seat" or "chair" in
     * their name stay. Call it on both sides.
     */
    public static void stayWithBlocks(Class<? extends Entity> type, boolean stays) { ShipyardEntities.choose(type, stays); }

    /** Hears when blocks become a ship, or a ship becomes blocks. Game thread of the server. */
    public static void onAssembly(AssemblyListener listener) { ASSEMBLY_LISTENERS.add(listener); }

    /** Gives blocks their own shape in the physics. Call before a world opens; the listener runs once, when the first one does. */
    public static void onRegisterBlockStates(Consumer<BlockStateRegistry> listener) { BlockPhysics.onRegister(listener); }

    /** Hears about every block that changes on a ship, also while the ship is being made. Game thread of the server. */
    public static void onBlockChange(BlockListener listener) { BLOCK_LISTENERS.add(listener); }

    /** Hears when a part broke off a ship and became its own. Game thread of the server. */
    public static void onSplit(SplitListener listener) { SPLIT_LISTENERS.add(listener); }

    /**
     * Hears once about every ship of an opened world, when its blocks are there. For counting them again, because after a crash, or if your
     * mod was gone for a while, they can be others than what you have saved. Game thread of the server.
     */
    public static void onShipLoaded(ShipLoadListener listener) { LOAD_LISTENERS.add(listener); }

    /** Only call this on the client. */
    public static void onDraw(ShipDrawListener listener) { DRAW_LISTENERS.add(listener); }

    /** Runs 60 times a second on the physics thread, for pushing ships. It must not touch the world. */
    public static void onPhysicsTick(Consumer<PhysLevel> listener) {
        CoreManager.core().getPhysTickEvent().on((Consumer<PhysTickEvent>) event -> Guard.run(listener, () -> listener.accept(event.getWorld())));
    }

    /**
     * Seats the player on a ship, where they steer it until they leave. Server side.
     *
     * @param block the seat disappears when this block does
     * @param place where the player sits, among the ship's own blocks
     * @param ahead the direction that counts as forward
     */
    public static boolean sit(EntityPlayer player, BlockPos block, Vec3d place, EnumFacing ahead) { return sit(player, block, place, ahead, false); }

    /** Like the other one. With {@code standing}, the player looks as if they stand there, for places without a chair. */
    public static boolean sit(EntityPlayer player, BlockPos block, Vec3d place, EnumFacing ahead, boolean standing) {
        if (shipAt(player.world, block) == null) return false;
        ShipSeat seat = new ShipSeat(player.world, block, place, ahead, standing);
        player.world.spawnEntity(seat);
        if (player.startRiding(seat)) return true;
        seat.setDead();
        return false;
    }

    /** Null when nobody steers the ship. Server side. */
    public static ShipDriver driverOf(Ship ship) { return driverOf(ship.getId()); }

    /** The same, by the ship's id. Also works in the physics thread, where it is always up to date. */
    public static ShipDriver driverOf(long ship) {
        ShipServer ships = CoreManager.ships();
        return ships == null ? null : ships.getDrivers().get(ship);
    }

    /** For this mod only. */
    public static List<AssemblyListener> assemblyListeners() { return ASSEMBLY_LISTENERS; }

    /** For this mod only. */
    public static List<ShipDrawListener> drawListeners() { return DRAW_LISTENERS; }

    /** For this mod only. */
    public static void shipSplit(World world, Ship ship, Ship newShip, Collection<BlockPos> blocks) {
        for (SplitListener listener : SPLIT_LISTENERS) Guard.run(listener, () -> listener.split(world, ship, newShip, blocks));
    }

    /** For this mod only. */
    public static void blockChanged(World world, BlockPos pos, IBlockState before, IBlockState after) {
        if (BLOCK_LISTENERS.isEmpty()) return;
        Ship ship = shipAt(world, pos);
        if (ship != null) for (BlockListener listener : BLOCK_LISTENERS) Guard.run(listener, () -> listener.changed(world, ship, pos, before, after));
    }

    /** For this mod only. */
    public static void shipLoaded(World world, Ship ship, Map<IBlockState, Integer> blocks) {
        for (ShipLoadListener listener : LOAD_LISTENERS) Guard.run(listener, () -> listener.loaded(world, ship, blocks));
    }
}
