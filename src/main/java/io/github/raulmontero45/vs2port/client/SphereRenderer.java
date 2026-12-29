package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.block.SphereEntity;
import java.nio.FloatBuffer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import org.joml.Matrix4d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.properties.ShipTransform;

/** From VS2's VSPhysicsEntityRenderer and VSPhysicsEntityModel. */
final class SphereRenderer extends Render<SphereEntity> {

    private static final ResourceLocation TEXTURE = new ResourceLocation("vs2port", "textures/test_sphere.png");
    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);
    private final Ball ball = new Ball();

    SphereRenderer(RenderManager manager) { super(manager); }

    @Override
    public void doRender(SphereEntity sphere, double x, double y, double z, float yaw, float partialTicks) {
        ShipTransform at = sphere.getRenderTransform();
        if (at == null) return;
        Vector3dc place = at.getPositionInWorld();
        GlStateManager.pushMatrix();
        GlStateManager.translate(place.x() - renderManager.viewerPosX, place.y() - renderManager.viewerPosY, place.z() - renderManager.viewerPosZ);
        MATRIX.clear();
        new Matrix4d().rotate(at.getShipToWorldRotation()).get(MATRIX);
        GlStateManager.multMatrix(MATRIX);
        // The game's models are upside down, and their floor is at 24
        GlStateManager.translate(0, -0.5, 0);
        GlStateManager.scale(-1, -1, 1);
        GlStateManager.translate(0, -1.501, 0);
        GlStateManager.enableRescaleNormal();
        bindEntityTexture(sphere);
        for (ModelRenderer part : ball.boxList) if (part == ball.main) part.render(1 / 16F);
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }

    @Override protected ResourceLocation getEntityTexture(SphereEntity sphere) { return TEXTURE; }

    private static final class Ball extends ModelBase {

        final ModelRenderer main;

        Ball() {
            textureWidth = 16;
            textureHeight = 16;
            main = new ModelRenderer(this);
            main.setRotationPoint(0, 24, 0);
            box(main, 0, 3, -4, -4, -4, 8, 2, 8);
            box(main, 1, 1, -4, -12, 4, 8, 8, 2);
            box(main, 2, 0, -2, -10, 6, 4, 4, 2);
            box(main, 0, 3, -4, -14, -4, 8, 2, 8);
            box(main, 2, 0, -2, -10, -8, 4, 4, 2);
            box(main, 0, 0, -2, -16, -2, 4, 2, 4);
            box(main, 0, 0, -2, -2, -2, 4, 2, 4);
            box(child(8, -7, -1.5708F), 2, 0, -2, -3, 0, 4, 4, 2);
            box(child(-6, -7, -1.5708F), 2, 0, -2, -3, 0, 4, 4, 2);
            box(child(-10, -4, 1.5708F), 0, 0, -4, -8, 4, 8, 8, 2);
            box(child(0, -4, 3.1416F), 0, 3, -4, -8, 4, 8, 8, 2);
            box(child(0, -4, 1.5708F), 0, 1, -4, -8, 4, 8, 8, 2);
        }

        private ModelRenderer child(float x, float y, float turned) {
            ModelRenderer part = new ModelRenderer(this);
            part.setRotationPoint(x, y, 0);
            part.rotateAngleY = turned;
            main.addChild(part);
            return part;
        }

        private static void box(ModelRenderer part, int u, int v, float x, float y, float z, int width, int height, int depth) {
            part.setTextureOffset(u, v).addBox(x, y, z, width, height, depth);
        }
    }
}
