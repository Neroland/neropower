"""City family: the 0.16.0 power grid. Substation, transformer, feeder, board, meter, backup starter,
field booster, street main, street lamp and city connection.

None of these has a renderer for its lamp (the Grid Board draws only figures), so the lamp is a small element
textured per ``status`` with one of the ``city_lamp_*`` sheets, and a front may have a working and a tripped sheet.

``write_models()`` writes the models, block states and item definitions:

    python -B -c "import sys; sys.path.insert(0,'tools'); from painters import city; city.write_models()"
"""
from .grid import _SIDES4, _box, _cinder_bar, _facing, _model, _plain, _tex, _write_json
from .kit import (ALLOY, A_DARK, A_LIGHT, CINDER, GRAPHITE, HAZ_K, HAZ_Y, P_AMBER, P_EMBER, P_GLOW, P_HOT, R_ALARM,
                  S, SOCKET, TRIP_W, _mix, family_mark, flange, frame, haz_band, line, louvre,
                  machine_base, new_img, noise_fill, plate_stack, recess, rect, rib, rng_for, save, tell)

STATUS = ("idle", "working", "starved", "tripped")
CERAMIC = [(150, 104, 82, 255), (118, 76, 60, 255), (190, 142, 116, 255)]
GLASS = [(206, 190, 150, 255), (176, 158, 118, 255), (236, 224, 190, 255)]


def _lamps():
    """The four lamp sheets: dark, lit, half lit, red with a white bar (reads without colour)."""
    for name, base, core in (("idle", (30, 34, 38, 255), (48, 54, 60, 255)), ("working", P_HOT, P_GLOW),
                             ("starved", P_EMBER, P_AMBER), ("tripped", R_ALARM, TRIP_W)):
        img = new_img()
        px = img.load()
        rect(px, 0, 0, S - 1, S - 1, base)
        if name == "tripped":
            rect(px, 4, 12, 27, 19, core)
        elif name == "starved":
            for y in range(S):
                for x in range(S):
                    if x + y < S:
                        px[x, y] = core
        else:
            rect(px, 8, 8, 23, 23, core)
        save(img, "block", "city_lamp_" + name)


def _copper():
    """Bus copper with joints every eight texels; the connectors of every city block are cut from it."""
    img = new_img()
    noise_fill(img, [CINDER[0], _mix(CINDER[0], CINDER[1], 0.25), _mix(CINDER[0], CINDER[2], 0.25)], rng_for("city_copper"))
    px = img.load()
    for x in range(S):
        for y in (0, 8, 16, 24):
            px[x, y] = CINDER[2]
            px[x, y + 7] = CINDER[1]
    for x in range(3, S, 8):
        for y in range(4, S, 8):
            px[x, y] = A_LIGHT
            px[x, y + 1] = A_DARK
    save(img, "block", "city_copper")


def _ceramic():
    """Ribbed insulator ceramic."""
    img = new_img()
    px = img.load()
    for y in range(S):
        col = (CERAMIC[2], CERAMIC[0], CERAMIC[1], _mix(CERAMIC[1], A_DARK, 0.5))[y % 4]
        rect(px, 0, y, S - 1, y, col)
    save(img, "block", "city_insulator")


# ---------------------------------------------------------------- Substation

def _substation():
    for name in ("", "_working", "_tripped"):                # the mimic diagram of the grid
        img = machine_base("substation_front")
        px = img.load()
        rect(px, 3, 3, 28, 17, SOCKET)
        frame(px, 2, 2, 29, 18, A_DARK)
        lit = {"": ALLOY[2], "_working": P_HOT, "_tripped": P_EMBER}[name]
        line(px, 6, 5, 25, 5, lit)                           # the bus
        line(px, 6, 6, 25, 6, _mix(lit, SOCKET, 0.45))
        for i, x in enumerate((7, 12, 17, 22)):              # four branches with their switches
            on = name == "_working" and i != 3
            line(px, x, 7, x, 14, P_HOT if on else ALLOY[2])
            rect(px, x - 1, 9, x + 2, 11, P_GLOW if on else ALLOY[0])
            frame(px, x - 1, 9, x + 2, 11, P_AMBER if on else ALLOY[3])
            px[x - 1, 15] = px[x, 15] = px[x + 1, 15] = P_AMBER if on else ALLOY[2]
        if name == "_tripped":                               # a struck-through bus
            for i in range(7):
                px[12 + i, 2 + i] = R_ALARM
                px[18 - i, 2 + i] = R_ALARM
        for x in (4, 12, 20):                                # cabinet doors under the desk
            recess(px, x, 21, x + 6, 28, ALLOY[0])
            px[x + 5, 24] = A_LIGHT
        tell(px, 28, 24, vertical=True)
        save(img, "block", "substation_front" + name)
    img = machine_base("substation_side")
    px = img.load()
    louvre(px, 7, 6, 24, 14)
    _cinder_bar(px, 2, 22, 29, 25)
    save(img, "block", "substation_side")
    img = machine_base("substation_top")
    px = img.load()
    family_mark(px, "grid")
    for x in (8, 23):
        flange(px, x - 4, 12, x + 3, 19, bolts=False)
    save(img, "block", "substation_top")
    img = _plain("substation_desk")                          # keys and two dials
    px = img.load()
    for y in (6, 11, 16):
        for x in range(5, 18, 4):
            rect(px, x, y, x + 2, y + 2, ALLOY[3])
            px[x, y] = A_LIGHT
            px[x + 2, y + 2] = A_DARK
    for y in (7, 15):
        rect(px, 21, y, 26, y + 4, SOCKET)
        line(px, 23, y + 3, 25, y + 1, P_HOT)
    save(img, "block", "substation_desk")


