#!/usr/bin/env python3
"""Generate NeroPower's colony buildings for NeroColonies: the Power House and the Grid Office, which share power.

Run from the repository root:

    python3 tools/gen_colony_blueprints.py           # write the JSON, then check it
    python3 tools/gen_colony_blueprints.py --check   # check the shipped JSON only (fails on drift)

NeroColonies (1.0.0+) builds blueprints another mod ships under ``data/<modid>/nerocolonies/blueprints/``,
keeps the machines inside them fed from a tending file under ``data/<modid>/nerocolonies/tending/``, and
lets a tending rule mark a block as a power source, from which the colony shares energy with its other
buildings. NeroPower ships one chain there, the Power House, levels I to III, and its tending file. They are data
only: NeroPower never depends on NeroColonies, and nothing here gates a NeroPower machine, recipe or item.

Only the safest NeroPower blocks stand inside. Radioisotope Generators (RTGs): sealed, no heat, no running
pollution, no failure ladder, fed one Isotope Pellet at a time; their spent pellet stays in an extract-only slot
the generator preset does not open to a face. Basic Battery Cells: plain storage with no failure, which never push
into another storage block. Each RTG stands between two cells and pushes its energy into them by adjacency; the
cells are the power sources. Every level holds both kinds, more of each at higher levels. Walls and roof are
Shielding Block, windows Shielding Glass. No NeroTech block is placed.

The Grid Office (0.16.0), levels I to III, brings power in from outside: one City Connection stands in its south
wall beside the door, with its front to the street, where a player leads a cable to it. Each level lets the colony
draw more from it in a colony cycle, so each level has a tending file of its own, and a morale file gives the
colony a little more cheer a level. A City Connection keeps no owner and cannot fail.

The rules checked (``check``): the mod-building purity rule NeroColonies applies (only ``neropower:``,
``nerolandcore:`` and ``nerocolonies:`` blocks plus air, only those namespaces as materials, at least one
material, never ``"stage": "founding"``, ``upgrade_to`` only inside ``neropower``); every block a registered
NeroPower block with an item; NeroColonies' default size limits; a full floor; a south entrance; a walkable way to
every machine; block light of at least 1 on every roofed walkable cell; no floating block; upgrades never shrink;
the block-entity cells of a level standing on the same plot cell, in the same state, in every higher level (an
upgrade never replaces a block entity); every tending rule's block placed by every named building; every rule
with a line or a power share; display names in ``en_us``. ``--check`` also fails on drift.

Coordinates: x runs west -> east, z runs north -> south, y up. The FRONT is the +Z (south) side, where the
entrance is. Layer 0 is the floor. The plot of a chain is its top level's footprint; a lower level stands
centred on X and flush with the plot's south edge, as NeroColonies places an upgrade. Standard library only.
"""
import json
import math
import os
import sys
from collections import deque

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "common", "src", "main", "resources")
OUT_DIR = os.path.join(RES, "data", "neropower", "nerocolonies", "blueprints")
TENDING_DIR = os.path.join(RES, "data", "neropower", "nerocolonies", "tending")
MORALE_DIR = os.path.join(RES, "data", "neropower", "nerocolonies", "morale")
LANG = os.path.join(RES, "assets", "neropower", "lang", "en_us.json")
BLOCKSTATES = os.path.join(RES, "assets", "neropower", "blockstates")
ITEMS = os.path.join(RES, "assets", "neropower", "items")

OWN = "neropower"
AIR = "minecraft:air"
MAX_W, MAX_H = 32, 40          # NeroColonies' default maxBlueprintFootprint / maxBlueprintHeight
CLEAR_UP_TO = 3                # unset cells up to this layer are air (clears the level below on upgrade)


def np_(s):
    return "neropower:" + s


def core(s):
    return "nerolandcore:" + s


def rng(a, b):
    return range(min(a, b), max(a, b) + 1)


def block_id(state):
    return state.split("[")[0]


# --------------------------------------------------------------------------- blocks

# Building blocks: plain full cubes (or glass) with no block entity, nothing that moves, spreads or ticks.
FLOOR = core("nero_alloy_block")
WALL = np_("shielding_block")
TRIM = core("starsteel_block")
WINDOW = np_("shielding_glass")
ROOF = np_("shielding_block")
LIGHT = core("void_crystal_block")      # a steady block light of 6 in every state

