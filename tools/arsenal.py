"""Rebuild display geometry while retaining the live item transforms and atlas paths."""

import json, math, uuid
from pathlib import Path
from math import sin, cos, pi

root = Path(__file__).resolve().parents[1]
sides = (-1, 1)


def start(key):
    global name, file, model, parts, groups
    name = key
    file = root / f"resourcepack/assets/funnel/models/item/{key}.json"
    model = json.loads(file.read_text())
    parts = []
    groups = {}


def box(x, y, z, w, h, d, c, label="Armor", axis="z", angle=0, lit=False):
    def end(sign):
        return [round(a + sign * b * 0.5, 5) for a, b in zip((x, y, z), (w, h, d))]

    lo, hi = end(-1), end(1)
    assert all(-16 <= a < b <= 32 for a, b in zip(lo, hi)), (name, label, lo, hi)
    tile = str(c) if name.startswith("destiny_wing") else "0"
    assert tile in model["textures"]
    u, v = c % 4 * 4 + 1, c // 4 * 4 + 1
    uv = [u, v, u + 2, v + 2]
    e = {
        "from": lo,
        "to": hi,
        "faces": {
            k: {"texture": "#" + tile, "uv": uv}
            for k in "north south east west up down".split()
        },
    }
    if angle:
        e["rotation"] = dict(
            axis=axis, angle=angle, origin=[round(a, 5) for a in (x, y, z)]
        )
    if lit:
        e.update(shade=False, light_emission=15)
    groups.setdefault(label.split(":")[0], []).append(len(parts))
    parts.append(e)


def save():
    if name in ("gp02_atomic_shield", "epyon_shield", "freedom_lupus_rifle"):
        display = model["display"]
        if name == "gp02_atomic_shield":
            display["gui"]["rotation"] = [12, 24, 0]
        for hand, sign in (("lefthand", 1), ("righthand", -1)):
            if name == "freedom_lupus_rifle":
                # Grip is at model origin. Barrel runs toward local +Z.
                first = ([-72, 0, 180], [0, 1.4, 1], 0.86)
                third = ([-106, 8, 180], [0, 1, -0.75], 1.02)
            elif name == "gp02_atomic_shield":
                first = ([21, 152 * sign, 0], [0.3, -2.7, -5.4], 0.91)
                # Minecraft mirrors the X translation for the left hand.
                third = ([65, 165 * sign, 0], [6.5, -1, 0], 1.23)
            else:
                first = ([23, -19 * sign, 0], [0.3, -2.4, -5], 1.04)
                third = ([65, -15 * sign, 0], [6 * sign, 2, -2 * sign], 1.24)
            for mode, (rotation, translation, scale) in (
                ("firstperson", first),
                ("thirdperson", third),
            ):
                display[mode + "_" + hand] = dict(
                    rotation=rotation, translation=translation, scale=[scale] * 3
                )
    model["elements"] = parts

    def write(path, obj):
        path.write_text(
            json.dumps(obj, ensure_ascii=False, separators=(",", ":")) + "\n"
        )

    write(file, model)
    print(name, len(parts))
    path = root / f"models/{name}.bbmodel"
    if not path.exists():
        return
    bb = json.loads(path.read_text())
    if name in ("gp02_atomic_shield", "epyon_shield", "freedom_lupus_rifle"):
        bb["display"] = model["display"]

    def uid(i):
        return str(uuid.uuid5(uuid.NAMESPACE_URL, name + "/" + str(i)))

    bb["elements"] = []
    bb["outliner"] = []
    if "groups" in bb:
        bb["groups"] = []
    labels = {}
    for label, ids in groups.items():
        g = dict(
            name=label,
            uuid=uid(label),
            origin=[8, 8, 8],
            rotation=[0, 0, 0],
            children=[uid(i) for i in ids],
        )
        if "groups" in bb:
            bb["groups"].append({k: v for k, v in g.items() if k != "children"})
        bb["outliner"].append(g)
        labels.update(dict.fromkeys(ids, label))
    for i, e in enumerate(parts):
        r = e.get("rotation", {})
        b = dict(
            name=labels[i],
            uuid=uid(i),
            type="cube",
            origin=r.get("origin", [8, 8, 8]),
            faces={
                k: dict(
                    texture=0,
                    uv=[round(v * bb["resolution"]["width"] / 16, 6) for v in f["uv"]],
                )
                for k, f in e["faces"].items()
            },
        )
        if r:
            b["rotation"] = [r["angle"] if r["axis"] == a else 0 for a in "xyz"]
        for k in ("from", "to", "shade", "light_emission"):
            if k in e:
                b[k] = e[k]
        bb["elements"].append(b)
    write(path, bb)


def tube(x, y, z, r, length, c, label="Barrel", axis="z", lit=False):
    # Octagonal section made of three interlocking rectangular prisms
    for a, b in [(1, 0.414), (0.707, 0.707), (0.414, 1)]:
        dims = [r * 2 * a, r * 2 * b, length]
        i = "xyz".index(axis)
        dims[i], dims[2] = dims[2], dims[i]
        box(x, y, z, *dims, c, label, lit=lit)


def wing(key, tip, width, sweep, blue):
    start("freedom_wing_" + key)
    box(8, 8, 8, 3.1, 3.4, 2.2, 12, "Pivot")
    tube(8, 8, 8, 1.11, 2.44, 13)
    tube(8, 8, 8, 0.7, 2.6, 1)
    # Straight spars, cropped shoulders and needle tips. Centering the chord
    # keeps the two copies symmetric when the mount rolls in opposite directions.
    step = (tip - 9) / 48
    for i in range(48):
        t = (i + 0.5) / 48
        y = 9 + step * (i + 0.5)
        w = width * min(0.79 + t * 0.87, 1, (1 - t) / (1 - sweep) + 0.018)
        if key in ("middle", "navy") and t > 0.42:
            w *= 0.77
        box(8, y, 8, w, step, 1.06 - 0.59 * t, 1, "navy silhouette")
        if i < 46:
            box(8, y, 8, w * 0.78, step, 1.16 - 0.59 * t, blue, "Laminate")
        if i < 16:
            box(8, y, 8, w * 0.38, step, 1.25 - 0.59 * t, 4, "Spar")
    save()


for args in [
    ("navy", 31, 3.34, 0.22, 1),
    ("blue", 30, 3.16, 0.27, 6),
    ("middle", 31, 4.61, 0.42, 5),
    ("lower", 28, 3.23, 0.31, 5),
    ("auxiliary", 23, 2.94, 0.37, 6),
]:
    wing(*args)
