package io.github.raulmontero45.vs2port.mixin.client;

import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.client.renderer.culling.ICamera;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.valkyrienskies.core.api.ships.Ship;

/** Draws the leash to fences on ships. From VS2's render_leashes. */
@Mixin(RenderLiving.class)
public abstract class RenderLivingMixin<T extends EntityLiving> {

    @WrapMethod(method = "renderLeash")
    private void vs2port$leashToShip(T animal, double x, double y, double z, float yaw, float part, Operation<Void> original) {
        Entity holder = animal.getLeashHolder();
        Ship ship = holder == null ? null : Ships.owning(holder.world, new BlockPos(holder));
        if (ship == null) {
            original.call(animal, x, y, z, yaw, part);
            return;
        }
        // The game reads the holder's place in the middle of its calculation, so move it for that long
        double[] before = {holder.posX, holder.posY, holder.posZ, holder.prevPosX, holder.prevPosY, holder.prevPosZ};
        Vec3d at = Ships.transform(Ships.shipToWorld(ship), holder.getPositionVector());
        holder.posX = holder.prevPosX = at.x;
        holder.posY = holder.prevPosY = at.y;
        holder.posZ = holder.prevPosZ = at.z;
        try {
            original.call(animal, x, y, z, yaw, part);
        } finally {
            holder.posX = before[0];
            holder.posY = before[1];
            holder.posZ = before[2];
            holder.prevPosX = before[3];
            holder.prevPosY = before[4];
            holder.prevPosZ = before[5];
        }
    }

    /** Also when only the fence on the ship is in view. */
    @WrapMethod(method = "shouldRender(Lnet/minecraft/entity/EntityLiving;Lnet/minecraft/client/renderer/culling/ICamera;DDD)Z")
    private boolean vs2port$seeLeash(T animal, ICamera view, double x, double y, double z, Operation<Boolean> original) {
        if (original.call(animal, view, x, y, z)) return true;
        Entity holder = animal.getLeashed() ? animal.getLeashHolder() : null;
        return holder != null && Ships.owning(holder.world, new BlockPos(holder)) != null && view.isBoundingBoxInFrustum(ShipBlocksNearby.toWorld(holder.world, holder.getRenderBoundingBox()));
    }
}
