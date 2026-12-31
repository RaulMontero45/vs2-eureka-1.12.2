package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagDouble;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.item.EntityItem;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipCollision;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.SealedAir;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.ShipSpot;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.BlockPortal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.valkyrienskies.core.api.ships.Ship;

/** Makes ships solid for entities, and measures distances to ship blocks from where they appear. */
@Mixin(Entity.class)
public abstract class EntityMixin implements ShipRider {

    @Unique private Long vs2port$ship;
    @Unique private int vs2port$ticksSinceTouch;
    @Unique private final Vector3d vs2port$carried = new Vector3d();
    @Unique private ShipSpot vs2port$spot;
    @Unique private ShipSpot vs2port$reported;
    @Unique private boolean vs2port$hitWall;
    @Unique private boolean vs2port$landed;
    @Unique private float vs2port$walked;
    @Unique private boolean vs2port$sealed;

    @Override public Long vs2port$getShip() { return vs2port$ship; }
    @Override public void vs2port$setShip(Long ship) { vs2port$ship = ship; }
    @Override public int vs2port$getTicksSinceTouch() { return vs2port$ticksSinceTouch; }
    @Override public void vs2port$setTicksSinceTouch(int ticks) { vs2port$ticksSinceTouch = ticks; }
    @Override public Vector3d vs2port$getCarried() { return vs2port$carried; }
    @Override public ShipSpot vs2port$getSpot() { return vs2port$spot; }
    @Override public void vs2port$setSpot(ShipSpot spot) { vs2port$spot = spot; }
    @Override public boolean vs2port$isSealed() { return vs2port$sealed; }
    @Override public void vs2port$setSealed(boolean sealed) { vs2port$sealed = sealed; }
    @Override public ShipSpot vs2port$getReported() { return vs2port$reported; }
    @Override public void vs2port$setReported(ShipSpot spot) { vs2port$reported = spot; }

    @Inject(method = "move", at = @At("HEAD"), cancellable = true)
    private void vs2port$waitForShip(MoverType type, double x, double y, double z, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        vs2port$hitWall = false;
        vs2port$landed = false;
        vs2port$walked += (float) (Math.sqrt(x * x + y * y + z * z) * 0.6);
        if (ShipyardEntities.leaveShip(self, vs2port$walked)) vs2port$walked = 0;
        if (!self.noClip && ShipCollision.isWaitingForShip(self)) ci.cancel();
    }

    /** A sneaking player doesn't walk off an edge. Without this, all of a ship would count as one. */
    @WrapOperation(method = "move", at = {
        @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/world/World;getCollisionBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"),
        @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/world/World;getCollisionBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"),
        @At(value = "INVOKE", ordinal = 2, target = "Lnet/minecraft/world/World;getCollisionBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;")
    })
    private List<AxisAlignedBB> vs2port$sneakOnShips(World world, Entity entity, AxisAlignedBB box, Operation<List<AxisAlignedBB>> original) {
        List<AxisAlignedBB> found = original.call(world, entity, box);
        return found.isEmpty() && ShipCollision.holds(entity, box, entity.stepHeight) ? Collections.singletonList(box) : found;
    }