start("freedom_backpack")
box(8, 8, 8, 10, 12, 5, 1)
for s in sides:
    x = 8 + 3 * s
    box(x, 9, 7, 4.5, 11, 5, 6)
    box(x, 12, 6, 3, 4, 4, 7, "Cowl", "x", 22.5)
    box(8 + 7 * s, 9, 8, 5, 3, 3, 2)
    tube(8 + 8 * s, 9, 8, 2, 5, 1)
    for i in range(5):
        box(x, 7 + i * 0.74, 4.4, 3, 0.37, 1, 3, "Vents", "x", 22.5)
    for r, y, c in [(1.7, 3, 2), (1.93, 2, 0), (1.42, 1.8, 8), (0.89, 1.6, 14)]:
        tube(x, y, 8, r, 0.8, c, "Jet", "y", c == 14)
save()


def gun(key):
    start(key)
    baz = "bazooka" in key
    sn = "sniper" in key
    rail = "railgun" in key
    bal = "balaena" in key
    end = 31.94 if sn else 31.8 if baz else 28.95 if bal else 28.5 if rail else 26.5
    y = 9.85 if baz else 8
    aft = -5.7 if sn else 2.5 if baz else 0.26
    nose = 13 if sn else 16 if baz else 12
    w = 3.65 if baz else 2.36 if sn else 2.78
    main = 2 if sn else 6 if bal else 4 if rail else 1
    box(8, y, (aft + nose) / 2, w, 2.8, nose - aft, main, "Receiver")
    for s in sides:
        x = 8 + s * w * 0.46
        box(x, y + 0.11, 8, 0.46, 2.62, 7.4, 2 if sn else 5, "Cheek")
        box(x, y - 0.83, 11.94, 0.45, 1.26, 2.4, main, "Chamfer", "x", -22.5)
        for i in range(5):
            box(
                x + s * 0.24,
                y + 0.39,
                6 + i * 0.73,
                0.09,
                0.88,
                0.32,
                0,
                "Extractor",
                "x",
                -22.5,
            )
        box(x + s * 0.26, y - 0.6, 7.6, 0.1, 0.24, 3.52, 3 if sn else 12)
    if not rail and not bal:
        box(8, y - 3.1, 6, 1.14, 4.65, 1.56, 2, "Grip", "x", -22.5 if not sn else 0)
        box(8, y - 2.26, 7.66, 0.66, 0.32, 2.65, 0)
        box(8, y - 1.85, 8.92, 0.69, 1.18, 0.31, 0)
    if sn:
        box(8, 7, -4.2, 2.72, 5.7, 3.25, 1, "Stock")
        box(8, 7, -5.91, 1.89, 4.8, 0.26, 15, "Butt pad")
        box(8, 5.71, 10.2, 1.61, 2.6, 2.5, 1, "Magazine", "x", 22.5)
        box(6.45, 6.62, 10.2, 3.65, 0.72, 1.16, 1, "Side handle")
        for s in sides:
            box(8 + s * 1.46, 4.34, 16.8, 0.46, 7, 0.59, 1, "Bipod", "z", 22.5 * s)
        for z, r, l, c in [
            (4, 0.48, 1, 3),
            (6, 0.79, 3.1, 0),
            (9, 1.06, 3.1, 1),
            (10.7, 1.1, 0.53, 3),
            (11, 0.86, 0.26, 14),
        ]:
            tube(8, 10.59, z, r, l, c, "Scope", lit=c == 14)
        tube(8, 8, 15.6, 0.86, 5.48, 3)
        for i in range(5):
            box(8, 8.25, 13.7 + i * 0.96, 1.82, 0.51, 0.52, 0)
    elif baz:
        tube(8, y, 10, 2.33, 12, 2)
        for s in sides:
            for i in range(7):
                box(
                    8 + s * 2.31,
                    y,
                    6.4 + i * 0.85,
                    0.16,
                    1.25,
                    0.36,
                    0,
                    "Pressure vents",
                )
        for z in (5, 13, 15):
            tube(8, y, z, 2.49, 0.64, 4)
        box(9.95, y + 1.51, 11, 1.5, 1.72, 5, 1)
        tube(10, y + 1.52, 13.57, 0.59, 0.25, 12, lit=True)
        for i in range(7):
            box(8, y - 2.25, 8 + i * 0.88, 2, 0.5, 0.3, 0)
    elif rail or bal:
        for s in sides:
            box(8 + s * 0.95, y, 18, 0.74, 2.4, 16, 6 if bal else 3)
            box(8 + s * 1.31, y + 0.49, 19, 0.12, 0.36, 11, 8 if bal else 5)
        box(8, y, 19, 1.19, 1.65, 15, 0)
        box(8, y + 0.9, 20, 0.38, 0.18, 12, 14 if bal else 12, lit=True)
    else:
        box(8, 9.71, 8, 1.22, 1.2, 5, 6)
        box(8, 9.7, 10.6, 0.89, 0.71, 0.24, 14, lit=True)
        box(8, 6, 13, 1.61, 1.21, 6, 5)
    r = 1.68 if baz else 0.36 if sn else 0.81 if bal else 0.58
    tube(8, y, (nose + end - 1) / 2, r, end - 1 - nose, 9 if sn else 2)
    for z in (nose + 0.36, end - 3, end - 2.45):
        tube(8, y, z, r * 1.14, 0.26, 3)
    tube(8, y, end - 1.09, r * 1.47, 2, 1)
    tube(8, y, end - 0.08, r * 0.96, 0.16, 0)
    if key == "freedom_lupus_rifle":
        # Center the grip (8, 4.9, 6) on the display pivot in every pose.
        for e in parts:
            for point in [e["from"], e["to"]] + (
                [e["rotation"]["origin"]] if "rotation" in e else []
            ):
                point[1] = round(point[1] + 3.1, 5)
                point[2] = round(point[2] + 2, 5)
    save()


for key in [
    "sniper_controller",
    "gp02_atomic_bazooka",
    "freedom_lupus_rifle",
    "freedom_balaena",
    "freedom_railgun",
]:
    gun(key)


