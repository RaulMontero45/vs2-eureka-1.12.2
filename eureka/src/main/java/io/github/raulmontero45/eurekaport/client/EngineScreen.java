package io.github.raulmontero45.eurekaport.client;

import org.lwjgl.opengl.GL11;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.BufferBuilder;
import java.util.List;
import io.github.raulmontero45.eurekaport.EngineMenu;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/** The engine's menu, where the coals sink while they burn. Translated from Eureka's EngineScreen (Apache-2.0). */
public final class EngineScreen extends GuiContainer {

    private static final ResourceLocation TEXTURE = new ResourceLocation("eurekaport", "textures/gui/engine.png");
    // All of these count pixels of the texture in twos, because it is twice as large as the game expects
    private static final int HOLE_X = 5;
    private static final int HOLE_Y = 4;
    private static final int HOLE_WIDTH = 78;
    private static final int HOLE_HEIGHT = 34;
    private static final int COAL_X = 92;
    private static final int COAL_WIDTH = 79;
    /** Where each row of coals is in the texture and how high it is, from the back to the front. */
    private static final int[][] COALS = {{9, 30}, {40, 22}, {64, 17}, {83, 13}};
    private static final int LOWEST_COAL = 13;

    private static final int GAUGE_Y = 14;
    private static final int GAUGE_WIDTH = 10;
    private static final int GAUGE_HEIGHT = 56;
    /** Of the left and the right one. */
    private static final int[] GAUGES_X = {16, 176 - 16 - GAUGE_WIDTH};

    private final EngineMenu menu;

    public EngineScreen(EngineMenu menu) {
        super(menu);
        this.menu = menu;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        super.drawScreen(mouseX, mouseY, partialTicks);
        renderHoveredToolTip(mouseX, mouseY);
        for (int tank = 0; tank < 2; tank++) {
            if (menu.getTankCapacity(tank) <= 0 || !isPointInRegion(GAUGES_X[tank], GAUGE_Y, GAUGE_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) continue;
            Fluid fluid = menu.getTankFluid(tank);
            boolean empty = fluid == null || menu.getTankAmount(tank) <= 0;
            drawHoveringText(List.of(empty ? I18n.format("eurekaport.tank_empty") : fluid.getLocalizedName(new FluidStack(fluid, 1000)),
                I18n.format("eurekaport.tank_amount", menu.getTankAmount(tank), menu.getTankCapacity(tank))), mouseX, mouseY);
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        mc.getTextureManager().bindTexture(TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.translate(guiLeft, guiTop, 0);
        GlStateManager.scale(2, 2, 1);
        drawTexturedModalRect(HOLE_X, HOLE_Y, 5, menu.getHeatLevel() > 1 ? 195 : 159, HOLE_WIDTH, HOLE_HEIGHT);
        if (menu.getFuelLeft() > 0) {
            float full = Math.min(1, menu.getFuelLeft() / (float) Math.max(menu.getFuelTotal(), menu.getFuelLeft()));
            for (int[] coal : COALS) {
                int drop = (int) ((LOWEST_COAL - full * LOWEST_COAL) * coal[1] / LOWEST_COAL);
                drawTexturedModalRect(HOLE_X, HOLE_Y + HOLE_HEIGHT - coal[1] + drop, COAL_X, coal[0], COAL_WIDTH, coal[1]);
            }
        }
        drawTexturedModalRect(HOLE_X, HOLE_Y, 5, menu.getHeatLevel() > 3 ? 86 : 122, HOLE_WIDTH, HOLE_HEIGHT);
        drawTexturedModalRect(0, 0, 0, 0, xSize / 2, ySize / 2);
        GlStateManager.popMatrix();
        GlStateManager.disableBlend();
        for (int tank = 0; tank < 2; tank++) if (menu.getTankCapacity(tank) > 0) drawGauge(guiLeft + GAUGES_X[tank], guiTop + GAUGE_Y, tank);
    }

    /** For the tanks of addons' engines, such as the water of a steam engine. */
    private void drawGauge(int x, int y, int tank) {
        drawRect(x - 1, y - 1, x + GAUGE_WIDTH + 1, y + GAUGE_HEIGHT + 1, 0xFF8B8B8B);
        drawRect(x, y, x + GAUGE_WIDTH, y + GAUGE_HEIGHT, 0xFF1E1E1E);
        Fluid fluid = menu.getTankFluid(tank);
        int level = fluid == null ? 0 : (int) Math.max(0, Math.min(GAUGE_HEIGHT, (long) menu.getTankAmount(tank) * GAUGE_HEIGHT / menu.getTankCapacity(tank)));
        if (level > 0) {
            TextureAtlasSprite sprite = mc.getTextureMapBlocks().getAtlasSprite(fluid.getStill().toString());
            mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
            int color = fluid.getColor();
            GlStateManager.color((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1);
            // The top one is cut off
            for (int from = 0; from < level; from += 16) drawPart(sprite, x, y + GAUGE_HEIGHT - from, Math.min(16, level - from));
            GlStateManager.color(1, 1, 1, 1);
        }
        // A mark every quarter
        for (int i = 1; i <= 3; i++) drawRect(x, y + GAUGE_HEIGHT * i / 4, x + GAUGE_WIDTH / 2, y + GAUGE_HEIGHT * i / 4 + 1, 0xAA000000);
    }

    private static void drawPart(TextureAtlasSprite sprite, int x, int bottom, int height) {
        double right = sprite.getInterpolatedU(GAUGE_WIDTH);
        double top = sprite.getInterpolatedV(16 - height);
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x, bottom, 0).tex(sprite.getMinU(), sprite.getMaxV()).endVertex();
        buffer.pos(x + GAUGE_WIDTH, bottom, 0).tex(right, sprite.getMaxV()).endVertex();
        buffer.pos(x + GAUGE_WIDTH, bottom - height, 0).tex(right, top).endVertex();
        buffer.pos(x, bottom - height, 0).tex(sprite.getMinU(), top).endVertex();
        Tessellator.getInstance().draw();
    }
}
