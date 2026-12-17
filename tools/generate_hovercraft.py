"""Author the three low-hover hulls with the existing vehicle material atlas."""

import argparse
import json
import math
from math import sin, pi
from pathlib import Path

PACK = Path("resourcepack/assets/funnel/models/item")
MATERIALS = (
    "charcoal",
    "deck",
    "alloy",
    "silver",
    "white",
    "red",
    "redLight",
    "blue",
    "blueLight",
    "gold",
    "thruster",
    "black",
    "navy",
    "metal",
)
UVS = {
    name: [i % 4 * 4 + 1, i // 4 * 4 + 1, i % 4 * 4 + 3, i // 4 * 4 + 3]
    for i, name in enumerate(MATERIALS)
}
FACES = ("north", "south", "east", "west", "up", "down")


def part(lo, hi, material, rotation=None):
    result = {
        "from": lo,
        "to": hi,
        "faces": {face: {"texture": "#0", "uv": UVS[material]} for face in FACES},
    }
    if rotation:
        origin, axis, angle = rotation
        result["rotation"] = {"origin": origin, "axis": axis, "angle": angle}
    return result


def pair(parts, lo, hi, material, rotation=None):
    parts.append(part(lo, hi, material, rotation))
    mirrored = None
    if rotation:
        origin, axis, angle = rotation
        mirrored = (
            [16 - origin[0], origin[1], origin[2]],
            axis,
            -angle if axis != "x" else angle,
        )
    parts.append(
        part([16 - hi[0], lo[1], lo[2]], [16 - lo[0], hi[1], hi[2]], material, mirrored)
    )


def skin(parts, stations, bottom, top, material, pitch=1.25, mirrored=False):
    profile(
        parts,
        [(*station, bottom, top) for station in stations],
        material,
        pitch,
        mirrored,
    )


def profile(parts, stations, material, pitch=1.25, mirrored=False):
    """Skin transverse stations whose width and height can both taper."""
    strips = []
    for (z0, *shape0), (z1, *shape1) in zip(stations, stations[1:]):
        count = max(1, math.ceil((z1 - z0) / pitch))
        for index in range(count):
            t = (index + 0.5) / count
            start = round(z0 + index * (z1 - z0) / count, 4)
            end = round(z0 + (index + 1) * (z1 - z0) / count, 4)
            shape = tuple(round(a + (b - a) * t, 4) for a, b in zip(shape0, shape1))
            if strips and strips[-1][0] == shape and strips[-1][2] == start:
                strips[-1] = (shape, strips[-1][1], end)
            else:
                strips.append((shape, start, end))
    for (left, right, bottom, top), start, end in strips:
        if mirrored:
            pair(parts, [left, bottom, start], [right, top, end], material)
        else:
            parts.append(part([left, bottom, start], [right, top, end], material))


def seat(parts, center_z, floor, trim):
    # Nothing crosses the center of the seat above trim level.
    parts.extend(
        [
            part(
                [4.85, floor, center_z - 2.65],
                [11.15, floor + 0.43, center_z + 2.3],
                "deck",
            ),
            part(
                [5.1, floor + 0.4, center_z - 2.58],
                [10.9, floor + 1.85, center_z - 1.96],
                "deck",
            ),
            part(
                [5.25, floor + 0.52, center_z - 1.89],
                [10.75, floor + 0.75, center_z + 0.72],
                "charcoal",
            ),
        ]
    )
    pair(
        parts,
        [4.08, floor, center_z - 2.75],
        [4.87, floor + 1.34, center_z + 2.36],
        trim,
    )


def intake(parts, cx, cy, z, width, height, outward=1):
    low, high = sorted((z, z + outward * 0.14))
    parts.append(
        part(
            [cx - width / 2, cy - height / 2, low],
            [cx + width / 2, cy + height / 2, high],
            "charcoal",
        )
    )
    for i in range(1, 6):
        x = cx + width * (i / 6 - 0.5)
        a, b = sorted((z + outward * 0.13, z + outward * 0.19))
        parts.append(
            part(
                [round(x, 3), cy - height * 0.40, a],
                [round(x + 0.12, 3), cy + height * 0.40, b],
                "metal",
            )
        )


def duct(parts, x, y, z0, z1, r, material):
    for a, b in [(1, 0.414), (0.707, 0.707), (0.414, 1)]:
        parts.append(
            part([x - a * r, y - b * r, z0], [x + a * r, y + b * r, z1], material)
        )


def nozzle(parts, x, y, z, r):
    for i, (factor, mat) in enumerate(
        [
            (1, "alloy"),
            (0.89, "deck"),
            (0.72, "black"),
            (0.52, "thruster"),
            (0.31, "silver"),
        ]
    ):
        duct(parts, x, y, z - 0.18 * i, z + 1.8 - 0.44 * i, r * factor, mat)


def waverider():
    p = []
    # Ventral shield, exposed red prow and folded chest.
    profile(
        p,
        [
            (-12, 4, 12, 7.2, 10),
            (-3, -0.5, 16.5, 6.2, 11),
            (9, -0.95, 16.95, 6.45, 11.9),
            (16, 1, 15, 7, 10.6),
            (23, 5, 11, 7.55, 9.2),
            (31.8, 7.4, 8.6, 8.21, 8.87),
        ],
        "charcoal",
        1,
    )
    profile(
        p,
        [
            (12, 4, 12, 9, 13),
            (17, 4.38, 11.62, 8.62, 12.45),
            (22, 5.53, 10.47, 8.18, 10.5),
            (29, 6.93, 9.07, 8.18, 9.82),
            (32, 7.53, 8.47, 8.33, 8.95),
        ],
        "red",
        0.67,
    )
    profile(
        p,
        [
            (16, 6, 10, 11.15, 13),
            (21, 6.66, 9.34, 10.45, 11.53),
            (26, 7.6, 8.4, 9.86, 10.07),
        ],
        "redLight",
        0.56,
    )
    profile(
        p,
        [
            (-5, 3, 13, 8, 13),
            (2, 1.34, 14.66, 8, 15.13),
            (10, 0.66, 15.34, 8, 15.13),
            (15, 2.15, 13.85, 9, 13.8),
            (18, 5.4, 10.6, 9.7, 12.42),
        ],
        "blue",
        0.8,
    )
    pair(p, [1.67, 11, 2], [5.36, 15.34, 11.5], "blueLight")
    # Red leading edges follow the dog-leg of each black binder.
    for i in range(42):
        t = (i + 0.5) / 42
        x = 2 - 18 * t
        z = 11.7 - 23 * t + 1.9 * sin(2 * pi * t)
        tail = -4.4 - 10.5 * t
        y = 7.46 + max(0, t - 0.58) * 3
        pair(p, [x, y, tail], [x + 18 / 42, y + 1.18 - 0.73 * t, z], "charcoal")
        pair(
            p,
            [x, y + 0.06, z],
            [x + 18 / 42, y + 1.27 - 0.73 * t, z + 1.29 - 0.78 * t],
            "red",
        )
        if i in (6, 7, 12, 13, 18, 19):
            pair(
                p,
                [x, y + 1.19 - 0.73 * t, z - 2.6],
                [x + 18 / 42, y + 1.25 - 0.73 * t, z - 0.22],
                "deck",
            )
    pair(
        p,
        [-2.53, 9.1, 1],
        [0.2, 11.42, 12.38],
        "white",
        ([-1.16, 10.26, 6.69], "y", 22.5),
    )
    # White folded leg fairings above blue articulated hip blocks.
    pair(p, [-2.67, 9, -7], [4.23, 15.62, 4.3], "deck")
    profile(
        p,
        [
            (-11, -4.4, 1.8, 13.2, 17.3),
            (-7, -6.04, 2.23, 12.05, 19.74),
            (0, -5.6, 2.34, 12.27, 20.68),
            (5, -3.72, 1.88, 14.56, 19.31),
            (7, -2.86, 0.85, 15.24, 17.63),
        ],
        "white",
        0.74,
        True,
    )
    pair(
        p,
        [-3.87, 17.61, -7],
        [0.36, 20.93, 3.63],
        "silver",
        ([-1.75, 19, -2], "x", -22.5),
    )
    pair(
        p,
        [-3.64, 15.13, 4.7],
        [0.42, 17.72, 8.56],
        "charcoal",
        ([-1.6, 16, 6], "x", 22.5),
    )
    pair(p, [-4.17, 14.37, -14.51], [1.4, 17.73, -9.85], "red")
    # Recessed side grilles and the blue leg-to-knee seam.
    pair(p, [-6.18, 14.13, -5.76], [-5.24, 17.42, -1.62], "silver")
    pair(p, [-6.24, 14.86, -5.21], [-6.16, 16.28, -2.23], "charcoal")
    for z in (-4.86, -4.24, -3.62, -3):
        pair(p, [-6.32, 14.94, z], [-6.23, 16.23, z + 0.18], "alloy")
    pair(p, [-5.85, 14, -1.24], [-5.29, 18.53, -0.75], "blue")
    pair(p, [-5.66, 15.86, 0.2], [-4.44, 16.34, 3.84], "blue")
    for x in (-1.42, 17.42):
        nozzle(p, x, 15.97, -14.86, 1.96)
        for i in range(4):
            p.append(
                part(
                    [x - 1.1, 17.79, 5.63 + i * 0.61],
                    [x + 1.1, 18.05, 5.94 + i * 0.61],
                    "deck",
                )
            )
    for x in (4.2, 11.8):
        p.append(part([x - 1.44, 10.81, 14.7], [x + 1.44, 12.45, 15.38], "gold"))
        duct(p, x, 11.63, 15.37, 15.44, 0.53, "black")
    # Offset dorsal rifle with green scope and long central stabiliser.
    p.extend(
        [
            part([2.44, 15.11, -1], [5.94, 19.16, 16.32], "charcoal"),
            part([3.1, 16.07, 16], [5.28, 18.91, 22.51], "black"),
            part([3.41, 18.93, 8], [4.97, 20.93, 10.5], "deck"),
            part([3.66, 19.32, 10.49], [4.72, 20.61, 10.65], "thruster"),
            part([2.33, 17.31, 7], [6, 17.65, 13.11], "gold"),
            part(
                [6.81, 12, -15.95],
                [9.19, 16.26, 2],
                "charcoal",
                ([8, 14, -7], "x", 22.5),
            ),
            part(
                [6.76, 15.68, -15.94],
                [9.24, 16.54, -6],
                "red",
                ([8, 14, -7], "x", 22.5),
            ),
        ]
    )
    duct(p, 4.19, 17.49, 22, 28.58, 0.57, "metal")
    duct(p, 4.19, 17.49, 28.58, 28.69, 0.48, "black")
    return p


def base_jabber():
    p = []
    profile(
        p,
        [
            (-15, -1, 17, 6, 9.1),
            (-9, -5.6, 21.6, 5.4, 9.36),
            (12, -6.2, 22.2, 5.16, 9.36),
            (20, -4, 20, 5.8, 9.24),
            (24, 5.2, 10.8, 6.87, 8.1),
        ],
        "deck",
        1,
    )
    for x in (1, 8, 15):
        for z in (-11, -4, 3, 10):
            p.append(
                part(
                    [x - 3.42, 9.32, z],
                    [x + 3.42, 9.58, z + 6.88],
                    "alloy" if x != 8 else "deck",
                )
            )
            for dx in (-2.98, 2.98):
                for dz in (0.46, 6.31):
                    p.append(
                        part(
                            [x + dx - 0.13, 9.58, z + dz],
                            [x + dx + 0.13, 9.63, z + dz + 0.26],
                            "metal",
                        )
                    )
    seat(p, 8, 9.59, "alloy")
    seat(p, -3.32, 9.59, "alloy")
    profile(
        p,
        [
            (-15, -8, -1, 7.2, 10.6),
            (-8, -12.15, -2.73, 6.1, 11.71),
            (5, -13.45, -3.36, 5.25, 12.2),
            (14, -12.68, -3.56, 5.8, 11.83),
            (21, -10.7, -2.99, 6.27, 10.95),
            (24, -8.5, -2.3, 6.55, 10.28),
        ],
        "alloy",
        0.85,
        True,
    )
    profile(
        p,
        [
            (-12, -8, -4, 10, 11.63),
            (2, -11.62, -4.36, 10, 12.64),
            (13, -10.44, -4.75, 10, 12.13),
            (19, -9.55, -3.84, 10, 11.43),
        ],
        "silver",
        1,
        True,
    )
    pair(p, [-9.21, 11.32, 15.2], [-4.72, 12.22, 17.64], "white")
    pair(
        p, [-9.29, 10, -14.44], [-8.63, 17.62, -7], "alloy", ([-9, 11, -10], "z", 22.5)
    )
    pair(
        p, [-3.32, 9.47, -15.9], [-2.81, 14, -6.8], "silver", ([-3, 11, -11], "x", 22.5)
    )
    pair(
        p,
        [-15.64, 7.28, 13.12],
        [-10.06, 8, 17.27],
        "silver",
        ([-13, 7.7, 15], "y", -22.5),
    )
    pair(
        p,
        [-1.11, 9.57, -10.9],
        [3.26, 11.88, -9.81],
        "alloy",
        ([1, 10.7, -10], "x", 22.5),
    )
    for x in (-5.55, 21.55):
        intake(p, x, 8.37, 24, 5.84, 3.24)
        nozzle(p, x, 8.38, -14.9, 2.68)
        for i in range(4):
            p.append(
                part([x - 2.12, 12.04, 3 + i], [x + 0.58, 12.78, 3.51 + i], "deck")
            )
    for x in (2.2, 13.8):
        p.append(part([x - 2.36, 6.65, 17], [x + 2.36, 10.77, 26.58], "silver"))
        intake(p, x, 8.45, 26.58, 3.89, 2.64)
        for i in range(5):
            p.append(
                part(
                    [x - 1.4, 10.77, 19 + i * 0.68],
                    [x + 1.4, 10.91, 19.29 + i * 0.68],
                    "deck",
                )
            )
    profile(
        p,
        [
            (14, 6.7, 9.3, 8, 9.95),
            (19, 5.83, 10.17, 7.06, 10.86),
            (24, 6.7, 9.3, 7.12, 9.84),
        ],
        "alloy",
        0.7,
    )
    p.append(part([6.91, 8.98, 23.96], [9.09, 9.37, 24.14], "gold"))
    duct(p, 8, 6.51, 18, 30.61, 0.71, "charcoal")
    duct(p, 8, 6.51, 30.61, 30.73, 0.51, "black")
    return p


def dendrobium():
    p = []
    # Lower keel runs behind the open saddle. The two containers rise outwards.
    profile(
        p,
        [
            (-8.35, 2, 14, 6.1, 15.5),
            (-8, -1, 17, 4.8, 18.5),
            (0.5, 0.55, 15.45, 5.4, 17.5),
            (4.1, 2.46, 13.54, 5.5, 13.2),
        ],
        "charcoal",
        1,
    )
    profile(
        p,
        [
            (0, 1.14, 14.86, 5.5, 8.21),
            (10, 3, 13, 5, 8.18),
            (16, 5.85, 10.15, 6.62, 8.41),
        ],
        "deck",
        0.75,
    )
    seat(p, 8, 8.18, "white")
    p.extend(
        [
            part([5.33, 8.45, 4], [10.67, 12.67, 5.61], "navy"),
            part([6.11, 11.81, 5.58], [9.89, 12.8, 5.86], "blue"),
            part([7, 7, 15.4], [9, 8.7, 16.13], "red"),
        ]
    )
    pair(
        p, [2.34, 7.53, 9.82], [5.86, 10.32, 15.13], "white", ([4.1, 9, 12], "y", 22.5)
    )
    pair(p, [-4.92, 10, -8.27], [1.42, 22, 4.6], "alloy", ([-2, 16, 0], "z", 22.5))
    pair(p, [-5.77, 11, -6.22], [0.14, 21.42, 5.52], "white", ([-2, 16, 0], "z", 22.5))
    # Build faceted container cross sections along X instead of stacking flat boxes.
    for i in range(36):
        x = 4.96 - (i + 1) * 0.58
        u = (i + 0.5) / 36
        h = 22.72 + 3.18 * min(u / 0.61, 1) - 3.86 * max(0, (u - 0.61) / 0.39)
        depth = min(4.46, 2.58 + u * 19, 1.86 + 10.5 * (1 - u))
        z = 14.24 - 4.68 * max(0, (u - 0.67) / 0.33)
        back = -8.45
        # Raised perimeter and segmented panel lines on the aft doors.
        if i not in (21, 22):
            pair(
                p,
                [x, h - depth + 0.33, back - 0.17],
                [x + 0.58, h + depth - 0.31, back],
                "silver",
            )
            pair(
                p,
                [x, h - depth + 0.52, back - 0.24],
                [x + 0.58, h + depth - 0.52, back - 0.17],
                "white",
            )
            pair(
                p,
                [x, h - 0.71, back - 0.31],
                [x + 0.58, h - 0.57, back - 0.24],
                "alloy",
            )
            pair(
                p,
                [x, h + depth - 0.34, back - 0.59],
                [x + 0.58, h + depth + 0.16, back + 0.54],
                "white",
            )
            if i in (5, 15, 28):
                for delta in (-1.68, 1.52):
                    duct(p, x + 0.29, h + delta, -8.97, -8.66, 0.54, "metal")
                    duct(p, 16 - x - 0.29, h + delta, -8.97, -8.66, 0.54, "metal")
                    pair(
                        p,
                        [x - 0.04, h + delta - 0.32, -9.06],
                        [x + 0.62, h + delta + 0.32, -8.96],
                        "silver",
                    )
        else:
            pair(
                p,
                [x, h + depth - 0.56, back - 0.81],
                [x + 0.58, h + depth + 1.07, back + 1.3],
                "silver",
            )
        if i in (21, 22):
            pair(
                p,
                [x, h - depth + 0.26, back + 0.65],
                [x + 0.58, h + depth - 0.48, z - 0.28],
                "deck",
            )
            continue
        pair(p, [x, h - depth, back], [x + 0.58, h + depth, z - 1.55], "white")
        pair(
            p,
            [x, h - depth + 0.73, z - 1.55],
            [x + 0.58, h + depth - 0.6, z - 0.18],
            "white",
        )
        pair(
            p,
            [x, h - depth + 0.38, z - 0.18],
            [x + 0.58, h - depth + 1.12, z],
            "silver",
        )
        pair(
            p, [x, h - depth - 0.78, back + 1], [x + 0.58, h - depth, z - 1.47], "deck"
        )
        if 2 <= i <= 18 or 25 <= i <= 30:
            top = h + depth
            for center in (-4.64, 4.32):
                pair(
                    p,
                    [x, top - 0.05, center - 3.79],
                    [x + 0.58, top + 0.11, center + 3.79],
                    "alloy",
                )
                if i not in (2, 18, 25, 30):
                    pair(
                        p,
                        [x, top + 0.11, center - 3.51],
                        [x + 0.58, top + 0.21, center + 3.51],
                        "silver",
                    )
                if i in (5, 15, 27):
                    pair(
                        p,
                        [x, top + 0.21, center - 1.14],
                        [x + 0.58, top + 0.43, center + 1.14],
                        "deck",
                    )
        if i % 5 == 1:
            pair(
                p,
                [x, h - depth - 0.99, back + 2],
                [x + 0.35, h - depth - 0.74, z - 1.8],
                "metal",
            )
    for x in (-6.35, -1.68, 17.68, 22.35):
        p.append(part([x - 2.13, 18.77, 11.45], [x + 2.13, 22.24, 14.12], "navy"))
        for i in range(4):
            for j in range(3):
                cx = x + (i - 1.5) * 0.9
                cy = 19.52 + j * 0.93
                p.append(
                    part(
                        [cx - 0.33, cy - 0.33, 14.12],
                        [cx + 0.33, cy + 0.33, 14.23],
                        "black",
                    )
                )
                p.append(
                    part(
                        [cx - 0.21, cy - 0.21, 14.23],
                        [cx + 0.21, cy + 0.21, 14.3],
                        "gold",
                    )
                )
    # Port gun and starboard field generator.
    for x in (-9.65, 23.2):
        duct(p, x, 12.3, -9, 9, 3.78, "silver")
        duct(p, x, 12.3, 1, 7, 4.14, "white")
        p.append(part([x - 1.56, 14, -6], [x + 1.56, 21, 8.4], "alloy"))
        p.append(part([x - 1.85, 17.83, -7], [x + 1.85, 19.43, 10], "white"))
    for a, b, r, c in [
        (8, 13, 2.64, "white"),
        (12.96, 15, 1.64, "alloy"),
        (14.94, 31.62, 1.01, "white"),
        (31.6, 31.88, 1.17, "silver"),
        (31.88, 31.96, 0.81, "black"),
    ]:
        duct(p, -9.65, 12.3, a, b, r, c)
    for z in (16, 22.67, 28.95):
        duct(p, -9.65, 12.3, z, z + 0.29, 1.12, "silver")
    for a, b, r, c in [
        (8, 15.28, 4.87, "white"),
        (15.28, 15.64, 4.34, "silver"),
        (15.64, 15.8, 3.87, "charcoal"),
        (15.8, 15.89, 3.52, "deck"),
        (15.89, 16.23, 0.61, "metal"),
    ]:
        duct(p, 23.2, 12.3, a, b, r, c)
    for angle in (45, -45, 0):
        p.append(
            part(
                [19.52, 12.17, 15.89],
                [26.88, 12.43, 16.12],
                "navy",
                ([23.2, 12.3, 16], "z", angle) if angle else None,
            )
        )
    # Bridge the doors behind the rider without obstructing the saddle.
    p.append(part([4.88, 20.26, -8.32], [11.12, 24.14, 3.6], "metal"))
    for x in (6.23, 9.77):
        duct(p, x, 21.51, -8.91, -8.31, 0.92, "alloy")
        duct(p, x, 21.51, -9.16, -8.9, 0.55, "deck")

    def bell(x, y, z0, z1, r, material):
        for i in range(7):
            theta = (i + 0.5) * math.pi / 14
            a, b = r * math.cos(theta), r * math.sin(theta)
            p.append(part([x - a, y - b, z0], [x + a, y + b, z1], material))

    # Four large bells in the upper bank and two staggered under the keel.
    # The lips sit forward of the tips of the stabilisers.
    for x, y in [
        (-2.8, 12.6),
        (4.4, 12.6),
        (11.6, 12.6),
        (18.8, 12.6),
        (1.1, 5.98),
        (14.9, 5.98),
    ]:
        bell(x, y, -8.42, 1.3, 3.53, "white")
        bell(x, y, -8.77, -7.67, 3.39, "alloy")
        bell(x, y, -9.34, -8.72, 3.17, "charcoal")
        bell(x, y, -9.49, -9.33, 2.76, "red")
        bell(x, y, -9.59, -9.48, 2.19, "black")
        bell(x, y, -9.74, -9.58, 1.76, "deck")
        bell(x, y, -9.91, -9.73, 1.18, "charcoal")
        bell(x, y, -10, -9.9, 0.73, "metal")
        for i in range(12):
            theta = i * pi / 6
            cx = x + 2.46 * math.cos(theta)
            cy = y + 2.46 * math.sin(theta)
            p.append(
                part(
                    [cx - 0.095, cy - 0.095, -9.54],
                    [cx + 0.095, cy + 0.095, -9.49],
                    "charcoal",
                )
            )
    # Long upper vanes, equatorial stabilisers and the descending lower pair.
    for x, y, slope in [
        (-2.8, 16.24, 0.08),
        (4.4, 16.24, 0.08),
        (-2.43, 9.24, -0.12),
        (1.1, 2.55, -0.46),
    ]:
        for i in range(16):
            t = (i + 0.5) / 16
            z = -1.2 - (i + 1) * 0.92
            center = y + slope * max(0, -z - 6)
            w = 1.82 - 0.92 * t
            h = 0.94 - 0.42 * t
            cx = x - (1.77 if slope < 0 else 0.54) * t
            pair(
                p,
                [cx - w, center - h, z],
                [cx + w, center + h, z + 0.92],
                "silver" if i == 6 else "white",
            )
    for x in (-9.65, 23.2):
        nozzle_z = -9.2
        duct(p, x, 12.3, nozzle_z, -8.4, 3.3, "white")
        duct(p, x, 12.3, -9.32, nozzle_z, 2.47, "silver")
        duct(p, x, 12.3, -9.46, -9.32, 1.93, "alloy")
    return p


def encode(elements):
    textures = {"0": "funnel:item/hover_vehicle_palette", "particle": "#0"}
    model = {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": elements,
        "display": {
            "fixed": {"rotation": [0, 180, 0]},
            "gui": {"rotation": [25, 205, 0], "scale": [0.7, 0.7, 0.7]},
        },
    }
    return json.dumps(model, separators=(",", ":")) + "\n"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    for builder in (waverider, base_jabber, dendrobium):
        name = builder.__name__.replace("base_jabber", "basejabber")
        file = PACK / (name + "_hull.json")
        content = encode(builder())
        if args.check:
            if file.read_text() != content:
                raise SystemExit(f"Regenerate {file}")
        else:
            file.write_text(content)


if __name__ == "__main__":
    main()
