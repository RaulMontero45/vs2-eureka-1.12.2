package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.VS2Config;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector3d;
import org.joml.primitives.AABBi;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.physics.blockstates.BoxesBlockShape;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.physics.blockstates.VsiBlockState;
import org.valkyrienskies.core.internal.world.chunks.VsiBlockType;

/**
 * Tells vs-core the shape, weight and friction of every block in the game, mods included.
 * The numbers are those of VS2, but chosen by material, because block names changed after 1.12.
 */
public final class BlockPhysics {

    /** What the core needs to know about one block state. */
    public static final class Info {
        public final VsiBlockType type;
        public final double mass;

        private Info(VsiBlockType type, double mass) {
            this.type = type;
            this.mass = mass;
        }
    }

    private static final class Weight {
        final double mass;
        final double friction;
        final double elasticity;

        Weight(double mass, double friction, double elasticity) {
            this.mass = mass;
            this.friction = friction;
            this.elasticity = elasticity;
        }
    }

    private static final int MAX_BOXES = 20;
    private static final EmptyWorld EMPTY_WORLD = new EmptyWorld();
    private static final AABBi FULL = new AABBi(0, 0, 0, 15, 15, 15);
    private static final Weight DEFAULT = new Weight(VS2Config.defaultBlockMass, VS2Config.defaultBlockFriction, VS2Config.defaultBlockElasticity);
    private static final Map<Material, Weight> BY_MATERIAL = new IdentityHashMap<>();
    private static final Map<Block, Weight> BY_BLOCK = new IdentityHashMap<>();
    /** Their weight is not reduced for their shape. */
    private static final Set<Block> WHOLE_WEIGHT = new HashSet<>();
    /** For blocks that get heavier and lighter. */
    private static final Map<Block, ToDoubleFunction<IBlockState>> BY_STATE = new HashMap<>();

    static {
        material(1250, 0.6, 0.3, Material.GRASS, Material.GROUND, Material.TNT);
        material(500, 0.5, 0.3, Material.WOOD);
        material(2500, 0.6, 0.3, Material.ROCK, Material.PISTON);
        material(7850, 0.2, 0.3, Material.IRON);
        material(7000, 0.2, 0.3, Material.ANVIL);
        material(200, 0.5, 0.15, Material.LEAVES);
        material(10, 0.5, 0.3, Material.PLANTS);
        material(20, 0.5, 0.3, Material.VINE);
        material(150, 0.6, 0.2, Material.SPONGE);
        material(500, 0.6, 0.5, Material.CLOTH);
        material(20, 0.6, 0.05, Material.CARPET);
        material(1500, 0.4, 0.3, Material.SAND, Material.CLAY);
        material(5, 0.5, 0.3, Material.CIRCUITS);
        material(2000, 0.2, 0.3, Material.GLASS);
        material(1000, 0.7, 0.3, Material.REDSTONE_LIGHT);
        material(800, 0.05, 0.3, Material.ICE);
        material(900, 0.02, 0.3, Material.PACKED_ICE);
        material(25, 0.2, 0.3, Material.SNOW);
        material(250, 0.2, 0.3, Material.CRAFTED_SNOW);
        material(600, 0.5, 0.3, Material.CACTUS);
        material(800, 0.3, 0.3, Material.GOURD);
        material(50, 0.1, 0.3, Material.CAKE);
        material(0.1, 0.5, 0.3, Material.FIRE, Material.PORTAL, Material.BARRIER, Material.STRUCTURE_VOID);
        material(0.1, 1.0, 0.3, Material.WEB);

        block(5000, 0.8, 0.3, Blocks.OBSIDIAN);
        block(19300, 0.2, 0.3, Blocks.GOLD_BLOCK);
        block(800, 0.6, 0.3, Blocks.LOG, Blocks.LOG2);
        block(800, 0.5, 0.3, Blocks.BOOKSHELF);
        block(1000, 0.4, 0.3, Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.NETHERRACK);
        block(2800, 0.5, 0.3, Blocks.FURNACE, Blocks.LIT_FURNACE);
        block(2400, 0.8, 0.3, Blocks.COBBLESTONE);
        block(2000, 0.6, 0.3, Blocks.BRICK_BLOCK);
        block(1000, 0.6, 0.3, Blocks.END_STONE);
        block(1500, 0.7, 0.3, Blocks.GRAVEL);
        block(3000, 0.4, 0.3, Blocks.REDSTONE_BLOCK);
        block(3000, 0.8, 0.3, Blocks.BEDROCK);
        block(500, 1.0, 1.0, Blocks.SLIME_BLOCK);
        block(200, 0.6, 0.3, Blocks.HAY_BLOCK);
    }

    private final VsiCore core;
    private final Map<IBlockState, Info> infos = new IdentityHashMap<>();
    private final Map<List<AABBic>, BoxesBlockShape> shapes = new HashMap<>();
    private final Info air;

