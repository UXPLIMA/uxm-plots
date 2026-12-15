"""Writes uxm-plots designs: a Sponge v3 schematic of one cell with UxmPlots metadata."""
import gzip, struct, math, random

def _s(b, v):
    e = v.encode('utf-8'); b += struct.pack('>H', len(e)); b += e

def _tag(v):
    if isinstance(v, bool): return 1
    if isinstance(v, int): return 3
    if isinstance(v, float): return 6
    if isinstance(v, str): return 8
    if isinstance(v, (bytes, bytearray)): return 7
    if isinstance(v, dict): return 10
    if isinstance(v, IntArray): return 11
    if isinstance(v, list): return 9
    raise TypeError(type(v))

class IntArray(list):
    pass

class Byte(int):
    pass

def _payload(b, v):
    if isinstance(v, Byte): b += struct.pack('>b', v); return
    t = _tag(v)
    if t == 1: b += struct.pack('>b', int(v))
    elif t == 3: b += struct.pack('>i', v)
    elif t == 6: b += struct.pack('>d', v)
    elif t == 8: _s(b, v)
    elif t == 7: b += struct.pack('>i', len(v)); b += bytes(v)
    elif t == 11: b += struct.pack('>i', len(v)); b += struct.pack('>%di' % len(v), *v)
    elif t == 9:
        et = _tagb(v[0]) if v else 0
        b.append(et); b += struct.pack('>i', len(v))
        for x in v: _payload(b, x)
    elif t == 10:
        for k, x in v.items():
            b.append(_tagb(x)); _s(b, k); _payload(b, x)
        b.append(0)

def _tagb(v):
    return 1 if isinstance(v, Byte) else _tag(v)

def nbt(root):
    b = bytearray(); b.append(10); _s(b, ''); _payload(b, root); return bytes(b)

VOID = 'minecraft:structure_void'

class Design:
    """Cell coordinates: x, z in [0, cell); y relative to the ground, 0 is the ground layer.

    The plot occupies [corner, corner + plot) on both axes; its outer ring is the wall line.
    """
    def __init__(self, plot, road, below, above):
        self.plot, self.road = plot, road
        self.cell = plot + road
        self.corner = road // 2
        self.below, self.above = below, above
        self.blocks = {}
        self.entities = []
        self.biomes = {}

    def set(self, x, y, z, state):
        if not state.startswith('minecraft:'): state = 'minecraft:' + state
        if -self.below <= y <= self.above:
            self.blocks[(x % self.cell, y, z % self.cell)] = state

    def setnew(self, x, y, z, state):
        """Set only where nothing is set yet."""
        if self.get(x, y, z) is None:
            self.set(x, y, z, state)

    def get(self, x, y, z):
        return self.blocks.get((x % self.cell, y, z % self.cell))

    def setif(self, x, y, z, state):
        """Set only where nothing is set or air is set."""
        cur = self.get(x, y, z)
        if cur is None or cur == 'minecraft:air':
            self.set(x, y, z, state)

    def chest(self, x, y, z, state, data):
        self.set(x, y, z, state)
        self.entities.append((x % self.cell, y, z % self.cell, state.split('[')[0], data))

    # plot geometry helpers, in cell coordinates
    def outside(self, x, z):
        """How far a column is outside the plot on each axis (0 inside)."""
        lo, hi = self.corner, self.corner + self.plot - 1
        dx = lo - x if x < lo else (x - hi if x > hi else 0)
        dz = lo - z if z < lo else (z - hi if z > hi else 0)
        return dx, dz

    def in_plot(self, x, z):
        return self.outside(x, z) == (0, 0)

    def write(self, path, data_version=4671):
        w = h = None
        ys = [y for (_, y, _) in self.blocks]
        lo = -self.below; hi = max(ys) if ys else 0
        H = hi - lo + 1; W = L = self.cell
        palette = {VOID: 0}
        data = bytearray()
        for y in range(lo, hi + 1):
            for z in range(L):
                for x in range(W):
                    st = self.blocks.get((x, y, z), VOID)
                    i = palette.setdefault(st, len(palette))
                    while True:
                        c = i & 0x7f; i >>= 7
                        if i: data.append(c | 0x80)
                        else: data.append(c); break
        bes = []
        for (x, y, z, ident, extra) in self.entities:
            bes.append({'Pos': IntArray([x, y - lo, z]), 'Id': ident, 'Data': extra})
        blocks = {'Palette': {k: v for k, v in palette.items()}, 'Data': bytes(data)}
        if bes: blocks['BlockEntities'] = bes
        schem = {
            'Version': 3, 'DataVersion': data_version,
            'Metadata': {'UxmPlots': {'PlotSize': self.plot, 'RoadSize': self.road,
                                      'PlotX': self.corner, 'PlotZ': self.corner, 'Ground': self.below}},
            'Width': W, 'Height': H, 'Length': L, 'Offset': IntArray([0, 0, 0]),
            'Blocks': blocks,
        }
        if self.biomes:
            bp = {}; bd = bytearray()
            for z in range(L):
                for x in range(W):
                    b = self.biomes.get((x, z), self.default_biome)
                    i = bp.setdefault('minecraft:' + b, len(bp))
                    while True:
                        c = i & 0x7f; i >>= 7
                        if i: bd.append(c | 0x80)
                        else: bd.append(c); break
            # one layer of biomes is read at the Ground layer; write every layer the same
            full = bytearray()
            for _ in range(H): full += bd
            schem['Biomes'] = {'Palette': bp, 'Data': bytes(full)}
        open(path, 'wb').write(gzip.compress(nbt({"Schematic": schem}), mtime=0))
        return W, H, L, len(palette)

