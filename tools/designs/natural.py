"""The two natural designs: sea and islands, floating islands."""
import math, random
from schem import Design, noise2
from nature import big_tree, bush, cover, plant_forest

SEA = -6
STONE = ['stone', 'stone', 'stone', 'andesite', 'andesite', 'tuff', 'cobblestone']
DIRT = ['dirt', 'dirt', 'coarse_dirt', 'rooted_dirt']

def road_columns(d):
    for x in range(d.cell):
        for z in range(d.cell):
            dx, dz = d.outside(x, z)
            if dx or dz:
                yield x, z, dx, dz

def sea():
    d = Design(plot=64, road=40, below=18, above=26)
    d.default_biome = 'plains'
    rnd = random.Random(23)
    nw, nw2, nt, nb, no = noise2(31), noise2(32), noise2(33), noise2(34), noise2(35)
    grass = []
    for x, z, dx, dz in road_columns(d):
        o = math.hypot(dx, dz)
        ow = o + 2.2 * nw(x, z) + 0.8 * nw2(x * 2.3, z * 2.3)
        beach = 3 + 1.5 * nb(x, z)
        if ow < 2.5:
            h = 0
        elif ow < 8:
            h = max(-4, min(0, -int((ow - 2.5) / 5.5 * 4.6 + 0.4 * nt(x * 1.5, z * 1.5) + 0.5)))
        elif ow < 8 + beach:
            h = -5 if ow < 8 + beach - 1.2 else -6
        else:
            h = max(-14, -7 - int((ow - 8 - beach) * 0.9))
        rock = no(x * 1.3, z * 1.3)
        outcrop = rock > 0.42 and -4 <= h <= -1
        for y in range(-d.below, 2):
            if y > h:
                b = 'water[level=0]' if y <= SEA else 'air'
            elif y == h:
                if h >= -4:
                    b = rnd.choice(STONE + ['mossy_cobblestone']) if outcrop else 'grass_block[snowy=false]'
                elif h >= SEA:
                    b = 'sand'
                else:
                    r = rnd.random()
                    b = 'gravel' if r < 0.15 else 'clay' if r < 0.22 else 'sand'
            elif y >= h - 2:
                b = (rnd.choice(STONE) if outcrop else rnd.choice(DIRT)) if h >= -4 else 'sand'
            elif y >= h - 4 and h < -4:
                b = 'sandstone'
            else:
                b = rnd.choice(STONE)
            d.set(x, y, z, b)
        if outcrop and rock > 0.6 and h >= -3:
            d.set(x, h + 1, z, rnd.choice(['stone', 'andesite', 'mossy_cobblestone']))
        if h <= -5:
            d.biomes[(x, z)] = 'warm_ocean'
        if h >= -4 and not outcrop:
            grass.append((x, h, z, o))
        elif h < SEA - 1:
            r = rnd.random()
            if r < 0.12:
                d.set(x, h + 1, z, 'seagrass')
            elif r < 0.16 and h < SEA - 4:
                for y in range(h + 1, SEA - 1):
                    d.set(x, y, z, 'kelp_plant')
                d.set(x, SEA - 1, z, 'kelp[age=25]')
            elif r < 0.20 and h >= -9:
                d.set(x, SEA + 1, z, 'lily_pad')
    spots = [(x, h, z) for x, h, z, o in grass if o >= 3 and h >= -3]
    plant_forest(d, spots, rnd, [('oak', 5), ('birch', 2), ('dark', 1), ('azalea', 3)], spacing=60, chance=0.4, scale=0.85)
    for x, h, z, o in grass:
        if rnd.random() < 0.05 and o >= 2:
            bush(d, x, h + 1, z, rnd, ('oak', 'azalea'))
    for x, h, z, o in grass:
        cover(d, x, h + 1, z, rnd)
    hi = d.corner + d.plot - 1
    c = hi + 1 + d.road // 2
    lighthouse(d, c, c, rnd)
    return d