    /** Registers every block state with the core. The game must have finished registering its blocks. */
    public BlockPhysics(VsiCore core) {
        this.core = core;
        // Many block states behave the same, so the core only gets each distinct behavior once
        Map<List<Object>, VsiBlockState> distinct = new HashMap<>();
        Map<IBlockState, VsiBlockState> states = new IdentityHashMap<>();
        Map<IBlockState, Double> masses = new IdentityHashMap<>();
        for (Block block : Block.REGISTRY) {
            for (IBlockState state : block.getBlockState().getValidStates()) {
                if (state.getMaterial() == Material.AIR) continue;
                Weight weight = BY_BLOCK.getOrDefault(block, BY_MATERIAL.getOrDefault(state.getMaterial(), DEFAULT));
                if (state.getMaterial().isLiquid()) {
                    boolean lava = state.getMaterial() == Material.LAVA;
                    int top = liquidTop(state);
                    states.put(state, distinct.computeIfAbsent(List.of(lava, top), key -> liquid(lava, top)));
                    masses.put(state, weight.mass);
                } else {
                    List<AABBic> boxes = boxes(state);
                    states.put(state, distinct.computeIfAbsent(List.of(boxes, weight.friction, weight.elasticity),
                        key -> solid(boxes, weight)));
                    masses.put(state, BY_STATE.containsKey(block) ? BY_STATE.get(block).applyAsDouble(state)
                        : WHOLE_WEIGHT.contains(block) ? weight.mass : weight.mass * filledShare(boxes));
                }
            }
        }
        Collection<VsiBlockState> unique = new LinkedHashSet<>(distinct.values());
        core.registerBlockStates(unique);
        states.forEach((state, vsState) ->
            infos.put(state, new Info(core.getBlockTypes().getType(vsState), masses.get(state))));
        air = new Info(core.getBlockTypes().getAir(), 0);
    }

    public static void setWeight(Block block, double mass, double friction, double elasticity) {
        BY_BLOCK.put(block, new Weight(mass, friction, elasticity));
        WHOLE_WEIGHT.add(block);
    }

    public static void setWeight(Block block, ToDoubleFunction<IBlockState> mass, double friction, double elasticity) {
        BY_BLOCK.put(block, new Weight(0, friction, elasticity));
        BY_STATE.put(block, mass);
    }

    public int size() { return infos.size(); }

    /** Anything unknown counts as air, which includes air itself. */
    public Info get(IBlockState state) {
        Info info = infos.get(state);
        return info != null ? info : air;
    }

    private VsiBlockState solid(List<AABBic> boxes, Weight weight) {
        BoxesBlockShape shape = shapes.computeIfAbsent(boxes, key -> {
            BoxesBlockShape made = core.getSolidShapeUtils().generateShapeFromBoxes(new ArrayList<>(key));
            return made != null ? made : core.getSolidShapeUtils().generateShapeFromBoxes(new ArrayList<>(List.of(FULL)));
        });
        return new VsiBlockState(core.newSolidStateBuilder().shape(shape)
            .friction(weight.friction).elasticity(weight.elasticity).hardness(1.0).build(), null);
    }

    private VsiBlockState liquid(boolean lava, int top) {
        return new VsiBlockState(null, core.newLiquidStateBuilder().boxShape(new AABBi(0, 0, 0, 15, top, 15))
            .density(lava ? 10000 : 1000).dragCoefficient(lava ? 1.0 : 0.3).velocity(new Vector3d()).build());
    }

    /** Height of the liquid's top layer, from 0 to 15. */
    private static int liquidTop(IBlockState state) {
        if (!(state.getBlock() instanceof BlockLiquid)) return 15;
        int level = state.getValue(BlockLiquid.LEVEL);
        return level == 0 || level >= 8 ? 15 : Math.max(0, Math.round((8 - level) * 16 / 9f) - 1);
    }

    /** The block's collision boxes in sixteenths of a block. Both ends are included, so a full block is 0 to 15. */
    @SuppressWarnings("deprecation")
    private static List<AABBic> boxes(IBlockState state) {
        List<AxisAlignedBB> found = new ArrayList<>();
        try {
            // Handles stairs and other blocks with several boxes. There is no world here, which some blocks can't take
            state.getBlock().addCollisionBoxToList(
                state, null, BlockPos.ORIGIN, new AxisAlignedBB(-1, -1, -1, 2, 2, 2), found, null, true);
        } catch (RuntimeException | LinkageError noWorld) {
            found.clear();
            try {
                AxisAlignedBB box = state.getCollisionBoundingBox(EMPTY_WORLD, BlockPos.ORIGIN);
                if (box != null) found.add(box);
            } catch (RuntimeException | LinkageError noTile) {
                return state.getMaterial().blocksMovement() ? List.of(FULL) : List.of();
            }
        }
        LinkedHashSet<AABBic> boxes = new LinkedHashSet<>();
        for (AxisAlignedBB box : found) {
            // Fences are 1.5 blocks tall, but the core only knows the inside of a block
            AABBi rounded = new AABBi(from(box.minX), from(box.minY), from(box.minZ), to(box.maxX), to(box.maxY), to(box.maxZ));
            if (rounded.minX <= rounded.maxX && rounded.minY <= rounded.maxY && rounded.minZ <= rounded.maxZ) boxes.add(rounded);
        }
        return boxes.size() > MAX_BOXES ? List.of(FULL) : new ArrayList<>(boxes);
    }

    private static int from(double edge) { return Math.max(0, (int) Math.round(edge * 16)); }
    private static int to(double edge) { return Math.min(15, (int) Math.round(edge * 16) - 1); }

    /** Slabs weigh half a block, and so on. Things without a shape, such as torches, already have their own weight. */
    private static double filledShare(List<AABBic> boxes) {
        if (boxes.isEmpty()) return 1;
        boolean[] filled = new boolean[4096];
        int count = 0;
        for (AABBic box : boxes)
            for (int x = box.minX(); x <= box.maxX(); x++)
                for (int y = box.minY(); y <= box.maxY(); y++)
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        int index = x << 8 | y << 4 | z;
                        if (!filled[index]) count++;
                        filled[index] = true;
                    }
        return count / 4096.0;
    }

    private static void material(double mass, double friction, double elasticity, Material... materials) {
        for (Material material : materials) BY_MATERIAL.put(material, new Weight(mass, friction, elasticity));
    }

    private static void block(double mass, double friction, double elasticity, Block... blocks) {
        for (Block block : blocks) BY_BLOCK.put(block, new Weight(mass, friction, elasticity));
    }
}
