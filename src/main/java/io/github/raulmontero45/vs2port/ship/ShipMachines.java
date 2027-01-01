package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.mixin.PistonAccessor;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntityPiston;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.Ship;

/**
 * Pistons and shulker boxes on ships push who stands there. They compare the entity's place with their own. In this version of the game
 * a shulker box then pushes someone by all the blocks between the ship and where its blocks are kept, and the game stops.
 */
public final class ShipMachines {

    private ShipMachines() { }

    /** The ship the block is on, if the entity is in the world. */
    public static Ship between(World world, BlockPos pos, Entity entity) { return ShipyardEntities.isThere(entity) ? null : Ships.owning(world, pos); }

    /** The entity's box where the block expects it. It keeps its size, because a turned box would be too wide. */
    public static AxisAlignedBB box(World world, BlockPos pos, Entity entity, AxisAlignedBB box) {
        Ship ship = between(world, pos, entity);
        if (ship == null) return box;
        Vec3d from = new Vec3d((box.minX + box.maxX) / 2, box.minY, (box.minZ + box.maxZ) / 2);
        return box.offset(Ships.transform(ship.getWorldToShip(), from).subtract(from));
    }

    public static Vec3d toWorld(Ship ship, double x, double y, double z) {
        Vector3d turned = ship.getShipToWorld().transformDirection(new Vector3d(x, y, z));
        return new Vec3d(turned.x, turned.y, turned.z);
    }

    /** Slime on a piston gives who touches it this speed in its direction, and leaves the rest. */
    public static void launch(Ship ship, Entity entity, EnumFacing facing) {
        Vec3d way = toWorld(ship, facing.getXOffset(), facing.getYOffset(), facing.getZOffset());
        double missing = 1 - (entity.motionX * way.x + entity.motionY * way.y + entity.motionZ * way.z);
        entity.motionX += way.x * missing;
        entity.motionY += way.y * missing;
        entity.motionZ += way.z * missing;
    }

    /** Of a block on a ship that a piston is still moving. */
    public static void finishPush(World world, BlockPos pos) {
        if (!CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4) || !(world.getTileEntity(pos) instanceof TileEntityPiston piston) || piston.getProgress(1) >= 1) return;
        ((PistonAccessor) piston).vs2port$push(1);
        ((PistonAccessor) piston).vs2port$setProgress(1);
    }
}