def floating():
    d = Design(plot=64, road=48, below=42, above=28)
    d.default_biome = 'forest'
    rnd = random.Random(11)
    nw, nw2, nt, nwid, deep, no = noise2(3), noise2(4), noise2(6), noise2(7), noise2(5), noise2(8)
    lo, hi = d.corner, d.corner + d.plot - 1
    spikes = [(rnd.randint(lo + 6, hi - 6), rnd.randint(lo + 6, hi - 6), rnd.randint(6, 14)) for _ in range(9)]
    centre = lo + d.plot // 2
    spikes = [s for s in spikes if abs(s[0] - centre) + abs(s[1] - centre) > 12]
    grass = []
    for x in range(d.cell):
        for z in range(d.cell):
            dx, dz = d.outside(x, z)
            in_plot = not (dx or dz)
            o = math.hypot(dx, dz)
            ow = o + 2.4 * nw(x, z) + 0.9 * nw2(x * 2.1, z * 2.1)
            W = 13 + 3 * nwid(x, z)
            if not in_plot and ow > W:
                # open sky up to the top of the wall, so a merge's closing wall goes again when plots part
                for y in range(-3, 2):
                    d.set(x, y, z, 'air')
                continue
            if in_plot:
                h = 0
                edge = W + min(x - lo, hi - x, z - lo, hi - z) + 1
            else:
                h = 0 if ow < 2.5 else max(-3, -int((ow - 2.5) / max(1.0, W - 2.5) * 3.3 + 0.4 * nt(x * 1.4, z * 1.4) + 0.35))
                edge = W - ow
            depth = min(20 + 4 * deep(x, z), 3 + edge * 1.3 + 3 * deep(x * 1.7, z * 1.7))
            for sx, sz, k in spikes:
                depth += k * math.exp(-((x - sx) ** 2 + (z - sz) ** 2) / 18.0)
            depth = int(min(39, max(3, depth)))
            rock = no(x * 1.2, z * 1.2)
            outcrop = (not in_plot) and rock > 0.45 and h <= -1
            for y in range(-depth, 2):
                if in_plot and y >= -3:
                    continue
                if y > h:
                    if y <= 1 and not in_plot:
                        d.set(x, y, z, 'air')
                    continue
                if y == h:
                    b = rnd.choice(STONE + ['mossy_cobblestone']) if outcrop else 'grass_block[snowy=false]'
                elif y >= h - 2:
                    b = rnd.choice(STONE) if outcrop else rnd.choice(DIRT)
                else:
                    r = rnd.random()
                    frac = -y / depth
                    b = 'moss_block' if r < 0.04 and frac < 0.35 else 'calcite' if r < 0.07 else rnd.choice(STONE)
                d.set(x, y, z, b)
            if not in_plot:
                if not outcrop:
                    grass.append((x, h, z, o))
                if edge < 2.5 and rnd.random() < 0.12:
                    d.set(x, -depth - 1, z, 'hanging_roots[waterlogged=false]')
    spots = [(x, h, z) for x, h, z, o in grass if o >= 2.5]
    plant_forest(d, spots, rnd, [('oak', 5), ('dark', 2), ('birch', 2), ('azalea', 3)], spacing=45, chance=0.55, scale=0.9)
    for x, h, z, o in grass:
        if rnd.random() < 0.07 and o >= 2:
            bush(d, x, h + 1, z, rnd, ('oak', 'azalea', 'oak'))
    for x, h, z, o in grass:
        cover(d, x, h + 1, z, rnd)
    # small islands in the roads: one half way along each, one over each crossing, and loose rocks
    mid = hi + d.road // 2
    islet(d, mid, 5, centre, 6, rnd)
    islet(d, centre, 7, mid, 6, rnd)
    islet(d, mid, 12, mid, 8, rnd)
    for _ in range(5):
        along = rnd.randint(lo + 8, hi - 8)
        across = hi + rnd.randint(14, d.road - 14)
        x, z = (across, along) if rnd.random() < 0.5 else (along, across)
        loose_rock(d, x, rnd.randint(-8, 14), z, rnd.uniform(1.6, 2.6), rnd)
    return d


