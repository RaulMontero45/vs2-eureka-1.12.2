package io.github.raulmontero45.vs2port.ship;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.VS2Port;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

/**
 * VS2's vs_mass data: the weight, friction and elasticity of blocks. The file in our jar is made from VS2's own by
 * tools/block_weights.py. Files in config/vs2port/vs_mass look the same and come first, like VS2's data packs.
 */
final class BlockWeights {

    record Weight(double mass, double friction, double elasticity, boolean noCollision) { }

    private record Rule(Map<String, String> state, Weight weight) { }

    private final Map<String, List<Rule>> blocks = new HashMap<>();
    private final Map<String, Weight> tags = new HashMap<>();

    private BlockWeights() { }

    static BlockWeights builtIn() {
        BlockWeights weights = new BlockWeights();
        try (Reader in = new InputStreamReader(BlockWeights.class.getResourceAsStream("/assets/vs2port/block_weights.json"), StandardCharsets.UTF_8)) {
            weights.read(in);
        } catch (IOException e) {
            throw new IllegalStateException("The block weights in the VS2 port's jar can't be read", e);
        }
        return weights;
    }

    /** Skips files that are wrong, and says so in the log. */
    static BlockWeights custom(Path folder) {
        BlockWeights weights = new BlockWeights();
        if (folder == null || !Files.isDirectory(folder)) return weights;
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : (Iterable<Path>) files.filter(path -> path.toString().endsWith(".json")).sorted()::iterator) {
                try (Reader in = Files.newBufferedReader(file)) {
                    weights.read(in);
                } catch (IOException | RuntimeException e) {
                    VS2Port.LOGGER.error("Could not read the block weights in {}", file, e);
                }
            }
        } catch (IOException e) {
            VS2Port.LOGGER.error("Could not read {}", folder, e);
        }
        return weights;
    }

    private void read(Reader in) {
        JsonElement all = new JsonParser().parse(in);
        if (all.isJsonObject()) add(all.getAsJsonObject());
        else for (JsonElement one : all.getAsJsonArray()) add(one.getAsJsonObject());
    }

    private void add(JsonObject one) {
        if (!one.has("mass")) throw new IllegalArgumentException("No mass in " + one);
        Weight weight = new Weight(one.get("mass").getAsDouble(),
            one.has("friction") ? one.get("friction").getAsDouble() : VS2Config.defaultBlockFriction,
            one.has("elasticity") ? one.get("elasticity").getAsDouble() : VS2Config.defaultBlockElasticity,
            one.has("no_collision") && one.get("no_collision").getAsBoolean());
        if (one.has("tag")) {
            tags.put(one.get("tag").getAsString(), weight);
            return;
        }
        // Such as minecraft:stone[variant=granite], because 1.12 has several blocks in one
        String block = one.get("block").getAsString();
        Map<String, String> state = new HashMap<>();
        int bracket = block.indexOf('[');
        if (bracket >= 0) {
            for (String part : block.substring(bracket + 1, block.length() - 1).split(",")) state.put(part.split("=")[0], part.split("=")[1]);
            block = block.substring(0, bracket);
        }
        blocks.computeIfAbsent(block, key -> new ArrayList<>()).add(new Rule(state, weight));
    }

    /** Null if nothing here is about this block. */
    Weight find(IBlockState state) {
        Rule best = null;
        for (Rule rule : blocks.getOrDefault(String.valueOf(state.getBlock().getRegistryName()), List.of())) {
            if (matches(rule, state) && (best == null || rule.state.size() > best.state.size())) best = rule;
        }
        if (best != null) return best.weight;
        if (!tags.isEmpty()) for (String tag : tagsOf(state)) if (tags.containsKey(tag)) return tags.get(tag);
        return null;
    }

    private static boolean matches(Rule rule, IBlockState state) {
        int found = 0;
        for (IProperty<?> property : state.getPropertyKeys()) {
            String wanted = rule.state.get(property.getName());
            if (wanted == null) continue;
            if (!wanted.equals(name(state, property))) return false;
            found++;
        }
        return found == rule.state.size();
    }

    private static <T extends Comparable<T>> String name(IBlockState state, IProperty<T> property) { return property.getName(state.getValue(property)); }

    /** 1.12 has no block tags. Its ore dictionary and the kind of block tell most of them, also for other mods' blocks. */
    private static Set<String> tagsOf(IBlockState state) {
        Block block = state.getBlock();
        boolean wood = state.getMaterial() == Material.WOOD;
        Set<String> tags = new HashSet<>();
        if (block instanceof BlockLeaves) tags.add("minecraft:leaves");
        if (block instanceof BlockLog) tags.add("minecraft:logs");
        if (block instanceof BlockSapling) tags.add("minecraft:saplings");
        if (block instanceof BlockCarpet) tags.add("minecraft:carpets");
        if (block instanceof BlockFence && wood) tags.add("minecraft:fences");
        if (block instanceof BlockFenceGate) tags.add("minecraft:fence_gates");
        if (block instanceof BlockDoor && wood) tags.add("minecraft:wooden_doors");
        if (block instanceof BlockTrapDoor && wood) tags.add("minecraft:wooden_trapdoors");
        if (block instanceof BlockStairs && wood) tags.add("minecraft:wooden_stairs");
        if (block instanceof BlockSlab && wood) tags.add("minecraft:wooden_slabs");
        if (block instanceof BlockButtonWood) tags.add("minecraft:wooden_buttons");
        if (block instanceof BlockPressurePlate && wood) tags.add("minecraft:wooden_pressure_plates");
        if (block instanceof BlockSign) tags.add("minecraft:signs");
        if (block instanceof BlockBanner) tags.add("minecraft:banners");
        if (block instanceof BlockBed) tags.add("minecraft:beds");
        if (block instanceof BlockShulkerBox) tags.add("minecraft:shulker_boxes");
        if (block instanceof BlockAnvil) tags.add("minecraft:anvil");
        if (block instanceof BlockFlowerPot) tags.add("minecraft:flower_pots");
        if (block instanceof BlockFlower) tags.add("minecraft:small_flowers");
        if (block instanceof BlockFire) tags.add("minecraft:fire");
        if (block instanceof BlockPortal) tags.add("minecraft:portals");
        Item item = Item.getItemFromBlock(block);
        ItemStack stack;
        try {
            stack = new ItemStack(item, 1, block.damageDropped(state));
            if (stack.isEmpty()) return tags;
            for (int id : OreDictionary.getOreIDs(stack)) {
                String ore = OreDictionary.getOreName(id);
                switch (ore) {
                    case "logWood" -> tags.add("minecraft:logs");
                    case "plankWood" -> tags.add("minecraft:planks");
                    case "slabWood" -> tags.add("minecraft:wooden_slabs");
                    case "stairWood" -> tags.add("minecraft:wooden_stairs");
                    case "treeLeaves" -> tags.add("minecraft:leaves");
                    case "treeSapling" -> tags.add("minecraft:saplings");
                    case "sand" -> tags.add("minecraft:sand");
                    default -> {
                        // blockSilver is what later became storage_blocks/silver
                        if (ore.startsWith("block") && ore.length() > 5) {
                            tags.add("forge:storage_blocks/" + ore.substring(5).replaceAll("(?<=[a-z])(?=[A-Z])", "_").toLowerCase(java.util.Locale.ROOT));
                        }
                    }
                }
            }
        } catch (RuntimeException e) {
            VS2Port.LOGGER.debug("No ore dictionary names for {}", state, e);
        }
        return tags;
    }
}