def substation_model(lamp):
    f, s, t, d = "front", "side", "top", "desk"
    return [
        _box((0, 0, 5), (16, 15, 16), {"north": f, "south": s, "west": s, "east": s, "up": t, "down": t},
             cull=("down", "south", "west", "east"), uv={"north": [0, 1, 16, 16]}),
        _box((1, 0, 2), (15, 6, 5), {"north": s, "west": s, "east": s, "up": d, "down": t}, cull=("down",),
             uv={"north": _tex(4, 2, 28, 14)}),                              # desk pedestal
        _box((0, 6, 0), (16, 7, 5), {"north": "copper", "south": s, "west": s, "east": s, "up": d, "down": s},
             cull=("west", "east"), uv={"up": [0, 1, 16, 10], "north": _tex(0, 0, 32, 2)}),
        _box((2, 15, 8), (6, 16, 12), "copper", cull=("up",)),
        _box((10, 15, 8), (14, 16, 12), "copper", cull=("up",)),
        _box((13, 7, 2), (15, 9, 4), "lamp", name="status_socket"),
    ]


# ---------------------------------------------------------------- Transformer

def _transformer():
    img = machine_base("substation_transformer_side")        # the tank behind the radiator fins
    px = img.load()
    rib(px, 4, 5, 27, 25, 6)
    haz_band(px, 27, 29)
    save(img, "block", "substation_transformer_side")
    img = machine_base("substation_transformer_front")
    px = img.load()
    rect(px, 9, 6, 22, 16, HAZ_Y)                            # the high voltage plate
    frame(px, 9, 6, 22, 16, HAZ_K)
    for x, y in ((17, 8), (16, 9), (15, 10), (14, 11), (15, 11), (16, 11), (17, 11), (16, 12), (15, 13), (14, 14)):
        px[x, y] = HAZ_K
        px[x - 1, y] = HAZ_K
    rect(px, 12, 20, 19, 25, SOCKET)                         # oil gauge
    rect(px, 13, 22, 18, 24, P_AMBER)
    rect(px, 13, 22, 18, 22, P_HOT)
    frame(px, 11, 19, 20, 26, A_LIGHT)
    save(img, "block", "substation_transformer_front")
    img = machine_base("substation_transformer_top")
    px = img.load()
    family_mark(px, "grid")
    for x, y in ((8, 21), (23, 21), (16, 9)):
        flange(px, x - 4, y - 4, x + 3, y + 3, bolts=False)
    save(img, "block", "substation_transformer_top")


def transformer_model():
    f, s, t = "front", "side", "top"
    els = [_box((2, 0, 2), (14, 10, 14), {"north": f, "south": f, "west": s, "east": s, "up": t, "down": t},
                cull=("down",))]
    for z in (2.5, 5, 7.5, 10, 12.5):                        # radiator fins on both flanks
        for x0, x1, face in ((0, 2, "west"), (14, 16, "east")):
            els.append(_box((x0, 1, z), (x1, 9, z + 1), s, cull=(face,),
                            uv={k: _tex(6, 6, 10, 22) for k in _SIDES4}))
    for x, z in ((4, 10.5), (12, 10.5), (8, 4.5)):           # three ceramic bushings, copper caps
        els.append(_box((x - 1, 10, z - 1), (x + 1, 15, z + 1), "insulator"))
        els.append(_box((x - 1.5, 11, z - 1.5), (x + 1.5, 12, z + 1.5), "insulator"))
        els.append(_box((x - 1.5, 13, z - 1.5), (x + 1.5, 14, z + 1.5), "insulator"))
        els.append(_box((x - 0.5, 15, z - 0.5), (x + 0.5, 16, z + 0.5), "copper", cull=("up",)))
    return els


