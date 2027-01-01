package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.ship.ShipSeat;
import io.github.raulmontero45.vs2port.ship.Ships;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3dc;
import org.joml.primitives.AABBdc;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.Ship;

/** What the game's drawing needs to know about ships. */
public final class ShipDraw {

    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);
    /** How what is being drawn right now is turned, or null. */
    private static Quaterniondc turned;

    private ShipDraw() { }

    /** The ship whose seat, chair or minecart this entity sits on, or null. */
    public static Ship mounted(Entity entity) {
        Entity vehicle = entity == null ? null : entity.getRidingEntity();
        if (vehicle instanceof ShipSeat seat) return seat.getShip();
        return vehicle != null && ShipyardEntities.isThere(vehicle) ? Ships.owning(vehicle.world, vehicle.getPosition()) : null;
    }

    /** From VS2's includeShipsIn. */
    public static float farthest(float far) {
        Entity camera = Minecraft.getMinecraft().getRenderViewEntity();
        if (camera == null) return far;
        double most = (double) far * far;
        for (ClientShip ship : ShipClient.loadedShips()) {
            AABBdc box = ship.getRenderAABB();
            double x = Math.max(Math.abs(box.minX() - camera.posX), Math.abs(box.maxX() - camera.posX));
            double y = Math.max(Math.abs(box.minY() - camera.posY), Math.abs(box.maxY() - camera.posY));
            double z = Math.max(Math.abs(box.minZ() - camera.posZ), Math.abs(box.maxZ() - camera.posZ));
            most = Math.max(most, x * x + y * y + z * z);
        }
        return (float) Math.sqrt(most);
    }

    /** Who sits on a tilted ship tilts with it. They already face where the ship turned to, so only the rest is added. */
    public static boolean tilt(Entity rider, double x, double y, double z) {
        if (!(mounted(rider) instanceof ClientShip ship)) return false;
        Quaterniondc turn = ship.getRenderTransform().getShipToWorldRotation();
        Quaterniond around = new Quaterniond(0, turn.y(), 0, turn.w());
        if (around.lengthSquared() < 1e-6) return false;
        Quaterniond tilt = new Quaterniond(turn).mul(around.normalize().conjugate());
        Vector3dc size = ship.getRenderTransform().getShipToWorldScaling();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        multiply(tilt);
        GlStateManager.scale(size.x(), size.y(), size.z());
        GlStateManager.translate(-x, -y, -z);
        turned = tilt;
        return true;
    }

    public static void setTurned(Quaterniondc turn) { turned = turn; }

    /** So that names face the player although what they belong to is turned. From VS2's MixinEntityRenderer. */
    public static void turnBack() { if (turned != null) multiply(new Quaterniond(turned).conjugate()); }

    private static void multiply(Quaterniondc turn) {
        MATRIX.clear();
        new Matrix4f().rotation(new org.joml.Quaternionf(turn)).get(MATRIX);
        GlStateManager.multMatrix(MATRIX);
    }
}
