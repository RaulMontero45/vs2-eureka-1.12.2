package io.github.raulmontero45.eurekaport.client;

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
    }
}
