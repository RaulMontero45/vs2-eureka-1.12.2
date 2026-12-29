package io.github.raulmontero45.vs2port.block;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.client.ShipClient;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import java.io.IOException;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.world.World;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.properties.ShipTransform;
import org.valkyrienskies.core.internal.physics.PhysicsEntityData;
import org.valkyrienskies.core.internal.physics.PhysicsEntityServer;
import org.valkyrienskies.core.internal.physics.VSSphereCollisionShapeData;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;

/** A ball with physics, which is no ship. From VS2's VSPhysicsEntity. */
public final class SphereEntity extends EntityLiving {

    /** As text, because the game has no type for such large numbers. */
    private static final DataParameter<String> ID = EntityDataManager.createKey(SphereEntity.class, DataSerializers.STRING);
    private static final double RADIUS = 0.5;

    private PhysicsEntityData data;
    /** Only while it is in a world, on the server. */
    private PhysicsEntityServer body;

    public SphereEntity(World world) {
        super(world);
        setSize(1, 1);
        setNoGravity(true);
        enablePersistence();
        setNoAI(true);
    }

    public SphereEntity(World world, Vector3dc place) {
        this(world);
        // VS2 makes it weigh only 500 so that it floats
        double mass = 500;
        double inertia = 0.4 * mass * RADIUS * RADIUS;
        setData(new PhysicsEntityData(CoreManager.ships().getShips().allocateShipId(ShipServer.dimensionId(world)),
            CoreManager.core().newShipTransform(place, new Vector3d(), new Quaterniond(), new Vector3d(1)),
            CoreManager.core().newShipInertiaData(new Vector3d(), mass, new Matrix3d().scale(inertia)), new Vector3d(), new Vector3d(),
            new VSSphereCollisionShapeData(RADIUS), -1, 0.3, 0.3, 0.6, false));
        setPosition(place.x(), place.y(), place.z());
    }

    private void setData(PhysicsEntityData data) {
        this.data = data;
        dataManager.set(ID, Long.toString(data.getShipId()));
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(ID, "");
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(1);
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (world.isRemote || CoreManager.ships() == null) return;
        if (data == null) {
            setDead();
            return;
        }
        if (body != null) return;
        VsiServerShipWorld ships = CoreManager.ships().getShips();
        String dimension = ShipServer.dimensionId(world);
        // Behind a portal this is a copy, and the old one is still there for a moment. VS2 also numbers it anew
        if (ships.retrieveLoadedPhysicsEntities().containsKey(data.getShipId())) {
            setData(new PhysicsEntityData(ships.allocateShipId(dimension), data.getTransform(), data.getInertiaData(), data.getLinearVelocity(), data.getAngularVelocity(),
                data.getCollisionShapeData(), data.getCollisionMask(), data.getStaticFrictionCoefficient(), data.getDynamicFrictionCoefficient(), data.getRestitutionCoefficient(), data.isStatic()));
        }
        body = ships.createPhysicsEntity(data, dimension);
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        if (world.isRemote || body == null) return;
        body = null;
        if (CoreManager.ships() != null) CoreManager.ships().getShips().deletePhysicsEntity(data.getShipId());
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote || body == null) return;
        ShipTransform now = body.getShipTransform();
        data.setTransform(now);
        data.setLinearVelocity(body.getLinearVelocity());
        data.setAngularVelocity(body.getAngularVelocity());
        setPosition(now.getPositionInWorld().x(), now.getPositionInWorld().y(), now.getPositionInWorld().z());
    }

    /** Null while this game doesn't know it yet. Client side. */
    public ShipTransform getRenderTransform() {
        String id = dataManager.get(ID);
        return id.isEmpty() ? null : ShipClient.ships().getPhysEntityClientRenderTransform(Long.parseLong(id));
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (data == null) return;
        try {
            tag.setByteArray("phys_entity_data", CoreManager.core().getDefaultMapper().writeValueAsBytes(data));
        } catch (JsonProcessingException e) {
            VS2Port.LOGGER.error("Could not save a physics entity", e);
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (!tag.hasKey("phys_entity_data")) return;
        try {
            setData(CoreManager.core().getDefaultMapper().readValue(tag.getByteArray("phys_entity_data"), PhysicsEntityData.class));
        } catch (IOException e) {
            VS2Port.LOGGER.error("Could not read a physics entity", e);
        }
    }

    /** Only the physics move it. */
    @Override public void travel(float strafe, float up, float forward) { }
    @Override public boolean canBePushed() { return false; }
    @Override protected void collideWithNearbyEntities() { }
    @Override public void fall(float distance, float damage) { }
}