# --- shared shapes -------------------------------------------------------------------

def noise2(seed):
    rnd = random.Random(seed)
    waves = [(rnd.uniform(0.02, 0.09), rnd.uniform(0.02, 0.09), rnd.uniform(0, 6.28), rnd.uniform(0.5, 1.0)) for _ in range(5)]
    def f(x, z):
        return sum(a * math.sin(x * fx + z * fz + p) for fx, fz, p, a in waves) / sum(w[3] for w in waves)
    return f

def leaves(kind):
    return f'{kind}_leaves[distance=1,persistent=true,waterlogged=false]'

def tree(d, x, y, z, rnd, kind='oak', height=None, radius=None):
    """A rounded broadleaf tree rooted on (x, y, z), y the first log block."""
    h = height or rnd.randint(6, 9)
    r = radius or rnd.choice([3, 3, 4])
    log = f'{kind}_log[axis=y]'
    for i in range(h):
        d.set(x, y + i, z, log)
    # a branch or two
    for _ in range(rnd.randint(1, 2)):
        bx, bz = rnd.choice([(1, 0), (-1, 0), (0, 1), (0, -1)])
        by = y + h - rnd.randint(2, 3)
        axis = 'x' if bx else 'z'
        d.set(x + bx, by, z + bz, f'{kind}_log[axis={axis}]')
        if r >= 4:
            d.set(x + 2 * bx, by + 1, z + 2 * bz, f'{kind}_log[axis={axis}]')
    cy = y + h - 1
    for dx in range(-r - 1, r + 2):
        for dz in range(-r - 1, r + 2):
            for dy in range(-2, r + 1):
                dist = math.sqrt(dx * dx + dz * dz + (dy * 1.4) ** 2)
                if dist <= r + rnd.uniform(-0.6, 0.4):
                    d.setif(x + dx, cy + dy, z + dz, leaves(kind))

def birch(d, x, y, z, rnd):
    h = rnd.randint(9, 11)
    for i in range(h):
        d.set(x, y + i, z, 'birch_log[axis=y]')
    mid = (4 + h + 1) / 2.0
    for dy in range(4, h + 2):
        r = 3.3 * math.sqrt(max(0.0, 1 - ((dy - mid) / (h + 2 - mid)) ** 2)) + 0.4
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                if dx * dx + dz * dz <= r * r + rnd.uniform(-0.8, 0.5) and not (dx == 0 and dz == 0 and dy < h):
                    d.setif(x + dx, y + dy, z + dz, leaves('birch'))
