package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.ship.BlockPhysics;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.util.AerodynamicUtils;
import org.valkyrienskies.core.impl.api_impl.config.ConfigPhysicsBackendType;
import org.valkyrienskies.core.impl.config.PhysicsConfig;
import org.valkyrienskies.core.impl.config.VSCoreConfig;
import org.valkyrienskies.core.internal.ShipTeleportData;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;

/**
 * VS2's /vs command, translated from the classes in its command folder. Ships are chosen by name, or like there with
 * {@code @v} and {@code @v[slug=name,id=5,limit=1]}.
 */
public final class VsCommand extends CommandBase {

    private static final String TEXT = "command.valkyrienskies.";

    private interface Action { void run(WorldServer world, ICommandSender sender, String[] args) throws CommandException; }

    private record Sub(int permission, String usage, int least, int most, Action action) { }

    private final Map<String, Sub> subs = new LinkedHashMap<>();

    public VsCommand() {
        VS2Config.Commands may = VS2Config.commands;
        subs.put("backend", new Sub(may.changeBackendCommandPerms, "engine [krunch|physx|jolt|DEFAULT], or lodDetail [amount]", 1, 2, this::backend));
        subs.put("delete", new Sub(may.deleteShipCommandPerms, "<ships> [true, to delete the blocks too]", 1, 2, this::delete));
        subs.put("dry", new Sub(may.dryShipCommandPerms, "<ship>", 1, 1, this::dry));
        subs.put("get-air", new Sub(may.getAirValuesPerms, "[density|temperature|pressure]", 0, 1, this::getAir));
        subs.put("get-gravity", new Sub(may.getAirValuesPerms, "", 0, 0, this::getGravity));
        subs.put("get-ship", new Sub(may.getShipCommandPerms, "", 0, 0, this::getShip));
        subs.put("perf-test", new Sub(2, "<spawn-ship-cube|jenga> <size>", 2, 2, this::perfTest));
        subs.put("remass", new Sub(may.remassShipCommandPerms, "<ships>", 1, 1, this::remass));
        subs.put("rename", new Sub(may.renameShipCommandPerms, "<ship> <new name>", 2, 2,
            (world, sender, args) -> CoreManager.core().renameShip(ship(sender, args[0]), args[1])));
        subs.put("scale", new Sub(may.scaleShipCommandPerms, "<ship> <new scale>", 2, 2,
            (world, sender, args) -> CoreManager.core().scaleShip(ships(), ship(sender, args[0]), parseDouble(args[1], 0.001))));
        subs.put("splitting", new Sub(may.deleteShipCommandPerms, "<ships> <true|false>", 2, 2, this::splitting));
        subs.put("set-static", new Sub(may.setStaticShipCommandPerms, "<ships> <true|false>", 2, 2, this::setStatic));
        subs.put("teleport", new Sub(may.teleportShipCommandPerms, "<ships> <x y z> [angles: x y z] [velocity: x y z] [angular velocity: x y z]", 4, 13, this::teleport));
    }

    @Override public String getName() { return "vs"; }
    /** Each part of it has its own. */
    @Override public int getRequiredPermissionLevel() { return 0; }
    @Override public boolean checkPermission(MinecraftServer server, ICommandSender sender) { return true; }

    @Override
    public String getUsage(ICommandSender sender) { return "/vs <" + String.join("|", allowed(sender)) + ">"; }

    private List<String> allowed(ICommandSender sender) {
        List<String> names = new ArrayList<>();
        subs.forEach((name, sub) -> { if (sender.canUseCommand(sub.permission, "vs")) names.add(name); });
        return names;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        Sub sub = args.length == 0 ? null : subs.get(args[0]);
        if (sub == null) throw new WrongUsageException(getUsage(sender));
        if (!sender.canUseCommand(sub.permission, "vs")) throw new CommandException("commands.generic.permission");
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        if (rest.length < sub.least || rest.length > sub.most) throw new WrongUsageException("/vs " + args[0] + " " + sub.usage);
        sub.action.run((WorldServer) sender.getEntityWorld(), sender, rest);
    }

    private static VsiServerShipWorld ships() { return CoreManager.ships().getShips(); }

    private void say(ICommandSender sender, String key, Object... values) { notifyCommandListener(sender, this, TEXT + key, values); }

    // Choosing ships

