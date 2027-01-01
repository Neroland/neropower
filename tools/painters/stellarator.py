"""Stellarator family (0.16.0): the core, the vessel cage and the coil block of the twisted ring.

A whole ring is drawn by ``StellaratorRenderer`` and its blocks hide themselves. The pictures of its surfaces are
``stellarator_hull`` (dark blue steel, bright trim round the windows), ``stellarator_case`` (the yellow coils), ``stellarator_steel`` (coil
corners and feet) and ``stellarator_plasma``; the renderer only darkens or cools them a little.

``write_models()`` writes the models, block states and item definitions:

    python -B -c "import sys; sys.path.insert(0,'tools'); from painters import stellarator; stellarator.write_models()"
"""
import math

from .grid import _SIDES4, _box, _cinder_bar, _facing, _model, _plain, _write_json
from .kit import (A_DARK, A_LIGHT, GRAPHITE, S, SHIELD, SOCKET, V_ARC, V_DEEP, V_GLOW,
                  V_LIGHT, _mix, flange, frame, louvre, machine_base, new_img, noise_fill, recess, rect, rib,
                  rng_for, save, tell)


def _shade(rgb, v):
    """A colour at a brightness, where 214 is the colour itself."""
    return tuple(min(255, int(c * v / 214.0)) for c in rgb) + (255,)


def _ramp(stops, at):
    """A colour between evenly spaced stops, for a place from 0 to 1."""
    at = max(0.0, min(1.0, at)) * (len(stops) - 1)
    i = min(int(at), len(stops) - 2)
    return tuple(int(a + (b - a) * (at - i)) for a, b in zip(stops[i], stops[i + 1])) + (255,)


HULL = (92, 110, 152)
TRIM = (196, 206, 224)
PAINT = (255, 192, 32)
PAINT_EDGE = (255, 228, 110)
STEEL = (64, 76, 106)
PLASMA = ((62, 14, 150), (128, 28, 222), (226, 44, 206), (255, 112, 196), (255, 226, 246))


def _core():
    """The core: a violet view port with the twisted ring engraved in it, and the controls beside it."""
    img = machine_base("stellarator_core_front")
    px = img.load()
    recess(px, 3, 3, 22, 22)
    frame(px, 2, 2, 23, 23, A_DARK)
    for step in range(220):                                   # the ring from above, pinched five times
        t = math.tau * step / 220.0
        r = 6.6 + 1.5 * math.cos(5 * t)
        x, y = 12.5 + r * math.cos(t), 12.5 + r * math.sin(t)
        px[int(round(x)), int(round(y))] = V_ARC if step % 44 < 30 else V_LIGHT
    for t in range(5):                                        # a bolt between every two pinches
        a = math.tau * (t + 0.5) / 5.0
        px[int(round(12.5 + 2.6 * math.cos(a))), int(round(12.5 + 2.6 * math.sin(a)))] = V_GLOW
    recess(px, 25, 3, 29, 7)                                  # the lamp well, filled by the renderer
    for y in (11, 15, 19):                                    # three gauge slots
        rect(px, 25, y, 29, y + 2, SOCKET)
        rect(px, 25, y + 1, 27, y + 1, SHIELD[1])
    _cinder_bar(px, 3, 25, 28, 28)
    for x in range(5, 28, 4):
        px[x, 26] = A_LIGHT
        px[x, 27] = A_DARK
    save(img, "block", "stellarator_core_front")

    img = machine_base("stellarator_core_side")
    px = img.load()
    flange(px, 9, 9, 22, 22)
    _cinder_bar(px, 2, 25, 29, 28)
    rib(px, 3, 11, 6, 20, 3, vertical=False)
    rib(px, 25, 11, 28, 20, 3, vertical=False)
    save(img, "block", "stellarator_core_side")

    img = machine_base("stellarator_core_top")
    px = img.load()
    flange(px, 9, 9, 22, 22)
    for x in range(3, 9):                                     # the family mark: two crossing strands
        y = 3 + (x - 3)
        px[x, y] = V_LIGHT
        px[x, 11 - y] = V_ARC
    louvre(px, 24, 9, 28, 22)
    tell(px, 26, 4)
    save(img, "block", "stellarator_core_top")


def _vessel():
    """Pale cryostat steel with weld seams; every bar of the cage takes its own strip."""
    img = new_img()
    noise_fill(img, [SHIELD[0], _mix(SHIELD[0], SHIELD[1], 0.4), _mix(SHIELD[0], SHIELD[2], 0.3)],
               rng_for("stellarator_vessel"))
    px = img.load()
    for i in range(S):
        for edge, col in ((0, SHIELD[1]), (1, _mix(SHIELD[1], A_LIGHT, 0.5)), (S - 2, SHIELD[2]), (S - 1, A_DARK)):
            px[i, edge] = col
            px[edge, i] = col
        if i % 8 == 3:
            px[i, 4] = px[4, i] = px[i, S - 5] = px[S - 5, i] = A_DARK
    save(img, "block", "stellarator_vessel")

    img = _plain("stellarator_joint")                         # the corner blocks of the cage
    px = img.load()
    rect(px, 6, 6, 25, 25, GRAPHITE[2])
    frame(px, 5, 5, 26, 26, A_DARK)
    for (x, y) in ((9, 9), (21, 9), (9, 21), (21, 21)):
        rect(px, x, y, x + 1, y + 1, A_LIGHT)
    save(img, "block", "stellarator_joint")


