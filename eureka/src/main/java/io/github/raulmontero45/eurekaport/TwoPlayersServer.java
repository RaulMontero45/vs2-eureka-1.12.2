package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import org.valkyrienskies.core.api.ships.Ship;

/** What TwoPlayersTest needs from its server, asked for over chat. Also works on a dedicated server, with -Dvs2port.autotest.server=true. */
public final class TwoPlayersServer {

    private BlockPos helm;

    public static void register() { MinecraftForge.EVENT_BUS.register(new TwoPlayersServer()); }

    /** Where the guest stood on the ship when leaving. */
    private Vec3d left;

    @SubscribeEvent
    public void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (helm != null) left = onShip(event.player);
    }

    /** Measured here, because later the host at the helm may have pushed the guest aside. */
    @SubscribeEvent
    public void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (left == null) return;
        String text = String.format(java.util.Locale.ROOT, "!returned %.3f", onShip(event.player).distanceTo(left));
        VS2Port.LOGGER.info("[two players test] {}, left at {}, now at {}", text, left, onShip(event.player));
        MinecraftServer server = event.player.getServer();
        server.addScheduledTask(() -> say(server, text));
    }

    private Vec3d onShip(EntityPlayer player) { return ShipApi.toShip(ShipApi.shipAt(player.world, helm), player.getPositionVector()).subtract(new Vec3d(helm)); }

    @SubscribeEvent
    public void onChat(ServerChatEvent event) {
        String text = event.getMessage();
        if (!text.startsWith("#")) return;
        EntityPlayerMP leader = event.getPlayer();
        MinecraftServer server = leader.getServer();
        server.addScheduledTask(() -> {
            if (text.equals("#build")) build(server);
            else if (text.equals("#place")) place(server, leader);
            else if (text.startsWith("#say ")) say(server, text.substring(5));
            else VS2Port.LOGGER.error("[two players test] unknown request {}", text);
        });
    }

    private static void say(MinecraftServer server, String text) { server.getPlayerList().sendMessage(new TextComponentString(text)); }

    private void build(MinecraftServer server) {
        WorldServer world = server.getWorld(0);
        BlockPos middle = world.getTopSolidOrLiquidBlock(new BlockPos(100, 0, 100)).up(6);
        for (BlockPos pos : BlockPos.getAllInBox(middle.add(-2, 0, -2), middle.add(2, 0, 2))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
        BlockPos wheel = middle.add(0, 1, -1);
        world.setBlockState(wheel, HelmBlock.OAK.getDefaultState().withProperty(HelmBlock.FACING, EnumFacing.SOUTH));
        for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= -1; z++) world.setBlockState(middle.add(x, 1, z), BalloonBlock.PLAIN.getDefaultState());
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(middle.add(-2, 0, -2), middle.add(2, 1, 2))) blocks.add(pos.toImmutable());
        Ship ship = ShipApi.makeShip(world, blocks);
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            player.capabilities.isFlying = true;
            player.sendPlayerAbilities();
            player.connection.setPlayerLocation(middle.getX() + 0.5, middle.getY() + 6, middle.getZ() + 1.5, 180, 20);
        }
        helm = new BlockPos(ShipApi.toShip(ship, new Vec3d(wheel).add(0.5, 0.5, 0.5)));
        say(server, "!made " + helm.getX() + " " + helm.getY() + " " + helm.getZ());
    }

    private void place(MinecraftServer server, EntityPlayerMP leader) {
        for (EntityPlayerMP player : server.getPlayerList().getPlayers()) {
            Vec3d deck = ShipApi.toWorld(player.world, new Vec3d(helm).add(player == leader ? 0.5 : -0.5, 0.2, 2.5));
            player.capabilities.isFlying = false;
            player.sendPlayerAbilities();
            player.connection.setPlayerLocation(deck.x, deck.y, deck.z, 180, 20);
            if (player != leader) player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Blocks.STONE));
        }
    }
}