# The machines (block entities). Facing south, into the room; an upgrade keeps the same state, so it never
# re-lays them. A cell's charge property is left to its default: the block entity sets it.
RTG = np_("radioisotope_generator[facing=south]")
CELL = np_("battery_cell_basic[facing=south]")

MACHINES = (np_("radioisotope_generator"), np_("battery_cell_basic"))
CONNECTION = np_("city_connection[facing=south]")
BLOCK_ENTITIES = set(MACHINES) | {np_("city_connection")}

# --------------------------------------------------------------------------- the chain

H = 5                          # floor, three layers of room, roof
PLOT = (11, 11)
# Each level's footprint in plot cells: (x0, z0, x1, z1). Centred on X, flush with the south edge (z = 10).
FOOTPRINTS = {1: (2, 4, 8, 10), 2: (1, 2, 9, 10), 3: (0, 0, 10, 10)}
DOOR = (4, 6)                  # plot x range of the south doorway, every level

# The fitted cells in plot coordinates (x, z) at layer 1, and the level each first appears in: one row of
# cell, RTG, cell per level, row A (z = 6) at level I, row B (z = 4) at level II, row C (z = 2) at level III.
# Rows never touch, so each RTG feeds only its own two cells.
FITTINGS = [
    (1, 4, 6, CELL), (1, 5, 6, RTG), (1, 6, 6, CELL),
    (2, 4, 4, CELL), (2, 5, 4, RTG), (2, 6, 4, CELL),
    (3, 4, 2, CELL), (3, 5, 2, RTG), (3, 6, 2, CELL),
]

NAMES = {"power_house": "Power House", "grid_office": "Grid Office"}
NUMERALS = {1: "I", 2: "II", 3: "III"}
KINDS = ("power_house", "grid_office")
PRIORITY = {"power_house": 50, "grid_office": 54}
STAGE = {1: "settled", 2: "growing", 3: "thriving"}

# The colony may draw this much energy from one Basic Battery Cell per colony cycle (NeroColonies caps the
# colony's total by its own config). About what one RTG makes in a default cycle of 100 ticks (30 NE/t), so the
# cells refill as fast as they are drawn; at 1,000 NE per call it takes four of NeroColonies' rounds.
CELL_SHARE = 4000

# The Grid Office: where its City Connection stands (plot x, z; layer 1, in the south wall of every level), what the
# colony may draw from it in a cycle, and its morale bonus, by level. NeroColonies' own cap is 200,000 a cycle.
CONNECTION_AT = (3, 10)
OFFICE_SHARE = {1: 50000, 2: 100000, 3: 200000}
OFFICE_MORALE = {1: 1, 2: 2, 3: 3}


class B:
    """A voxel grid of a fixed footprint. Unset cells at or below CLEAR_UP_TO are air, above are holes."""

    def __init__(self, w, d):
        self.w = w
        self.d = d
        self.c = {}

    def inside(self, x, z):
        return 0 <= x < self.w and 0 <= z < self.d

    def set(self, x, y, z, s):
        if not self.inside(x, z) or y < 0 or y >= H:
            raise SystemExit("cell (%d,%d,%d) outside %dx%dx%d" % (x, y, z, self.w, H, self.d))
        self.c[(x, y, z)] = s

    def get(self, x, y, z):
        return self.c.get((x, y, z))

    def fill(self, x0, y0, z0, x1, y1, z1, s):
        for x in rng(x0, x1):
            for y in rng(y0, y1):
                for z in rng(z0, z1):
                    self.set(x, y, z, s)