def islet(d, cx, cy, cz, R, rnd):
    n = noise2(cx * 31 + cz * 7 + cy)
    soil = random.Random(cx * 31 + cz * 7 + cy)
    tops = []
    for dx in range(-R - 2, R + 3):
        for dz in range(-R - 2, R + 3):
            r = math.hypot(dx, dz)
            rr = R + 1.3 * n(dx * 3, dz * 3)
            if r > rr:
                continue
            depth = int(1 + (rr - r) * 1.7 + 2.5 * (n(dx * 7, dz * 7) + 1))
            for y in range(-depth, 1):
                b = 'grass_block[snowy=false]' if y == 0 else soil.choice(DIRT) if y > -3 else rnd.choice(STONE)
                d.set(cx + dx, cy + y, cz + dz, b)
            if rr - r < 1.2 and rnd.random() < 0.2:
                d.set(cx + dx, cy - depth - 1, cz + dz, 'hanging_roots[waterlogged=false]')
            tops.append((cx + dx, cz + dz))
    big_tree(d, cx, cy + 1, cz, rnd, rnd.choice(['oak', 'azalea', 'oak']), scale=0.85)
    for x, z in tops:
        cover(d, x, cy + 1, z, rnd)


def loose_rock(d, cx, cy, cz, R, rnd):
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            for dy in range(-4, 2):
                v = (dx / R) ** 2 + (dz / R) ** 2 + (dy / (R * 1.2 if dy < 0 else R * 0.6)) ** 2
                if v <= 1 + rnd.uniform(-0.25, 0.1):
                    top = dy >= 0 and d.get(cx + dx, cy + dy + 1, cz + dz) is None
                    d.set(cx + dx, cy + dy, cz + dz, 'moss_block' if top and rnd.random() < 0.5 else rnd.choice(STONE))


def lighthouse(d, cx, cz, rnd):
    for dx in range(-6, 7):
        for dz in range(-6, 7):
            r = math.hypot(dx, dz)
            if r > 6:
                continue
            top = int(-2 - (r - 3) * 1.6) if r > 3 else -2
            for y in range(-16, top + 1):
                d.set(cx + dx, y, cz + dz, rnd.choice(['stone', 'andesite', 'mossy_cobblestone', 'cobblestone']) if y > top - 2 else 'stone')
            if top < SEA:
                for y in range(top + 1, SEA + 1):
                    d.set(cx + dx, y, cz + dz, 'water[level=0]')
            elif r > 3:
                for y in range(top + 1, 2):
                    d.set(cx + dx, y, cz + dz, 'air')
            d.biomes[((cx + dx) % d.cell, (cz + dz) % d.cell)] = 'warm_ocean'
    for y in range(-1, 15):
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                r = math.hypot(dx, dz)
                if y <= 1 and r <= 3.2:
                    d.set(cx + dx, y, cz + dz, 'air' if y > 0 and r < 1.8 else 'stone_bricks' if y <= 0 else 'air')
                if r <= 2.4 and r > 1.4:
                    d.set(cx + dx, y, cz + dz, 'red_concrete' if (y // 3) % 2 else 'white_concrete')
    # gallery, lamp room and cap
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            r = math.hypot(dx, dz)
            if r <= 3.2:
                d.set(cx + dx, 15, cz + dz, 'dark_oak_slab[type=top,waterlogged=false]' if r > 2 else 'white_concrete')
            if 2.4 < r <= 3.2:
                d.set(cx + dx, 16, cz + dz, 'iron_bars[east=false,north=false,south=false,west=false,waterlogged=false]')
            if r <= 1.6:
                d.set(cx + dx, 16, cz + dz, 'glass' if r > 0.5 else 'sea_lantern')
                d.set(cx + dx, 17, cz + dz, 'glass' if r > 0.5 else 'sea_lantern')
                d.set(cx + dx, 18, cz + dz, 'red_concrete')
    d.set(cx, 19, cz, 'red_concrete')
    d.set(cx, 20, cz, 'lightning_rod[facing=up,powered=false,waterlogged=false]')
