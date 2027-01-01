package io.github.raulmontero45.eurekaport.client;

import io.github.raulmontero45.eurekaport.EurekaConfig;
import io.github.raulmontero45.eurekaport.HelmMenu;
import io.github.raulmontero45.vs2port.api.ShipApi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import org.valkyrienskies.core.api.ships.Ship;

/** The helm's menu. Translated from Eureka's ShipHelmScreen (Apache-2.0). */
public final class HelmScreen extends GuiContainer {

    private static final ResourceLocation TEXTURE = new ResourceLocation("eurekaport", "textures/gui/ship_helm.png");
    private static final int GRAY = 0x404040;

    private final HelmMenu menu;

    public HelmScreen(HelmMenu menu) {
        super(menu);
        this.menu = menu;
    }

    @Override
    public void initGui() {
        super.initGui();
        buttonList.add(new HelmButton(HelmMenu.ASSEMBLE, guiLeft + 10, guiTop + 73, "eurekaport.helm.assemble"));
        buttonList.add(new HelmButton(HelmMenu.ALIGN, guiLeft + 10, guiTop + 103, "eurekaport.helm.align"));
        buttonList.add(new HelmButton(HelmMenu.DISASSEMBLE, guiLeft + 10, guiTop + 133, "eurekaport.helm.disassemble"));
        updateScreen();
    }

    private Ship ship() { return ShipApi.shipAt(mc.world, menu.getHelm()); }

    @Override
    public void updateScreen() {
        super.updateScreen();
        boolean onShip = ship() != null;
        for (GuiButton button : buttonList) {
            button.enabled = button.id == HelmMenu.ASSEMBLE ? !onShip : onShip && (button.id == HelmMenu.ALIGN || EurekaConfig.allowDisassembly);
            if (button.id == HelmMenu.ALIGN) button.displayString = I18n.format(menu.isAligning() ? "eurekaport.helm.aligning" : "eurekaport.helm.align");
        }
    }

    @Override protected void actionPerformed(GuiButton button) { mc.playerController.sendEnchantPacket(menu.windowId, button.id); }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        drawDefaultBackground();
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(TEXTURE);
        drawTexturedModalRect(guiLeft, guiTop, 0, 0, xSize, ySize);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        Ship ship = ship();
        if (ship == null) return;
        if (ship.getSlug() != null) fontRenderer.drawString(ship.getSlug(), 6, 6, GRAY);
        fontRenderer.drawString(String.format("%.2fm/s", speed(ship)), 8, 25, GRAY);
    }

    /** An anchored ship still has the speed it had before, but it doesn't move. */
    private static double speed(Ship ship) {
        boolean still = ship.getTransform().getPositionInWorld().distance(ship.getPrevTickTransform().getPositionInWorld()) < 1e-6;
        return still ? 0 : ship.getVelocity().length();
    }

    private static final class HelmButton extends GuiButton {

        HelmButton(int id, int x, int y, String text) { super(id, x, y, 156, 23, I18n.format(text)); }

        /** The picture of the menu already has the normal look of the buttons. */
        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
            hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
            mc.getTextureManager().bindTexture(TEXTURE);
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableBlend();
            if (!enabled) drawTexturedModalRect(x, y, 0, 189, width, height);
            else if (hovered) drawTexturedModalRect(x, y, 0, 166, width, height);
            mc.fontRenderer.drawString(displayString, x + (width - mc.fontRenderer.getStringWidth(displayString)) / 2, y + (height - 8) / 2, GRAY);
        }
    }
}
