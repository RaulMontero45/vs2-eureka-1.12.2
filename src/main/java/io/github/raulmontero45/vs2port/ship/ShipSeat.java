package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import java.util.ArrayList;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Rotations;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Ship;

/**
 * Invisible, and holds the player who steers a ship, like VS2's ShipMountingEntity. It is in the world where the ship
 * appears, not where the ship's blocks are kept, because the game only shows entities near the player.
 */
public final class ShipSeat extends Entity {

    private static final DataParameter<BlockPos> BLOCK = EntityDataManager.createKey(ShipSeat.class, DataSerializers.BLOCK_POS);
    /** From the block's corner. This is the game's only type with three numbers. */
    private static final DataParameter<Rotations> OFFSET = EntityDataManager.createKey(ShipSeat.class, DataSerializers.ROTATIONS);
    private static final DataParameter<EnumFacing> AHEAD = EntityDataManager.createKey(ShipSeat.class, DataSerializers.FACING);
    private static final DataParameter<Boolean> STANDING = EntityDataManager.createKey(ShipSeat.class, DataSerializers.BOOLEAN);

    /** The seat goes when this does. Only known on the server. */
    private Block block;

    /** For the game, which creates it like this on the client and when loading. */
    public ShipSeat(World world) {
        super(world);
        setSize(0.3F, 0.3F);
        noClip = true;
    }

    public ShipSeat(World world, BlockPos pos, Vec3d place, EnumFacing ahead, boolean standing) {
        this(world);
        dataManager.set(BLOCK, pos.toImmutable());
        dataManager.set(OFFSET, new Rotations((float) (place.x - pos.getX()), (float) (place.y - pos.getY()), (float) (place.z - pos.getZ())));
        dataManager.set(AHEAD, ahead);
        dataManager.set(STANDING, standing);
        moveToShip();
    }

    @Override
    protected void entityInit() {
        dataManager.register(BLOCK, BlockPos.ORIGIN);
        dataManager.register(OFFSET, new Rotations(0, 0, 0));
        dataManager.register(AHEAD, EnumFacing.NORTH);
        dataManager.register(STANDING, false);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        dataManager.set(BLOCK, BlockPos.fromLong(tag.getLong("block")));
        dataManager.set(OFFSET, new Rotations(tag.getFloat("x"), tag.getFloat("y"), tag.getFloat("z")));
        dataManager.set(AHEAD, EnumFacing.byIndex(tag.getInteger("ahead")));
        dataManager.set(STANDING, tag.getBoolean("standing"));
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
        Rotations offset = dataManager.get(OFFSET);
        tag.setLong("block", dataManager.get(BLOCK).toLong());
        tag.setFloat("x", offset.getX());
        tag.setFloat("y", offset.getY());
        tag.setFloat("z", offset.getZ());
        tag.setInteger("ahead", getAhead().getIndex());
        tag.setBoolean("standing", dataManager.get(STANDING));
    }

    /** Null if the ship is gone. */
    public Ship getShip() { return Ships.owning(world, dataManager.get(BLOCK)); }
    public EnumFacing getAhead() { return dataManager.get(AHEAD); }

    private boolean moveToShip() {
        Ship ship = getShip();
        if (ship == null) return false;
        Rotations offset = dataManager.get(OFFSET);
        Vec3d at = Ships.transform(ship.getShipToWorld(), new Vec3d(dataManager.get(BLOCK)).add(offset.getX(), offset.getY(), offset.getZ()));
        setPosition(at.x, at.y, at.z);
        return true;
    }

    @Override
    public void onUpdate() {
        prevPosX = posX;
        prevPosY = posY;
        prevPosZ = posZ;
        if (world.isRemote) return;
        Block now = world.getBlockState(dataManager.get(BLOCK)).getBlock();
        if (block == null) block = now;
        if (!isBeingRidden() || now != block || getShip() == null) setDead();
    }

    /** Called right after the ships moved, on both sides. */
    void follow() {
        if (isDead || !moveToShip()) return;
        for (Entity rider : new ArrayList<>(getPassengers())) {
            updatePassenger(rider);
            if (world.isRemote) ShipDragger.turn(rider, getShip());
        }
    }

    @Override
    public void updatePassenger(Entity rider) {
        if (isPassenger(rider)) rider.setPosition(posX, posY + getMountedYOffset() + rider.getYOffset(), posZ);
    }

    @Override
    protected void removePassenger(Entity rider) {
        super.removePassenger(rider);
        if (world.isRemote || CoreManager.ships() == null) return;
        Ship ship = getShip();
        if (ship != null) CoreManager.ships().getDrivers().remove(ship.getId());
    }

    /** The client follows the ship by itself, which is smoother than the server's updates. */
    @Override public void setPositionAndRotationDirect(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) { }
    @Override public boolean shouldRiderSit() { return !dataManager.get(STANDING); }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override protected boolean canTriggerWalking() { return false; }
}
