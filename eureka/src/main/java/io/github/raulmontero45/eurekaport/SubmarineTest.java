package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.AutoTest;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import org.valkyrienskies.core.api.ships.ServerShip;

/** A closed box under water. Whether it is dry inside depends on the settings, and with a hole in it, it never is. */
public final class SubmarineTest implements AutoTest.Step {

    private static final BlockPos AT = new BlockPos(-300, 150, 300);

    private final Minecraft mc = Minecraft.getMinecraft();
    private volatile BlockPos middle;
    private volatile boolean serverWet;
    private int step;
    private int ticks;
    private boolean bad;

    @Override
    public Boolean tick() {
        ticks++;
        switch (step) {
            case 0:
                onServer(this::build);
                return next();
            case 1:
                if (ticks < 60 || middle == null || ShipApi.shipAt(mc.world, middle) == null) return ticks < 400 ? null : fail("no ship");
                onServer((world, player) -> {
                    player.capabilities.isFlying = false;
                    player.sendPlayerAbilities();
                    Vec3d in = ShipApi.toWorld(world, new Vec3d(middle).add(0.5, -0.9, 0.5));
                    player.connection.setPlayerLocation(in.x, in.y, in.z, 0, 0);
                });
                return next();
            case 2:
                if (ticks == 30) onServer((world, player) -> serverWet = isWet(player));
                if (ticks < 40) return null;
                check("closed", !VS2Config.enableConnectivity, !VS2Config.isConnectivityEnabled(true));
                onServer((world, player) -> world.setBlockToAir(middle.add(0, 0, 3)));
                return next();
            case 3:
                if (ticks == 30) onServer((world, player) -> serverWet = isWet(player));
                if (ticks < 40) return null;
                check("open", true, true);
                onServer((world, player) -> world.setBlockState(middle.add(0, 0, 3), Blocks.PLANKS.getDefaultState()));
                return next();
            case 4:
                if (ticks == 30) onServer((world, player) -> serverWet = isWet(player));
                if (ticks < 40) return null;
                check("closed again", !VS2Config.enableConnectivity, !VS2Config.isConnectivityEnabled(true));
                onServer((world, player) -> {
                    for (BlockPos pos : BlockPos.getAllInBox(middle.add(-2, -1, -2), middle.add(2, 2, 2))) world.setBlockState(pos, Blocks.WATER.getDefaultState());
                });
                return next();
            case 5:
                if (ticks == 30) onServer((world, player) -> serverWet = isWet(player));
                if (ticks < 40) return null;
                check("full of its own water", true, true);
                VS2Port.LOGGER.info("[submarine test] {}", bad ? "FAILED" : "PASSED");
                return !bad;
            default: throw new IllegalStateException();
        }
    }

    private void check(String box, boolean server, boolean client) {
        boolean seen = isWet(mc.player);
        boolean camera = ActiveRenderInfo.getBlockStateAtEntityViewpoint(mc.world, mc.player, 1).getMaterial() == Material.WATER;
        boolean good = serverWet == server && seen == client && camera == client;
        bad |= !good;
        VS2Port.LOGGER.info("[submarine test] {}: {}, wet on the server {}, for the player {}, for the camera {}, at {}", good ? "ok" : "WRONG", box, serverWet, seen, camera,
            ShipApi.toShip(ShipApi.shipAt(mc.world, middle), mc.player.getPositionVector()).subtract(new Vec3d(middle)));
    }

    private static boolean isWet(EntityPlayer player) { return player.isInWater() || player.isInsideOfMaterial(Material.WATER); }

    private void build(WorldServer world, EntityPlayerMP player) {
        List<BlockPos> hull = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(-3, -3, -3), AT.add(3, 3, 3))) {
            BlockPos off = pos.subtract(AT);
            if (Math.max(Math.abs(off.getX()), Math.max(Math.abs(off.getY()), Math.abs(off.getZ()))) == 3) hull.add(pos.toImmutable());
        }
        // Raised floor to stand on
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(-2, -2, -2), AT.add(2, -2, 2))) hull.add(pos.toImmutable());
        for (BlockPos pos : hull) world.setBlockState(pos, Blocks.PLANKS.getDefaultState(), 2);
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.connection.setPlayerLocation(AT.getX() + 0.5, AT.getY() + 12, AT.getZ() + 0.5, 0, 40);
        ServerShip ship = (ServerShip) ShipApi.makeShip(world, hull);
        ship.setStatic(true);
        // The sea around it, and where its inside is too
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(-6, -6, -6), AT.add(6, 6, 6))) world.setBlockState(pos, Blocks.WATER.getDefaultState(), 2);
        middle = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
    }

    private interface Task { void run(WorldServer world, EntityPlayerMP player); }

    private void onServer(Task task) {
        mc.getIntegratedServer().addScheduledTask(() -> task.run(mc.getIntegratedServer().getWorld(0), mc.getIntegratedServer().getPlayerList().getPlayers().get(0)));
    }

    private Boolean next() {
        step++;
        ticks = 0;
        return null;
    }

    private Boolean fail(String why) {
        VS2Port.LOGGER.error("[submarine test] FAILED in step {}: {}", step, why);
        return false;
    }
}