    private static List<ServerShip> ships(String text) throws CommandException {
        String slug = null;
        Long id = null;
        int limit = Integer.MAX_VALUE;
        if (text.startsWith("@")) {
            if (!text.startsWith("@v")) throw new CommandException("argument.ship.selector.missing");
            String options = text.substring(2);
            if (!options.isEmpty()) {
                if (!options.startsWith("[") || !options.endsWith("]")) throw new CommandException("argument.ship.options.unterminated");
                for (String option : options.substring(1, options.length() - 1).split(",")) {
                    if (option.trim().isEmpty()) continue;
                    String[] parts = option.split("=", 2);
                    String name = parts[0].trim();
                    if (parts.length < 2 || parts[1].trim().isEmpty()) throw new CommandException("argument.ship.options.valueless", name);
                    String value = parts[1].trim();
                    switch (name) {
                        case "slug" -> slug = value;
                        case "id" -> id = parseLong(value);
                        case "limit" -> limit = parseInt(value);
                        default -> throw new CommandException("argument.entity.options.unknown", name);
                    }
                }
            }
        } else {
            slug = text;
        }
        List<ServerShip> found = new ArrayList<>();
        for (ServerShip ship : ships().getAllShips()) {
            if (found.size() < limit && (slug == null || slug.equals(ship.getSlug())) && (id == null || id == ship.getId())) found.add(ship);
        }
        if (found.isEmpty()) throw new CommandException(TEXT + "get_ship.fail");
        return found;
    }

    private static ServerShip ship(ICommandSender sender, String text) throws CommandException {
        List<ServerShip> found = ships(text);
        if (found.size() > 1) throw new CommandException("argument.ship.multiple_found");
        return found.get(0);
    }

    /** The commands that look at blocks need the ship's own dimension, which for VS2 is always the sender's. */
    private static WorldServer worldOf(ServerShip ship) throws CommandException {
        for (WorldServer world : CoreManager.ships().getServer().worlds) if (ShipServer.dimensionId(world).equals(ship.getChunkClaimDimension())) return world;
        throw new CommandException(TEXT + "get_ship.fail");
    }

    // The commands

    private void backend(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        PhysicsConfig physics = VSCoreConfig.SERVER.getPhysics();
        if (args[0].equals("engine")) {
            if (args.length == 1) {
                say(sender, "backend.current", physics.getPhysicsBackend().name());
                return;
            }
            physics.setPhysicsBackend(switch (args[1]) {
                case "krunch", "DEFAULT" -> ConfigPhysicsBackendType.KRUNCH_CLASSIC;
                case "physx" -> ConfigPhysicsBackendType.KRUNCH_PHYSX;
                case "jolt" -> ConfigPhysicsBackendType.KRUNCH_JOLT;
                default -> throw new WrongUsageException("/vs backend " + subs.get("backend").usage);
            });
            VS2Config.physicsBackend = physics.getPhysicsBackend().name();
            say(sender, "backend.set", VS2Config.physicsBackend);
        } else if (args[0].equals("lodDetail")) {
            if (args.length == 2) physics.setLodDetail(VS2Config.lodDetail = parseInt(args[1], -1));
            Object amount = physics.getLodDetail() == -1 ? new TextComponentTranslation(TEXT + "lod.disabled") : physics.getLodDetail();
            say(sender, args.length == 2 ? "lod.set" : "lod.current", amount);
        } else {
            throw new WrongUsageException("/vs backend " + subs.get("backend").usage);
        }
        if (args.length == 2) ConfigManager.sync("vs2port", Config.Type.INSTANCE);
    }

    private void delete(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        List<ServerShip> chosen = ships(args[0]);
        boolean blocks = args.length > 1 && parseBoolean(args[1]);
        String name = chosen.get(0).getSlug();
        for (ServerShip ship : chosen) ShipBuilder.delete(CoreManager.ships(), worldOf(ship), ship, blocks, false);
        if (chosen.size() == 1) say(sender, "delete.success_one", name); else say(sender, "delete.success", chosen.size());
    }

