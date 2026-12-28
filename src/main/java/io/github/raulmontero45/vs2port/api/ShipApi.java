package io.github.raulmontero45.vs2port.api;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.BlockPhysics;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.events.PhysTickEvent;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.PhysLevel;

/** For addons. Early and still changing. An addon needs {@code required-after:vs2port} and may call this from preInit on. */
public final class ShipApi {

    public interface BlockListener {
        void changed(World world, Ship ship, BlockPos pos, IBlockState before, IBlockState after);
    }

    private static final List<BlockListener> BLOCK_LISTENERS = new CopyOnWriteArrayList<>();

    private ShipApi() { }

    /** The ship whose blocks are kept at this place, or null. Works on both sides. */
    public static Ship shipAt(World world, BlockPos pos) { return Ships.owning(world, pos); }

    /** Every ship, in all dimensions. Server side; empty when no world is open. */
    public static Iterable<? extends Ship> allShips() {
        ShipServer ships = CoreManager.ships();
        return ships == null ? List.of() : ships.getShips().getAllShips();
    }

    /** Call before a world opens. {@code kilograms} is for the whole block, whatever its shape. */
    public static void setBlockWeight(Block block, double kilograms, double friction, double elasticity) {
        BlockPhysics.setWeight(block, kilograms, friction, elasticity);
    }

    /** Hears about every block that changes on a ship, also while the ship is being made. Game thread of the server. */
    public static void onBlockChange(BlockListener listener) { BLOCK_LISTENERS.add(listener); }

    /** Runs 60 times a second on the physics thread, for pushing ships. It must not touch the world. */
    public static void onPhysicsTick(Consumer<PhysLevel> listener) {
        CoreManager.core().getPhysTickEvent().on((Consumer<PhysTickEvent>) event -> listener.accept(event.getWorld()));
    }

    /**
     * Seats the player on a ship, where they steer it until they leave. Server side.
     *
     * @param block the seat disappears when this block does
     * @param place where the player sits, among the ship's own blocks
     * @param ahead the direction that counts as forward
     */
    public static boolean sit(EntityPlayer player, BlockPos block, Vec3d place, EnumFacing ahead) {
        if (shipAt(player.world, block) == null) return false;
        ShipSeat seat = new ShipSeat(player.world, block, place, ahead);
        player.world.spawnEntity(seat);
        if (player.startRiding(seat)) return true;
        seat.setDead();
        return false;
    }

    /** Null when nobody steers the ship. Server side. */
    public static ShipDriver driverOf(Ship ship) {
        ShipServer ships = CoreManager.ships();
        return ships == null ? null : ships.getDrivers().get(ship.getId());
    }

    /** For this mod only. */
    public static void blockChanged(World world, BlockPos pos, IBlockState before, IBlockState after) {
        if (BLOCK_LISTENERS.isEmpty()) return;
        Ship ship = shipAt(world, pos);
        if (ship != null) for (BlockListener listener : BLOCK_LISTENERS) listener.changed(world, ship, pos, before, after);
    }
}
