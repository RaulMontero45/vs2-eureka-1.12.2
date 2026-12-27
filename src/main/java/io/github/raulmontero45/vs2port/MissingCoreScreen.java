package io.github.raulmontero45.vs2port;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiErrorScreen;
import net.minecraftforge.fml.client.CustomModLoadingErrorDisplayException;

/** Client only: tells the player where to get vs-core instead of just crashing. */
final class MissingCoreScreen {

    static void show() {
        throw new Display();
    }

    private static final class Display extends CustomModLoadingErrorDisplayException {
        Display() {
            super("vs-core is missing. Get it here: " + VS2Port.CORE_URL, null);
        }

        @Override public void initGui(GuiErrorScreen screen, FontRenderer font) { }

        @Override
        public void drawScreen(GuiErrorScreen screen, FontRenderer font, int mouseX, int mouseY, float partialTicks) {
            int x = screen.width / 2;
            int y = screen.height / 2 - 20;
            screen.drawCenteredString(font, "Valkyrien Skies' vs-core is missing", x, y, 0xFF5555);
            screen.drawCenteredString(font, "Put the vs-core jars in your mods folder. Get them here:", x, y + 16, 0xFFFFFF);
            screen.drawCenteredString(font, VS2Port.CORE_URL, x, y + 30, 0x55FFFF);
        }
    }
}
