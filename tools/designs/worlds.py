"""Writes the world file shipped with each design, from the shipped creative world's file.

Run: python -I worlds.py <src/main/resources/worlds/creative.conf> <src/main/resources/designs>
"""
import re, sys, os
shipped, outdir = sys.argv[1], sys.argv[2]
base = open(shipped, encoding='utf-8').read()
W = {
 'classic':  dict(plot=64, road=7,  bottom=-64, layers=['bedrock 1','stone 123','dirt 3','grass_block 1'], walls=('smooth_stone','stone_slab','brick_slab'), road_mat='smooth_stone', biome='plains'),
 'castle':   dict(plot=48, road=32, bottom=-64, layers=['bedrock 1','stone 123','dirt 3','grass_block 1'], walls=('stone_bricks','stone_brick_slab','brick_slab'), road_mat='stone_bricks', biome='plains'),
 'floating': dict(plot=64, road=48, bottom=80,  layers=['dirt 3','grass_block 1'], walls=('dirt_path','moss_carpet','oak_slab'), road_mat='grass_block', biome='forest'),
 'sea':      dict(plot=64, road=40, bottom=-64, layers=['bedrock 1','stone 123','dirt 4','grass_block 1'], walls=('dirt_path','moss_carpet','oak_slab'), road_mat='grass_block', biome='plains'),
 'city':     dict(plot=64, road=29, bottom=-64, layers=['bedrock 1','stone 123','dirt 3','grass_block 1'], walls=('polished_andesite','polished_andesite_slab','brick_slab'), road_mat='smooth_stone', biome='plains'),
}
def line(t, key, value):
    t2, n = re.subn(r'(?m)^(' + re.escape(key) + r'\s*=\s*).*$', lambda m: m.group(1) + value, t, count=1)
    assert n == 1, key
    return t2
q = lambda v: '"' + v + '"'
for name, w in W.items():
    t = base.replace('called "creative"', 'called "' + name + '"', 1)
    t = line(t, 'create-world', 'true')
    t = line(t, 'plot-size', str(w['plot']))
    t = line(t, 'road-size', str(w['road']))
    t = line(t, 'bottom-y', str(w['bottom']))
    t = line(t, '  body', q(w['walls'][0]))
    t = line(t, '  unclaimed-top', q(w['walls'][1]))
    t = line(t, '  claimed-top', q(w['walls'][2]))
    t = line(t, 'road-material', q(w['road_mat']))
    t = line(t, 'biome', q(w['biome']))
    t = line(t, 'design', q(name))
    t, n = re.subn(r'(?m)^layers = \[[^\]]*\]', 'layers = [\n' + ''.join('  ' + q(l) + '\n' for l in w['layers']) + ']', t, count=1)
    assert n == 1
    open(os.path.join(outdir, name + '.conf'), 'w', encoding='utf-8', newline='\n').write(t)
print('ok')