def shields():
    start("gp02_atomic_shield")
    # The face points along +Z, matching the native hammer shield pose.
    # The radiator is broad at the shoulders, with a projecting central boss.
    for i in range(32):
        y = 1.6 + (i + 0.5) * 0.83
        half = min(8.35, 3.86 + 0.74 * (y - 1.6), 4.16 + 0.92 * (28.16 - y))
        box(
            8,
            y,
            7.63,
            half * 2,
            0.83,
            3.22,
            5,
            "Hexagonal white main shield plate " + str(i),
        )
        box(8, y, 5.99, half * 1.76, 0.83, 0.56, 2, "Rear frame")
        if 5 < y < 24:
            w = min(6.12, 2.87 + (y - 5) * 0.63, 3.35 + (24 - y) * 0.97)
            box(8, y, 9.82, 2 * w, 0.83, 1.33, 4, "Inset rim")
        if 10 < y < 24:
            w = min(5.67, 1.43 + (y - 10) * 0.91, 3.03 + (24 - y) * 0.96)
            box(8, y, 10.58, w * 2, 0.83, 1.74, 5, "Crest plate")
    box(8, 15, 5.48, 3.22, 24, 1.73, 1, "Rear bazooka integrated stowage rail")
    for i in range(11):
        box(
            8,
            4 + i * 2.13,
            4.48,
            3.96,
            0.53,
            0.71,
            3,
            "Removable barrel securing clamp " + str(i),
        )
    for s in sides:
        x = 8 + s * 6.87
        box(x, 19.2, 9.11, 2.91, 8.7, 2.23, 5, "Shoulder housing", "y", s * 22.5)
        box(x, 19, 10.29, 1.93, 6.32, 0.59, 2, "Vent recess", "y", s * 22.5)
        for i in range(7):
            box(
                x,
                16.78 + i * 0.74,
                10.64,
                1.31,
                0.712,
                0.37,
                10,
                ("Port" if s < 0 else "Starboard") + " amber cooling shutter " + str(i),
                "y",
                s * 22.5,
            )
        box(8 + s * 4.65, 7.58, 9.71, 3.92, 6.2, 2.04, 5, "Lower facet", "z", -s * 22.5)
        for i in range(8):
            box(
                8 + s * (0.198 + i * 0.396),
                18.34 + i * 0.215,
                11.54,
                0.396,
                1.37,
                0.23,
                12,
                "GP02 red V emblem "
                + ("left" if s < 0 else "right")
                + " swept wing "
                + str(i),
            )
        box(
            8 + s * 0.83,
            13.38,
            11.54,
            1.94,
            0.24,
            0.24,
            12,
            "Caution chevron",
            "z",
            s * 22.5,
        )
    for i in range(10):
        box(8, 18.29 - i * 0.42, 11.55, 1.67 - i * 0.148, 0.42, 0.24, 12, "Crest stem")
    box(8, 5.29, 10.26, 8.96, 5.39, 1.53, 5, "Lower glacis", "x", 22.5)
    box(8, 8.51, 10.23, 3.88, 2.64, 1.23, 5, "Central join")
    box(8, 23.88, 10.26, 6.43, 1.25, 1.09, 4, "Crown joint")
    box(8, 25.86, 9.63, 6.86, 3.52, 1.36, 5, "Crown")
    # Center the old display-mounted radiator on the offhand grip.
    for e in parts:
        for point in [e["from"], e["to"]] + (
            [e["rotation"]["origin"]] if "rotation" in e else []
        ):
            point[1] = round(point[1] - 6.88, 5)
    save()

    start("epyon_shield")
    # Burgundy armour frames the recessed heat rod socket and paired prongs.
    for i in range(39):
        y = -4.61 + 0.62 * i
        half = min(4.71, 0.31 + (y + 5) * 0.34, 2.14 + (19.46 - y) * 0.52)
        box(8, y, 8, half * 2, 0.62, 2.14, 1, "Spine")
        for s in sides:
            box(8 + s * half * 0.61, y, 6.72, half * 0.78, 0.62, 1.29, 12, "Wing plate")
            if i > 8:
                box(
                    8 + s * half * 0.89,
                    y,
                    6.01,
                    half * 0.15,
                    0.62,
                    0.31,
                    0,
                    "Outer trim",
                )
        if i < 26:
            box(8, y, 6.28, half * 0.54, 0.62, 1.41, 12, "Keel")
    for s in sides:
        box(8 + s * 3.19, 15.21, 6.34, 1.62, 7.73, 1.47, 12, "Shoulder", "z", s * 22.5)
        box(8 + s * 1.83, 19.04, 6.28, 1.26, 3.52, 1.49, 12, "Prong")
        for i in range(3):
            box(
                8 + s * 2.77,
                8.29 + i * 0.73,
                5.99,
                1.57,
                0.32,
                0.37,
                1,
                "Vane",
                "z",
                s * 22.5,
            )
        box(8 + s * 0.75, 10.8, 5.44, 1.72, 0.51, 0.34, 10, "Insignia", "z", s * 22.5)
    for r, z, c in [
        (2.12, 6.13, 0),
        (1.73, 5.67, 2),
        (1.24, 5.29, 1),
        (0.86, 4.97, 12),
    ]:
        tube(8, 14.04, z, r, 0.68, c, "Rod socket")
    box(8, 7.5, 9.8, 2.52, 5, 1.78, 2, "Arm brace")
    save()


shields()
start("epyon_beam_sword")
for y, r, l, c in [
    (3, 0.72, 5.48, 1),
    (0.43, 0.93, 0.69, 4),
    (5.7, 1.16, 1.23, 4),
    (6.54, 0.85, 0.69, 5),
]:
    tube(8, y, 8, r, l, c, "Emitter", "y")
for i in range(6):
    box(8, 1.26 + i * 0.65, 8, 1.53, 0.26, 1.54, 2)
for s in sides:
    box(8 + s * 1.23, 6.36, 8, 0.5, 2.43, 1.05, 4, "Claw", "z", -s * 22.5)
for i in range(25):
    t = (i + 0.5) / 25
    r = min(0.8 + t * 2, 1.04, 4.4 * (1 - t))
    for w, d, c in [(2, 0.65, 6), (1.28, 1, 9), (0.58, 1.15, 10)]:
        box(8, 7.22 + i, 8, r * w, 1, r * d, c, "Plasma", lit=True)
save()
for tip in (False, True):
    start("epyon_rod_" + ("tip" if tip else "link"))
    tube(8, 8, 7.95, 0.57, 7.38, 0)
    for i in range(9):
        r = 1.4 * (1 - i / 10) if tip else 1.24 - i * 0.073
        box(8, 8, 5.59 + i * 0.62, 2 * r, r * 1.18, 0.62, 12 if i != 2 else 10)
        box(8, 8.52, 5.59 + i * 0.62, r * 0.89, 0.58, 0.62, 1)
    for s in sides:
        box(
            8 + s * 1.05,
            8,
            6.55,
            0.61,
            0.68,
            3.4,
            3 if tip else 12,
            "Barb",
            "y",
            -22.5 * s,
        )
    tube(8, 8, 5.1, 0.97, 0.61, 2)
    save()
