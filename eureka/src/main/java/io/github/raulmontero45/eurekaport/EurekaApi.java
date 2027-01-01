package io.github.raulmontero45.eurekaport;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** For addons of Eureka. Translated from Eureka's API (Apache-2.0). Everything here is for the server side's game thread. */
public final class EurekaApi {

    /** Overrides the redstone signal seen by Eureka's ballast and floaters. */
    public interface SignalOverride {
        /** The signal (0 to 15) to use, or null to not override. */
        Integer getSignal(World world, BlockPos pos);
    }

    /** A block whose behaviour depends on a redstone signal that can be overridden with {@link SignalOverride}. */
    public interface SignalControlled {
        void updateSignal(IBlockState state, World world, BlockPos pos);
    }

    /** Goes up when something is added here. */
    public static final int API_VERSION = 1;

    private static final List<SignalOverride> OVERRIDES = new CopyOnWriteArrayList<>();

    private EurekaApi() { }

    /** Whether the block at this place is part of a ship that Eureka knows, because it has a helm, balloon, floater or anchor. */
    public static boolean isEurekaShip(World world, BlockPos pos) { return control(world, pos) != null; }

    /**
     * Adds engine power to the ship of this block for the current tick. Call it every tick, like Eureka's own engine does.
     *
     * @param heat from 0 for the minimum engine power to 1 for the full engine power
     * @param multiplier how many standard Eureka engines this source is worth
     * @return false if there is no such ship
     */
    public static boolean addEnginePower(World world, BlockPos pos, float heat, double multiplier) {
        EurekaControl control = control(world, pos);
        if (control == null) return false;
        float share = Math.max(0, Math.min(1, heat));
        control.addPower((EurekaConfig.enginePowerLinearMin + (EurekaConfig.enginePowerLinear - EurekaConfig.enginePowerLinearMin) * share) * multiplier,
            (EurekaConfig.enginePowerAngularMin + (EurekaConfig.enginePowerAngular - EurekaConfig.enginePowerAngularMin) * share) * multiplier);
        return true;
    }

    /**
     * Steers the ship of this block like a seated player would, for the current tick. Ignored while a player steers it. Calls
     * from several blocks in one tick are added up and limited to -1 to 1.
     *
     * @param facing the direction the controller faces, so that controllers facing different ways steer the ship the same way
     * @param left how much to turn; positive is left
     * @return false if there is no such ship
     */
    public static boolean submitControl(World world, BlockPos pos, EnumFacing facing, float forward, float left, float up) {
        EurekaControl control = control(world, pos);
        if (control == null) return false;
        control.submitExternalControl(facing, forward, left, up);
        return true;
    }

    /**
     * Requests a vertical velocity (m/s, positive is up) for the current tick, used when nobody asks to go up or down. The
     * balloons are still the limit of how fast it can go up. Requests from several blocks in one tick are averaged.
     *
     * @return false if there is no such ship
     */
    public static boolean submitVerticalVelocity(World world, BlockPos pos, double velocity) {
        EurekaControl control = control(world, pos);
        if (control == null) return false;
        control.submitVerticalVelocity(velocity);
        return true;
    }

    /** Ballast and floaters use the highest of the real signal and all overrides, so this can't hide real redstone. */
    public static void registerSignalOverride(SignalOverride override) { OVERRIDES.add(override); }

    public static void unregisterSignalOverride(SignalOverride override) { OVERRIDES.remove(override); }

    /** The signal a {@link SignalControlled} block at this place should use. */
    public static int getSignal(World world, BlockPos pos) {
        int best = world.getRedstonePowerFromNeighbors(pos);
        for (SignalOverride override : OVERRIDES) {
            Integer signal = override.getSignal(world, pos);
            if (signal != null) best = Math.max(best, Math.max(0, Math.min(15, signal)));
        }
        return best;
    }

    /** Makes the {@link SignalControlled} block at this place read its signal again. Call it after your override changed. */
    public static void refreshSignal(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof SignalControlled block) block.updateSignal(state, world, pos);
    }

    /** What moves the ship of this block, or null if there is no such ship. Only on the server. */
    public static EurekaControl getShipControl(World world, BlockPos pos) { return control(world, pos); }

    private static EurekaControl control(World world, BlockPos pos) { return world.isRemote ? null : Helms.controlAt(world, pos); }
}
