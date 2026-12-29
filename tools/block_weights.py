"""Makes src/main/resources/assets/vs2port/block_weights.json from VS2's own vs_mass files.

Usage: python tools/block_weights.py <folder of a Valkyrien-Skies-2 checkout>

The numbers are VS2's. This only knows what each block of 1.12.2 is called since 1.13.
"""
import glob, json, os, sys

root = os.path.join(sys.argv[1], 'common/src/main/resources/data/valkyrienskies/vs_mass')
blocks, tags = {}, {}
for file in sorted(glob.glob(root + '/**/*.json', recursive=True)):
    if '/compat/' in file.replace('\\', '/') and '/default/' not in file.replace('\\', '/'): continue
    data = json.load(open(file, encoding='utf8'))
    for one in data if isinstance(data, list) else [data]:
        values = {k: one[k] for k in ('mass', 'friction', 'elasticity', 'no_collision') if k in one}
        (tags if 'tag' in one else blocks).setdefault(one.get('tag') or one['block'], values)

COLORS = 'white orange magenta light_blue yellow lime pink gray silver cyan purple blue brown green red black'.split()
WOODS = 'oak spruce birch jungle acacia dark_oak'.split()
new = {}
def put(old, now): new[old] = now
def variants(block, prop, pairs):
    for value, now in pairs.items(): put(f'{block}[{prop}={value}]', now)

variants('stone', 'variant', dict(stone='stone', granite='granite', smooth_granite='polished_granite', diorite='diorite',
    smooth_diorite='polished_diorite', andesite='andesite', smooth_andesite='polished_andesite'))
variants('dirt', 'variant', dict(dirt='dirt', coarse_dirt='coarse_dirt', podzol='podzol'))
for sand, red in ('sandstone', ''), ('red_sandstone', 'red_'):
    variants(sand, 'type', {sand: sand, 'chiseled_' + sand: 'chiseled_' + sand, 'smooth_' + sand: f'cut_{sand}'})
for slab in 'stone_slab', 'double_stone_slab':
    variants(slab, 'variant', dict(stone='smooth_stone_slab', sandstone='sandstone_slab', wood_old='#wooden_slabs', cobblestone='cobblestone_slab',
        brick='brick_slab', stone_brick='stone_brick_slab', nether_brick='nether_brick_slab', quartz='quartz_slab'))
put('double_stone_slab[seamless=true,variant=stone]', 'smooth_stone')
put('double_stone_slab[seamless=true,variant=sandstone]', 'smooth_sandstone')
put('double_stone_slab[seamless=true,variant=quartz]', 'smooth_quartz')
for slab in 'stone_slab2', 'double_stone_slab2': put(slab, 'red_sandstone_slab')
put('double_stone_slab2[seamless=true]', 'smooth_red_sandstone')
for slab in 'purpur_slab', 'purpur_double_slab': put(slab, 'purpur_slab')
for slab in 'wooden_slab', 'double_wooden_slab': put(slab, '#wooden_slabs')
variants('stonebrick', 'variant', dict(stonebrick='stone_bricks', mossy_stonebrick='mossy_stone_bricks', cracked_stonebrick='cracked_stone_bricks',
    chiseled_stonebrick='chiseled_stone_bricks'))
variants('monster_egg', 'variant', dict(stone='infested_stone', cobblestone='infested_cobblestone', stone_brick='infested_stone_bricks',
    mossy_brick='infested_mossy_stone_bricks', cracked_brick='infested_cracked_stone_bricks', chiseled_brick='infested_chiseled_stone_bricks'))
variants('quartz_block', 'variant', dict(default='quartz_block', chiseled='chiseled_quartz_block', lines_x='quartz_pillar', lines_y='quartz_pillar',
    lines_z='quartz_pillar'))
variants('prismarine', 'variant', dict(prismarine='prismarine', prismarine_bricks='prismarine_bricks', dark_prismarine='dark_prismarine'))
variants('double_plant', 'variant', dict(sunflower='#tall_flowers', syringa='#tall_flowers', double_rose='#tall_flowers', paeonia='#tall_flowers',
    double_grass='tall_grass', double_fern='large_fern'))
variants('tallgrass', 'type', dict(dead_bush='dead_bush', tall_grass='grass', fern='fern'))
variants('cobblestone_wall', 'variant', dict(cobblestone='cobblestone_wall', mossy_cobblestone='mossy_cobblestone_wall'))
variants('sponge', 'wet', dict(false='sponge', true='wet_sponge'))
for mushroom in 'brown_mushroom_block', 'red_mushroom_block':
    put(mushroom, mushroom)
    variants(mushroom, 'variant', dict(stem='mushroom_stem', all_stem='mushroom_stem'))