for hot in (False, True):
    start("heat_hawk_" + ("on" if hot else "off"))
    tube(8, 11.85, 8, 1.13, 22.74, 1, "Shaft", "y")
    for i in range(14):
        tube(8, 1.26 + i * 1.06, 8, 1.31, 0.56, 2, "Grip", "y")
    for y in (1, 16, 19, 21):
        tube(8, y, 8, 1.59, 0.73, 8, "Ferrule", "y")
    box(7.88, 24.84, 8, 6.9, 5.21, 3.15, 12)
    box(11.37, 24.86, 8, 2.44, 6.63, 2.91, 2, "Blade socket")
    for i in range(3):
        box(11.81, 23.41 + i * 1.31, 8, 0.72, 0.7, 3.22, 9, "Fastener")
    for i in range(63):
        y = 17.79 + i * 0.215
        t = (y - 24.78) / 6.84
        edge = 18.75 - 6.95 * t * t
        inner = 9.44 + 1.5 * abs(t)
        for a, b, d, c in [
            (0, 0.56, 2.45, 2),
            (0.56, 0.79, 1.72, 4 if hot else 3),
            (0.79, 0.93, 1, 6 if hot else 2),
            (0.93, 1, 0.43, 7 if hot else 3),
        ]:
            box(
                inner + (edge - inner) * (a + b) / 2,
                y,
                8,
                (edge - inner) * (b - a),
                0.215,
                d,
                c,
                "Crescent heat blade",
                lit=hot and a > 0.55,
            )
    for i in range(32):
        a = i * pi / 16
        box(
            8 + 2.42 * cos(a),
            24.8 + 2.42 * sin(a),
            8,
            0.51,
            0.51,
            4,
            8,
            "Circular GN hinge",
        )
        box(
            8 - 3.24 * sin(a / 2),
            20.6 - 3.91 * cos(a / 2),
            8,
            0.63,
            0.63,
            0.83,
            0 if i % 3 else 8,
            "External hose loop",
        )
    tube(8, 24.8, 8, 1.87, 4.28, 1)
    tube(8, 24.8, 8, 1.12, 4.57, 9)
    save()

for active in (False, True):
    start("barbatos_ultra_mace" + ("_pile" if active else ""))
    box(8, -1.85, 8, 0.88, 26.62, 0.88, 2, "Continuous forged shaft")
    box(8, -6, 8, 1.16, 10, 1.16, 1, "Grip sleeve")
    for i in range(12):
        box(8, -10.7 + i * 0.83, 8, 1.27, 0.35, 1.27, 0, "Binding")
    for y, r, h, c in [
        (-15.19, 0.88, 1.45, 2),
        (-14, 0.74, 0.91, 3),
        (5, 0.69, 0.42, 4),
        (9, 0.91, 1.6, 1),
        (19, 1.03, 16, 1),
        (26, 0.74, 3, 2),
    ]:
        tube(8, y, 8, r, h, c, "Shaft assembly", "y")
    box(8, 10.81, 8, 2.44, 1.65, 2.44, 3, "Root coupling")
    box(8, 13.24, 8, 2.7, 3.25, 2.7, 2, "Thick forged proximal head core")
    box(
        8,
        15,
        8,
        2.56,
        0.9,
        2.56,
        0,
        "Actuated six-sided reinforcing collar" if active else "Lock collar",
        "y",
        45,
    )
    for side, s, ew in [
        ("East", 1, True),
        ("West", -1, True),
        ("North", -1, False),
        ("South", 1, False),
    ]:

        def blade(label, r, y, w, h, t, c, a=0):
            x, z = (s * r, 0) if ew else (0, s * r)
            box(
                8 + x,
                y,
                8 + z,
                w if ew else t,
                h,
                t if ew else w,
                c,
                side + " " + label,
                "z" if ew else "x",
                a * s * (1 if ew else -1),
            )

        blade("long continuous main plate", 1.71, 21.04, 1.77, 15.24, 0.32, 2)
        blade("long straight cutting edge", 2.55, 21.41, 0.27, 12.66, 0.21, 3)
        blade("proximal thick armor plate", 1.74, 12.89, 1.64, 3.5, 1.38, 1)
        blade("proximal middle armor plate", 1.78, 15.82, 1.3, 2.39, 1.07, 2)
        blade("proximal forward armor plate", 1.76, 18.22, 1.1, 2.44, 0.77, 1)
        blade("proximal bevel", 1.89, 11.39, 1.34, 1.13, 1.2, 2, -22.5)
        blade("root guard outer swept edge", 2.63, 12.47, 0.74, 3.16, 0.54, 2, 22.5)
        blade("root guard outer tip", 3.15, 10.73, 0.35, 1.23, 0.39, 3)
        blade("fork diagonal outer edge", 2.12, 28.09, 0.61, 2.43, 0.28, 3, 22.5)
        for i in range(3):
            blade(f"tooth {i+1} flat face", 2.8, 17.86 + 3.2 * i, 0.91, 1.13, 0.31, 2)
            blade("carbide point", 3.17, 18.59 + 3.2 * i, 0.26, 0.85, 0.24, 3)
            blade("inset", 1.56, 20 + i * 2, 0.46, 1.38, 0.38, 0)
        blade("Latch", 1.97, 13.4, 0.61, 0.55, 1.48, 10)
    tube(
        8,
        28.01,
        8,
        0.48,
        2.26,
        4,
        "Driven pile" if active else "Silver retracted central pile rod",
        "y",
    )
    if active:
        for i in range(6):
            tube(
                8,
                29.26 + i * 0.45,
                8,
                0.55 - 0.09 * i,
                0.48,
                3,
                "Piled penetrating tungsten sharp tip " + str(i),
                "y",
            )
    save()

