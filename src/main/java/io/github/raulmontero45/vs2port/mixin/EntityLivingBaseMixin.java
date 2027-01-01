package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.util.math.MathHelper;
import io.github.raulmontero45.vs2port.CoreManager;
import org.valkyrienskies.core.api.ships.Ship;
import io.github.raulmontero45.vs2port.ship.Ships;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import net.minecraft.block.state.IBlockState;
import java.util.List;
import net.minecraft.util.math.AxisAlignedBB;
import io.github.raulmontero45.vs2port.ship.ShipCollision;
import io.github.raulmontero45.vs2port.ship.ShipPaths;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseMixin {

    /** Translated from VS2's ladders. */
    @Inject(method = "isOnLadder", at = @At("RETURN"), cancellable = true)
    private void vs2port$climbOnShips(CallbackInfoReturnable<Boolean> cir) {
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        if (cir.getReturnValue() || self instanceof EntityPlayer && ((EntityPlayer) self).isSpectator()) return;
        // Slightly higher, because someone on deck can be a hair below the top of its blocks
        for (Vec3d at : ShipBlocksNearby.toNearbyShips(self.world, self.posX, self.getEntityBoundingBox().minY + 0.01, self.posZ, 1)) {
            BlockPos pos = new BlockPos(at);
            if (ForgeHooks.isLivingOnLadder(self.world.getBlockState(pos), self.world, pos, self)) cir.setReturnValue(true);
        }
    }

    /** What lives on ships is seen where it appears. */
    @WrapMethod(method = "canEntityBeSeen")
    private boolean vs2port$seeOnShips(Entity other, Operation<Boolean> original) {
        Entity self = (Entity) (Object) this;
        if (!ShipyardEntities.isThere(self) && !ShipyardEntities.isThere(other)) return original.call(other);
        return self.world.rayTraceBlocks(ShipEntities.toWorld(self.world, self.posX, self.posY + self.getEyeHeight(), self.posZ),
            ShipEntities.toWorld(other.world, other.posX, other.posY + other.getEyeHeight(), other.posZ), false, true, false) == null;
    }

    /** Ice on ships is slippery. */
    @WrapOperation(method = "travel", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState vs2port$slideOnShips(World world, BlockPos pos, Operation<IBlockState> original) {
        Entity self = (Entity) (Object) this;
        BlockPos onShip = ShipBlocksNearby.standingOn(world, self.posX, self.getEntityBoundingBox().minY - 0.5, self.posZ);
        return original.call(world, onShip == null ? pos : onShip);
    }

    /** Who leaves the seat stays there. The game would look for solid ground nearby, and doesn't know the ship. */
    @Inject(method = "dismountEntity", at = @At("HEAD"), cancellable = true)
    private void vs2port$leaveSeat(Entity vehicle, CallbackInfo ci) {
        boolean there = ShipyardEntities.isThere(vehicle);
        if (!there && !(vehicle instanceof ShipSeat)) return;
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        Ship ship = there ? Ships.owning(vehicle.world, vehicle.getPosition()) : ((ShipSeat) vehicle).getShip();
        Vec3d at = new Vec3d(vehicle.posX, vehicle.posY + (there ? vehicle.height : 0.05), vehicle.posZ);
        if (ship != null) {
            // Where it will be in two ticks, and from there on the ship carries them. From VS2's MixinServerPlayer
            Vec3d onShip = there ? at : Ships.transform(ship.getWorldToShip(), at);
            Vec3d before = Ships.transform(ship.getPrevTickTransform().getShipToWorld(), onShip);
            Vec3d now = Ships.transform(ship.getShipToWorld(), onShip);
            at = now.add(now.subtract(before).scale(2));
            ((ShipRider) this).vs2port$setShip(ship.getId());
            ((ShipRider) this).vs2port$setTicksSinceTouch(0);
        } else if (there) {
            // The ship is gone, so stay where it was. The vehicle may have put its rider far away already
            at = ShipyardEntities.isThere(self) ? new Vec3d(self.prevPosX, self.prevPosY, self.prevPosZ) : self.getPositionVector();
            if (CoreManager.isShipyard(MathHelper.floor(at.x) >> 4, MathHelper.floor(at.z) >> 4)) at = new Vec3d(self.world.getSpawnPoint()).add(0.5, 0, 0.5);
        }
        self.setPositionAndUpdate(at.x, at.y, at.z);
        ci.cancel();
    }

    // Endermen and chorus fruit. The game looks for the ground below, which would be far below a ship, or inside it

    @WrapOperation(method = "attemptTeleport", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState vs2port$teleportToShip(World world, BlockPos pos, Operation<IBlockState> original) { return ShipPaths.look(world, pos, original.call(world, pos)); }

    @WrapOperation(method = "attemptTeleport", at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/entity/EntityLivingBase;setPositionAndUpdate(DDD)V"))
    private void vs2port$teleportOnDeck(EntityLivingBase self, double x, double y, double z, Operation<Void> original) {
        // The game has already changed the place, but not the box around it
        self.setPosition(x, y, z);
        original.call(self, x, ShipCollision.onDeck(self, x, y, z), z);
    }

    @WrapOperation(method = "attemptTeleport", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getCollisionBoxes(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"))
    private List<AxisAlignedBB> vs2port$notIntoShip(World world, Entity self, AxisAlignedBB box, Operation<List<AxisAlignedBB>> original) {
        List<AxisAlignedBB> found = original.call(world, self, box);
        return found.isEmpty() && ShipCollision.isInside(world, box) ? List.of(box) : found;
    }
}
