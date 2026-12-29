package io.github.raulmontero45.vs2port.client;

import net.minecraft.entity.EntityLivingBase;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityHanging;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import org.valkyrienskies.core.api.ships.Ship;

/** Finds the item frames, minecarts, armor stands and so on on ships that the player looks at. The same as the game's own search for entities, but among a ship's blocks. */
public final class ShipAim {

    private ShipAim() { }

    public static void findOnShips(Minecraft mc, float partialTicks) {
        Entity viewer = mc.getRenderViewEntity();
        if (viewer == null || mc.world == null || mc.playerController == null) return;
        Vec3d eyes = viewer.getPositionEyes(partialTicks);
        double reach = mc.playerController.extendedReach() ? 6 : 3;
        Vec3d end = eyes.add(viewer.getLook(partialTicks).scale(reach));
        RayTraceResult before = mc.objectMouseOver;
        double closest = before == null || before.typeOfHit == RayTraceResult.Type.MISS ? reach : Math.min(reach, before.hitVec.distanceTo(eyes));
        // As far around as the game searches, because on a flat ship nearly everything stands above its blocks
        AxisAlignedBB around = viewer.getEntityBoundingBox().expand(end.x - eyes.x, end.y - eyes.y, end.z - eyes.z).grow(1);
        for (Ship ship : Ships.touching(mc.world, around)) {
            Vec3d from = Ships.transform(Ships.worldToShip(ship), eyes);
            Vec3d to = Ships.transform(Ships.worldToShip(ship), end);
            for (Entity entity : mc.world.getEntitiesWithinAABBExcludingEntity(viewer, new AxisAlignedBB(from, to).grow(1))) {
                if (!ShipyardEntities.isThere(entity) || !entity.canBeCollidedWith()) continue;
                if (entity.getLowestRidingEntity() == viewer.getLowestRidingEntity() && !entity.canRiderInteract()) continue;
                RayTraceResult hit = entity.getEntityBoundingBox().grow(entity.getCollisionBorderSize()).calculateIntercept(from, to);
                if (hit == null || hit.hitVec.distanceTo(from) >= closest) continue;
                closest = hit.hitVec.distanceTo(from);
                mc.objectMouseOver = new RayTraceResult(entity, Ships.transform(Ships.shipToWorld(ship), hit.hitVec));
                mc.pointedEntity = entity instanceof EntityItemFrame || entity instanceof EntityLivingBase ? entity : null;
            }
        }
    }
}