def house(level):
    """One level of the Power House, in its own coordinates."""
    x0, z0, x1, z1 = FOOTPRINTS[level]
    w, d = x1 - x0 + 1, z1 - z0 + 1
    b = B(w, d)
    b.fill(0, 0, 0, w - 1, 0, d - 1, FLOOR)
    b.fill(0, 1, 0, w - 1, 3, d - 1, AIR)
    # the shell: shielding walls, starsteel corners, a band of shielding glass, a shielding roof
    for x in range(w):
        for z in range(d):
            if x in (0, w - 1) or z in (0, d - 1):
                corner = x in (0, w - 1) and z in (0, d - 1)
                for y in (1, 2, 3):
                    b.set(x, y, z, TRIM if corner else WALL)
                if not corner and y_window(x, z, w, d):
                    b.set(x, 2, z, WINDOW)
            b.set(x, 4, z, ROOF)
    for x in range(w):
        b.set(x, 4, 0, TRIM)
        b.set(x, 4, d - 1, TRIM)
    for z in range(d):
        b.set(0, 4, z, TRIM)
        b.set(w - 1, 4, z, TRIM)
    # the south doorway, two high, three wide
    for px in rng(*DOOR):
        for y in (1, 2):
            b.set(px - x0, y, d - 1, AIR)
    # the fittings of this level and every level below, at their plot cells
    for tier, px, pz, state in FITTINGS:
        if tier <= level:
            if not (x0 < px < x1 and z0 < pz < z1):
                raise SystemExit("level %d: fitting %s at plot %d,%d is not inside the room" % (level, state, px, pz))
            b.set(px - x0, 1, pz - z0, state)
    return b


def office(level):
    """One level of the Grid Office, in its own coordinates: an alloy hall with tall windows, a skylight, and a
    control desk under it."""
    x0, z0, x1, z1 = FOOTPRINTS[level]
    w, d = x1 - x0 + 1, z1 - z0 + 1
    b = B(w, d)
    glass = core("plasma_glass_block")
    b.fill(0, 0, 0, w - 1, 0, d - 1, FLOOR)
    b.fill(0, 1, 0, w - 1, 3, d - 1, AIR)
    b.fill(0, 4, 0, w - 1, 4, d - 1, WALL)
    for x in range(w):
        for z in range(d):
            if x not in (0, w - 1) and z not in (0, d - 1):
                continue
            along = x if z in (0, d - 1) else z
            pillar = along % 2 == 0
            for y in (1, 2, 3):
                b.set(x, y, z, TRIM if pillar else (WINDOW if z != d - 1 or y == 3 else FLOOR))
            b.set(x, 4, z, TRIM)
    mid = w // 2
    # the skylight and, under it, a desk of alloy with a glowing top: wider at every level
    for x in rng(mid - level, mid + level):
        b.set(x, 4, 2, glass)
        b.set(x, 1, 2, glass if x % 2 else FLOOR)
    for px in rng(*DOOR):
        for y in (1, 2):
            b.set(px - x0, y, d - 1, AIR)
    b.set(CONNECTION_AT[0] - x0, 1, CONNECTION_AT[1] - z0, CONNECTION)
    return b


HOUSES = {"power_house": house, "grid_office": office}


def y_window(x, z, w, d):
    """A window every other wall cell, never beside a corner and never in the south wall (the doorway's)."""
    if z == d - 1:
        return False
    if z == 0:
        return 2 <= x <= w - 3 and x % 2 == 0
    return 2 <= z <= d - 3 and z % 2 == 0


# --------------------------------------------------------------------------- materials

def materials_for(level, states, lower_states):
    """The bill. Block entities (RTGs, cells) are priced for what this level adds over the level below, one for
    one: the standing ones are kept, never re-laid. Lights one for one; bulk building blocks at 45 % (rounded
    up), as NeroColonies prices its own. Largest first."""
    counts = {}
    for s in states:
        bid = block_id(s)
        if bid != AIR:
            counts[bid] = counts.get(bid, 0) + 1
    before = {}
    for s in lower_states:
        bid = block_id(s)
        if bid in BLOCK_ENTITIES:
            before[bid] = before.get(bid, 0) + 1
    out = []
    for bid, n in counts.items():
        if bid in BLOCK_ENTITIES:
            cnt = n - before.get(bid, 0)
        elif bid == LIGHT:
            cnt = n
        else:
            cnt = max(1, int(math.ceil(n * 0.45)))
        if cnt > 0:
            out.append((bid, cnt))
    out.sort(key=lambda t: (-t[1], t[0]))
    return [{"item": bid, "count": cnt} for (bid, cnt) in out]


