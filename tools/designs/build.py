"""Builds the five shipped plot designs. Run: python -I build.py <out-dir> [names...]"""
import math, random, sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from schem import Design, tree, birch, leaves, noise2

FLOWERS = ['poppy', 'dandelion', 'oxeye_daisy', 'cornflower', 'azure_bluet', 'allium']

def road_t(d, x):
    """Position across the road strip, 0 beside this plot's high side, or None inside the plot range."""
    hi = d.corner + d.plot - 1
    t = (x - (hi + 1)) % d.cell
    return t if t < d.road else None

def along(d, v):
    """Position along a plot side, 0..plot-1, or None in a crossing."""
    s = v - d.corner
    return s if 0 <= s < d.plot else None

def columns(d):
    for x in range(d.cell):
        for z in range(d.cell):
            yield x, z, road_t(d, x), road_t(d, z)

# ---------------------------------------------------------------------------------------
# 1. Classic: a seven wide road of smooth stone, a stone brick crossing, lamps at corners.
# ---------------------------------------------------------------------------------------
def classic():
    d = Design(plot=64, road=7, below=1, above=4)
    for x, z, tx, tz in columns(d):
        if tx is None and tz is None:
            continue
        if tx is not None and tz is not None:
            edge = tx in (0, 6) or tz in (0, 6)
            centre = tx == 3 and tz == 3
            ring = max(abs(tx - 3), abs(tz - 3)) == 1
            d.set(x, 0, z, 'chiseled_stone_bricks' if centre else 'polished_andesite' if (edge or ring) else 'stone_bricks')
            if tx in (0, 6) and tz in (0, 6):
                d.set(x, 1, z, 'stone_brick_wall')
                d.set(x, 2, z, 'stone_brick_wall')
                d.set(x, 3, z, 'lantern[hanging=false,waterlogged=false]')
            continue
        t = tx if tx is not None else tz
        s = along(d, z if tx is not None else x)
        if t in (0, 6):
            d.set(x, 0, z, 'polished_andesite')
        elif t == 3:
            d.set(x, 0, z, 'stone_bricks' if s % 2 == 0 else 'smooth_stone')
        else:
            d.set(x, 0, z, 'smooth_stone')
    return d

# ---------------------------------------------------------------------------------------
# 2. Castle: every plot a courtyard, walled by lit gothic wings under green copper roofs,
#    with a round keep at every crossing.
# ---------------------------------------------------------------------------------------
CASTLE_H = 20  # the facade's top course