def _coil():
    """Superconducting tape on a graphite former."""
    img = new_img()
    noise_fill(img, GRAPHITE, rng_for("stellarator_coil"))
    px = img.load()
    for y in range(S):
        row = y % 6
        if row < 4:
            col = (V_LIGHT, V_ARC, _mix(V_ARC, V_DEEP, 0.35), _mix(V_ARC, V_DEEP, 0.7))[row]
            for x in range(S):
                px[x, y] = _mix(col, GRAPHITE[2], 0.18) if (x + y // 6 * 5) % 11 == 0 else col
    for x0 in (0, 15, 30):                                    # steel clamps across the tape
        for y in range(S):
            px[x0, y] = A_LIGHT
            px[x0 + 1, y] = A_DARK
    save(img, "block", "stellarator_coil")

    img = _plain("stellarator_coil_cap")
    px = img.load()
    recess(px, 7, 7, 24, 24)
    rect(px, 11, 11, 20, 20, V_DEEP)
    frame(px, 10, 10, 21, 21, V_ARC)
    rect(px, 14, 14, 17, 17, V_LIGHT)
    for (x, y) in ((4, 4), (26, 4), (4, 26), (26, 26)):
        px[x, y] = A_LIGHT
        px[x + 1, y + 1] = A_DARK
    save(img, "block", "stellarator_coil_cap")


def _render_sheets():
    """What the renderer draws a whole ring with."""
    img = new_img()                                           # the bars of a coil: yellow paint with lit edges
    px = img.load()
    rng = rng_for("stellarator_case")
    for y in range(S):
        for x in range(S):
            v = 214 - rng.randrange(10)
            metal = PAINT
            if y in (0, 1, S - 2, S - 1):
                v = 232 if y in (0, S - 2) else 206
                metal = PAINT_EDGE
            elif y in (2, S - 3):
                v = 120
            elif x in (0, 1):
                v = 138 if x == 0 else 240
            elif x in (8, 24) and y in (7, 8, 23, 24):
                v = 110
            px[x, y] = _shade(metal, v)
    save(img, "block", "stellarator_case")

    img = new_img()                                           # coil corners, feet and rail: dark steel, lit edges
    px = img.load()
    rng = rng_for("stellarator_steel")
    for y in range(S):
        for x in range(S):
            edge = min(x % 16, 15 - x % 16, y, S - 1 - y)
            px[x, y] = _shade(STEEL, (290 if edge < 2 else 160 if edge < 4 else 214) - rng.randrange(10))
    save(img, "block", "stellarator_steel")

    # The hull from one coil to the next (across) and once round the tube (down): four rows of windows.
    img = new_img().resize((32, 128))
    px = img.load()
    rng = rng_for("stellarator_hull")
    for y in range(128):
        row = y % 32
        for x in range(32):
            v = 214 - rng.randrange(9)
            metal = HULL
            dx, dy = max(6 - x, x - 25, 0), max(5 - row, row - 26, 0)
            rim = max(dx, dy)
            corner = (x in (6, 7, 24, 25)) + (row in (5, 6, 25, 26))
            if rim == 0 and not (corner == 2 and (x in (6, 25) or row in (5, 26))):
                px[x, y] = (0, 0, 0, 0)
                continue
            if rim <= 1:
                v = 236 if (x < 7 or row < 6) else 176
                metal = TRIM
            elif rim == 2:
                v = 140
            if row == 0:
                v = 132
            elif row == 1:
                v = 250
            if x in (3, 28) and row in (9, 16, 23):
                v = 116
            px[x, y] = _shade(metal, v)
    save(img, "block", "stellarator_hull")

    img = new_img()                                           # bright field lines on a deep violet body
    px = img.load()
    for down in range(S):
        for across in range(S):
            x, y = across // 2 * 2, down // 2 * 2
            slow = math.sin(2 * math.pi * (x + y) / S)
            fine = math.sin(2 * math.pi * (x + 3 * y) / S + slow)
            thin = math.sin(2 * math.pi * (2 * x + 5 * y) / S - 1.4 * slow)
            at = 0.42 + 0.13 * slow + 0.24 * fine + 0.1 * thin
            px[across, down] = _ramp(PLASMA, round(7 * (at + 0.35 * max(0.0, at - 0.62))) / 7.0)
    save(img, "block", "stellarator_plasma")


def paint():
    _core()
    _vessel()
    _coil()
    _render_sheets()


SHEET = [
    {"id": "stellarator_core", "block": True,
     "faces": ["stellarator_core_front", "stellarator_core_side", "stellarator_core_top"]},
    {"id": "stellarator_vessel", "block": True, "faces": ["stellarator_vessel", "stellarator_joint"]},
    {"id": "stellarator_coil", "block": True, "faces": ["stellarator_coil", "stellarator_coil_cap"]},
]
AUDIT = {"allow_lime": False, "allow_charge": False}


# ---------------------------------------------------------------- models

def core_model():
    """A heavy foot and head with a waist between them; the front plate stands proud of the waist."""
    side = {**{f: "side" for f in _SIDES4}, "up": "top", "down": "top"}
    front = {**side, "north": "front"}
    return [
        _box((0, 0, 0), (16, 3, 16), front, cull=("down", "north", "south", "west", "east"), name="foot"),
        _box((0, 13, 0), (16, 16, 16), front, cull=("up", "north", "south", "west", "east"), name="head"),
        _box((0, 3, 0), (16, 13, 2), front, cull=("north", "west", "east"), name="front plate"),
        _box((1, 3, 2), (15, 13, 15), side, name="waist"),
        _box((4, 4, 15), (12, 12, 16), side, cull=("south",), name="back port"),
        _box((0, 4, 4), (1, 12, 12), side, cull=("west",), name="west port"),
        _box((15, 4, 4), (16, 12, 12), side, cull=("east",), name="east port"),
    ]


def vessel_model():
    """A cage: eight corner joints and twelve bars, open everywhere else so the plasma can be seen."""
    out = []
    for x in (0, 13):
        for y in (0, 13):
            for z in (0, 13):
                cull = ("west" if x == 0 else "east", "down" if y == 0 else "up", "north" if z == 0 else "south")
                out.append(_box((x, y, z), (x + 3, y + 3, z + 3), "joint", cull=cull,
                                uv={f: [2, 2, 14, 14] for f in ("down", "up", "north", "south", "west", "east")}))
    for a in (0.5, 13.5):
        for b in (0.5, 13.5):
            out.append(_box((3, a, b), (13, a + 2, b + 2), {f: "steel" for f in ("down", "up", "north", "south")}))
            out.append(_box((a, 3, b), (a + 2, 13, b + 2), {f: "steel" for f in _SIDES4}))
            out.append(_box((a, b, 3), (a + 2, b + 2, 13), {f: "steel" for f in ("down", "up", "west", "east")}))
    return out


def coil_model():
    """A wound core with capped ends on all six faces: three crossing blocks, so no edge is sharp."""
    return [
        _box((3, 3, 3), (13, 13, 13), "wind", name="winding"),
        _box((5, 1, 5), (11, 15, 11), {**{f: "wind" for f in _SIDES4}, "up": "cap", "down": "cap"}, name="upright"),
        _box((1, 5, 5), (15, 11, 11), {"up": "wind", "down": "wind", "north": "wind", "south": "wind",
                                       "west": "cap", "east": "cap"}, name="across"),
        _box((5, 5, 1), (11, 11, 15), {"up": "wind", "down": "wind", "west": "wind", "east": "wind",
                                       "north": "cap", "south": "cap"}, name="along"),
    ]


def write_models():
    ns = "neropower:block/"
    core = _model({"particle": ns + "stellarator_core_side", "front": ns + "stellarator_core_front",
                   "side": ns + "stellarator_core_side", "top": ns + "stellarator_core_top"}, core_model())
    _write_json("models/block/stellarator_core.json", core)
    _write_json("blockstates/stellarator_core.json", {"variants": _facing(ns + "stellarator_core")})
    _write_json("models/block/stellarator_vessel.json", _model({
        "particle": ns + "stellarator_vessel", "steel": ns + "stellarator_vessel",
        "joint": ns + "stellarator_joint"}, vessel_model()))
    _write_json("models/block/stellarator_vessel_hidden.json", {"textures": {"particle": ns + "stellarator_vessel"}})
    _write_json("blockstates/stellarator_vessel.json", {"variants": {
        "ring=%d" % n: {"model": ns + "stellarator_vessel" + ("_hidden" if n else "")} for n in range(3)}})
    _write_json("models/block/stellarator_coil.json", _model({
        "particle": ns + "stellarator_coil", "wind": ns + "stellarator_coil",
        "cap": ns + "stellarator_coil_cap"}, coil_model()))
    _write_json("models/block/stellarator_coil_hidden.json", {"textures": {"particle": ns + "stellarator_coil"}})
    _write_json("blockstates/stellarator_coil.json", {"variants": {
        "ring=%d" % n: {"model": ns + "stellarator_coil" + ("_hidden" if n else "")} for n in range(3)}})
    for block in ("stellarator_core", "stellarator_vessel", "stellarator_coil"):
        _write_json("models/item/%s.json" % block, {"parent": ns + block})
        _write_json("items/%s.json" % block, {"model": {"type": "minecraft:model", "model": ns + block}})