# --------------------------------------------------------------------------- emit

POOL = "#ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789$%&+=-~<>/|!?:;@,'`()[]{}"


def cells(b):
    grid = dict(b.c)
    for x in range(b.w):
        for z in range(b.d):
            for y in range(1, CLEAR_UP_TO + 1):
                grid.setdefault((x, y, z), AIR)
    return grid


def to_doc(kind, level, b, lower_states):
    W, D = b.w, b.d
    grid = cells(b)
    states = sorted(set(grid.values()), key=lambda s: (s != AIR, s))
    palette = {}
    pool = [ch for ch in POOL if ch != "."]
    for s in states:
        palette[s] = "_" if s == AIR else pool.pop(0)
    layers = []
    for y in range(H):
        rows = []
        for z in range(D):
            rows.append("".join(palette[grid[(x, y, z)]] if (x, y, z) in grid else "." for x in range(W)))
        layers.append(rows)
    doc = {"name": "blueprint.neropower.%s_%d" % (kind, level), "category": "industry", "stage": STAGE[level],
           "priority": PRIORITY[kind] + level, "max": 1, "level": level}
    if level < 3:
        doc["upgrade_to"] = "neropower:%s_%d" % (kind, level + 1)
    doc["capacity"] = {"housing": 0, "storage": 0, "jobs": 0}
    doc["palette"] = {ch: s for s, ch in sorted(palette.items(), key=lambda kv: kv[1])}
    doc["layers"] = layers
    doc["materials"] = materials_for(level, grid.values(), lower_states)
    doc["rotate"] = True
    return doc


def dumps(doc):
    lines = ["{"]
    keys = list(doc.keys())
    for i, k in enumerate(keys):
        v = doc[k]
        comma = "," if i < len(keys) - 1 else ""
        if k == "palette":
            lines.append('  "palette": {')
            items = list(v.items())
            for j, (ch, s) in enumerate(items):
                lines.append("    %s: %s%s" % (json.dumps(ch), json.dumps(s), "," if j < len(items) - 1 else ""))
            lines.append("  }" + comma)
        elif k == "layers":
            lines.append('  "layers": [')
            for j, layer in enumerate(v):
                lines.append("    [")
                for r, row in enumerate(layer):
                    lines.append("      %s%s" % (json.dumps(row), "," if r < len(layer) - 1 else ""))
                lines.append("    ]" + ("," if j < len(v) - 1 else ""))
            lines.append("  ]" + comma)
        elif k in ("materials", "machines", "buildings"):
            lines.append('  %s: [' % json.dumps(k))
            for j, m in enumerate(v):
                lines.append("    %s%s" % (json.dumps(m), "," if j < len(v) - 1 else ""))
            lines.append("  ]" + comma)
        else:
            lines.append("  %s: %s%s" % (json.dumps(k), json.dumps(v), comma))
    lines.append("}")
    return "\n".join(lines) + "\n"


# --------------------------------------------------------------------------- the tending file

def tending():
    """The RTG is kept fuelled with Isotope Pellets through a side (the GENERATOR preset takes items on every
    face); it lists no outputs, and its spent pellet stays in the extract-only slot, which the preset does not
    open to any face. The Basic Battery Cells are power sources only: no item lines, so no Engineer touches
    them."""
    return {
        "buildings": ["neropower:power_house_%d" % level for level in (1, 2, 3)],
        "machines": [
            {"block": np_("radioisotope_generator"),
             "fuel": [{"item": np_("isotope_pellet"), "keep": 1, "reserve": 0, "face": "side"}],
             "budget": 4},
            {"block": np_("battery_cell_basic"), "power": {"share": CELL_SHARE}},
        ],
    }


def office_tending(level):
    """The Grid Office's City Connection is a power source; the higher the level, the more it may give."""
    return {"buildings": ["neropower:grid_office_%d" % level],
            "machines": [{"block": np_("city_connection"), "power": {"share": OFFICE_SHARE[level]}}]}


def morale():
    return {"buildings": [{"building": "neropower:grid_office_%d" % level, "bonus": OFFICE_MORALE[level]}
                          for level in (1, 2, 3)]}


