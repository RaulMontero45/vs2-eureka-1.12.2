package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityHanging;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import org.valkyrienskies.core.api.ships.Ship;

/** Finds the item frames and paintings on ships that the player looks at. The same as the game's own search for entities, but among a ship's blocks. */
public final class ShipAim {

    private ShipAim() { }

    public static void findHanging(Minecraft mc, float partialTicks) {
        Entity viewer = mc.getRenderViewEntity();
        if (viewer == null || mc.world == null || mc.playerController == null) return;
        Vec3d eyes = viewer.getPositionEyes(partialTicks);
        double reach = mc.playerController.extendedReach() ? 6 : 3;
        Vec3d end = eyes.add(viewer.getLook(partialTicks).scale(reach));
        RayTraceResult before = mc.objectMouseOver;
        double closest = before == null || before.typeOfHit == RayTraceResult.Type.MISS ? reach : Math.min(reach, before.hitVec.distanceTo(eyes));
        for (Ship ship : Ships.touching(mc.world, new AxisAlignedBB(eyes, end))) {
            Vec3d from = Ships.transform(Ships.worldToShip(ship), eyes);
            Vec3d to = Ships.transform(Ships.worldToShip(ship), end);
            for (EntityHanging hanging : mc.world.getEntitiesWithinAABB(EntityHanging.class, new AxisAlignedBB(from, to).grow(1))) {
                if (!hanging.canBeCollidedWith()) continue;
                RayTraceResult hit = hanging.getEntityBoundingBox().grow(hanging.getCollisionBorderSize()).calculateIntercept(from, to);
                if (hit == null || hit.hitVec.distanceTo(from) >= closest) continue;
                closest = hit.hitVec.distanceTo(from);
                mc.objectMouseOver = new RayTraceResult(hanging, Ships.transform(Ships.shipToWorld(ship), hit.hitVec));
                mc.pointedEntity = hanging instanceof EntityItemFrame ? hanging : null;
            }
        }
    }
}