    /**
     * Shortens the movement at ships before the game does the same at its own blocks. The numbered variables are the game's
     * notes of the movement it started with. Those of x and z must change too, or stepping up would retry the full way and
     * go through the ship. The one of y stays, because from that the game sees that the entity landed.
     */
    @Inject(method = "move", at = @At(value = "INVOKE", ordinal = 4,
        target = "Lnet/minecraft/entity/Entity;getEntityBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private void vs2port$collide(MoverType type, double unusedX, double unusedY, double unusedZ, CallbackInfo ci,
        @Local(index = 2, argsOnly = true) LocalDoubleRef x, @Local(index = 4, argsOnly = true) LocalDoubleRef y,
        @Local(index = 6, argsOnly = true) LocalDoubleRef z, @Local(index = 14) LocalDoubleRef startX, @Local(index = 18) LocalDoubleRef startZ) {
        Entity self = (Entity) (Object) this;
        ShipCollision.Result result = ShipCollision.move(self, self.getEntityBoundingBox(), x.get(), y.get(), z.get(), self.stepHeight);
        if (result == null) return;
        double backX = result.movement.x() - x.get();
        double backZ = result.movement.z() - z.get();
        double back = Math.sqrt(backX * backX + backZ * backZ);
        if (back > 1e-3) {
            // Only stop moving into the wall, so that entities slide along it
            double into = (self.motionX * backX + self.motionZ * backZ) / back;
            self.motionX -= into * backX / back;
            self.motionZ -= into * backZ / back;
            vs2port$hitWall = true;
        }
        if (result.ship != null && y.get() < 0 && result.movement.y() > y.get() + 1e-9) {
            vs2port$ship = result.ship;
            vs2port$ticksSinceTouch = 0;
            vs2port$landed = true;
        }
        x.set(result.movement.x());
        y.set(result.movement.y());
        z.set(result.movement.z());
        startX.set(result.movement.x());
        startZ.set(result.movement.z());
    }

    /** The block under the feet, for step sounds, slime blocks and so on. From VS2, like the next two. */
    @ModifyVariable(method = "move", at = @At(value = "STORE", ordinal = 0), index = 26)
    private BlockPos vs2port$standOn(BlockPos pos) { return vs2port$below(pos); }

    @ModifyVariable(method = "createRunningParticles", at = @At("STORE"), index = 4)
    private BlockPos vs2port$runOn(BlockPos pos) { return vs2port$below(pos); }

    @Unique
    private BlockPos vs2port$below(BlockPos pos) {
        Entity self = (Entity) (Object) this;
        BlockPos onShip = ShipBlocksNearby.standingOn(self.world, self.posX, self.posY - 0.2, self.posZ);
        return onShip == null ? pos : onShip;
    }

    /** The rider of a chair that stays among the ship's blocks. */
    @WrapOperation(method = "updateRidden", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;updatePassenger(Lnet/minecraft/entity/Entity;)V"))
    private void vs2port$rideOnShip(Entity vehicle, Entity rider, Operation<Void> original) {
        original.call(vehicle, rider);
        ShipyardEntities.bringRider(vehicle, rider);
    }

    /** Riders are saved together with what they ride, and the game removes those that are not in the same chunk. */
    @Inject(method = "writeToNBT", at = @At("RETURN"))
    private void vs2port$saveWithVehicle(NBTTagCompound tag, CallbackInfoReturnable<NBTTagCompound> cir) {
        Entity self = (Entity) (Object) this;
        Entity vehicle = self.getRidingEntity();
        if (vehicle == null || self instanceof EntityPlayer || !ShipyardEntities.isThere(vehicle)) return;
        NBTTagList at = new NBTTagList();
        for (double part : new double[] {vehicle.posX, vehicle.posY, vehicle.posZ}) at.appendTag(new NBTTagDouble(part));
        tag.setTag("Pos", at);
    }

    /** What a mob drops on a moving ship moves with it. From VS2's thrown_velocity. */
    @Inject(method = "entityDropItem(Lnet/minecraft/item/ItemStack;F)Lnet/minecraft/entity/item/EntityItem;", at = @At("RETURN"))
    private void vs2port$dropOnShip(ItemStack stack, float height, CallbackInfoReturnable<EntityItem> cir) {
        if (cir.getReturnValue() == null) return;
        ((ShipRider) cir.getReturnValue()).vs2port$setShip(ShipRider.shipOf((Entity) (Object) this));
        ((ShipRider) cir.getReturnValue()).vs2port$setTicksSinceTouch(0);
    }

    @Inject(method = "doBlockCollisions", at = @At("TAIL"))
    private void vs2port$touchShipBlocks(CallbackInfo ci) { ShipBlocksNearby.touchBlocks((Entity) (Object) this); }

    /**
     * Which part of the portal someone stands in, from 0 to 1, so that they leave the other one at the same part. For a portal on a
     * ship, the game would get millions, and send them that far away. Newer versions limit it to the portal as well.
     */
    @WrapOperation(method = "setPortal", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;pct(DDD)D", ordinal = 0))
    private double vs2port$acrossPortal(double value, double from, double to, Operation<Double> original, @Local(argsOnly = true) BlockPos portal) {
        Entity self = (Entity) (Object) this;
        Ship ship = Ships.owning(self.world, portal);
        if (ship == null) return original.call(value, from, to);
        Vec3d there = Ships.transform(ship.getWorldToShip(), self.getPositionVector());
        IBlockState state = self.world.getBlockState(portal);
        boolean alongZ = state.getBlock() == Blocks.PORTAL && state.getValue(BlockPortal.AXIS) == EnumFacing.Axis.Z;
        // The game only uses how large it is, not whether it is negative
        return Math.min(1, Math.abs(original.call(value + (alongZ ? there.z - self.posZ : there.x - self.posX), from, to)));
    }

    @WrapOperation(method = "setPortal", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/MathHelper;pct(DDD)D", ordinal = 1))
    private double vs2port$upPortal(double value, double from, double to, Operation<Double> original, @Local(argsOnly = true) BlockPos portal) {
        Entity self = (Entity) (Object) this;
        Ship ship = Ships.owning(self.world, portal);
        if (ship == null) return original.call(value, from, to);
        return MathHelper.clamp(original.call(value + Ships.transform(ship.getWorldToShip(), self.getPositionVector()).y - self.posY, from, to), 0, 1);
    }

    @Inject(method = "onEntityUpdate", at = @At("HEAD"))
    private void vs2port$findSealedAir(CallbackInfo ci) { SealedAir.update((Entity) (Object) this); }

    /** Whether the eyes are in water. */
    @WrapMethod(method = "isInsideOfMaterial")
    private boolean vs2port$inShipWater(Material material, Operation<Boolean> original) {
        Entity self = (Entity) (Object) this;
        if (!(vs2port$sealed && material == Material.WATER) && original.call(material)) return true;
        for (Vec3d at : ShipBlocksNearby.toNearbyShips(self.world, self.posX, self.posY + self.getEyeHeight(), self.posZ, 0.1)) {
            if (self.world.getBlockState(new BlockPos(at)).getMaterial() == material) return true;
        }
        return false;
    }

    @Inject(method = "move", at = @At("RETURN"))
    private void vs2port$afterMove(MoverType type, double x, double y, double z, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (vs2port$hitWall) self.collidedHorizontally = self.collided = true;
        if (self.onGround && !vs2port$landed && vs2port$ship != null) {
            vs2port$ship = null;
            vs2port$carried.zero();
        }
    }

    @Inject(method = "getDistanceSq(DDD)D", at = @At("HEAD"), cancellable = true)
    private void vs2port$distance(double x, double y, double z, CallbackInfoReturnable<Double> cir) { vs2port$distanceToShip(x, y, z, cir); }

    @Inject(method = "getDistanceSq(Lnet/minecraft/util/math/BlockPos;)D", at = @At("HEAD"), cancellable = true)
    private void vs2port$distance(BlockPos pos, CallbackInfoReturnable<Double> cir) { vs2port$distanceToShip(pos.getX(), pos.getY(), pos.getZ(), cir); }

    /** To an item frame on a ship, or from it. */
    @Inject(method = "getDistanceSq(Lnet/minecraft/entity/Entity;)D", at = @At("HEAD"), cancellable = true)
    private void vs2port$distance(Entity other, CallbackInfoReturnable<Double> cir) {
        Entity self = (Entity) (Object) this;
        vs2port$distanceToShip(other.posX, other.posY, other.posZ, cir);
        if (cir.isCancelled() || !CoreManager.isShipyard(MathHelper.floor(self.posX) >> 4, MathHelper.floor(self.posZ) >> 4)
            || CoreManager.isShipyard(MathHelper.floor(other.posX) >> 4, MathHelper.floor(other.posZ) >> 4)) return;
        cir.setReturnValue(ShipEntities.toWorld(self.world, self.posX, self.posY, self.posZ).squareDistanceTo(other.posX, other.posY, other.posZ));
    }

    @Inject(method = "getDistanceSqToCenter", at = @At("HEAD"), cancellable = true)
    private void vs2port$distanceToCenter(BlockPos pos, CallbackInfoReturnable<Double> cir) {
        vs2port$distanceToShip(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, cir);
    }

    @Unique
    private void vs2port$distanceToShip(double x, double y, double z, CallbackInfoReturnable<Double> cir) {
        int chunkX = MathHelper.floor(x) >> 4;
        int chunkZ = MathHelper.floor(z) >> 4;
        if (!CoreManager.isShipyard(chunkX, chunkZ)) return;
        Entity self = (Entity) (Object) this;
        if (CoreManager.isShipyard(MathHelper.floor(self.posX) >> 4, MathHelper.floor(self.posZ) >> 4)) return;
        Ship ship = Ships.owning(self.world, new BlockPos(x, y, z));
        if (ship != null) cir.setReturnValue(Ships.transform(ship.getShipToWorld(), new Vec3d(x, y, z)).squareDistanceTo(self.posX, self.posY, self.posZ));
    }
}