def dumps_tending(doc):
    out = ["{", '  "buildings": %s,' % json.dumps(doc["buildings"]), '  "machines": [']
    for j, m in enumerate(doc["machines"]):
        out.append("    {")
        keys = list(m.keys())
        for i, k in enumerate(keys):
            comma = "," if i < len(keys) - 1 else ""
            v = m[k]
            if isinstance(v, list):
                out.append("      %s: [" % json.dumps(k))
                for r, line in enumerate(v):
                    out.append("        %s%s" % (json.dumps(line), "," if r < len(v) - 1 else ""))
                out.append("      ]" + comma)
            else:
                out.append("      %s: %s%s" % (json.dumps(k), json.dumps(v), comma))
        out.append("    }" + ("," if j < len(doc["machines"]) - 1 else ""))
    out.append("  ]")
    out.append("}")
    return "\n".join(out) + "\n"


# --------------------------------------------------------------------------- checks

ALLOWED_NS = (OWN, "nerolandcore", "nerocolonies")
MOD_AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
CORE_BLOCKS = {"nero_alloy_block", "starsteel_block", "plasma_glass_block", "void_crystal_block"}
COLONY_BLOCKS = {"storage_crate"}
LIGHTS = {core("void_crystal_block"): 6, core("plasma_glass_block"): 4}
STAGES = ("settled", "growing", "thriving")
# Only these NeroPower blocks may stand in a colony building: the safe ones (see the module docstring).
SAFE_OWN = {np_("city_connection"), np_("radioisotope_generator"), np_("battery_cell_basic"), np_("shielding_block"),
            np_("shielding_glass")}
MAX_SHARE = 10000000


def grid_of(doc):
    pal = doc["palette"]
    g = {}
    for y, layer in enumerate(doc["layers"]):
        for z, row in enumerate(layer):
            for x, ch in enumerate(row):
                if ch in pal:
                    g[(x, y, z)] = pal[ch]
    return g


def dims(doc):
    L = doc["layers"]
    return len(L[0][0]), len(L[0]), len(L)


def passable(s):
    return s is None or block_id(s) in MOD_AIR


def walk(doc):
    """Cells a walker reaches from the south edge: standing cells with ground below and two clear cells, stepping
    up or down one block."""
    g = grid_of(doc)
    W, D, Hh = dims(doc)

    def stand(x, y, z):
        if not (0 <= x < W and 0 <= z < D) or y < 1:
            return False
        if not passable(g.get((x, y, z))) or not passable(g.get((x, y + 1, z))):
            return False
        below = g.get((x, y - 1, z))
        return below is not None and block_id(below) not in MOD_AIR

    seen = set()
    q = deque()
    for x in range(W):
        if stand(x, 1, D - 1):
            seen.add((x, 1, D - 1))
            q.append((x, 1, D - 1))
    while q:
        x, y, z = q.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for dy in (0, 1, -1):
                n = (x + dx, y + dy, z + dz)
                if n in seen:
                    continue
                if dy == 1 and not passable(g.get((x, y + 2, z))):
                    continue
                if stand(*n):
                    seen.add(n)
                    q.append(n)
    return seen, g


def light_at(lights, x, y, z):
    """Block light at a cell: the brightest light less its Manhattan distance (occlusion ignored; the rooms
    here are open)."""
    best = 0
    for (lx, ly, lz), lv in lights:
        best = max(best, lv - abs(lx - x) - abs(ly - y) - abs(lz - z))
    return best


def dark_cells(doc, seen, g):
    """Walkable cells under a roof whose feet get no block light (hostile mobs spawn only at block light 0)."""
    lights = [(p, LIGHTS[block_id(s)]) for p, s in g.items() if block_id(s) in LIGHTS]
    Hh = len(doc["layers"])
    out = []
    for (x, y, z) in sorted(seen):
        roofed = any(g.get((x, yy, z)) is not None and block_id(g[(x, yy, z)]) not in MOD_AIR
                     for yy in range(y + 2, Hh))
        if roofed and light_at(lights, x, y, z) < 1:
            out.append((x, y, z))
    return out


