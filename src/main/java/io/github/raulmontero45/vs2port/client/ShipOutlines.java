package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.joml.Matrix4d;
import org.joml.Vector2d;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.primitives.AABBdc;
import org.joml.primitives.AABBic;
import org.joml.primitives.Intersectiond;
import org.lwjgl.opengl.GL11;
import org.valkyrienskies.core.api.ships.ClientShip;

/** With F3+B, shows the boxes, center of mass, axes, drag and lift of ships. Translated from VS2's MixinDebugRenderer. */
public final class ShipOutlines {

    /** For tests. */
    public static volatile int drawn;

    @SubscribeEvent
    public void onDraw(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!mc.getRenderManager().isDebugBoundingBox() || mc.isReducedDebug() || mc.world == null) return;
        int count = 0;
        Entity camera = mc.getRenderViewEntity();
        float part = event.getPartialTicks();
        Vector3d cam = new Vector3d(camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * part,
            camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * part, camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * part);
        // Whether something solid is between the player and the ship
        Vec3d eye = camera.getPositionEyes(part);
        Vec3d end = eye.add(camera.getLook(part).scale(20));
        RayTraceResult hit = mc.world.rayTraceBlocks(eye, end, false, true, false);
        if (hit != null) end = hit.hitVec;

        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GlStateManager.depthMask(false);
        GlStateManager.glLineWidth(2);
        for (ClientShip ship : ShipClient.loadedShips()) {
            if (!ship.getChunkClaimDimension().equals(ShipServer.dimensionId(mc.world))) continue;
            AABBdc box = ship.getRenderAABB();
            boolean through = mc.player.isSpectator() || mc.player.isCreative() || box.containsPoint(mc.player.posX, mc.player.posY, mc.player.posZ)
                || box.intersectsLineSegment(eye.x, eye.y, eye.z, end.x, end.y, end.z, new Vector2d()) != Intersectiond.OUTSIDE;
            draw(ship, box, cam, through);
            count++;
        }
        drawn = count;
        GlStateManager.enableDepth();
        GlStateManager.glLineWidth(1);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
    }

    private static void draw(ClientShip ship, AABBdc box, Vector3d cam, boolean through) {
        AABBic blocks = ship.getShipAABB();
        AxisAlignedBB outer = new AxisAlignedBB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).offset(-cam.x, -cam.y, -cam.z);
        if (blocks == null) {
            // A ship without blocks, so something is wrong
            depth(!through);
            RenderGlobal.drawSelectionBoundingBox(outer, 1, 0, 0, 1);
            return;
        }
        depth(true);
        RenderGlobal.drawSelectionBoundingBox(outer, 234 / 255F, 0, 217 / 255F, 1);
        // The rest turns with the ship. Its blocks are too far away for the numbers of the graphics card
        Vector3d middle = new Vector3d(blocks.minX() + blocks.maxX(), blocks.minY() + blocks.maxY(), blocks.minZ() + blocks.maxZ()).div(2);
        Vector3d mass = new Vector3d(ship.getRenderTransform().getPositionInModel()).sub(middle);
        GlStateManager.pushMatrix();
        java.nio.FloatBuffer matrix = net.minecraft.client.renderer.GLAllocation.createDirectFloatBuffer(16);
        new Matrix4d().translation(-cam.x, -cam.y, -cam.z).mul(ship.getRenderTransform().getShipToWorld()).translate(middle).get(matrix);
        GlStateManager.multMatrix(matrix);
        AxisAlignedBB inner = new AxisAlignedBB(blocks.minX() - middle.x, blocks.minY() - middle.y, blocks.minZ() - middle.z,
            blocks.maxX() - middle.x, blocks.maxY() - middle.y, blocks.maxZ() - middle.z);
        RenderGlobal.drawSelectionBoundingBox(inner, 0.5F, 0, 0, 1);
        depth(!through);
        RenderGlobal.drawSelectionBoundingBox(new AxisAlignedBB(mass.x - 0.125, mass.y - 0.125, mass.z - 0.125, mass.x + 0.125, mass.y + 0.125, mass.z + 0.125),
            250 / 255F, 194 / 255F, 19 / 255F, 1);
        if (through) axes(inner, mass);
        GlStateManager.popMatrix();

        // Only known in a game that runs on this computer, like in VS2, which draws them away from the ship by mistake
        ShipServer ships = CoreManager.ships();
        ShipServer.Forces forces = ships == null ? null : ships.forces().get(ship.getId());
        if (forces == null) return;
        depth(true);
        Vector3d from = box.center(new Vector3d()).sub(cam);
        force(from, forces.drag(), 0, 0.5F, 1);
        force(from, forces.lift(), 0, 1, 0.5F);
    }

    private static void depth(boolean on) { if (on) GlStateManager.enableDepth(); else GlStateManager.disableDepth(); }

    private static void force(Vector3d from, Vector3dc force, float red, float green, float blue) {
        Vector3d to = new Vector3d(force).mul(0.01).max(new Vector3d(-10)).min(new Vector3d(10)).add(from);
        BufferBuilder lines = Tessellator.getInstance().getBuffer();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        lines.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
        lines.pos(from.x, from.y, from.z).color(red, green, blue, 1).endVertex();
        lines.pos(to.x, to.y, to.z).color(1, 1, 1, 0F).endVertex();
        Tessellator.getInstance().draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
    }

    /** Lines through the center of mass. Each has a cross where it begins and an arrow where it ends. */
    private static void axes(AxisAlignedBB box, Vector3d mass) {
        double size = 0.125;
        BufferBuilder lines = Tessellator.getInstance().getBuffer();
        lines.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
        double[] min = {box.minX, box.minY, box.minZ};
        double[] max = {box.maxX, box.maxY, box.maxZ};
        for (int axis = 0; axis < 3; axis++) {
            int a = (axis + 1) % 3;
            int b = (axis + 2) % 3;
            Vector3d start = new Vector3d(mass).setComponent(axis, min[axis]);
            Vector3d end = new Vector3d(mass).setComponent(axis, max[axis]);
            line(lines, axis, start, end);
            line(lines, axis, moved(start, a, -size, b, -size), moved(start, a, size, b, size));
            line(lines, axis, moved(start, a, -size, b, size), moved(start, a, size, b, -size));
            for (int side = -1; side <= 1; side += 2) {
                line(lines, axis, moved(end, axis, -size, a, side * size), end);
                line(lines, axis, moved(end, axis, -size, b, side * size), end);
            }
        }
        Tessellator.getInstance().draw();
    }

    private static Vector3d moved(Vector3d from, int a, double byA, int b, double byB) {
        return new Vector3d(from).setComponent(a, from.get(a) + byA).setComponent(b, from.get(b) + byB);
    }

    private static void line(BufferBuilder lines, int axis, Vector3d from, Vector3d to) {
        for (Vector3d end : new Vector3d[] {from, to}) lines.pos(end.x, end.y, end.z).color(axis == 0 ? 1F : 0, axis == 1 ? 1F : 0, axis == 2 ? 1F : 0, 1F).endVertex();
    }
}
