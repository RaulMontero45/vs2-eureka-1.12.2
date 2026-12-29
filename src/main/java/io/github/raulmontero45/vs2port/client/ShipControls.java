package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.Network;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import org.lwjgl.input.Keyboard;

/** The player's side of steering. Sneaking gets the player up, like leaving any vehicle. */
public final class ShipControls {

    public static final KeyBinding DOWN = new KeyBinding("vs2port.key.down", Keyboard.KEY_V, "vs2port.key.category");
    public static final KeyBinding CRUISE = new KeyBinding("vs2port.key.cruise", Keyboard.KEY_C, "vs2port.key.category");

    private ShipControls() { }

    public static void register() {
        ClientRegistry.registerKeyBinding(DOWN);
        ClientRegistry.registerKeyBinding(CRUISE);
        RenderingRegistry.registerEntityRenderingHandler(ShipSeat.class, Invisible::new);
        RenderingRegistry.registerEntityRenderingHandler(io.github.raulmontero45.vs2port.block.SphereEntity.class, SphereRenderer::new);
    }

    static void tick(Minecraft mc) {
        if (!(mc.player.getRidingEntity() instanceof ShipSeat)) return;
        GameSettings keys = mc.gameSettings;
        // Every tick, like VS2
        Network.sendKeys(both(keys.keyBindForward, keys.keyBindBack), both(keys.keyBindLeft, keys.keyBindRight), both(keys.keyBindJump, DOWN),
            mc.player.isSprinting(), CRUISE.isKeyDown());
    }

    private static int both(KeyBinding plus, KeyBinding minus) { return (plus.isKeyDown() ? 1 : 0) - (minus.isKeyDown() ? 1 : 0); }

    private static final class Invisible extends Render<ShipSeat> {
        Invisible(RenderManager manager) { super(manager); }
        @Override public boolean shouldRender(ShipSeat seat, ICamera camera, double x, double y, double z) { return false; }
        @Override protected ResourceLocation getEntityTexture(ShipSeat seat) { return null; }
    }
}