def light_up(kind, level, b, lower_states):
    """Sets lights into the floor until no roofed walkable cell is dark, each time under the open cell nearest the
    darkest one."""
    for _ in range(200):
        doc = to_doc(kind, level, b, lower_states)
        seen, g = walk(doc)
        dark = dark_cells(doc, seen, g)
        if not dark:
            return doc
        lights = [(p, LIGHTS[block_id(s)]) for p, s in g.items() if block_id(s) in LIGHTS]
        x, y, z = min(dark, key=lambda c: (light_at(lights, *c), c))
        # Into the floor under the nearest open cell (a walker may stand on a machine; never replace one).
        spots = [(abs(fx - x) + abs(fz - z), fx, fz) for fx in range(1, b.w - 1) for fz in range(1, b.d - 1)
                 if b.get(fx, 1, fz) == AIR and b.get(fx, 0, fz) != LIGHT]
        if not spots:
            break
        _, fx, fz = min(spots)
        b.set(fx, 0, fz, LIGHT)
    raise SystemExit("%s_%d: could not light every roofed cell" % (kind, level))


def check(bid, doc, lang, all_docs):
    problems = []
    pal = doc["palette"]
    W, D, Hh = dims(doc)
    if doc.get("stage") not in STAGES:
        problems.append("stage %r (settled, growing or thriving; never founding)" % doc.get("stage"))
    if not doc.get("materials"):
        problems.append("no materials")
    if W > MAX_W or D > MAX_W or Hh > MAX_H:
        problems.append("size %dx%dx%d over %dx%dx%d" % (W, D, Hh, MAX_W, MAX_W, MAX_H))
    for k, s in pal.items():
        if len(k) != 1:
            problems.append("palette key %r" % k)
        b = block_id(s)
        if b in MOD_AIR:
            continue
        nsp, name = b.split(":", 1)
        if nsp not in ALLOWED_NS:
            problems.append("impure block %s" % b)
        elif nsp == OWN and not (os.path.exists(os.path.join(BLOCKSTATES, name + ".json"))
                                 and os.path.exists(os.path.join(ITEMS, name + ".json"))):
            problems.append("unknown NeroPower block or block without an item: %s" % b)
        elif nsp == OWN and b not in SAFE_OWN:
            problems.append("NeroPower block %s is not on the safe list" % b)
        elif nsp == "nerolandcore" and name not in CORE_BLOCKS:
            problems.append("unchecked Neroland Core block %s" % b)
        elif nsp == "nerocolonies" and name not in COLONY_BLOCKS:
            problems.append("unexpected NeroColonies block %s" % b)
    for m in doc.get("materials", []):
        if m["item"].split(":", 1)[0] not in ALLOWED_NS:
            problems.append("impure material %s" % m["item"])
        if m.get("count", 0) <= 0:
            problems.append("material %s with no count" % m["item"])
    up = doc.get("upgrade_to")
    if up:
        if not up.startswith(OWN + ":"):
            problems.append("upgrade_to %s leaves the namespace" % up)
        target = all_docs.get(up.split(":", 1)[1])
        if target is None:
            problems.append("upgrade_to %s missing" % up)
        else:
            tw, td, _ = dims(target)
            if tw < W or td < D:
                problems.append("upgrade_to %s shrinks" % up)
    g = grid_of(doc)
    for x in range(W):
        for z in range(D):
            s = g.get((x, 0, z))
            if s is None or block_id(s) in MOD_AIR:
                problems.append("floor hole at %d,%d" % (x, z))
    for (x, y, z), s in g.items():
        if y == 0 or block_id(s) in MOD_AIR:
            continue
        if not any((g.get(p) is not None and block_id(g[p]) not in MOD_AIR) for p in (
                (x + a, y + b2, z + c2) for a in (-1, 0, 1) for b2 in (-1, 0, 1) for c2 in (-1, 0, 1)
                if (a, b2, c2) != (0, 0, 0))):
            problems.append("%s at %d,%d,%d floats" % (block_id(s), x, y, z))
    if not any(block_id(s) in LIGHTS for s in pal.values()):
        problems.append("no light")
    seen, g = walk(doc)
    dark = dark_cells(doc, seen, g)
    if dark:
        problems.append("%d roofed walkable cells at block light 0, e.g. %d,%d,%d" % ((len(dark),) + dark[0]))
    if not seen:
        problems.append("no south (+Z) entrance")
    for (x, y, z), s in g.items():
        if not (block_id(s).startswith("nerocolonies:") or block_id(s) in BLOCK_ENTITIES):
            continue
        near = any((x + dx, y + dy, z + dz) in seen for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))
                   for dy in (-1, 0, 1))
        if not near:
            problems.append("%s at %d,%d,%d cannot be reached on foot" % (block_id(s), x, y, z))
    # every RTG pushes into at least one cell beside it
    for (x, y, z), s in g.items():
        if block_id(s) == np_("radioisotope_generator"):
            beside = [g.get((x + dx, y, z + dz)) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            if not any(n is not None and block_id(n) == np_("battery_cell_basic") for n in beside):
                problems.append("RTG at %d,%d,%d has no Battery Cell beside it" % (x, y, z))
    if doc["name"] not in lang:
        problems.append("display name %s missing from en_us" % doc["name"])
    return problems


def entity_cells(doc, plot_w, plot_d):
    """Every block-entity cell as (state, plot x, y, plot z): the level centred on X, flush with the south edge."""
    W, D, _ = dims(doc)
    x0, z0 = (plot_w - W) // 2, plot_d - D
    return {(s, x + x0, y, z + z0) for (x, y, z), s in grid_of(doc).items() if block_id(s) in BLOCK_ENTITIES}


def check_chain(docs):
    """A lower level's block-entity cells stand, in the same state, in every higher level (an upgrade never
    replaces a block entity), every Power House level adds more of each machine, and every Grid Office has one
    City Connection with its front to the street."""
    problems = []
    for kind in KINDS:
        pw, pd, _ = dims(docs["%s_3" % kind])
        for lower in (1, 2):
            for upper in range(lower + 1, 4):
                a = entity_cells(docs["%s_%d" % (kind, lower)], pw, pd)
                b = entity_cells(docs["%s_%d" % (kind, upper)], pw, pd)
                if not a <= b:
                    problems.append("%s_%d: block entities move in %s_%d: %s"
                                    % (kind, lower, kind, upper, sorted(a - b)))
    for level in (1, 2, 3):
        doc = docs["power_house_%d" % level]
        counts = {m: sum(1 for s in grid_of(doc).values() if block_id(s) == m) for m in MACHINES}
        for m in MACHINES:
            if counts[m] == 0:
                problems.append("power_house_%d: no %s" % (level, m))
        if level > 1:
            below = docs["power_house_%d" % (level - 1)]
            for m in MACHINES:
                if counts[m] <= sum(1 for s in grid_of(below).values() if block_id(s) == m):
                    problems.append("power_house_%d: no more %s than the level below" % (level, m))
        doc = docs["grid_office_%d" % level]
        found = [p for p, s in grid_of(doc).items() if s == CONNECTION]
        if len(found) != 1 or found[0][2] != dims(doc)[1] - 1:
            problems.append("grid_office_%d: needs one City Connection in the south wall, has %s" % (level, found))
    return problems


def check_tending(doc, docs, expected, blocks):
    problems = []
    named = doc.get("buildings", [])
    if sorted(named) != sorted("neropower:" + b for b in expected):
        problems.append("tending names %s, not %s" % (named, expected))
    for rule in doc.get("machines", []):
        for b in named:
            bdoc = docs.get(b.split(":", 1)[1])
            if bdoc is None or not any(block_id(s) == rule["block"] for s in bdoc["palette"].values()):
                problems.append("tending machine %s is not placed by %s" % (rule["block"], b))
        power = rule.get("power")
        if power is not None:
            share = power.get("share") if isinstance(power, dict) else None
            if not isinstance(share, int) or isinstance(share, bool) or not 1 <= share <= MAX_SHARE:
                problems.append("tending machine %s: power share %r (1 to %d)" % (rule["block"], share, MAX_SHARE))
        if not (rule.get("inputs") or rule.get("fuel") or rule.get("outputs") or power is not None):
            problems.append("tending machine %s has no line and no power" % rule["block"])
    if sorted(r["block"] for r in doc.get("machines", [])) != sorted(blocks):
        problems.append("tending does not cover exactly %s" % (blocks,))
    return problems


def load_lang():
    with open(LANG, encoding="utf-8") as f:
        return json.load(f)


def summary(docs):
    print("%-14s %-8s %-8s %-7s %5s %s" % ("id", "category", "stage", "WxDxH", "bill", "machines"))
    for bid in sorted(docs):
        d = docs[bid]
        W, D, Hh = dims(d)
        g = grid_of(d).values()
        m = ", ".join("%d %s" % (n, k.split(":")[1]) for k, n in
                      ((k, sum(1 for s in g if block_id(s) == k)) for k in sorted(BLOCK_ENTITIES)) if n)
        print("%-14s %-8s %-8s %-7s %5d %s" % (bid, d["category"], d["stage"], "%dx%dx%d" % (W, D, Hh),
                                               sum(x["count"] for x in d["materials"]), m))


def build():
    docs = {}
    for kind in KINDS:
        lower_states = []
        for level in (1, 2, 3):
            doc = light_up(kind, level, HOUSES[kind](level), lower_states)
            docs["%s_%d" % (kind, level)] = doc
            lower_states = list(grid_of(doc).values())
    return docs


def main(argv):
    check_only = "--check" in argv
    docs = build()
    tend = tending()
    texts = {os.path.join(OUT_DIR, bid + ".json"): dumps(doc) for bid, doc in docs.items()}
    texts[os.path.join(TENDING_DIR, "power_house.json")] = dumps_tending(tend)
    for level in (1, 2, 3):
        texts[os.path.join(TENDING_DIR, "grid_office_%d.json" % level)] = dumps_tending(office_tending(level))
    texts[os.path.join(MORALE_DIR, "grid_office.json")] = dumps(morale())
    drift = 0
    if check_only:
        for path, text in sorted(texts.items()):
            if not os.path.exists(path) or open(path, encoding="utf-8").read() != text:
                print("DRIFT %s" % os.path.relpath(path, ROOT))
                drift += 1
        for folder in (OUT_DIR, TENDING_DIR, MORALE_DIR):
            if os.path.isdir(folder):
                for f in sorted(os.listdir(folder)):
                    if f.endswith(".json") and os.path.join(folder, f) not in texts:
                        print("DRIFT %s (no longer generated)" % os.path.relpath(os.path.join(folder, f), ROOT))
                        drift += 1
    else:
        for folder in (OUT_DIR, TENDING_DIR, MORALE_DIR):
            os.makedirs(folder, exist_ok=True)
            for f in os.listdir(folder):
                if f.endswith(".json") and os.path.join(folder, f) not in texts:
                    os.remove(os.path.join(folder, f))
        for path, text in texts.items():
            with open(path, "w", encoding="utf-8", newline="\n") as f:
                f.write(text)
        print("wrote %d blueprints, 4 tending files and 1 morale file" % len(docs))
    for path in texts:
        if os.path.exists(path):
            with open(path, encoding="utf-8") as f:
                json.load(f)
    lang = load_lang()
    names = {"blueprint.neropower.%s_%d" % (kind, level): "%s %s" % (NAMES[kind], NUMERALS[level])
             for kind in KINDS for level in (1, 2, 3)}
    missing = 0
    for k, v in sorted(names.items()):
        if lang.get(k) != v:
            print("LANG en_us needs %s: %s" % (json.dumps(k), json.dumps(v)))
            missing += 1
    summary(docs)
    failed = drift + missing
    for bid in sorted(docs):
        for p in check(bid, docs[bid], lang, docs):
            print("ERROR %s: %s" % (bid, p))
            failed += 1
    tending_problems = check_tending(tend, docs, [b for b in docs if b.startswith("power_house")], MACHINES)
    for level in (1, 2, 3):
        tending_problems += check_tending(office_tending(level), docs, ["grid_office_%d" % level],
                                          (np_("city_connection"),))
    for p in check_chain(docs) + tending_problems:
        print("ERROR %s" % p)
        failed += 1
    print("%d blueprints, 4 tending files, %d problems" % (len(docs), failed))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
