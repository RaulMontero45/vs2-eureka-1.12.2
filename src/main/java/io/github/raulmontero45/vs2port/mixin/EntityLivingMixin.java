package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.ship.SavedOnShip;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.entity.EntityLiving;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.valkyrienskies.core.api.ships.Ship;

/** Mobs keep their place on a ship. From VS2's save_mob_location_on_ship. */
@Mixin(EntityLiving.class)
public abstract class EntityLivingMixin implements SavedOnShip {

    @Unique private Long vs2port$savedShip;
    @Unique private Vec3d vs2port$savedPlace;

    @Inject(method = "writeEntityToNBT", at = @At("RETURN"))
    private void vs2port$savePlace(NBTTagCompound tag, CallbackInfo ci) {
        EntityLiving self = (EntityLiving) (Object) this;
        Long id = ShipRider.shipOf(self);
        Ship ship = id == null || Ships.of(self.world) == null ? null : Ships.of(self.world).getById(id);
        if (ship == null || !ship.getWorldAABB().containsPoint(self.posX, self.posY, self.posZ)) return;
        Vec3d at = Ships.transform(ship.getWorldToShip(), self.getPositionVector());
        tag.setLong("LastShipId", id);
        tag.setDouble("RelativeShipX", at.x);
        tag.setDouble("RelativeShipY", at.y);
        tag.setDouble("RelativeShipZ", at.z);
    }

    @Inject(method = "readEntityFromNBT", at = @At("RETURN"))
    private void vs2port$readPlace(NBTTagCompound tag, CallbackInfo ci) {
        if (!tag.hasKey("LastShipId")) return;
        vs2port$savedShip = tag.getLong("LastShipId");
        vs2port$savedPlace = new Vec3d(tag.getDouble("RelativeShipX"), tag.getDouble("RelativeShipY"), tag.getDouble("RelativeShipZ"));
    }

    @Override
    public void vs2port$backToShip() {
        EntityLiving self = (EntityLiving) (Object) this;
        Ship ship = vs2port$savedShip == null || Ships.of(self.world) == null ? null : Ships.of(self.world).getById(vs2port$savedShip);
        vs2port$savedShip = null;
        if (ship == null || !VS2Config.saveMobsPositionOnShip) return;
        Vec3d at = Ships.transform(ship.getShipToWorld(), vs2port$savedPlace);
        // The game throws away mobs that it finds in the wrong chunk, so don't send them where nothing is loaded
        if (self.world.isBlockLoaded(new BlockPos(at))) self.setPosition(at.x, at.y, at.z);
    }
}
