package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.api.ShipApi;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockCrops;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIEatGrass;
import net.minecraft.entity.ai.EntityAIFollowOwner;
import net.minecraft.entity.ai.EntityAIHarvestFarmland;
import net.minecraft.entity.ai.EntityAIOcelotSit;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.ServerShip;

/** What mobs do with the blocks of a turned ship: a villager farms, a cat sits on a chest, a sheep eats, and a wolf comes to its owner. */
public final class AnimalsTest extends ServerSteps {

    private static final BlockPos AT = new BlockPos(-1100, 200, 700);

    private final List<Entity> made = new ArrayList<>();
    private ServerShip ship;
    private BlockPos deck;
    private EntityVillager farmer;
    private EntityOcelot cat;
    private EntitySheep sheep;
    private EntityWolf wolf;
    private EntityPig jumper;
    private EntityBoat boat;
    private final List<EntityZombie> shaded = new ArrayList<>();
    private boolean roofAtOnce;
    private EntityZombie sunny;
    private EntityAIBase farms;
    private EntityAIBase sits;
    private EntityAIBase eats;

    public AnimalsTest() {
        super("animals test");
        steps.add(() -> { hover(AT.getX() + 6, AT.getY() + 5, AT.getZ() - 7, 0, 35); return true; });
        steps.add(() -> waited > 40);
        steps.add(() -> { build(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { animals(); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            say(starts(farms, 2000), "a villager finds the field on the ship");
            say(starts(sits, 20000), "a cat finds the chest on the ship");
            say(starts(eats, 200000), "a sheep finds the grass on the ship");
            return true;
        });
        steps.add(() -> {
            go(farmer, farms);
            go(cat, sits);
            go(sheep, eats);
            return waited > 200 || reaped() && cat.isSitting() && world.getBlockState(deck.add(9, 0, 6)).getBlock() == Blocks.DIRT;
        });
        steps.add(() -> {
            say(reaped(), "the villager harvests it, from " + inShip(farmer));
            Vec3d at = inShip(cat);
            say(cat.isSitting() && at.y > 1.6 && Math.abs(at.x - 5.5) < 0.8 && Math.abs(at.z - 6.5) < 0.8, "the cat sits on the chest, at " + at);
            say(world.getBlockState(deck.add(9, 0, 6)).getBlock() == Blocks.DIRT, "the sheep has eaten the grass: " + world.getBlockState(deck.add(9, 0, 6)).getBlock().getLocalizedName());
            return true;
        });
        steps.add(() -> {
            for (int x = 1; x < 4; x++) world.setBlockToAir(deck.add(x, 1, 1));
            farmer.getVillagerInventory().addItem(new ItemStack(Items.WHEAT_SEEDS, 5));
            farms = new EntityAIHarvestFarmland(farmer, 0.6);
            say(starts(farms, 2000), "the villager finds where to plant on the ship");
            return true;
        });
        steps.add(() -> {
            go(farmer, farms);
            return waited > 200 || planted();
        });
        steps.add(() -> { say(planted(), "and plants there, from " + inShip(farmer)); return true; });
        // Teleports, boats and shade
        steps.add(() -> {
            jumper = new EntityPig(world);
            put(jumper, new Vec3d(AT).add(26, -1.9, 1));
            Vec3d at = world(6.5, 5, 1.5);
            say(jumper.attemptTeleport(at.x, at.y, at.z), "a mob can teleport to the ship");
            boat = new EntityBoat(world);
            Vec3d from = world(2.5, 1.05, 7);
            boat.setPosition(from.x, from.y, from.z);
            world.spawnEntity(boat);
            made.add(boat);
            for (BlockPos pos : BlockPos.getAllInBox(deck.add(8, 4, -1), deck.add(15, 4, 6))) world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
            world.setWorldTime(6000);
            roofAtOnce = underRoof();
            sunny = put(new EntityZombie(world), new Vec3d(AT).add(27.5, -1.9, 3.5));
            return true;
        });
        steps.add(() -> waited > 20);
        steps.add(() -> {
            say(underRoof(), "the ship's new roof gives shade, and in the tick it was built: " + roofAtOnce);
            for (int i = 0; i < 5; i++) shaded.add(put(new EntityZombie(world), world(11.1 + i * 0.2, 1.05, 2.5)));
            Vec3d at = inShip(jumper);
            say(Math.abs(at.y - 1) < 0.05 && Math.abs(at.x - 6.5) < 1 && Math.abs(at.z - 1.5) < 1, "and stands on deck, at " + at);
            Vec3d push = world(1, 0, 0).subtract(world(0, 0, 0)).scale(0.3);
            boat.motionX = push.x;
            boat.motionZ = push.z;
            return true;
        });
        steps.add(() -> waited > 40);
        steps.add(() -> {
            Vec3d at = inShip(boat);
            say(at.x > 2.7 && at.x < 3.8 && Math.abs(at.y - 1) < 0.05, "a boat soon stops on deck, at " + at);
            return true;
        });
        steps.add(() -> sunny.isBurning() || sunny.isDead || waited > 400);
        steps.add(() -> waited > 100);
        steps.add(() -> {
            say(sunny.isBurning() || sunny.isDead, "a zombie burns in the sun");
            for (EntityZombie zombie : shaded) say(!zombie.isBurning() && !zombie.isDead && zombie.getHealth() == zombie.getMaxHealth() && inShip(zombie).y > 0.9,
                "but not under the ship's roof, at " + inShip(zombie) + ", health " + zombie.getHealth() + ", burning " + zombie.isBurning() + ", hurt by " + (zombie.getLastDamageSource() == null ? null : zombie.getLastDamageSource().damageType));
            return true;
        });
        steps.add(() -> { player.capabilities.isFlying = false; stopHovering(); player.sendPlayerAbilities(); Vec3d at = world(6.5, 1.05, 3.5); player.connection.setPlayerLocation(at.x, at.y, at.z, 0, 0); return true; });
        steps.add(() -> waited > 20);
        steps.add(() -> { wolf.tasks.addTask(1, new EntityAIFollowOwner(wolf, 1, 10, 2)); return true; });
        steps.add(() -> waited > 100 || wolf.getDistance(player) < 5);
        steps.add(() -> waited > 30);
        steps.add(() -> {
            Vec3d at = inShip(wolf);
            say(wolf.getDistance(player) < 6 && at.y > 0.9 && at.y < 1.5, "a wolf comes to its owner on the ship and stands on deck, at " + at + ", the owner is at " + inShip(player));
            made.forEach(Entity::setDead);
            ShipBuilder.land(CoreManager.ships(), world, ship);
            return true;
        });
        steps.add(() -> waited > 45);
    }

    private Vec3d inShip(Entity entity) { return ShipApi.toShip(ship, entity.getPositionVector()).subtract(new Vec3d(deck)); }
    private Vec3d world(double x, double y, double z) { return ShipApi.toWorld(ship, new Vec3d(deck).add(x, y, z)); }

    /** They only think about it now and then. */
    private static boolean starts(EntityAIBase goal, int tries) {
        for (int i = 0; i < tries; i++) if (goal.shouldExecute()) {
            goal.startExecuting();
            return true;
        }
        return false;
    }

    private void go(EntityLiving mob, EntityAIBase goal) {
        if (goal.shouldContinueExecuting()) goal.updateTask();
    }

    private boolean reaped() {
        for (int x = 1; x < 4; x++) if (!(world.getBlockState(deck.add(x, 1, 1)).getBlock() instanceof BlockCrops)) return true;
        return false;
    }

    private boolean underRoof() {
        BlockPos pos = new BlockPos(world(11.5, 1.05, 2.5)).up();
        return ShipBlocksNearby.rainHeight(world, pos).getY() > pos.getY();
    }

    private boolean planted() {
        for (int x = 1; x < 4; x++) if (world.getBlockState(deck.add(x, 1, 1)).getBlock() instanceof BlockCrops) return true;
        return false;
    }

    private void build() {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(AT, AT.add(12, 0, 8))) {
            world.setBlockState(pos, Blocks.PLANKS.getDefaultState());
            all.add(pos.toImmutable());
        }
        // Where the wolf waits
        for (BlockPos pos : BlockPos.getAllInBox(AT.add(25, -3, 0), AT.add(28, -3, 3))) world.setBlockState(pos, Blocks.STONE.getDefaultState());
        ship = (ServerShip) ShipApi.makeShip(world, all);
        ship.setStatic(true);
        deck = new BlockPos(ShipApi.toShip(ship, new Vec3d(AT).add(0.5, 0.5, 0.5)));
        Vector3d place = new Vector3d(ship.getTransform().getPositionInWorld()).add(0, 0.4, 0);
        CoreManager.ships().getShips().teleportShip(ship, CoreManager.core().newShipTeleportData(place, new Quaterniond().rotateY(Math.toRadians(30)), new Vector3d(), new Vector3d(), null, null, null));
        for (int x = 1; x < 4; x++) {
            world.setBlockState(deck.add(x, 0, 1), Blocks.FARMLAND.getDefaultState());
            world.setBlockState(deck.add(x, 1, 1), Blocks.WHEAT.getDefaultState().withProperty(BlockCrops.AGE, 7));
        }
        world.setBlockState(deck.add(5, 1, 6), Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, net.minecraft.util.EnumFacing.NORTH));
        world.setBlockState(deck.add(9, 0, 6), Blocks.GRASS.getDefaultState());
    }

    private <T extends EntityLiving> T put(T mob, Vec3d at) {
        mob.tasks.taskEntries.clear();
        mob.setPosition(at.x, at.y, at.z);
        mob.enablePersistence();
        world.spawnEntity(mob);
        made.add(mob);
        return mob;
    }

    private void animals() {
        farmer = put(new EntityVillager(world, 0), world(2.5, 1.05, 4.5));
        cat = new EntityOcelot(world);
        cat.setTamed(true);
        cat.setOwnerId(player.getUniqueID());
        put(cat, world(5.5, 1.05, 3.5));
        sheep = put(new EntitySheep(world), world(9.5, 1.05, 6.5));
        wolf = new EntityWolf(world);
        wolf.setTamed(true);
        wolf.setOwnerId(player.getUniqueID());
        put(wolf, new Vec3d(AT).add(27, -1.9, 2));
        farms = new EntityAIHarvestFarmland(farmer, 0.6);
        sits = new EntityAIOcelotSit(cat, 0.8);
        eats = new EntityAIEatGrass(sheep);
    }
}
