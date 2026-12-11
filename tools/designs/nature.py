"""Hand-shaped trees, bushes and ground cover for the natural designs."""
import math, random

def leaf(kind):
    return f'minecraft:{kind}_leaves[distance=1,persistent=true,waterlogged=false]'

SPECIES = {
    'oak':    dict(log='oak', leaves=['oak'] * 9 + ['jungle'], height=(8, 12), thick=1, branches=(3, 5), reach=(3, 5), rx=(2.6, 3.6), ry=(1.6, 2.2)),
    'dark':   dict(log='dark_oak', leaves=['dark_oak'] * 3 + ['oak'], height=(7, 9), thick=2, branches=(3, 5), reach=(3, 5), rx=(3.0, 4.0), ry=(1.6, 2.1)),
    'birch':  dict(log='birch', leaves=['birch'] * 5 + ['oak'], height=(11, 15), thick=1, branches=(2, 4), reach=(2, 4), rx=(2.4, 3.2), ry=(1.8, 2.6)),
    'azalea': dict(log='oak', leaves=['azalea', 'azalea', 'flowering_azalea'], height=(5, 7), thick=1, branches=(2, 4), reach=(2, 4), rx=(2.6, 3.4), ry=(1.6, 2.2)),
}

SOFT = ('short_grass', 'tall_grass', 'fern', 'large_fern', 'poppy', 'dandelion', 'cornflower', 'azure_bluet',
        'oxeye_daisy', 'allium', 'lily_of_the_valley', 'pink_petals', 'bush', 'moss_carpet', 'air')

def soft(state):
    return state is None or any(state.startswith('minecraft:' + s) for s in SOFT)

def solid(state, d, x, z):
    """Whether a root may lie on this block: ground, not air, water or a plant. Unset inside a plot is ground."""
    if state is None:
        return d.in_plot(x, z)
    return not (soft(state) or 'water' in state or 'leaves' in state or 'kelp' in state or 'seagrass' in state)

def on_road(d, x, z):
    """Whether a column is road. Trees stay on the road: a plot is somebody's to build on, a reset would put
    the leaves back, and a merge closes a build with the plot's corner column, leaves and all."""
    return not d.in_plot(x % d.cell, z % d.cell)

def place_wood(d, x, y, z, state, force=False):
    if not on_road(d, x, z):
        return
    cur = d.get(x, y, z)
    if force or soft(cur) or (cur and 'leaves' in cur):
        d.set(x, y, z, state)

def blob(d, cx, cy, cz, rx, ry, rnd, kinds):
    r = int(math.ceil(rx)) + 1
    ryi = int(math.ceil(ry)) + 1
    for dx in range(-r, r + 1):
        for dz in range(-r, r + 1):
            for dy in range(-ryi, ryi + 1):
                v = (dx / rx) ** 2 + (dz / rx) ** 2 + (dy / ry) ** 2
                if v <= 1 + rnd.uniform(-0.45, 0.1) and not (v > 0.55 and rnd.random() < 0.18):
                    if on_road(d, cx + dx, cz + dz):
                        d.setif(cx + dx, cy + dy, cz + dz, leaf(rnd.choice(kinds)))
    # a few leaves hanging under the clump
    for _ in range(int(rx * 2)):
        dx, dz = rnd.randint(-r + 1, r - 1), rnd.randint(-r + 1, r - 1)
        if (dx / rx) ** 2 + (dz / rx) ** 2 < 0.7 and on_road(d, cx + dx, cz + dz):
            d.setif(cx + dx, cy - int(ry) - 1, cz + dz, leaf(rnd.choice(kinds)))

def line(a, b):
    (x0, y0, z0), (x1, y1, z1) = a, b
    n = max(abs(x1 - x0), abs(y1 - y0), abs(z1 - z0), 1)
    return [(round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n), round(z0 + (z1 - z0) * i / n)) for i in range(n + 1)]

