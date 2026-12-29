package io.github.raulmontero45.vs2port.client;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ShipItems;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;

/** What players can read about ships. Translated from VS2's mass_tooltip, vs2_alpha_hud and ship_debug_overlay. */
public final class ShipInfo {

    @SubscribeEvent
    public void onModels(ModelRegistryEvent event) {
        for (Item item : ShipItems.ALL) ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }

    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent event) {
        // The game also asks while it starts, for its search, when there is no player
        if (event.getEntityPlayer() == null || !(event.getItemStack().getItem() instanceof ItemBlock)) return;
        VS2Config.MassTooltip when = VS2Config.massTooltipVisibility;
        if (when == VS2Config.MassTooltip.DISABLED || when == VS2Config.MassTooltip.ADVANCED && !event.getFlags().isAdvanced()) return;
        String text = massText(event.getItemStack().getItem(), event.getItemStack().getMetadata());
        event.getToolTip().add(Math.min(1, event.getToolTip().size()), TextFormatting.DARK_GRAY + text);
    }

    /** Each kind of stone has its own weight, but in 1.12 they are one block, so the item's number decides. */
    @SuppressWarnings("deprecation")
    public static String massText(Item item, int metadata) {
        double mass = CoreManager.blocks().get(((ItemBlock) item).getBlock().getStateFromMeta(item.getMetadata(metadata))).mass;
        return I18n.format("tooltip.valkyrienskies.mass") + (VS2Config.useImperialUnits ? imperial(mass) : ": " + mass + "kg");
    }

    private static String imperial(double mass) {
        double ounces = mass * 35.274;
        int pounds = (int) Math.floor(ounces / 16);
        int rest = (int) Math.floor((ounces / 16 - pounds) * 16);
        return ": " + (pounds > 0 ? pounds + (pounds == 1 ? "lb. " : "lbs. ") : "") + (rest > 0 ? rest + "oz." : "");
    }

    @SubscribeEvent
    public void onText(RenderGameOverlayEvent.Text event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.showDebugInfo && mc.player != null) addDebugInfo(mc, event.getLeft(), event.getRight());
        if (VS2Config.renderDebugText) drawHud(mc);
    }

    /** The F3 screen. The server's part is only there when it is in the same game. */
    public static void addDebugInfo(Minecraft mc, List<String> left, List<String> right) {
        ShipServer server = mc.getIntegratedServer() == null ? null : CoreManager.ships();
        if (server != null) left.add("Ships Loaded: " + server.getShips().getLoadedShips().size() + "/" + server.getShips().getAllShips().size());
        Long id = ShipRider.shipOf(mc.player);
        Ship under = id == null || Ships.of(mc.world) == null ? null : Ships.of(mc.world).getById(id);
        if (under != null) left.add("Dragged by: " + under.getSlug());

        RayTraceResult aim = mc.objectMouseOver;
        if (aim == null || aim.typeOfHit != RayTraceResult.Type.BLOCK) return;
        BlockPos pos = aim.getBlockPos();
        Ship ship = Ships.owning(mc.world, pos);
        if (ship == null) return;
        right.add("");
        right.add(TextFormatting.UNDERLINE + "Targeted Ship: " + ship.getSlug());
        ServerShip real = server == null ? null : server.getShips().getLoadedShips().getById(ship.getId());
        if (real != null) {
            right.add("Static: " + real.isStatic());
            right.add("Mass: " + real.getInertiaData().getMass() + " kg");
            right.add("");
        }
        right.add(numbers("Ship Scale", ship.getTransform().getShipToWorldScaling()));
        right.add(numbers("Linear Velocity", ship.getVelocity()) + String.format(Locale.ROOT, ", total: %.3f m/s", ship.getVelocity().length()));
        right.add(numbers("Angular Velocity", ship.getAngularVelocity()));
        Vec3d at = ShipEntities.toWorld(mc.world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        right.add(String.format(Locale.ROOT, "Targeted World Position: %.3f / %.3f / %.3f", at.x, at.y, at.z));
    }

    private static String numbers(String name, Vector3dc value) { return String.format(Locale.ROOT, "%s: %.3f / %.3f / %.3f", name, value.x(), value.y(), value.z()); }

    private static void drawHud(Minecraft mc) {
        List<String> lines = new ArrayList<>(List.of("VS 2 Beta Build"));
        ShipServer server = mc.getIntegratedServer() == null ? null : CoreManager.ships();
        if (server != null) {
            lines.add("VS PhysTPS:  " + Math.round(server.getPipeline().computePhysTps()));
            lines.add("VS VoxelChunks:  " + server.getPipeline().getLoadedVoxelChunks());
            lines.add("VS PhysicsBackendType:  " + server.getPipeline().getPhysicsBackendType().name());
        }
        lines.add("Using UDP: " + CoreManager.core().getClientUsesUDP());
        for (int i = 0; i < lines.size(); i++) {
            int y = 20 + i * 9;
            Gui.drawRect(1, y - 1, 3 + mc.fontRenderer.getStringWidth(lines.get(i)), y + 8, -1873784752);
            mc.fontRenderer.drawString(lines.get(i), 2, y, 14737632);
        }
    }
}
