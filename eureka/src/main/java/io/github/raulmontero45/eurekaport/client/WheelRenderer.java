package io.github.raulmontero45.eurekaport.client;

import io.github.raulmontero45.eurekaport.HelmBlock;
import io.github.raulmontero45.eurekaport.HelmTile;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;
import org.valkyrienskies.core.api.ships.Ship;

/** The helm's wheel, which turns as fast as the ship does. Translated from Eureka's ShipHelmBlockEntityRenderer (Apache-2.0). */
final class WheelRenderer extends TileEntitySpecialRenderer<HelmTile> {

    /** Filled each time the game loads its models. */
    static final Map<Block, IBakedModel> WHEELS = new HashMap<>();

    @Override
    public void render(HelmTile helm, double x, double y, double z, float partialTicks, int destroyStage, float alpha) {
        BlockPos pos = helm.getPos();
        IBlockState state = helm.getWorld().getBlockState(pos);
        IBakedModel wheel = WHEELS.get(state.getBlock());
        if (wheel == null) return;
        Ship ship = ShipApi.shipAt(helm.getWorld(), pos);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y + 0.6, z + 0.5);
        GlStateManager.rotate(-state.getValue(HelmBlock.FACING).getHorizontalAngle(), 0, 1, 0);
        GlStateManager.translate(0, 0, 0.19);
        if (ship != null) GlStateManager.rotate((float) (ship.getAngularVelocity().y() / 20 * 180), 0, 0, 1);
        GlStateManager.translate(-0.5, -0.625, -0.25);
        bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        RenderHelper.disableStandardItemLighting();
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
        buffer.setTranslation(-pos.getX(), -pos.getY(), -pos.getZ());
        Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelRenderer().renderModelFlat(helm.getWorld(), wheel, state, pos, buffer, false, 0);
        buffer.setTranslation(0, 0, 0);
        Tessellator.getInstance().draw();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.popMatrix();
    }
}
