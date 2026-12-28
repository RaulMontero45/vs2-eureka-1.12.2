package io.github.raulmontero45.vs2port;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiErrorScreen;
import net.minecraftforge.fml.client.CustomModLoadingErrorDisplayException;

/** Client only: explains an installation mistake on screen instead of just crashing. */
final class StartupErrorScreen {

    static void show(String title, String help, String link) {
        throw new Display(title, help, link);
    }

    private static final class Display extends CustomModLoadingErrorDisplayException {
        private final String title;
        private final String help;
        private final String link;

        Display(String title, String help, String link) {
            super(title + ". " + help + " " + link, null);
            this.title = title;
            this.help = help;
            this.link = link;
        }

        @Override public void initGui(GuiErrorScreen screen, FontRenderer font) { }

        @Override
        public void drawScreen(GuiErrorScreen screen, FontRenderer font, int mouseX, int mouseY, float partialTicks) {
            int x = screen.width / 2;
            int y = screen.height / 2 - 20;
            screen.drawCenteredString(font, title, x, y, 0xFF5555);
            screen.drawCenteredString(font, help, x, y + 16, 0xFFFFFF);
            screen.drawCenteredString(font, link, x, y + 30, 0x55FFFF);
        }
    }
}
