package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDoor.EnumDoorHalf;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.EntityAIMoveIndoors;
import net.minecraft.entity.ai.EntityAIOpenDoor;
import net.minecraft.entity.ai.EntityAIRestrictOpenDoor;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Blocks;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.village.Village;
import net.minecraft.village.VillageDoorInfo;
import net.minecraft.village.VillageSiege;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;

/** A village on a turned ship, next to a house on the ground. */
public final class VillageTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-900, 200, 700);
    private static final int DOORS = 21;
    private static final int LENGTH = DOORS + 2;
    private static final int WIDTH = 11;

    private final List<Entity> made = new ArrayList<>();
    private final List<VillageSiege> sieges = new ArrayList<>();
    private ServerShip ship;
    private BlockPos deck;
    private Village village;
    private EntityVillager first;
    private boolean opened;

    public VillageTest() {
        super("village test");
        steps.add(() -> {
            world.setWorldTime(6000);
            hover(AT.getX() + LENGTH / 2.0, AT.getY() + 9, AT.getZ() - 6, 0, 45);
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> { build(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { settle(); return true; });
        steps.add(() -> waited > 160);
        steps.add(() -> { villages(); return true; });
        steps.add(() -> { golem(); return true; });
        steps.add(() -> {
            for (int i = 0; i < 300; i++) sieges.add(new VillageSiege(world));
            sieges.forEach(VillageSiege::tick);
            world.setWorldTime(17990);
            // Zombies attack the village that is nearest to a player
            hover(village.getCenter().getX(), AT.getY() + 9, village.getCenter().getZ() + 4, 0, 45);
            return true;
        });
        steps.add(() -> waited > 5 && !world.isDaytime());
        steps.add(() -> { siege(); return true; });
        steps.add(() -> { indoors(); return true; });
        steps.add(() -> { place(); return true; });
        // Nobody starts to walk before they stand
        steps.add(() -> waited > 10 && first.onGround || waited > 60);
        steps.add(() -> { walk(); return true; });
        steps.add(() -> {
            opened |= doorsOpen() > 0;
            return waited > 200 || waited > 10 && ShipApi.toShip(ship, first.getPositionVector()).z - deck.getZ() > 7.5 && doorsOpen() == 0;
        });
        steps.add(() -> {
            Vec3d at = ShipApi.toShip(ship, first.getPositionVector()).subtract(new Vec3d(deck));
            say(opened && at.z > 7 && at.y > 0.9, "a villager opens a door on the ship and goes in, to " + at + (opened ? "" : ", but no door opened"));
            say(doorsOpen() == 0, "and closes it behind them: " + doorsOpen() + " open");
            return true;
        });
        steps.add(() -> { portal(); return true; });
        steps.add(() -> {
            for (Entity one : world.getEntitiesWithinAABB(EntityZombie.class, player.getEntityBoundingBox().grow(80))) one.setDead();
            made.forEach(Entity::setDead);
            world.setWorldTime(6000);
            return true;
        });
    }

    private void door(BlockPos pos) {
        IBlockState door = Blocks.OAK_DOOR.getDefaultState().withProperty(BlockDoor.FACING, EnumFacing.SOUTH);
        world.setBlockState(pos, door.withProperty(BlockDoor.HALF, EnumDoorHalf.LOWER), 2);
        world.setBlockState(pos.up(), door.withProperty(BlockDoor.HALF, EnumDoorHalf.UPPER), 2);
    }

    /** Lights it once, not for every block, which would take most of a minute. */
    private void floor(BlockPos from, BlockPos to) {
        Set<Chunk> chunks = new HashSet<>();
        for (BlockPos pos : BlockPos.getAllInBox(from, to)) {
            Chunk chunk = world.getChunk(pos);
            ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
            int section = pos.getY() >> 4;
            if (sections[section] == Chunk.NULL_BLOCK_STORAGE) sections[section] = new ExtendedBlockStorage(section << 4, true);
            sections[section].set(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, Blocks.STONE.getDefaultState());
            chunks.add(chunk);
        }
        for (Chunk chunk : chunks) {
            chunk.generateSkylightMap();
            chunk.markDirty();
        }
    }

    private void build() {
        floor(AT.add(-34, -3, -40), AT.add(LENGTH + 34, -3, 50));
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(LENGTH - 1, 0, WIDTH - 1))) all.add(pos.toImmutable());
        // The roof, held up at its end
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(0, 3, 6), AT.add(LENGTH - 1, 3, WIDTH - 1))) all.add(pos.toImmutable());
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(0, 1, WIDTH - 1), AT.add(LENGTH - 1, 2, WIDTH - 1))) all.add(pos.toImmutable());
        for (BlockPos pos : all) world.setBlockState(pos, Blocks.PLANKS.getDefaultState(), 2);
        ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
        CoreManager.ships().getShips().teleportShip(ship, CoreManager.core().newShipTeleportData(new Vector3d(ship.getTransform().getPositionInWorld()),
            new Quaterniond().rotateY(Math.toRadians(30)), new Vector3d(), new Vector3d(), null, null, null));
        for (int i = 0; i < DOORS; i++) door(deck.add(i + 1, 1, 5));
        // The house on the ground
        BlockPos house = AT.add(LENGTH / 2, -2, -10);
        door(house);
        for (BlockPos pos : BlockPos.getAllInBox(house.add(-1, 2, 1), house.add(1, 2, 5))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState(), 2);
    }

    private EntityVillager villager(Vec3d at) {
        EntityVillager villager = new EntityVillager(world);
        villager.tasks.taskEntries.clear();
        villager.setPosition(at.x, at.y, at.z);
        world.spawnEntity(villager);
        made.add(villager);
        return villager;
    }

    private void settle() {
        for (int i = 0; i < 20; i++) {
            EntityVillager one = villager(ShipApi.toWorld(ship, new Vec3d(deck).add(i + 1.5, 1.1, 2.5)));
            if (first == null) first = one;
        }
        villager(new Vec3d(AT).add(LENGTH / 2 + 0.5, -1.9, -11.5));
    }

    private void villages() {
        List<Village> all = new ArrayList<>();
        for (Village one : world.getVillageCollection().getVillageList()) if (one.getCenter().distanceSq(AT) < 80 * 80) all.add(one);
        village = world.getVillageCollection().getNearestVillage(new BlockPos(first), 32);
        for (Village one : all) if (ShipApi.shipAt(world, one.getVillageDoorInfoList().get(0).getDoorBlockPos()) == ship) village = one;
        say(all.size() == 2, "the ship and the ground each have a village: " + all.size());
        say(village != null && village.getNumVillageDoors() == DOORS, "the ship's has all its doors: " + (village == null ? "none" : village.getNumVillageDoors()));
        for (Village one : all) if (one != village) say(one.getNumVillageDoors() == 1, "the one on the ground has its own: " + one.getNumVillageDoors());
        say(village.getNumVillagers() >= 20, "it knows its villagers: " + village.getNumVillagers());
        Vec3d center = ShipApi.toWorld(ship, new Vec3d(deck).add(DOORS / 2.0 + 1, 1.5, 5.5));
        say(Math.sqrt(village.getCenter().distanceSq(center.x, center.y, center.z)) < 2, "it is where the ship is: " + village.getCenter() + ", expected " + center);
        say(first.getHomePosition().distanceSq(center.x, center.y, center.z) < 15 * 15, "villagers live there: " + first.getHomePosition());
        say(village.isBlockPosWithinSqVillageRadius(new BlockPos(first)), "and are inside it");
    }

    private void golem() {
        int now = village.getVillageDoorInfoList().get(0).getLastActivityTimestamp() + 1;
        while (now % 20 == 0 || now % 30 == 0) now++;
        List<EntityIronGolem> golems = new ArrayList<>();
        for (int i = 0; i < 200_000 && golems.isEmpty(); i++) {
            village.tick(now);
            if (i % 500 == 0) golems = world.getEntitiesWithinAABB(EntityIronGolem.class, player.getEntityBoundingBox().grow(60));
        }
        made.addAll(golems);
        Vec3d on = golems.isEmpty() ? null : ShipApi.toShip(ship, golems.get(0).getPositionVector()).subtract(new Vec3d(deck));
        say(on != null && on.y > 0.5 && on.x > -1 && on.x < LENGTH + 1 && on.z > -1 && on.z < WIDTH + 1, "an iron golem appears on the ship: " + on);
        say(village.getNumVillageDoors() == DOORS, "and the doors are still there: " + village.getNumVillageDoors());
    }

    private int zombies() { return world.getEntitiesWithinAABB(EntityZombie.class, player.getEntityBoundingBox().grow(80)).size(); }

    private void siege() {
        world.setWorldTime(18000);
        int before = zombies();
        for (int i = 0; i < 80 && zombies() == before; i++) sieges.forEach(VillageSiege::tick);
        say(zombies() > before, "zombies attack the ship's village: " + before + ", then " + zombies());
    }

    /** An animal that goes through a portal on the ship. */
    private void portal() {
        BlockPos corner = deck.add(8, 1, 1);
        for (BlockPos pos : BlockPos.getAllInBox(corner, corner.add(3, 4, 0))) world.setBlockState(pos, Blocks.OBSIDIAN.getDefaultState(), 2);
        for (BlockPos pos : BlockPos.getAllInBox(corner.add(1, 1, 0), corner.add(2, 3, 0))) world.setBlockToAir(pos);
        say(Blocks.PORTAL.trySpawnPortal(world, corner.add(1, 1, 0)), "a portal opens on the ship");
        EntityPig pig = new EntityPig(world);
        Vec3d at = ShipApi.toWorld(ship, new Vec3d(corner).add(1.5, 1, 0.5));
        pig.setPosition(at.x, at.y, at.z);
        world.spawnEntity(pig);
        pig.setPortal(corner.add(1, 1, 0));
        Vec3d part = pig.getLastPortalVec();
        say(part.x >= 0 && part.x <= 1 && part.y > 0.9 && part.y <= 1, "it stands at the bottom of the portal: " + part);
        // The game only builds a portal for players
        WorldServer nether = world.getMinecraftServer().getWorld(-1);
        EntityPig guide = new EntityPig(nether);
        guide.setPosition(at.x / 8, 70, at.z / 8);
        nether.getDefaultTeleporter().makePortal(guide);
        Entity there = pig.changeDimension(-1);
        boolean inside = false;
        if (there != null) for (BlockPos pos : BlockPos.getAllInBox(new BlockPos(there), new BlockPos(there).up())) inside |= there.world.getBlockState(pos).getBlock() == Blocks.PORTAL;
        say(inside && Math.abs(there.posX - at.x / 8) < 150 && Math.abs(there.posZ - at.z / 8) < 150, "and gets to a portal in the nether: "
            + (there == null ? null : there.getPositionVector() + " in " + there.dimension) + ", expected near " + at.x / 8 + " " + at.z / 8 + ", the old one was at " + pig.getPositionVector());
        if (there != null) there.setDead();
    }

    /** In front of a door. */
    private void place() {
        for (Entity one : made) if (one != first) one.setDead();
        for (Entity one : world.getEntitiesWithinAABB(EntityZombie.class, player.getEntityBoundingBox().grow(80))) one.setDead();
        Vec3d from = ShipApi.toWorld(ship, new Vec3d(deck).add(12.5, 1.05, 2.5));
        first.setPosition(from.x, from.y, from.z);
    }

    /** Into the house behind it. */
    private void walk() {
        Vec3d to = ShipApi.toWorld(ship, new Vec3d(deck).add(12.5, 1.05, 8.5));
        first.tasks.addTask(1, new EntityAIOpenDoor(first, true));
        say(first.getNavigator().tryMoveToXYZ(to.x, to.y, to.z, 0.6), "a villager finds the way into a house on the ship");
    }

    private int doorsOpen() {
        int open = 0;
        for (int i = 0; i < DOORS; i++) if (BlockDoor.isOpen(world, deck.add(i + 1, 1, 5))) open++;
        return open;
    }

    private void indoors() {
        VillageDoorInfo door = village.getNearestDoor(new BlockPos(first));
        Vec3d inside = ShipApi.toWorld(ship, new Vec3d(door.getInsideBlockPos()).add(0.5, 0, 0.5));
        say(door.getDoorBlockPos().getX() <= deck.getX() + 3, "the nearest door of the first villager is one of the first: " + door.getDoorBlockPos().subtract(deck));
        EntityAIMoveIndoors goal = new EntityAIMoveIndoors(first);
        boolean starts = false;
        for (int i = 0; i < 2000 && !starts; i++) starts = goal.shouldExecute();
        if (starts) goal.startExecuting();
        PathPoint end = first.getNavigator().getPath() == null ? null : first.getNavigator().getPath().getFinalPathPoint();
        say(starts && end != null && inside.distanceTo(new Vec3d(end.x + 0.5, end.y, end.z + 0.5)) < 5, "at night it goes to a house on the ship, to " + end + ", expected " + inside);
        first.setPosition(inside.x, inside.y + 0.1, inside.z);
        say(new EntityAIRestrictOpenDoor(first).shouldExecute(), "and stays there");
    }
}