put('cauldron', 'water_cauldron'); put('cauldron[level=0]', 'cauldron')
for color in COLORS:
    now = 'light_gray' if color == 'silver' else color
    for old, kind in ('concrete', 'concrete'), ('concrete_powder', 'concrete_powder'), ('stained_glass', 'stained_glass'), ('stained_glass_pane', 'stained_glass_pane'):
        put(f'{old}[color={color}]', f'{now}_{kind}')
    put(f'{color}_glazed_terracotta', f'{now}_glazed_terracotta')
    put(f'{color}_shulker_box', '#shulker_boxes')
for wood in WOODS:
    put(f'{wood}_stairs', '#wooden_stairs')
    if wood != 'oak':
        put(f'{wood}_fence', '#fences'); put(f'{wood}_fence_gate', '#fence_gates'); put(f'{wood}_door', '#wooden_doors')
for old, now in dict(planks='#planks', sand='#sand', log='#logs', log2='#logs', leaves='#leaves', leaves2='#leaves', sapling='#saplings', wool='#wool',
    carpet='#carpets', stained_hardened_clay='#terracotta', hardened_clay='#terracotta', red_flower='#small_flowers', yellow_flower='#small_flowers',
    deadbush='dead_bush', snow_layer='snow', snow='snow_block', skull='skeleton_skull', noteblock='note_block', lit_furnace='furnace',
    lit_redstone_ore='redstone_ore', lit_redstone_lamp='redstone_lamp', unlit_redstone_torch='redstone_torch', powered_repeater='repeater',
    unpowered_repeater='repeater', powered_comparator='comparator', unpowered_comparator='comparator', daylight_detector_inverted='daylight_detector',
    golden_rail='powered_rail', standing_sign='#signs', wall_sign='#signs', standing_banner='#banners', wall_banner='#banners', bed='#beds',
    mob_spawner='spawner', melon_block='melon', pumpkin='carved_pumpkin', lit_pumpkin='jack_o_lantern', reeds='sugar_cane', waterlily='lily_pad',
    web='cobweb', slime='slime_block', nether_brick='nether_bricks', red_nether_brick='red_nether_bricks', brick_block='bricks', end_bricks='end_stone_bricks',
    grass='grass_block', grass_path='dirt_path', quartz_ore='nether_quartz_ore', magma='magma_block', piston_extension='moving_piston',
    trapdoor='#wooden_trapdoors', stone_stairs='cobblestone_stairs', anvil='#anvil', portal='#portals', end_portal='#portals', end_gateway='#portals',
    fence='#fences', fence_gate='#fence_gates', wooden_door='#wooden_doors', wooden_button='#wooden_buttons', wooden_pressure_plate='#wooden_pressure_plates',
    flower_pot='#flower_pots', fire='#fire', flowing_water='water', flowing_lava='lava', nether_wart_block='#wart_blocks').items(): put(old, now)
# These kept their names
for name in '''bedrock water lava gravel gold_ore iron_ore coal_ore glass lapis_ore lapis_block dispenser detector_rail sticky_piston piston piston_head
brown_mushroom red_mushroom gold_block iron_block tnt bookshelf mossy_cobblestone obsidian torch chest redstone_wire diamond_ore diamond_block crafting_table wheat
farmland furnace ladder rail lever stone_pressure_plate iron_door redstone_ore redstone_torch stone_button ice cactus clay jukebox netherrack soul_sand glowstone
cake iron_bars glass_pane pumpkin_stem melon_stem vine brick_stairs stone_brick_stairs mycelium nether_brick_fence nether_brick_stairs nether_wart enchanting_table
brewing_stand end_portal_frame end_stone dragon_egg redstone_lamp cocoa sandstone_stairs emerald_ore ender_chest tripwire_hook tripwire emerald_block command_block
beacon carrots potatoes trapped_chest light_weighted_pressure_plate heavy_weighted_pressure_plate daylight_detector redstone_block hopper quartz_stairs
activator_rail dropper barrier iron_trapdoor sea_lantern hay_block coal_block packed_ice red_sandstone_stairs end_rod chorus_plant chorus_flower purpur_block
purpur_pillar purpur_stairs beetroots repeating_command_block chain_command_block frosted_ice bone_block structure_void observer structure_block
cobblestone'''.split(): put(name, name)

out, missing = [], []
for old, now in new.items():
    values = tags.get('minecraft:' + now[1:]) if now[0] == '#' else blocks.get('minecraft:' + now)
    if values: out.append({'block': 'minecraft:' + old, **values})
    else: missing.append(f'{old} ({now})')
# For blocks of other mods
for tag, values in tags.items(): out.append({'tag': tag, **values})
here = os.path.dirname(os.path.abspath(__file__))
with open(os.path.join(here, '../src/main/resources/assets/vs2port/block_weights.json'), 'w', encoding='utf8', newline='\n') as file:
    file.write('[\n' + ',\n'.join('  ' + json.dumps(one) for one in out) + '\n]\n')
print(len(out), 'written. VS2 gives these no weight of their own, so they get its default:', ', '.join(missing))