def big_tree(d, x, y, z, rnd, species='oak', scale=1.0):
    """A tree rooted on (x, y, z), y the first block above the ground."""
    s = SPECIES[species]
    wood = f'minecraft:{s["log"]}_wood[axis=y]'
    h = int(rnd.randint(*s['height']) * scale)
    thick = s['thick']
    # the trunk, leaning a little as it rises
    tx, tz = x, z
    lean = rnd.choice([(1, 0), (-1, 0), (0, 1), (0, -1)])
    top = None
    for i in range(h):
        if i > 3 and rnd.random() < 0.18:
            tx += lean[0]; tz += lean[1]
        for ox in range(thick):
            for oz in range(thick):
                if thick == 2 and i > h - 3 and (ox, oz) != (0, 0):
                    continue
                place_wood(d, tx + ox, y + i, tz + oz, wood, force=True)
        top = (tx, y + h - 1, tz)
    # roots spreading over the ground and into it
    roots = (1, 2) if species == 'birch' else (2, 3)
    for k in range(rnd.randint(4, 6)):
        ang = k * 2 * math.pi / 6 + rnd.uniform(-0.4, 0.4)
        length = rnd.randint(*roots) + thick
        px, pz = x + (thick - 1) / 2.0, z + (thick - 1) / 2.0
        for step in range(1, length + 1):
            rx_ = round(px + math.cos(ang) * step)
            rz_ = round(pz + math.sin(ang) * step)
            ry_ = y if step <= length // 2 else y - 1
            if ry_ == y and not solid(d.get(rx_, y - 1, rz_), d, rx_, rz_):
                break
            place_wood(d, rx_, ry_, rz_, wood, force=(ry_ < y))
    # branches, each ending in a clump of leaves
    n = rnd.randint(*s['branches'])
    base_ang = rnd.uniform(0, 2 * math.pi)
    for k in range(n):
        ang = base_ang + k * 2 * math.pi / n + rnd.uniform(-0.35, 0.35)
        start_y = y + int(h * rnd.uniform(0.55, 0.85))
        reach = rnd.randint(*s['reach'])
        sx, sz = x, z
        end = (round(sx + math.cos(ang) * reach), start_y + rnd.randint(1, 3), round(sz + math.sin(ang) * reach))
        for p in line((sx, start_y, sz), end):
            place_wood(d, *p, wood)
        blob(d, end[0], end[1] + 1, end[2], rnd.uniform(*s['rx']), rnd.uniform(*s['ry']), rnd, s['leaves'])
    blob(d, top[0], top[1] + 1, top[2], rnd.uniform(*s['rx']) + 0.5, rnd.uniform(*s['ry']) + 0.3, rnd, s['leaves'])
    return h

def bush(d, x, y, z, rnd, kinds=('oak',)):
    blob(d, x, y, z, rnd.uniform(1.2, 2.0), rnd.uniform(0.9, 1.3), rnd, list(kinds))

FLOWERS = ['poppy', 'dandelion', 'cornflower', 'azure_bluet', 'oxeye_daisy', 'allium', 'lily_of_the_valley']

def free(state):
    return state is None or state == 'minecraft:air'

def cover(d, x, y, z, rnd):
    """Something growing on the grass at (x, y, z), the block above the ground, or nothing."""
    r = rnd.random()
    if r < 0.38:
        d.setif(x, y, z, 'short_grass')
    elif r < 0.45:
        if free(d.get(x, y, z)) and free(d.get(x, y + 1, z)):
            d.set(x, y, z, 'tall_grass[half=lower]'); d.set(x, y + 1, z, 'tall_grass[half=upper]')
    elif r < 0.50:
        d.setif(x, y, z, 'fern')
    elif r < 0.52:
        if free(d.get(x, y, z)) and free(d.get(x, y + 1, z)):
            d.set(x, y, z, 'large_fern[half=lower]'); d.set(x, y + 1, z, 'large_fern[half=upper]')
    elif r < 0.57:
        d.setif(x, y, z, rnd.choice(FLOWERS))
    elif r < 0.60:
        d.setif(x, y, z, f'pink_petals[facing={rnd.choice(["north", "south", "east", "west"])},flower_amount={rnd.randint(2, 4)}]')
    elif r < 0.63:
        d.setif(x, y, z, 'bush')
    elif r < 0.65:
        d.setif(x, y, z, 'moss_carpet')

def plant_forest(d, spots, rnd, species_weights, spacing=30, chance=0.55, scale=1.0):
    """Trees over the given (x, y, z) ground spots, y being the ground block."""
    names = [n for n, w in species_weights for _ in range(w)]
    planted = []
    rnd.shuffle(spots)
    for x, y, z in spots:
        if rnd.random() > chance:
            continue
        if any((x - px) ** 2 + (z - pz) ** 2 < spacing for px, pz in planted):
            continue
        sp = rnd.choice(names)
        if sp == 'dark':
            # a 2x2 trunk needs ground on all four
            pass
        d.set(x, y, z, 'minecraft:rooted_dirt' if rnd.random() < 0.5 else 'minecraft:podzol[snowy=false]')
        big_tree(d, x, y + 1, z, rnd, sp, scale)
        planted.append((x, z))
    return planted