# ---------------------------------------------------------------- Feeder

def _feeder():
    for name in ("", "_working", "_tripped"):
        img = machine_base("grid_feeder_front")
        px = img.load()
        rect(px, 5, 3, 26, 9, (214, 206, 186, 255))          # the district's name plate
        frame(px, 4, 2, 27, 10, A_DARK)
        for x0, x1, y in ((7, 20, 5), (7, 15, 7)):
            line(px, x0, y, x1, y, (70, 66, 58, 255))
        for i, x in enumerate((5, 13, 21)):                  # three cable glands
            on = name == "_working"
            flange(px, x, 20, x + 6, 26, bore=P_HOT if on else SOCKET, bolts=False)
            if on:
                px[x + 3, 23] = P_GLOW
        recess(px, 8, 13, 23, 17)                            # the knife switch, thrown or open
        if name == "_tripped":
            line(px, 9, 16, 15, 13, CINDER[2])
            rect(px, 20, 14, 22, 16, R_ALARM)
        else:
            rect(px, 9, 15, 22, 16, CINDER[0])
            line(px, 9, 14, 22, 14, CINDER[2])
        save(img, "block", "grid_feeder_front" + name)
    img = machine_base("grid_feeder_side")
    px = img.load()
    for y in (8, 15, 22):
        _cinder_bar(px, 2, y, 29, y + 2)
    tell(px, 15, 28)
    save(img, "block", "grid_feeder_side")
    img = machine_base("grid_feeder_top")
    px = img.load()
    family_mark(px, "grid")
    for x in (8, 15, 22):                                    # three arrows toward the front
        line(px, x, 13, x, 26, CINDER[0])
        for i in range(3):
            px[x - i, 13 + i] = CINDER[2]
            px[x + i, 13 + i] = CINDER[2]
    save(img, "block", "grid_feeder_top")


def feeder_model(lamp):
    f, s, t = "front", "side", "top"
    els = [
        _box((1, 0, 2), (15, 13, 16), {"north": f, "south": s, "west": s, "east": s, "up": t, "down": t},
             cull=("down", "south"), uv={"north": [1, 2, 15, 15]}),
        _box((0, 13, 1), (16, 14, 16), {"north": "copper", "south": s, "west": s, "east": s, "up": t, "down": s},
             cull=("south", "west", "east"), uv={"north": _tex(0, 0, 32, 2)}),               # rain hood
    ]
    for x in (2.5, 6.5, 10.5):                               # the glands stand out as sockets
        els.append(_box((x + 0.25, 2.5, 0.5), (x + 2.75, 5, 2), "copper"))
    els.append(_box((12.5, 10.5, 1.5), (14.5, 12.5, 2), "lamp", name="status_socket"))
    return els


# ---------------------------------------------------------------- Grid Board