    private void dry(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        ServerShip ship = ship(sender, args[0]);
        AABBic box = ship.getShipAABB();
        if (box == null) throw new CommandException(TEXT + "dry.no_blocks");
        WorldServer there = worldOf(ship);
        int count = 0;
        for (BlockPos pos : BlockPos.getAllInBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!there.getBlockState(pos).getMaterial().isLiquid()) continue;
            there.setBlockState(pos, Blocks.AIR.getDefaultState(), 2);
            count++;
        }
        say(sender, "dry.success", count);
    }

    private void getAir(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        AerodynamicUtils air = ships().getAerodynamicUtils();
        String dimension = ShipServer.dimensionId(world);
        double height = sender.getPositionVector().y;
        double shown = Math.round(height * 10) / 10.0;
        double density = air.getAirDensityForY(height, dimension);
        double temperature = air.getAirTemperatureForY(height, dimension);
        double pressure = air.getAirPressureForY(height, dimension);
        if (args.length == 0) say(sender, "air_values", shown, density, temperature, pressure);
        else switch (args[0]) {
            case "density" -> say(sender, "air_values.density", shown, density);
            case "temperature" -> say(sender, "air_values.temperature", shown, temperature);
            case "pressure" -> say(sender, "air_values.pressure", shown, pressure);
            default -> throw new WrongUsageException("/vs get-air " + subs.get("get-air").usage);
        }
    }

    private void getGravity(WorldServer world, ICommandSender sender, String[] args) {
        say(sender, "get_gravity", dimensionName(world), ships().getAerodynamicUtils().getAtmosphereForDimension(ShipServer.dimensionId(world)).getThird());
    }

    private void getShip(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        Entity entity = sender.getCommandSenderEntity();
        if (entity == null) throw new CommandException(TEXT + "get_ship.only_usable_by_entities");
        Vec3d eyes = entity.getPositionEyes(1);
        RayTraceResult hit = world.rayTraceBlocks(eyes, eyes.add(entity.getLookVec().scale(10)), false, false, true);
        Ship ship = hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK ? null : Ships.owning(world, hit.getBlockPos());
        if (ship == null) throw new CommandException(TEXT + "get_ship.fail");
        say(sender, "get_ship.success", ship.getSlug(), ship.getId());
    }

    private void remass(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        int count = 0;
        for (ServerShip ship : ships(args[0])) {
            if (remass(worldOf(ship), ship)) count++;
            else sender.sendMessage(new TextComponentTranslation(TEXT + "remass.fail", ship.getSlug()));
        }
        say(sender, "remass.success", count);
    }

    /** Takes all blocks away from the core and gives them back, in case their weights have changed. */
    private static boolean remass(WorldServer world, ServerShip ship) {
        AABBic box = ship.getShipAABB();
        if (box == null || ships().getLoadedShips().getById(ship.getId()) == null) return false;
        boolean wasStatic = ship.isStatic();
        ship.setStatic(true);
        String dimension = ShipServer.dimensionId(world);
        BlockPhysics blocks = CoreManager.blocks();
        BlockPhysics.Info air = blocks.get(Blocks.AIR.getDefaultState());
        for (int pass = 0; pass < 2; pass++) {
            for (BlockPos pos : BlockPos.getAllInBox(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                IBlockState state = world.getBlockState(pos);
                BlockPhysics.Info real = blocks.get(state);
                if (real.type == air.type) continue;
                if (pass == 0) ships().onSetBlock(pos.getX(), pos.getY(), pos.getZ(), dimension, real.type, air.type, 0, 0);
                else ships().onSetBlock(pos.getX(), pos.getY(), pos.getZ(), dimension, air.type, real.type, 0, real.mass);
            }
            // At a weight of zero, the core also forgets where the middle was
            if (pass == 0) ships().onSetBlock(box.minX(), box.minY(), box.minZ(), dimension, air.type, air.type, ship.getInertiaData().getMass(), 0);
        }
        ship.setStatic(wasStatic);
        return true;
    }

    /** Many ships at once: a cube of iron blocks where the player looks, or a tower of planks. */
    private void perfTest(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayerMP player = sender.getCommandSenderEntity() instanceof EntityPlayerMP ? (EntityPlayerMP) sender.getCommandSenderEntity() : getCommandSenderAsPlayer(sender);
        boolean cube = args[0].equals("spawn-ship-cube");
        if (!cube && !args[0].equals("jenga")) throw new WrongUsageException("/vs perf-test " + subs.get("perf-test").usage);
        int size = parseInt(args[1], 1, cube ? 20 : 300);
        List<List<BlockPos>> all = new ArrayList<>();
        Vec3d look = player.getLookVec();
        long start = System.currentTimeMillis();
        if (cube) {
            BlockPos middle = new BlockPos((int) (player.posX + look.x * (size + 10)), (int) (player.posY + look.y * (size + 10)), (int) (player.posZ + look.z * (size + 10)));
            for (int i = 0; i < size * size * size; i++) all.add(List.of(middle.add((i % size - size / 2) * 2, (i / size % size - size / 2) * 2, (i / size / size - size / 2) * 2)));
        } else {
            Vec3d eyes = player.getPositionEyes(1);
            RayTraceResult hit = world.rayTraceBlocks(eyes, eyes.add(look.scale(10)), true, true, true);
            BlockPos corner = hit == null || hit.getBlockPos() == null ? new BlockPos(eyes.add(look.scale(10))) : hit.getBlockPos();
            if (!world.isAirBlock(corner)) corner = corner.up();
            for (int y = 0; y < size; y++) for (int row = 0; row < 3; row++) {
                List<BlockPos> plank = new ArrayList<>();
                for (int i = 0; i < 3; i++) plank.add(y % 2 == 0 ? corner.add(row, y, i) : corner.add(i, y, row));
                all.add(plank);
            }
        }
        for (List<BlockPos> blocks : all) for (BlockPos pos : blocks) {
            if (!world.isValid(pos)) throw new CommandException("commands.setblock.outOfWorld");
            world.setBlockState(pos, (cube ? Blocks.IRON_BLOCK : Blocks.PLANKS).getDefaultState(), 3);
        }
        long placed = System.currentTimeMillis();
        for (List<BlockPos> blocks : all) ShipBuilder.build(ships(), world, blocks);
        long end = System.currentTimeMillis();
        sender.sendMessage(new TextComponentString("[VS2] Created " + all.size() + " ships in " + (end - start) + "ms (place: " + (placed - start) + "ms, assemble: "
            + (end - placed) + "ms, " + (end - start) / all.size() + "ms/ship)"));
    }

    private void splitting(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        List<ServerShip> chosen = ships(args[0]);
        boolean enable = parseBoolean(args[1]);
        for (ServerShip ship : chosen) CoreManager.ships().getSplitter().setEnabled(ship.getId(), enable);
        say(sender, "set_splitting", enable, chosen.size());
    }

    private void setStatic(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        List<ServerShip> chosen = ships(args[0]);
        boolean value = parseBoolean(args[1]);
        for (ServerShip ship : chosen) ship.setStatic(value);
        say(sender, "set_static.success", chosen.size(), value);
    }

    private void teleport(WorldServer world, ICommandSender sender, String[] args) throws CommandException {
        if ((args.length - 1) % 3 != 0) throw new WrongUsageException("/vs teleport " + subs.get("teleport").usage);
        List<ServerShip> chosen = ships(args[0]);
        Vec3d from = sender.getPositionVector();
        Vector3d place = new Vector3d(parseCoordinate(from.x, args[1], true).getResult(), parseCoordinate(from.y, args[2], 0, 0, false).getResult(),
            parseCoordinate(from.z, args[3], true).getResult());
        Entity entity = sender.getCommandSenderEntity();
        Quaterniond rotation = args.length < 7 ? new Quaterniond() : new Quaterniond().rotateZYX(Math.toRadians(relative(args[6], 0)),
            Math.toRadians(relative(args[5], entity == null ? 0 : -entity.rotationYaw)), Math.toRadians(relative(args[4], entity == null ? 0 : entity.rotationPitch)));
        Vector3d velocity = args.length < 10 ? new Vector3d() : new Vector3d(relative(args[7], 0), relative(args[8], 0), relative(args[9], 0));
        Vector3d spin = args.length < 13 ? new Vector3d() : new Vector3d(relative(args[10], 0), relative(args[11], 0), relative(args[12], 0));
        ShipTeleportData data = CoreManager.core().newShipTeleportData(place, rotation, velocity, spin, ShipServer.dimensionId(world), null, null);
        for (ServerShip ship : chosen) CoreManager.core().teleportShip(ships(), ship, data);
        NumberFormat format = NumberFormat.getInstance();
        say(sender, "teleport.success", chosen.size(),
            new TextComponentTranslation(TEXT + "teleport.teleport_data", dimensionName(world), place.toString(format), rotation.toString(format), velocity.toString(format)));
    }

    private static double relative(String text, double base) throws CommandException {
        if (!text.startsWith("~")) return parseDouble(text);
        return base + (text.length() == 1 ? 0 : parseDouble(text.substring(1)));
    }

    private static String dimensionName(WorldServer world) { return world.provider.getDimensionType().getName(); }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args, BlockPos target) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, allowed(sender));
        Sub sub = subs.get(args[0]);
        if (sub == null || !sender.canUseCommand(sub.permission, "vs") || CoreManager.ships() == null) return Collections.emptyList();
        if (args.length == 2) {
            if (args[0].equals("backend")) return getListOfStringsMatchingLastWord(args, "engine", "lodDetail");
            if (args[0].equals("get-air")) return getListOfStringsMatchingLastWord(args, "density", "temperature", "pressure");
            if (!sub.usage.startsWith("<ship")) return Collections.emptyList();
            List<String> names = new ArrayList<>(List.of("@v"));
            for (ServerShip ship : ships().getAllShips()) if (ship.getSlug() != null) names.add(ship.getSlug());
            return getListOfStringsMatchingLastWord(args, names);
        }
        if (args[0].equals("teleport") && args.length <= 5) return getTabCompletionCoordinate(args, 2, target);
        if (args.length > 3) return Collections.emptyList();
        if (args[0].equals("backend") && args[1].equals("engine")) return getListOfStringsMatchingLastWord(args, "krunch", "physx", "jolt", "DEFAULT");
        return sub.usage.contains("true") ? getListOfStringsMatchingLastWord(args, "true", "false") : Collections.emptyList();
    }
}