for kind in ["single_cannon", "twin_cannon", "controller"]:
    start("brau_bro_" + kind)
    box(8, 8.54, 9.66, 9.42, 4.53, 8.78, 1, "Core")
    box(8, 10.53, 9.41, 8.8, 1.37, 7.93, 6, "Top broad blue-violet armor")
    box(8, 6.36, 9.98, 7.74, 1.36, 7.65, 7, "Belly armor")
    for i in range(7):
        box(
            8,
            12.05 + 1.87 * sin(i * pi / 12),
            9.24 - i * 0.55,
            1.25,
            0.98,
            0.71,
            0,
            "Arched black upward cable segment " + str(i),
        )
    box(8, 11.64, 9.42, 3, 0.91, 2.82, 7, "Top violet elevated cable swivel")
    box(8, 14, 5.74, 1.74, 1.3, 1.07, 3, "Upper cable attachment terminal")
    for j, s in enumerate(sides):
        x = 8 + s * 2.33
        base = "Emitter " + str(j + 1)
        for i in range(7):
            box(x, 6.86 + i * 0.52, 4.85, 2.91, 0.23, 0.26, 3, "Aft vanes")
        for i in range(6):
            box(
                8 + s * 4.68,
                8.42,
                6.45 + i * 1.22,
                1.1,
                4.35,
                1.19,
                6 if i < 4 else 7,
                "Side casing",
            )
            box(
                8 + s * 5.22,
                8.86,
                6.38 + i * 1.22,
                0.19,
                2.33,
                0.49,
                0,
                ("Port" if s < 0 else "Starboard")
                + " black deep cooling slot "
                + str(i),
                "x",
                -22.5,
            )
            box(x, 11.27, 6.42 + i * 0.65, 2.86, 0.19, 0.27, 1, "Dorsal louvers")
        tube(x, 8.52, 13.64, 2.28, 2.56, 2, base + " wide metal ring drum")
        tube(x, 8.52, 14.72, 2.11, 0.79, 0, base + " throat")
        tube(x, 8.52, 15.16, 1.88, 0.56, 5, base + " ivory ceramic base collar")
        for i in range(11):
            tube(
                x,
                8.52,
                15.61 + i * 0.45,
                1.74 - 0.143 * i,
                0.45,
                9 if i != 2 else 4,
                base + " white ceramic conical section " + str(i),
            )
        box(x, 8.52, 20.49, 0.38, 0.38, 0.56, 9, base + " final ceramic pinpoint")
        for i in range(18):
            a = i * pi / 9
            box(
                x + 2.07 * cos(a),
                8.52 + 2.07 * sin(a),
                14.91,
                0.35,
                0.35,
                0.4,
                10 if i % 3 == 0 else 3,
                "Ring teeth",
            )
        for r, z, c in [(1.87, 5.52, 2), (1.54, 5.18, 0), (0.86, 5.02, 11)]:
            tube(x, 8.52, z, r, 0.48, c, "Socket")
    if kind == "controller":
        for e in parts:
            for k in ["from", "to"]:
                e[k] = [round(8 + (a - b) * 0.52, 5) for a, b in zip(e[k], (8, 9, 12))]
            if "rotation" in e:
                e["rotation"]["origin"] = [
                    (a + b) / 2 for a, b in zip(e["from"], e["to"])
                ]
        box(8, 5.45, 7, 1.14, 3, 2.24, 1, "Handle")
    save()

for key in ("inner", "outer", "root", "controller"):
    start("destiny_" + ("wing_" if key != "controller" else "") + key)
    if key in ("inner", "outer"):
        outer = key == "outer"
        for i in range(46):
            t = (i + 0.5) / 46
            y = -4 + t * 24
            x = 8 + (4.31 if outer else -3.78) * t * t
            w = (6.72 if outer else 5.48) * min(0.41 + 2.1 * t, 1, 1.58 * (1 - t))
            for offset, ratio, c, d in [
                (0, 1, 3, 0.37),
                (-0.05, 0.79, 0, 0.48),
                (-0.12, 0.48, 1, 0.59),
                (-0.21, 0.11, 2, 0.71),
            ]:
                box(
                    x + w * offset,
                    y,
                    8,
                    w * ratio,
                    24 / 46,
                    d * (1 - 0.76 * t),
                    c,
                    "Light sail",
                    lit=True,
                )
            if 10 < i < 34 and i % 6 < 4:
                box(
                    x + w * 0.57,
                    y,
                    8,
                    w * 0.13,
                    24 / 46,
                    0.19,
                    0,
                    "Trailing sparks",
                    lit=True,
                )
    elif key == "root":
        for i in range(20):
            t = (i + 0.5) / 20
            w = min(6.85, 11 * (1 - t))
            box(7 + 3 * t, 2.5 + i, 8, w, 1, 4 - 2 * t, 0)
            box(7 + 3 * t - w * 0.21, 2.5 + i, 8, w * 0.48, 1, 4.48 - 2 * t, 1)
        tube(8, 6, 8, 1.87, 5.47, 2)
        tube(8, 6, 8, 1.39, 5.79, 0)
    else:
        box(8, 8, 8, 4, 7, 4, 6)
        for s in sides:
            for i in range(4):
                box(
                    8 + s * (2 + i * 0.88),
                    9 + i * 0.33,
                    8,
                    0.87,
                    7 - i * 0.71,
                    2.58,
                    12 if i % 2 else 1,
                    "Fin",
                    "z",
                    -s * 22.5,
                )
        tube(8, 8, 8, 1.44, 4.34, 10)
    save()


def magnum():
    # Receiver around the grip, exposed five-pack cassette and stepped barrel.
    global name, file, model, parts, groups
    name = "magnum_controller"
    assets = root / "resourcepack/assets/funnel"
    file = assets / "models/item/magnum_controller.json"
    pose = json.loads((file.parent / "freedom_lupus_rifle.json").read_text())["display"]
    pose["gui"] = dict(rotation=[20, -60, -15], translation=[3,-1,0], scale=[.44]*3)
    for hand in ("lefthand", "righthand"):
        pose["firstperson_" + hand] = dict(rotation=[3, 190, 0], translation=[-1.25,-2.6,-2.2], scale=[.79]*3)
    model = dict(ambientocclusion=False, textures={"0":"funnel:item/heavy_weapon_palette","particle":"#0"}, display=pose)
    parts, groups = [], {}
    # Open stock, grip and squared trigger guard
    box(8,8,8,1.16,3.9,1.36,1,"Grip","x",-22.5)
    box(8,6.25,7.4,1.3,.44,1.52,0,"Grip")
    box(8,6.18,9.35,.55,.28,3.85,1,"Guard")
    box(8,7.83,11.14,.55,3.35,.38,1,"Guard")
    box(8,8.89,9.27,.38,1.14,.33,0,"Trigger","x",22.5)
    tube(8,10.4,4.41,.45,7.8,1,"Stock")
    box(8,10.35,.44,1.4,1.65,2,1,"Stock")
    box(8,10.45,1.49,1.7,2.22,.48,0,"Stock","x",22.5)
    box(8,11.25,5.55,1.18,.46,4.3,1,"Stock","x",-22.5)
    # Narrow receiver, long forward shroud and raised wedge sight
    box(8,10.5,11.5,1.92,2.17,10.1,0)
    box(8,11.76,9.6,1.44,.61,5.2,1)
    box(8,10.84,18.44,1.56,1.47,8.54,1)
    box(8,10.02,18.22,1.18,.36,8.48,0)
    box(8,11.89,14.92,1.21,.88,2.32,2,"Sight")
    box(8,12.62,15.52,1.42,1.29,1.81,1,"Sight")
    box(8,13.15,14.91,1.45,.61,3.22,1,"Sight","x",-22.5)
    box(8,12.75,16.45,.84,.48,.1,14,"Sight",lit=True)
    # Taper to a small, recessed bore
    for z,r,length,c in [(22.92,.49,.52,0),(23.96,.58,1.6,1),(24.88,.66,.3,2),
                         (26.43,.62,2.81,1),(29,.53,2.35,1),(30.85,.44,1.36,1),
                         (31.57,.34,.1,0),(31.64,.16,.05,12)]:
        tube(8,10.82,z,r,length,c)
    box(8,8.63,13.48,1.85,1.91,4.29,0,"E-pack")
    for side in sides:
        x = 8+side*1.07
        box(x,10.25,12.74,.31,.46,8.4,2)
        box(x,11.42,10.88,.44,1.2,3.59,6,"Breech")
        box(x,11.55,8.2,.34,.89,1.86,1,"Breech")
        box(x,11.27,13.61,.34,.76,1.91,1,"Breech","x",-22.5)
        box(x,9.78,10.25,.41,.85,2.56,1)
        for z,y in [(8.4,11.56),(10.92,9.81),(15.44,9.15)]:
            tube(8+side*1.38,y,z,.21,.29,3,"Pins","x")
        for j in range(5):
            box(8+side*.95,8.85,11.85+j*.78,.13,1.12,.51,12,"E-pack")
        box(x,7.82,13.38,.36,1.24,3.89,6,"E-pack","x",-22.5)
        box(x,8.64,15.68,.39,1.34,2.63,1,"E-pack","x",-22.5)
        box(x,6.93,12.9,.37,.36,2.41,1,"E-pack","x",-22.5)
        box(x,7.36,11.67,.37,1.56,.41,1,"E-pack","x",22.5)
    save()
    (assets / "items/magnum_controller.json").write_text(
        json.dumps({"model":{"type":"minecraft:model","model":"funnel:item/magnum_controller"}})+"\n")