def castle():
    d = Design(plot=48, road=32, below=1, above=70)
    rnd = random.Random(7)
    half = d.road // 2  # 16
    c = (d.road - 1) / 2.0

    def stone(x, y, z):
        r = (x * 73856093 ^ y * 19349663 ^ z * 83492791) % 100
        return 'cracked_stone_bricks' if r < 8 else 'andesite' if r < 16 else 'tuff_bricks' if r < 22 else 'stone_bricks'

    def u_of(t):
        """Distance out from the nearer plot, 1..half, and whether that plot is on the high side."""
        if t is None:
            return 0, None
        ua, ub = t + 1, d.road - t
        return (ua, True) if ua <= ub else (ub, False)

    face = {  # stairs facing away from the plot, by axis and side
        ('x', True): 'east', ('x', False): 'west', ('z', True): 'south', ('z', False): 'north'}
    toward = {k: {'east': 'west', 'west': 'east', 'south': 'north', 'north': 'south'}[v] for k, v in face.items()}

    for x, z, tx, tz in columns(d):
        if tx is None and tz is None:
            continue
        ux, sx = u_of(tx)
        uz, sz = u_of(tz)
        # The keep at the crossing
        if tx is not None and tz is not None:
            r = math.hypot(tx - c, tz - c)
            if r <= 11.5:
                keep_column(d, x, z, tx, tz, r, c, stone)
                continue
        built = ux >= 4 or uz >= 4
        if not built:
            # the courtyard's walk and its hedge
            u = max(ux, uz)
            if u <= 2:
                d.setnew(x, 0, z, 'polished_andesite')
            else:
                d.setnew(x, 0, z, 'grass_block[snowy=false]')
                hedge = rnd.random()
                d.setnew(x, 1, z, leaves('flowering_azalea') if hedge < 0.45 else leaves('azalea'))
                if hedge > 0.85:
                    d.setnew(x, 2, z, leaves('azalea'))
            continue
        # A wing: which wing owns the column, and how far it reaches
        wings = []
        if ux >= 4:
            wings.append(('x', ux, sx, along(d, z)))
        if uz >= 4:
            wings.append(('z', uz, sz, along(d, x)))
        roof_y = max(CASTLE_H + 1 + (u - 5) for _, u, _, _ in wings)
        roof_owner = max(wings, key=lambda w: w[1])
        d.set(x, 0, z, 'stone_bricks')
        facade = [w for w in wings if w[1] == 4]
        deeper = any(w[1] > 4 for w in wings)
        if len(facade) == 1 and not deeper:
            axis, _, side, s = facade[0]
            facade_column(d, x, z, axis, side, s, face, toward, stone)
            continue
        if facade and not deeper:
            # the inner corner where two facades meet: a solid quoin
            for y in range(1, CASTLE_H + 1):
                d.set(x, y, z, 'polished_andesite' if y % 4 == 0 else stone(x, y, z))
            d.set(x, CASTLE_H + 1, z, 'stone_brick_wall')
            d.set(x, CASTLE_H + 2, z, 'stone_brick_wall')
            d.set(x, CASTLE_H + 3, z, 'lantern[hanging=false,waterlogged=false]')
            continue
        # interior and roof
        u = roof_owner[1]
        if u == 5:
            # the light behind every window, and the parapet walk
            for y in range(1, CASTLE_H + 1):
                d.setnew(x, y, z, 'glowstone')
        if u >= half:
            d.set(x, roof_y, z, 'waxed_oxidized_cut_copper')
            d.set(x, roof_y + 1, z, 'waxed_oxidized_cut_copper_slab[type=bottom,waterlogged=false]')
        else:
            axis, _, side, _ = roof_owner
            d.set(x, roof_y, z, f'waxed_oxidized_cut_copper_stairs[facing={face[(axis, side)]},half=bottom,shape=straight,waterlogged=false]')
        if u > 5:
            d.set(x, roof_y - 1, z, 'waxed_oxidized_cut_copper')
    return d


