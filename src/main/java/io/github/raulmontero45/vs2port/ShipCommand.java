package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.Collections;
import java.util.List;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;

/** /vs2 make turns blocks into a ship, /vs2 unmake does the reverse, /vs2 list tells where the ships are. */
public class ShipCommand extends CommandBase {

    @Override public String getName() { return "vs2"; }
    @Override public int getRequiredPermissionLevel() { return 2; }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/vs2 make (the block you look at), /vs2 make <x y z> [x y z], /vs2 unmake [ship number], or /vs2 list";
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        ShipServer ships = CoreManager.ships();
        if (args.length == 1 && args[0].equals("list")) {
            int count = 0;
            for (ServerShip ship : ships.getShips().getAllShips()) {
                say(sender, describe(ship));
                count++;
            }
            if (count == 0) say(sender, "There are no ships");
        } else if (args.length > 0 && args[0].equals("make") && (args.length == 1 || args.length == 4 || args.length == 7)) {
            BlockPos from = args.length == 1 ? lookedAt(getCommandSenderAsPlayer(sender)) : parseBlockPos(sender, args, 1, false);
            BlockPos to = args.length == 7 ? parseBlockPos(sender, args, 4, false) : from;
            ServerShip ship;
            try {
                ship = ShipBuilder.build(ships.getShips(), (WorldServer) sender.getEntityWorld(), from, to);
            } catch (IllegalArgumentException e) {
                throw new CommandException(e.getMessage());
            }
            if (ship == null) throw new CommandException("There are no blocks there");
            say(sender, "Made " + describe(ship));
        } else if (args.length > 0 && args.length < 3 && args[0].equals("unmake")) {
            WorldServer world = (WorldServer) sender.getEntityWorld();
            ServerShip ship = args.length == 2 ? ships.getShips().getAllShips().getById(parseLong(args[1]))
                : (ServerShip) Ships.owning(world, lookedAt(getCommandSenderAsPlayer(sender)));
            if (ship == null) throw new CommandException(args.length == 2 ? "There is no ship with that number, see /vs2 list" : "That is not a ship");
            if (!ship.getChunkClaimDimension().equals(ShipServer.dimensionId(world))) throw new CommandException("That ship is in another dimension");
            String name = ship.getSlug();
            try {
                say(sender, "Turned ship " + name + " back into " + ShipBuilder.land(ships, world, ship) + " blocks");
            } catch (IllegalArgumentException e) {
                throw new CommandException(e.getMessage());
            }
        } else {
            throw new WrongUsageException(getUsage(sender));
        }
    }

    private static BlockPos lookedAt(EntityPlayerMP player) throws CommandException {
        RayTraceResult hit = ForgeHooks.rayTraceEyes(player, 20);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) throw new CommandException("You are not looking at a block");
        return hit.getBlockPos();
    }

    private static String describe(ServerShip ship) {
        Vector3dc at = ship.getTransform().getPositionInWorld();
        return String.format("ship %d (%s) at %.1f %.1f %.1f, %.0f kg",
            ship.getId(), ship.getSlug(), at.x(), at.y(), at.z(), ship.getInertiaData().getMass());
    }

    private static void say(ICommandSender sender, String text) { sender.sendMessage(new TextComponentString("[VS2] " + text)); }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos target) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "make", "unmake", "list");
        if (args.length <= 7 && args[0].equals("make")) return getTabCompletionCoordinate(args, args.length <= 4 ? 1 : 4, target);
        return Collections.emptyList();
    }
}