magnum()


def neozeong():
    global name, file, model, parts, groups
    assets = root / "resourcepack/assets/funnel"
    palette = {"0": "funnel:item/neozeong_palette", "particle": "#0"}
    name = "neozeong_hull"
    file = assets / f"models/item/{name}.json"
    model = dict(ambientocclusion=False, textures=palette, display={"fixed":{"rotation":[0,180,0]}})
    parts, groups = [], {}

    from PIL import Image
    # Burgundy shadows, oxblood lacquer, titanium and ceramic trim.
    paint = Image.new("RGB", (64,64))
    for i,hexcode in enumerate(("151421","343242","555665","898896",
            "b6b6bd","fff6ee","641828","932331","bb3241","d7464c",
            "ed6260","ff9785","da8b21","ffcb44","fff2ab","72ffbf")):
        x,y=i%4*16,i//4*16
        paint.paste("#"+hexcode,(x,y,x+16,y+16))
    paint.save(assets/"textures/item/neozeong_palette.png")

    def roundel(x,y,z,r,d,c,axis="z"):
        # Overlapping square sections form an octagon with flat, flush rims.
        for angle in (0,45):
            dims = (1.414*r,1.414*r,d) if axis=="z" else (1.414*r,d,1.414*r)
            box(x,y,z,*dims,c,"Castings",axis,angle)

    def nozzle(x,y,z,r):
        for i,(k,c) in enumerate(((1,3),(.83,1),(.66,0),(.36,2),(.21,0))):
            if r<.6:
                if i in (0,2):
                    box(x,y,z+i*.085,1.56*r*k,1.56*r*k,.22,c)
            else:
                roundel(x,y,z+i*.085,r*k,.22,c)

    # Continuous keel, inset waist and sealed central apron.
    box(8,10,1,5.6,11,6,1)
    box(8,10.6,4,3.7,5,2,7)
    box(8,9,4.9,2.7,2,.6,2)
    box(8,8.1,2,8,1.4,7.6,2)
    box(8,7,5.5,3.8,2.5,1,3)
    box(8,5.2,5,3.6,4,2.8,8)
    box(8,3.7,6.4,2.85,3.3,1,10)
    box(8,3.6,7,1.1,2.35,.22,4)
    box(8,3.6,7.15,.65,1.88,.16,0)
    box(8,3.6,7.25,.33,1.45,.08,2)
    box(8,6.9,6.25,1.4,1.8,.4,4)
    # Rear thruster pack under the waist.
    for x in (6.1,9.9):
        for y,r,c in ((1.8,1.6,1),(.3,1.76,2),(-.12,1.82,0)):
            tube(x,y,-1,r,1.8 if y>0 else .42,c,"Verniers","y")
    # Tangent segments, backed by a darker rim. Keep the crown below y=32.
    for i in range(48):
        a = i*pi/24
        rot = ((i+6)%12-6)*7.5
        for r,w,z,c in ((18.92,1.05,-7,12),(18.85,.66,-6.93,13),(18.68,.19,-6.84,14)):
            dims = (w, .1311*r+.09)
            if ((i+6)//12)%2:
                dims = dims[::-1]
            box(8+r*cos(a),12+r*sin(a),z,*dims,.45,c,"Shard","z",rot,True)
        if i%6==0:
            box(8+18.86*cos(a),12+18.86*sin(a),-6.68,.81,.81,.27,14,"Shard","z",45,True)

    arms = {}
    # Recessed collar, Sinanju helm and layered chest escutcheon.
    box(8,14.87,3.35,1.05,3,1.7,6)
    box(8,14.15,5,2.56,2,1.54,6)
    tube(8,15.79,5.71,1.04,1.48,8,"Helm")
    box(8,16.48,5.95,1.35,.51,1.29,9)
    box(8,15.72,6.56,1.84,.62,.33,0)
    box(8,15.76,6.76,.53,.32,.14,15,lit=True)
    box(8,15.22,6.72,.54,.64,.32,1)
    box(8,15.05,6.93,.34,.36,.13,7)
    box(8,16.16,6.83,.45,.45,.18,10,"Crest","z",45)
    for i in range(7):
        box(8,16.53+i*.27,6.75-i*.09,.38-i*.05,.32,.34-i*.035,10,"Horn","x",-18)
    box(8,14.38,6.03,2.1,1.11,.35,0)
    box(8,14.15,6.29,.11,.78,.12,14)
    box(8,12.36,5.79,2.96,2.75,1.39,8)
    box(8,12.69,6.19,2.12,2.12,.88,9,"Keel","z",45)
    nozzle(8,13.4,6.68,.26)
    nozzle(8,10.66,6.03,.4)
    for s in sides:
        def p(x,y,z,w,h,d,c,a=0):
            box(8+s*x,y,z,w,h,d,c,"Carapace","z",s*a)
        # Cheek guards, collar and overlapping breastplates
        p(.89,15.48,6.64,.34,.94,.36,9,-16)
        p(.59,16.18,6.77,1.03,.21,.21,9,18)
        p(.69,15.29,6.82,.19,.62,.13,3,-24)
        p(1.36,14.55,6.13,.71,.85,.42,8,32)

        # Cross sections along the inclined long axis of each armor shell.
        def shell(cx,cy,cz,length,height,depth,angle,count):
            tilt = math.radians(angle)
            step = length/count
            for i in range(count):
                t = (i+.5)*2/count-1
                r = math.sqrt(1-t*t)
                x = cx+t*length*.5*cos(tilt)
                y = cy+t*length*.5*sin(tilt)
                for level,h,d,c in ((0,1,.69,7),(.04,.81,.93,8),
                                     (.12,.54,1,9),(.36,.21,.78,10)):
                    offset = height*r*level
                    p(x-offset*sin(tilt),y+offset*cos(tilt),cz,
                      step+.004,height*r*h,depth*r*d,c,angle)
                    # The larger adjacent section covers the inward end.
                    if t:
                        parts[-1]["faces"].pop("west" if s*t > 0 else "east")
                    if level == .36:
                        parts[-1]["faces"].pop("down")

        shell(2.86,12.71,5.28,4.88,3.43,3.46,25,11)
        p(2.32,11.16,6.11,2.22,.54,.53,7,25)
        for j in range(3):
            p(1.75,10.52-j*.34,5.68,1.03,.17,.19,3,18)
        p(1.91,15.98,4.34,.59,2.72,.86,8,-31)
        p(1.99,16.04,4.82,.2,2.66,.15,10,-31)
        p(1.77,14.95,5.21,1.86,.86,1.24,6,45)
        p(1.81,15.05,5.89,1.69,.54,.32,9,45)
        for k in range(3):
            p(.46-.11*k,14.63-.255*k,6.269,.99-.25*k,.105,.08,14,22.5)
        p(.88,14.71,6.26,.16,.45,.12,12,-22.5)
        p(2.3,10.32,4.78,1.36,1.61,.9,7,22.5)
        p(2.25,9.57,5.28,.88,.21,.14,5,22.5)
        p(2.7,8.35,4.68,3.97,1.38,1.6,2,22.5)
        # Paired waist emitters: recessed ceramic bezel, copper contacts and lens.
        x = 8+s*4.46
        p(4.46,9.05,4.35,2.28,2.1,2.9,6,22.5)
        for z,r,c in ((5.88,1.05,1),(6.05,.94,3),(6.22,.79,0),(6.39,.59,2),(6.56,.43,1)):
            roundel(x,9.05,z,r,.21,c)
        for j in range(8):
            a=j*pi/4
            box(x+.71*cos(a),9.05+.71*sin(a),6.39,.15,.15,.16,12,"Contacts")
        box(x,9.05,6.72,.4,.4,.17,15,"Lens","z",45,True)
        p(5.25,3.52,6.37,2.32,.15,.12,7)
        for k in range(3):
            p(3.1+.29*k,3.11,6.51,.14,.43,.09,4,-22.5)
        # Paired scabbards and locking collars on the rear deck.
        p(2.29,13.51,-3.55,3.71,4.39,5.3,7)
        p(2.29,15.71,-3.41,3.19,.56,5.15,9)
        p(2.29,13.38,-6.29,2.89,2.96,.5,2)
        p(2.29,13.38,-6.59,2.31,2.37,.22,0)
        p(2.29,13.38,-6.77,1.42,1.65,.28,1)
        # Raked shoulder shells taper outward to blade antennae.
        shell(6.49,15.74,2.13,10.06,5.36,7.02,17,19)
        p(5.87,13.48,4.57,4.34,1.27,1.11,8,18)
        p(5.84,12.91,5.13,3.66,.11,.14,6,18)
        for x,y,z in ((6.34,16.03,5.64),(9.12,17.16,4.96)):
            for dz,r,c in ((0,.74,6),(.2,.61,2),(.34,.47,4),(.43,.26,3)):
                tube(8+s*x,y,z+dz,r,.78 if not dz else .32,c)
        for i in range(24):
            t=i/24
            x=10.2+3.15*t
            w=2.68*(1-t)**.83
            y=17.1+i*.598
            p(x,y,1,w,.613,1.95*w,8)
            p(x+.16*w,y,1+.43*w,.48*w,.611,1.22*w,10)
            if 2<i<18:
                p(x-.17*w,y,1+w,.29*w,.61,.28,2 if i<17 else 6)
        p(10.4,13,1,2.3,8,4,8,22.5)
        p(11,12.5,2,1.5,6.5,3,9,22.5)
        nozzle(8+s*9.7,14.3,5,1.2)
        # Folded rear manipulators stay behind the shoulder outline.
        for j in range(2):
            x=7.2+j*2.4
            p(x,12,-3,2.3,7,3,6,22.5)
            p(x+1,8,-3,2.15,4,2.8,8)
            for k in range(3):
                p(x+.36+k*.63,5.6,-3,.51,1.65,.9,2)
        # Articulated upper arm and five closely grouped metal finger barrels.
        arm_start = len(parts)
        p(7.7,11,2,3.25,5.8,3.4,1,22.5)
        for j in range(4):
            p(7.55+j*.32,11.9-j*.77,3.9,2.6,.64,.7,2,22.5)
        for offset in (-1,1):
            p(8.02+offset,10.58,4.48,.39,3.5,.42,1,22.5)
            p(8.16+offset,10.24,4.74,.21,2.27,.24,4,22.5)
        for r,z,c in ((1.31,5.67,1),(1.04,5.91,3),(.76,6.14,0),(.43,6.32,2)):
            roundel(8+s*8.81,8.72,z,r,.29,c)
        p(8.9,8.5,3.6,2.75,2.9,3.9,6)
        p(8.9,8.5,5.55,1.7,1.9,.45,3)
        # Tapered forearm with a chamfered cuff and inset barrel carrier.
        for i in range(11):
            t = i/10
            r = 1.57+.47*sin(pi*t)-.21*t
            x = 8+s*(9.06+.64*t)
            y,z = 8.1-2.36*t,4.35+4.96*t
            for w,h,c in ((1,.49,7),(.87,.78,8),(.62,.96,9),(.34,1,10)):
                box(x,y,z,2*r*w,1.92*r*h,.57,c,"Gauntlet","x",25.45)
        for z,r,c in ((9.45,1.68,6),(9.64,1.55,4),(9.79,1.44,1)):
            tube(8+s*9.7,5.54,z,r,.25,c,"Cuff")
        p(9.7,5.52,9.85,2.83,1.84,.21,2)
        for dx,dy in ((-.95,.53),(0,.53),(.95,.53),(-.52,-.5),(.52,-.5)):
            x=8+s*(9.7+dx)
            y=5.45+dy
            tube(x,y,11,.45,2.78,2)
            tube(x,y,11.54,.49,.25,3)
            tube(x,y,12.36,.46,.29,4)
            tube(x,y,12.53,.32,.08,0)
        arms["arm_l" if s < 0 else "arm_r"] = parts[arm_start:]
        # Flared skirt with staggered armor panels.
        for i in range(14):
            t=i/13
            w=4.75+3.2*t
            y=7.42-i*.39
            p(w/2,y,1,w,.41,7.5+2*t,7)
            p((w+1.7)/2,y,5,w-1.7,.41,1.2+1.45*t,9)
            p(w-.55,y,3.4,1.16,.41,4,8)
            p(2.33+t,y,5.71+.72*t,.13,.4,.09,6)
        p(4.53,5.02,6.44,2.84,4.35,.31,7,13)
        p(4.53,5.12,6.63,2.55,4.11,.23,8,13)
        p(3.25,5.33,6.78,.12,3.79,.1,10,13)
        p(6.52,4.67,5.96,.84,4.76,.5,7,24)
        p(5.2,2.93,6.81,2.17,.48,.16,5)
        p(5.2,2.93,6.93,1.86,.26,.11,6)
        p(2.8,2.6,6.4,.84,.75,.15,3)
        # Splayed long tanks, one white identification band per side.
        # Continuous tilted sections keep stripes perpendicular to tank axes.
        def tank(t,z,w,h,d,c):
            p(4.25+t*sin(pi/15),2.5-t*cos(pi/15),z,w,h,d,c,12)
        for start,end,r,c in (
            (0,2,2.36,7),(2,2.38,2.59,6),(2.38,6,2.54,8),
            (6,6.12,2.55,7),(6.12,12.2,2.54,8),(12.2,13.55,2.54,5),
            (13.55,16.3,2.54,8),(16.3,16.69,2.36,6),
            (16.69,17,2.14,2),(17,17.34,1.87,0),(17.34,17.59,1.54,3)):
            for k in range(5):
                shade = (7,8,8,9,8)[k] if c==8 else c
                tank((start+end)/2,0,2*r*cos(k*pi/10),end-start,
                     2*r*sin((k+1)*pi/10),shade)
                # Only the outermost cap faces can be seen at equal-radius joints.
                faces = parts[-1]["faces"]
                if start in (6.12,12.2,13.55):
                    faces.pop("up")
                if end in (6,12.2,13.55):
                    faces.pop("down")
        tank(14.83,2.56,.52,3.51,.21,6)
        tank(14.85,2.71,.19,2.32,.13,3)
        for y in (6,12):
            for z,r,c in ((-4,2,2),(-4.4,1.7,0),(-4.7,1.2,6)):
                roundel(8+3*s,y,z,r,.5,c)
    # Cull only faces fully buried in another unrotated solid.
    solids = [e for e in parts if "rotation" not in e]
    for e in solids:
        lo,hi = e["from"],e["to"]
        for other in solids:
            if other is e:
                continue
            a,b = other["from"],other["to"]
            if any(a[i]>hi[i] or b[i]<lo[i] for i in range(3)):
                continue
            for i,(neg,pos) in enumerate((("west","east"),("down","up"),("north","south"))):
                if any(a[k]>lo[k] or b[k]<hi[k] for k in range(3) if k!=i):
                    continue
                if a[i]<lo[i]<=b[i]:
                    e["faces"].pop(neg,None)
                if a[i]<=hi[i]<b[i]:
                    e["faces"].pop(pos,None)
    parts = [e for e in parts if e["faces"]]
    save()
    # Keep the complete hull for the inventory icon. Split at the shoulder for riding.
    arm_ids = {id(e) for arm in arms.values() for e in arm}
    arms["torso"] = [e for e in parts if id(e) not in arm_ids]
    for suffix, mesh in arms.items():
        key = "neozeong_" + suffix
        geometry = dict(model, elements=[e for e in mesh if e["faces"]])
        (file.parent / (key+".json")).write_text(json.dumps(geometry,separators=(",",":"))+"\n")
        (assets / "items" / (key+".json")).write_text(json.dumps(
            {"model":{"type":"minecraft:model","model":"funnel:item/"+key}})+"\n")
    # Pocket-size controller uses the same mesh, independent of the display scale.
    controller = "neozeong_controller"
    pose = dict(rotation=[12,165,0],scale=[.29]*3)
    (file.parent / (controller+".json")).write_text(json.dumps(dict(
        parent="funnel:item/"+name,textures=palette,display=dict(gui=pose,
        firstperson_lefthand=dict(rotation=[0,180,0],scale=[0]*3),
        firstperson_righthand=dict(rotation=[0,180,0],scale=[0]*3),
        thirdperson_lefthand=dict(scale=[0]*3),thirdperson_righthand=dict(scale=[0]*3),ground=pose))))
    for key in (name,controller):
        (assets / "items" / (key+".json")).write_text(json.dumps(
            {"model":{"type":"minecraft:model","model":"funnel:item/"+key}})+"\n")


neozeong()


def vsbr():
    global name, file, model, parts, groups
    assets = root / "resourcepack/assets/funnel"
    for role in ("cannon","controller"):
        name = "vsbr_"+role
        file = assets / f"models/item/{name}.json"
        pose = {"fixed":{"rotation":[0,180,0]}}
        if role == "controller":
            pose["gui"] = dict(rotation=[18,126,-30],scale=[.6]*3,translation=[-3,-1,0])
            for mode in ("firstperson","thirdperson"):
                for hand in ("left","right"):
                    pose[mode+"_"+hand+"hand"] = dict(scale=[0]*3)
        model = dict(ambientocclusion=False,textures={"0":"funnel:item/heavy_weapon_palette","particle":"#0"},display=pose)
        parts,groups=[],{}
        box(8,8,12,2.5,2.8,20,1)
        box(8,8,6,3.4,4.4,9,6)
        box(8,8,2,3.6,4.6,1,2)
        box(8,8,1.4,2.6,3,.3,0)
        box(8,8,10,3.7,4.7,1.25,4)
        for side in sides:
            x=8+side*1.6
            box(x,8,6,.5,3.6,5.8,7)
            tube(x+side*.35,8,7,1.16,.42,2,"Pivot","x")
            tube(x+side*.6,8,7,.69,.18,0,"Pivot","x")
            box(x,8,13.7,.64,3.8,5.86,7)
            box(x,8,17.1,.54,3.36,1.34,6,"Cheek","x",22.5)
            box(x+side*.36,8.8,13.4,.12,.44,4.7,8)
            for j in range(3):
                box(x+side*.38,7.6,12+j*.74,.14,1.1,.38,0,"Vent","x",22.5)
            box(8,8+side*1.06,22.9,2.66,1.28,12,4)
            box(8,8+side*1.74,21,1.74,.24,7,5)
            box(8,8+side*.9,29.4,2.25,.91,1,3)
        box(8,8,25,2.2,.8,10,0)
        box(8,8,30.05,1.72,.5,.21,14,lit=True)
        box(8,10.15,14,1.3,.65,3.2,1)
        box(8,10.15,15.66,1,.44,.18,14,lit=True)
        save()
        (assets/"items"/(name+".json")).write_text(json.dumps(
            {"model":{"type":"minecraft:model","model":"funnel:item/"+name}})+"\n")


vsbr()