def facade_column(d, x, z, axis, side, s, face, toward, stone):
    """The wall facing a courtyard, at four out from the plot."""
    out = face[(axis, side)]       # away from the plot
    inn = toward[(axis, side)]     # toward the plot
    m = s % 8 if s is not None else -1
    door = s is not None and d.plot // 2 - 2 <= s <= d.plot // 2 + 1
    for y in range(1, CASTLE_H + 1):
        block = stone(x, y, z)
        if y <= 2 or y in (11, 12):
            block = 'polished_andesite'
        if m == 0 and y < CASTLE_H - 1:
            block = 'chiseled_stone_bricks' if y % 6 == 0 else 'stone_bricks'
        window = m in (3, 4, 5) and not door
        if window:
            low = 3 <= y <= 9 or (y == 10 and m == 4)
            high = 14 <= y <= 18 or (y == 19 and m == 4)
            if low or high:
                block = 'yellow_stained_glass'
            if m == 4 and (3 <= y <= 8 or 14 <= y <= 17):
                block = 'polished_andesite'
            if y in (6, 16) and m in (3, 5):
                block = 'polished_andesite'
        if door and y <= 7:
            k = s - (d.plot // 2 - 2)
            if y <= 5 or (y == 6 and k in (1, 2)):
                block = 'air'
        d.set(x, y, z, block)
    # crenellated parapet
    d.set(x, CASTLE_H + 1, z, 'stone_bricks')
    if (x + z) % 2 == 0:
        d.set(x, CASTLE_H + 2, z, 'stone_brick_wall')
    # buttresses with lanterns, on the courtyard side
    bx, bz = step(inn)
    if m == 0 and not door:
        for y in range(1, CASTLE_H - 2):
            d.set(x + bx, y, z + bz, 'stone_bricks' if y % 5 else 'chiseled_stone_bricks')
        d.set(x + bx, CASTLE_H - 2, z + bz, f'stone_brick_stairs[facing={out},half=bottom,shape=straight,waterlogged=false]')
        d.set(x + bx, CASTLE_H - 4, z + bz, 'stone_bricks')
    if m in (3, 4, 5) and not door:
        d.set(x + bx, 2, z + bz, f'stone_brick_stairs[facing={out},half=top,shape=straight,waterlogged=false]')
        d.set(x + bx, 13, z + bz, f'stone_brick_stairs[facing={out},half=top,shape=straight,waterlogged=false]')
    if door:
        k = s - (d.plot // 2 - 2)
        # a dark hall behind the door
        ix, iz = step(out)
        for y in range(1, 7):
            d.set(x + ix, y, z + iz, 'dark_oak_planks')
        d.set(x + bx, 0, z + bz, 'polished_andesite')
        d.set(x + bx, 1, z + bz, 'air')
        d.set(x + bx, 2, z + bz, 'air')


def step(direction):
    return {'east': (1, 0), 'west': (-1, 0), 'south': (0, 1), 'north': (0, -1)}[direction]


def keep_column(d, x, z, tx, tz, r, c, stone):
    top = 42
    d.set(x, 0, z, 'stone_bricks')
    angle = math.atan2(tz - c, tx - c)
    slot = (angle / (2 * math.pi) * 16) % 16
    window = abs(slot - round(slot)) < 0.2 and int(round(slot)) % 2 == 0
    if r > 9.5:
        for y in range(1, top + 1):
            b = stone(x, y, z)
            if y in (12, 24, 36):
                b = 'polished_andesite'
            if window and (6 <= y <= 10 or 17 <= y <= 21 or 27 <= y <= 30 or 35 <= y <= 39):
                b = 'yellow_stained_glass'
            d.set(x, y, z, b)
    elif r > 8.5:
        for y in range(1, top + 1):
            d.set(x, y, z, 'glowstone' if window and (6 <= y <= 10 or 17 <= y <= 21 or 27 <= y <= 30 or 35 <= y <= 39) else 'stone_bricks')
    # corbelled parapet, overhanging by one
    if r > 8.5:
        d.set(x, top + 1, z, 'stone_bricks')
        crenel = int(round((angle / (2 * math.pi)) * 40)) % 2 == 0
        if r > 10.5 and crenel:
            d.set(x, top + 2, z, 'stone_brick_wall')
    # floor of the walk inside the parapet, then the cone
    if r <= 10.5:
        d.set(x, top, z, 'stone_bricks')
        cone_top = top + 1 + int(round((10.5 - r) * 1.9))
        for y in range(top + 1, cone_top + 1):
            if y >= cone_top - 1 or r > 9.6:
                d.set(x, y, z, 'waxed_oxidized_cut_copper')
        if r < 0.8:
            d.set(x, cone_top + 1, z, 'waxed_oxidized_copper')
            d.set(x, cone_top + 2, z, 'lightning_rod[facing=up,powered=false,waterlogged=false]')


# ---------------------------------------------------------------------------------------
# 5. City: tree-lined pavements, two lanes each way, lamps, benches, and a roundabout with a
#    planted island at every crossing.
# ---------------------------------------------------------------------------------------
def city():
    d = Design(plot=64, road=29, below=2, above=14)
    rnd = random.Random(5)
    c = (d.road - 1) / 2.0  # 14
    for x, z, tx, tz in columns(d):
        if tx is None and tz is None:
            continue
        if tx is not None and tz is not None:
            crossing(d, x, z, tx, tz, c, rnd)
            continue
        t = tx if tx is not None else tz
        s = along(d, z if tx is not None else x)
        pavement = t <= 5 or t >= 23
        if pavement:
            tt = t if t <= 5 else 28 - t
            if tt == 0:
                b = 'stone_bricks'
            elif tt == 5:
                b = 'smooth_stone'
            else:
                b = 'smooth_stone' if ((s // 2) + (tt // 2)) % 2 == 0 else 'polished_andesite'
            d.set(x, 0, z, b)
        elif t in (6, 22):
            d.set(x, 0, z, 'polished_andesite')
            d.set(x, -1, z, 'stone')
        else:
            d.set(x, 0, z, 'air')
            b = 'gray_concrete'
            if t == 14:
                b = 'yellow_concrete'
            elif t in (10, 18) and s % 8 < 4:
                b = 'white_concrete'
            if s <= 3 or s >= d.plot - 4:
                b = 'white_concrete' if t % 2 == 1 else 'gray_concrete'
            elif s in (4, d.plot - 5) and ((t < 14 and s == 4) or (t > 14 and s == d.plot - 5)):
                b = 'white_concrete'
            d.set(x, -1, z, b)
    # the furniture along every side, on both pavements
    for side_t in (0, 28):
        for s in range(d.plot):
            k = s % 16
            for axis in ('x', 'z'):
                def put(t_off, y, state):
                    t = side_t + t_off if side_t == 0 else side_t - t_off
                    hi = d.corner + d.plot - 1
                    a = hi + 1 + t
                    b = d.corner + s
                    if axis == 'x':
                        d.set(a, y, b, state)
                    else:
                        d.set(b, y, a, state)
                plot_dir = {('x', 0): 'west', ('x', 28): 'east', ('z', 0): 'north', ('z', 28): 'south'}[(axis, side_t)]
                road_dir = {'west': 'east', 'east': 'west', 'north': 'south', 'south': 'north'}[plot_dir]
                if k == 4 and 3 <= s <= d.plot - 4:
                    for t_off in (2, 3, 4):
                        for o1 in (-1, 0, 1):
                            tt = side_t + t_off if side_t == 0 else side_t - t_off
                            hi = d.corner + d.plot - 1
                            a = hi + 1 + tt
                            b = d.corner + s + o1
                            if axis == 'x':
                                d.set(a, 0, b, 'coarse_dirt')
                            else:
                                d.set(b, 0, a, 'coarse_dirt')
                    put(3, 0, 'podzol[snowy=false]')
                    tt = side_t + 3 if side_t == 0 else side_t - 3
                    hi = d.corner + d.plot - 1
                    a = hi + 1 + tt
                    b = d.corner + s
                    if axis == 'x':
                        birch(d, a, 1, b, rnd)
                    else:
                        birch(d, b, 1, a, rnd)
                if k == 12:
                    for y in range(1, 8):
                        put(5, y, 'polished_blackstone_wall')
                    put(6, 7, 'polished_blackstone_slab[type=top,waterlogged=false]')
                    put(7, 7, 'polished_blackstone_slab[type=top,waterlogged=false]')
                    put(7, 6, 'lantern[hanging=true,waterlogged=false]')
                if k in (8, 9, 10):
                    put(1, 1, f'spruce_stairs[facing={plot_dir},half=bottom,shape=straight,waterlogged=false]')
                if k == 14:
                    put(1, 1, 'composter[level=0]')
    return d


def crossing(d, x, z, tx, tz, c, rnd):
    corner = (tx <= 6 or tx >= 22) and (tz <= 6 or tz >= 22)
    if corner:
        edge = tx in (6, 22) or tz in (6, 22)
        d.set(x, 0, z, 'polished_andesite' if edge else 'smooth_stone')
        if tx in (2, 26) and tz in (2, 26):
            for y in range(1, 8):
                d.set(x, y, z, 'polished_blackstone_wall')
            d.set(x, 8, z, 'lantern[hanging=false,waterlogged=false]')
        return
    r = math.hypot(tx - c, tz - c)
    if r <= 4.6:
        if r > 3.6:
            d.set(x, 0, z, 'stone_bricks')
            d.set(x, 1, z, 'stone_brick_slab[type=bottom,waterlogged=false]')
        else:
            d.set(x, 0, z, 'grass_block[snowy=false]')
            if r > 1.2:
                d.set(x, 1, z, rnd.choice(FLOWERS + ['short_grass', 'short_grass']))
        d.set(x, -1, z, 'dirt')
        if r < 0.8:
            tree(d, x, 1, z, random.Random(9), kind='oak', height=6, radius=3)
        return
    d.set(x, 0, z, 'air')
    ang = math.atan2(tz - c, tx - c)
    dash = 8.6 <= r <= 9.5 and int((ang + math.pi) / (2 * math.pi) * 24) % 2 == 0
    d.set(x, -1, z, 'white_concrete' if dash else 'gray_concrete')


from natural import floating, sea
BUILDERS = {'classic': classic, 'castle': castle, 'floating': floating, 'sea': sea, 'city': city}

if __name__ == '__main__':
    out = sys.argv[1]
    names = sys.argv[2:] or list(BUILDERS)
    for name in names:
        d = BUILDERS[name]()
        if not hasattr(d, 'default_biome'):
            d.default_biome = 'plains'
        print(name, d.write(os.path.join(out, name + '.schem'), data_version=5023), 'blocks', len(d.blocks))