def _board():
    img = _plain("grid_board_frame")
    px = img.load()
    for p in (3, 28):
        for q in (3, 28):
            px[p, q] = A_LIGHT
    _cinder_bar(px, 8, 1, 23, 3)
    tell(px, 27, 29)
    save(img, "block", "grid_board_frame")
    img = new_img()                                          # the dark glass the figures glow on
    px = img.load()
    rect(px, 0, 0, S - 1, S - 1, SOCKET)
    for y in range(0, S, 2):
        for x in range(y // 2 % 2, S, 4):
            px[x, y] = _mix(SOCKET, ALLOY[0], 0.35)
    for x in range(4, 28):
        px[x, 14] = _mix(SOCKET, ALLOY[1], 0.8)
    save(img, "block", "grid_board_screen")


def board_model():
    z, c = "frame", "screen"
    return [
        _box((0, 0, 14), (16, 16, 16), {"north": c, "south": z, "west": z, "east": z, "up": z, "down": z},
             cull=("south", "west", "east", "up", "down")),
        _box((0, 15, 13), (16, 16, 14), z, cull=("west", "east", "up")),
        _box((0, 0, 13), (16, 1, 14), z, cull=("west", "east", "down")),
        _box((0, 1, 13), (1, 15, 14), z, cull=("west",)),
        _box((15, 1, 13), (16, 15, 14), z, cull=("east",)),
    ]


# ---------------------------------------------------------------- Power Meter

def _meter():
    for name in ("", "_working", "_tripped"):
        img = new_img()                                      # the drum seen through its glass
        noise_fill(img, GLASS, rng_for("power_meter_drum"))
        px = img.load()
        rect(px, 0, 0, S - 1, 1, GLASS[2])
        rect(px, 0, 6, S - 1, 15, (226, 220, 204, 255))
        for i in range(5):                                   # five counter wheels
            x = 1 + i * 6
            rect(px, x, 7, x + 4, 14, (34, 32, 30, 255))
            line(px, x + 1, 9, x + 3, 9, TRIP_W)
            line(px, x + 3 if i % 2 else x + 1, 9, x + 2, 12, TRIP_W)
        disc = {"": ALLOY[3], "_working": P_HOT, "_tripped": R_ALARM}[name]
        rect(px, 0, 20, S - 1, 22, disc)                     # the spinning disc
        for x in range(0, S, 8):
            rect(px, x, 20, x + 1, 22, _mix(disc, A_DARK, 0.6))
        rect(px, 0, 28, S - 1, S - 1, GLASS[1])
        save(img, "block", "power_meter_drum" + name)
    img = machine_base("power_meter_side")
    px = img.load()
    for y in (19, 24):
        line(px, 4, y, 27, y, A_DARK)
        line(px, 4, y + 1, 27, y + 1, A_LIGHT)
    tell(px, 15, 28)
    save(img, "block", "power_meter_side")
    img = machine_base("power_meter_top")
    px = img.load()
    rect(px, 11, 11, 20, 20, SOCKET)
    frame(px, 10, 10, 21, 21, A_LIGHT)
    line(px, 15, 16, 19, 12, P_HOT)
    save(img, "block", "power_meter_top")


def meter_model(lamp):
    s, t = "side", "top"
    return [
        _box((2, 0, 3), (14, 6, 13), {"north": s, "south": s, "west": s, "east": s, "up": t, "down": t},
             cull=("down",), uv={k: [2, 9, 14, 15] for k in _SIDES4}),
        _box((5, 1, 0), (11, 5, 3), "copper", cull=("north",)),             # the line: out in front
        _box((5, 1, 13), (11, 5, 16), "copper", cull=("south",)),           # in at the back
        _box((4, 6, 4), (12, 13, 12), {"north": "drum", "south": "drum", "west": "drum", "east": "drum"},
             uv={k: [0, 0, 16, 16] for k in _SIDES4}),
        _box((3.5, 13, 3.5), (12.5, 14, 12.5), {"north": s, "south": s, "west": s, "east": s, "up": t, "down": s}),
        _box((6, 14, 7.5), (10, 15, 8.5), s),                                # carrying handle
        _box((12, 3, 2.5), (13.5, 4.5, 3), "lamp", name="status_socket"),
    ]


# ---------------------------------------------------------------- Backup Starter

def _starter():
    img = machine_base("backup_starter_front")
    px = img.load()
    haz_band(px, 3, 6)
    recess(px, 5, 10, 14, 19, GRAPHITE[1])                   # the key switch
    rect(px, 9, 12, 10, 17, HAZ_Y)
    for i, h in enumerate((4, 7, 9)):                        # three steps up: the generators come on
        rect(px, 19 + i * 3, 19 - h, 20 + i * 3, 19, P_AMBER)
        px[19 + i * 3, 19 - h] = P_HOT
    for x in (6, 12, 18, 24):
        rect(px, x, 24, x + 2, 26, CINDER[0])
        px[x, 24] = CINDER[2]
    save(img, "block", "backup_starter_front")
    img = machine_base("backup_starter_side")
    px = img.load()
    plate_stack(px, 5, 8, 26, 22)
    tell(px, 15, 28)
    save(img, "block", "backup_starter_side")
    img = machine_base("backup_starter_top")
    px = img.load()
    family_mark(px, "grid")
    recess(px, 9, 11, 22, 24)
    save(img, "block", "backup_starter_top")
    img = new_img()                                          # the flywheel: graphite, a yellow rim
    noise_fill(img, GRAPHITE, rng_for("backup_starter_wheel"))
    px = img.load()
    frame(px, 0, 0, S - 1, S - 1, HAZ_Y)
    frame(px, 1, 1, S - 2, S - 2, _mix(HAZ_Y, HAZ_K, 0.35))
    for i in range(4, S - 4):
        for q in (i, S - 1 - i):
            px[i, q] = px[min(S - 1, i + 1), q] = A_LIGHT
    rect(px, 13, 13, 18, 18, CINDER[0])
    frame(px, 13, 13, 18, 18, CINDER[2])
    save(img, "block", "backup_starter_wheel")


def starter_model(lamp):
    f, s, t, w = "front", "side", "top", "wheel"
    return [
        _box((1, 0, 3), (11, 12, 16), {"north": f, "south": s, "west": s, "east": s, "up": t, "down": t},
             cull=("down", "south"), uv={"north": [0, 0, 16, 16]}),
        _box((11, 0, 6), (15, 3, 15), s, cull=("down",)),                    # wheel cradle
        _box((12, 2, 5), (14, 12, 15), {"west": w, "east": w, "up": "copper", "down": "copper", "north": "copper",
                                         "south": "copper"}, uv={"west": [0, 0, 16, 16], "east": [0, 0, 16, 16]}),
        _box((11, 6, 9), (15.5, 8, 11), "copper"),                           # its shaft
        _box((3, 12, 7), (4, 15, 8), "copper"),                              # battery terminals
        _box((8, 12, 7), (9, 15, 8), "copper"),
        _box((2.5, 14, 6.5), (9.5, 15, 8.5), "insulator"),
        _box((8.5, 9.5, 2.5), (10.5, 11.5, 3), "lamp", name="status_socket"),
    ]


# ---------------------------------------------------------------- Field Booster

def _booster():
    img = machine_base("field_booster_base")
    px = img.load()
    for x0 in (9, 16):                                       # double chevron: twice as fast
        for k in range(5):
            px[x0 + 4 - k, 23 - k] = px[x0 + 5 - k, 23 - k] = P_HOT
            px[x0 + 4 - k, 23 + k] = px[x0 + 5 - k, 23 + k] = P_HOT
    tell(px, 26, 27, vertical=True)
    save(img, "block", "field_booster_base")
    img = machine_base("field_booster_top")
    px = img.load()
    family_mark(px, "grid")
    flange(px, 9, 9, 22, 22)
    save(img, "block", "field_booster_top")
    for name in ("", "_working", "_tripped"):                # the field rings
        img = new_img()
        px = img.load()
        mid = {"": ALLOY[3], "_working": P_HOT, "_tripped": P_EMBER}[name]
        rows = (_mix(mid, A_LIGHT, 0.4), mid, _mix(mid, P_GLOW, 0.7) if name == "_working" else mid,
                _mix(mid, A_DARK, 0.45))
        for y in range(S):
            for x in range(S):
                px[x, y] = rows[y % 4] if x % 8 else A_DARK
        save(img, "block", "field_booster_ring" + name)


def booster_model(lamp):
    b, t, r = "base", "top", "ring"
    els = [
        _box((1, 0, 1), (15, 4, 15), {"north": b, "south": b, "west": b, "east": b, "up": t, "down": t},
             cull=("down",), uv={k: [1, 9, 15, 15] for k in _SIDES4}),
        _box((6.5, 4, 6.5), (9.5, 15, 9.5), "insulator"),
        _box((7, 15, 7), (9, 16, 9), "copper", cull=("up",)),
    ]
    for half, y in ((6, 5), (5, 8), (4, 11), (2.75, 13.5)):  # four rings, smaller toward the top
        lo, hi = 8 - half, 8 + half
        els.append(_box((lo, y, lo), (hi, y + 1.25, lo + 1.25), r))
        els.append(_box((lo, y, hi - 1.25), (hi, y + 1.25, hi), r))
        els.append(_box((lo, y, lo + 1.25), (lo + 1.25, y + 1.25, hi - 1.25), r))
        els.append(_box((hi - 1.25, y, lo + 1.25), (hi, y + 1.25, hi - 1.25), r))
    for y in (5.25, 8.25, 11.25):                            # spokes
        els.append(_box((3, y, 7.5), (13, y + 0.75, 8.5), "copper"))
    els.append(_box((12, 1.5, 0.5), (14, 3.5, 1), "lamp", name="status_socket"))
    return els


# ---------------------------------------------------------------- Street Main and Street Lamp

def _street():
    for name in ("", "_working"):
        img = machine_base("street_main_front")
        px = img.load()
        rect(px, 8, 6, 23, 22, GRAPHITE[0])                  # the street: three lamps along a line
        frame(px, 7, 5, 24, 23, A_LIGHT)
        line(px, 10, 20, 21, 20, ALLOY[3])
        for x in (11, 15, 19):
            line(px, x, 12, x, 19, ALLOY[3])
            rect(px, x, 9, x + 1, 11, P_GLOW if name else ALLOY[2])
            if name:
                px[x - 1, 10] = px[x + 2, 10] = P_AMBER
        rect(px, 23, 26, 25, 27, A_LIGHT)                    # door handle
        save(img, "block", "street_main_front" + name)
    img = machine_base("street_main_side")
    px = img.load()
    louvre(px, 9, 7, 22, 12)
    _cinder_bar(px, 2, 24, 29, 26)
    tell(px, 15, 29)
    save(img, "block", "street_main_side")
    img = new_img()                                          # cast iron post: fluted
    px = img.load()
    for y in range(S):
        for x in range(S):
            px[x, y] = (GRAPHITE[2], GRAPHITE[1], GRAPHITE[0], GRAPHITE[1])[x % 4]
    for y in (0, 15, 16, 31):
        rect(px, 0, y, S - 1, y, CINDER[1] if y in (15, 31) else CINDER[0])
    save(img, "block", "street_lamp_post")
    img = _plain("street_lamp_cap")
    px = img.load()
    _cinder_bar(px, 0, 28, S - 1, 30)
    save(img, "block", "street_lamp_cap")
    for level, (edge, core) in enumerate(((ALLOY[0], ALLOY[1]), (P_EMBER, P_AMBER), (P_AMBER, P_HOT), (P_HOT, P_GLOW))):
        img = new_img()                                      # lantern glass: dark, low, dimmed, full
        px = img.load()
        rect(px, 0, 0, S - 1, S - 1, edge)
        rect(px, 6, 4, 25, 27, _mix(edge, core, 0.6))
        rect(px, 10, 8, 21, 23, core)
        for i in (0, 1, 15, 16, 30, 31):
            rect(px, i, 0, i, S - 1, GRAPHITE[1])
        rect(px, 0, 0, S - 1, 1, GRAPHITE[2])
        rect(px, 0, 30, S - 1, 31, GRAPHITE[0])
        save(img, "block", "street_lamp_glass_%d" % level)


def street_main_model(lamp):
    f, s, t = "front", "side", "cap"
    return [
        _box((2, 0, 3), (14, 2, 13), t, cull=("down",)),                     # plinth
        _box((3, 2, 4), (13, 13, 12), {"north": f, "south": s, "west": s, "east": s, "up": t, "down": t},
             uv={"north": [1, 1, 15, 15]}),
        _box((2, 13, 3), (14, 14, 13), t),                                   # stepped cap with a small lantern
        _box((4, 14, 5), (12, 15, 11), t),
        _box((7, 15, 7), (9, 16, 9), "lamp", cull=("up",), name="status_socket"),
        _box((2, 3, 6), (3, 12, 7), "copper"),                               # conduits up one flank
        _box((2, 3, 9), (3, 12, 10), "copper"),
    ]


def lamp_post_model():
    p = "post"
    return [_box((6.5, 0, 6.5), (9.5, 16, 9.5), p, cull=("up", "down"), uv={k: _tex(0, 0, 6, 32) for k in _SIDES4}),
            _box((6, 7, 6), (10, 8, 10), p, uv={k: _tex(0, 15, 8, 17) for k in _SIDES4})]


def lamp_top_model():
    p, g, c = "post", "glass", "cap"
    els = [
        _box((6.5, 0, 6.5), (9.5, 4, 9.5), p, cull=("down",), uv={k: _tex(0, 0, 6, 8) for k in _SIDES4}),
        _box((5, 4, 5), (11, 5, 11), c),
        _box((4.5, 5, 4.5), (11.5, 12, 11.5), g, uv={k: [0, 0, 16, 16] for k in _SIDES4}),
        _box((3, 12, 3), (13, 13, 13), c),
        _box((5, 13, 5), (11, 14.5, 11), c),
        _box((7.25, 14.5, 7.25), (8.75, 16, 8.75), "copper"),
    ]
    for x, z in ((4, 4), (11, 4), (4, 11), (11, 11)):        # corner bars round the glass
        els.append(_box((x, 5, z), (x + 1, 12, z + 1), p, uv={k: _tex(0, 2, 2, 14) for k in _SIDES4}))
    return els


# ---------------------------------------------------------------- City Connection

def _connection():
    for name in ("", "_working"):
        img = machine_base("city_connection_front")
        px = img.load()
        rect(px, 4, 4, 27, 20, SOCKET)                       # a skyline whose windows light up
        frame(px, 3, 3, 28, 21, CINDER[0])
        win = P_HOT if name else ALLOY[1]
        for x0, x1, top in ((5, 9, 12), (11, 15, 7), (17, 20, 10), (22, 26, 14)):
            rect(px, x0, top, x1, 20, ALLOY[2])
            for y in range(top + 2, 20, 3):
                for x in range(x0 + 1, x1, 2):
                    px[x, y] = win if (x * 3 + y) % 4 else _mix(win, SOCKET, 0.6)
        haz_band(px, 25, 28)
        save(img, "block", "city_connection_front" + name)
    img = machine_base("city_connection_side")
    px = img.load()
    for x in (6, 13, 20):
        rect(px, x, 4, x + 4, 24, CINDER[0])
        line(px, x, 4, x, 24, CINDER[2])
        line(px, x + 4, 4, x + 4, 24, CINDER[1])
    for y in (8, 20):
        rect(px, 4, y, 26, y + 1, ALLOY[3])
    tell(px, 15, 28)
    save(img, "block", "city_connection_side")
    img = machine_base("city_connection_top")
    px = img.load()
    family_mark(px, "grid")
    rect(px, 9, 9, 22, 22, CINDER[1])
    frame(px, 9, 9, 22, 22, CINDER[2])
    rect(px, 12, 12, 19, 19, SOCKET)
    save(img, "block", "city_connection_top")


def connection_model(lamp):
    f, s, t = "front", "side", "top"
    els = [
        _box((1, 0, 1), (15, 11, 15), {"north": f, "south": s, "west": s, "east": s, "up": t, "down": t},
             cull=("down",), uv={"north": [1, 1, 15, 15]}),
        _box((5, 11, 5), (11, 13, 11), "insulator"),
        _box((4, 13, 4), (12, 16, 12), {"north": "copper", "south": "copper", "west": "copper", "east": "copper",
                                         "up": t, "down": "copper"}, cull=("up",)),
    ]
    for x, z in ((0, 0), (14, 0), (0, 14), (14, 14)):        # corner posts
        els.append(_box((x, 0, z), (x + 2, 12, z + 2), t, cull=("down",)))
    els.append(_box((7, 9.75, 0.5), (9, 10.75, 1), "lamp", name="status_socket"))
    return els


def paint():
    _lamps()
    _copper()
    _ceramic()
    _substation()
    _transformer()
    _feeder()
    _board()
    _meter()
    _starter()
    _booster()
    _street()
    _connection()


SHEET = [
    {"id": "substation", "block": True, "faces": ["substation_side", "substation_top", "substation_desk"],
     "states": ["substation_front", "substation_front_working", "substation_front_tripped"]},
    {"id": "substation_transformer", "block": True,
     "faces": ["substation_transformer_front", "substation_transformer_side", "substation_transformer_top"]},
    {"id": "grid_feeder", "block": True, "faces": ["grid_feeder_side", "grid_feeder_top"],
     "states": ["grid_feeder_front", "grid_feeder_front_working", "grid_feeder_front_tripped"]},
    {"id": "grid_board", "block": True, "faces": ["grid_board_frame", "grid_board_screen"]},
    {"id": "power_meter", "block": True, "faces": ["power_meter_side", "power_meter_top"],
     "states": ["power_meter_drum", "power_meter_drum_working", "power_meter_drum_tripped"]},
    {"id": "backup_starter", "block": True,
     "faces": ["backup_starter_front", "backup_starter_side", "backup_starter_top", "backup_starter_wheel"]},
    {"id": "field_booster", "block": True, "faces": ["field_booster_base", "field_booster_top"],
     "states": ["field_booster_ring", "field_booster_ring_working", "field_booster_ring_tripped"]},
    {"id": "street_main", "block": True, "faces": ["street_main_side", "street_lamp_cap"],
     "states": ["street_main_front", "street_main_front_working"]},
    {"id": "street_lamp", "block": True, "faces": ["street_lamp_post", "street_lamp_cap"],
     "states": ["street_lamp_glass_%d" % i for i in range(4)]},
    {"id": "city_connection", "block": True, "faces": ["city_connection_side", "city_connection_top"],
     "states": ["city_connection_front", "city_connection_front_working"]},
]
AUDIT = {"allow_lime": False, "allow_charge": False}


# id: (model function, textures, the texture key that changes, its sheets by status)
MACHINES = {
    "substation": (substation_model, {"side": "substation_side", "top": "substation_top", "desk": "substation_desk"},
                   "front", "substation_front", ("working", "tripped")),
    "grid_feeder": (feeder_model, {"side": "grid_feeder_side", "top": "grid_feeder_top"},
                    "front", "grid_feeder_front", ("working", "tripped")),
    "power_meter": (meter_model, {"side": "power_meter_side", "top": "power_meter_top"},
                    "drum", "power_meter_drum", ("working", "tripped")),
    "backup_starter": (starter_model, {"side": "backup_starter_side", "top": "backup_starter_top",
                                       "wheel": "backup_starter_wheel"}, "front", "backup_starter_front", ()),
    "field_booster": (booster_model, {"base": "field_booster_base", "top": "field_booster_top"},
                      "ring", "field_booster_ring", ("working", "tripped")),
    "street_main": (street_main_model, {"side": "street_main_side", "cap": "street_lamp_cap"},
                    "front", "street_main_front", ("working",)),
    "city_connection": (connection_model, {"side": "city_connection_side", "top": "city_connection_top"},
                        "front", "city_connection_front", ("working",)),
}


def write_models():
    """Write every model, blockstate and item definition of the family (CRLF, like the repo)."""
    ns = "neropower:block/"
    for block, (shape, sheets, changing, sheet, looks) in MACHINES.items():
        tex = {k: ns + v for k, v in sheets.items()}
        tex["particle"] = tex.get("side") or tex["base"]
        elements = shape("lamp")
        used = {f["texture"][1:] for el in elements for f in el["faces"].values()}
        for shared in ("copper", "insulator"):
            if shared in used:
                tex[shared] = ns + "city_" + shared
        tex[changing] = ns + sheet
        tex["lamp"] = ns + "city_lamp_idle"
        _write_json("models/block/%s.json" % block, _model(tex, elements))
        variants = {}
        for status in STATUS:
            ref = ns + block
            if status != "idle":
                ref += "_" + status
                _write_json("models/block/%s_%s.json" % (block, status), {"parent": ns + block, "textures": {
                    changing: ns + sheet + ("_" + status if status in looks else ""),
                    "lamp": ns + "city_lamp_" + status}})
            variants.update({k + ",status=" + status: v for k, v in _facing(ref).items()})
        _write_json("blockstates/%s.json" % block, {"variants": variants})

    _write_json("models/block/substation_transformer.json", _model({
        "particle": ns + "substation_transformer_side", "front": ns + "substation_transformer_front",
        "side": ns + "substation_transformer_side", "top": ns + "substation_transformer_top",
        "copper": ns + "city_copper", "insulator": ns + "city_insulator"}, transformer_model()))
    _write_json("blockstates/substation_transformer.json", {"variants": _facing(ns + "substation_transformer")})
    _write_json("models/block/grid_board.json", _model({
        "particle": ns + "grid_board_frame", "frame": ns + "grid_board_frame",
        "screen": ns + "grid_board_screen"}, board_model()))
    _write_json("blockstates/grid_board.json", {"variants": _facing(ns + "grid_board")})

    _write_json("models/block/street_lamp_post.json", _model({
        "particle": ns + "street_lamp_post", "post": ns + "street_lamp_post"}, lamp_post_model()))
    variants = {}
    for level in range(4):
        ref = ns + "street_lamp" + ("_%d" % level if level else "")
        glass = ns + "street_lamp_glass_%d" % level
        if level:
            _write_json("models/block/street_lamp_%d.json" % level, {"parent": ns + "street_lamp", "textures": {"glass": glass}})
        else:
            _write_json("models/block/street_lamp.json", _model({
                "particle": ns + "street_lamp_cap", "post": ns + "street_lamp_post", "cap": ns + "street_lamp_cap",
                "copper": ns + "city_copper", "glass": glass}, lamp_top_model()))
        variants["light=%d,top=true" % level] = {"model": ref}
        variants["light=%d,top=false" % level] = {"model": ns + "street_lamp_post"}
    _write_json("blockstates/street_lamp.json", {"variants": variants})

    for block in list(MACHINES) + ["substation_transformer", "grid_board", "street_lamp"]:
        shown = {"street_lamp": "street_lamp_3"}.get(block, block)
        _write_json("models/item/%s.json" % block, {"parent": ns + shown})
        _write_json("items/%s.json" % block, {"model": {"type": "minecraft:model", "model": ns + shown}})
