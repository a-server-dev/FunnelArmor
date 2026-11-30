"""Author the three low-hover hulls with the existing vehicle material atlas."""

import argparse
import json
import math
from pathlib import Path

PACK = Path("resourcepack/assets/funnel/models/item")
MATERIALS = (
    "charcoal", "deck", "alloy", "silver", "white", "red", "redLight",
    "blue", "blueLight", "gold", "thruster", "black", "navy", "metal",
)
UVS = {
    name: [i % 4 * 4 + 1, i // 4 * 4 + 1, i % 4 * 4 + 3, i // 4 * 4 + 3]
    for i, name in enumerate(MATERIALS)
}
FACES = ("north", "south", "east", "west", "up", "down")


def part(lo, hi, material, rotation=None):
    result = {
        "from": lo, "to": hi,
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
        mirrored = ([16 - origin[0], origin[1], origin[2]], axis, -angle if axis != "x" else angle)
    parts.append(part([16 - hi[0], lo[1], lo[2]], [16 - lo[0], hi[1], hi[2]], material, mirrored))


def skin(parts, stations, bottom, top, material, pitch=1.25, mirrored=False):
    profile(parts, [(*station, bottom, top) for station in stations], material, pitch, mirrored)


def profile(parts, stations, material, pitch=1.25, mirrored=False):
    """Skin transverse stations whose width and height can both taper."""
    strips = []
    for (z0, *shape0), (z1, *shape1) in zip(stations, stations[1:]):
        count = max(1, math.ceil((z1 - z0) / pitch))
        for index in range(count):
            t = (index + .5) / count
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
    parts.extend([
        part([4.85, floor, center_z - 2.65], [11.15, floor + .43, center_z + 2.3], "deck"),
        part([5.1, floor + .4, center_z - 2.58], [10.9, floor + 1.85, center_z - 1.96], "deck"),
        part([5.25, floor + .52, center_z - 1.89], [10.75, floor + .75, center_z + .72], "charcoal"),
    ])
    pair(parts, [4.08, floor, center_z - 2.75], [4.87, floor + 1.34, center_z + 2.36], trim)


def intake(parts, cx, cy, z, width, height, outward=1):
    low, high = sorted((z, z + outward * .14))
    parts.append(part([cx - width / 2, cy - height / 2, low],
                      [cx + width / 2, cy + height / 2, high], "charcoal"))
    for i in range(1, 6):
        x = cx + width * (i / 6 - .5)
        a, b = sorted((z + outward * .13, z + outward * .19))
        parts.append(part([round(x, 3), cy - height * .40, a],
                          [round(x + .12, 3), cy + height * .40, b], "metal"))


def waverider():
    parts = []
    # Thin, red-edged swept wings on the lowest layer of the airframe.
    wing = [(-12.5,-16,-10),(-9,-15,-7),(-5,-11.8,-3.25),(1,-7.8,1),
            (6,-4.5,2.25),(10,-1,2.9)]
    skin(parts, wing, 7.38, 8.01, "charcoal", .7, mirrored=True)
    skin(parts, [(z, left, min(right, left+.69)) for z,left,right in wing],
         7.36, 8.08, "red", .7, mirrored=True)
    for x,z in ((-12.9,-7.7),(-8.5,-2.7),(-5.0,2.0)):
        pair(parts,[x,8.005,z],[x+2.9,8.13,z+.28],"deck")

    profile(parts,[(-14,3.4,12.6,7.6,9.8),(-8,.1,15.9,6.3,10.7),
                   (3,-1.9,17.9,6.15,10.9),(13,-.2,16.2,6.4,10.38),
                   (20,3,13,7.2,9.75),(32,7.65,8.35,8.18,8.56)],"charcoal",.85)
    profile(parts,[(13,3.0,13,8.55,10.73),(18,3.6,12.4,8.5,11.30),
                   (22,4.55,11.45,8.38,10.35),(26,5.55,10.45,8.31,9.69),
                   (32,7.67,8.33,8.43,8.84)],"red",.69)
    profile(parts,[(16,4.72,11.28,10.45,11.15),(19,5.07,10.93,10.77,11.2),
                   (22,5.55,10.45,10.20,10.48),(27,6.58,9.42,9.41,9.76),
                   (31.7,7.67,8.33,8.86,8.97)],"redLight",.72)

    # Broad red leading flaps flare at the wing roots before narrowing at midspan.
    profile(parts,[(-10.3,-14.6,-13.33,7.54,8.16),(-6.6,-13.0,-11.75,7.54,8.20),
                   (-2.2,-9.84,-7.61,7.55,8.29),(2.5,-6.91,-3.02,7.56,8.63),
                   (7.1,-3.96,.54,7.60,9.02),(9.8,-1.0,1.83,7.62,8.83)],
            "red",.85,mirrored=True)
    pair(parts,[-5.46,8.40,1.7],[-2.64,8.61,6.75],"redLight",([-4,8.51,4.17],"y",22.5))
    pair(parts,[-2.27,7.02,6.62],[1.82,8.12,11.12],"deck",([-.21,7.59,8.89],"y",22.5))

    # Faceted blue chest over a dark frame. The rim steps down toward the nose.
    profile(parts,[(-5,4.2,11.8,10,12.3),(0,3.15,12.85,10,13.6),
                   (6,2.45,13.55,9.95,15.24),(12,2.8,13.2,10.06,14.98),
                   (16,3.35,12.65,9.9,13.57),(19,5.05,10.95,9.76,11.74)],"blue",.8)
    profile(parts,[(1,5.22,10.78,12.8,13.8),(5.3,4.43,11.57,14.11,15.71),
                   (10.6,4.0,12.0,14.28,15.52),(13.5,4.6,11.4,13.40,14.62),
                   (16.4,5.82,10.18,12.62,13.47)],"blueLight",.8)
    parts.append(part([5.44,14.98,7.1],[10.56,15.85,10.8],"navy",([8,15.38,8.95],"x",22.5)))
    pair(parts,[3.19,11.08,14.2],[5.12,12.21,15.44],"gold",([4.2,11.63,14.8],"y",22.5))
    pair(parts,[-.35,8.62,3.6],[2.8,11.97,12.5],"white",([1.25,10.2,7.9],"y",22.5))
    pair(parts,[-.21,9.54,5.2],[.09,10.1,11.4],"silver",([1.25,10.2,7.9],"y",22.5))

    # Folded white leg armor and engines form the upper layer above the wing.
    legs=[(-14.2,.8,4.7,10.9,17.1),(-11.7,-1.27,5.1,10.45,19.15),
          (-8.7,-1.78,5.24,10.8,19.48),(-4.2,-1.35,5.13,11.15,18.4),
          (.5,-.35,5.01,11.4,16.8),(4.45,1.58,4.77,11.78,14.2)]
    profile(parts,legs,"white",.8,mirrored=True)
    profile(parts,[(z,lo+.7,hi-.6,y1-.4,y1+.62) for z,lo,hi,_,y1 in legs],
            "white",.87,mirrored=True)
    pair(parts,[.67,12.0,2.55],[4.48,16.25,5.72],"charcoal",([2.61,13.8,4.19],"x",-22.5))
    pair(parts,[1.52,12.19,4.1],[3.85,14.68,6.45],"deck")
    profile(parts,[(-10.7,-1.6,-.92,13.64,16.43),(-8.4,-1.96,-1.25,13.3,17.26),
                   (-5.8,-1.72,-.96,13.45,17.2),(-3.9,-1.45,-.84,13.97,16.41)],
            "silver",.9,mirrored=True)
    pair(parts,[-1.98,14.07,-8.41],[-1.60,14.55,-6.65],"deck")
    pair(parts,[-1.86,14.67,-6.20],[-1.52,15.24,-4.87],"blueLight")
    pair(parts,[.19,11.48,-14.3],[4.35,15.87,-12.6],"charcoal")
    pair(parts,[.52,15.58,-14.3],[4.25,17.72,-12.3],"red",([2.4,16.3,-13.3],"x",22.5))
    pair(parts,[.60,16.64,-13.74],[4.1,17.95,-12.82],"redLight")
    for x in (2.4,13.6):
        intake(parts,x,13.91,-14.31,3.4,2.2,-1)
        parts.append(part([x-1.12,13.74,-14.56],[x+1.12,14.12,-14.31],"thruster"))
    pair(parts,[.05,16.1,-13.3],[.89,21.95,-8.19],"charcoal",([.46,16.17,-11.2],"z",22.5))
    pair(parts,[.065,21.53,-13.12],[.87,22.05,-8.49],"redLight",([.46,16.17,-11.2],"z",22.5))

    # Angular cheek plates and gold/black exhaust hardware under the red tail fairings.
    pair(parts,[-1.82,14.15,-8.6],[-1.47,17.30,-4.2],"white",([-1.65,15.7,-6.4],"x",-22.5))
    pair(parts,[-1.33,16.5,-10.55],[-.72,18.15,-7.25],"white",([-.99,17.15,-8.9],"x",22.5))
    pair(parts,[.73,12.89,-14.61],[4.0,14.91,-14.42],"gold")
    pair(parts,[1.08,13.2,-14.79],[3.54,14.58,-14.58],"black")
    pair(parts,[1.58,13.47,-14.93],[3.09,14.32,-14.74],"thruster")

    # The offset rifle rides on a dark articulated frame over the chest.
    parts.extend([
        part([3.45,13.12,-2.75],[5.9,17.23,4.17],"deck",([4.75,15.14,.65],"x",22.5)),
        part([2.93,15.21,3.13],[5.58,17.72,16.9],"charcoal"),
        part([3.16,17.5,4.65],[5.38,18.43,11.0],"deck"),
        part([3.35,16.86,16.7],[5.18,17.94,20.0],"charcoal"),
        part([3.75,17.09,19.79],[4.63,17.88,28.42],"metal"),
        part([3.61,17.03,27.97],[4.76,17.95,28.69],"charcoal"),
        part([3.39,18.27,7.04],[4.41,19.13,8.46],"black"),
        part([3.71,18.47,8.4],[4.1,18.98,8.55],"thruster"),
        part([2.86,16.35,9.62],[3.02,16.62,13.59],"gold"),
    ])
    return parts


def base_jabber():
    parts=[]
    skin(parts,[(-16,-.2,16.2),(-12,-5,21),(-4,-8.6,24.6),(8,-9.5,25.5),
                (17,-7.7,23.7),(23,-2.4,18.4),(27,2.8,13.2)],5.25,8.7,"deck",.9)
    skin(parts,[(-14,-1.6,17.6),(-8,-5.9,21.9),(7,-6.15,22.15),(15,-5,21),
                (19,-.25,16.25)],8.64,9.55,"alloy",1.0)
    fairing=[(-15,-6.5,-.7),(-12,-10.5,-2.3),(-6,-12.45,-3.9),
             (7,-13,-4.3),(16,-11.6,-3.7),(22,-8.3,-2.5),(25,-5.6,-1.2)]
    skin(parts,fairing,7.2,10.65,"alloy",.8,mirrored=True)
    skin(parts,[(z,lo+.65,hi-.42) for z,lo,hi in fairing],10.55,11.54,"silver",.8,mirrored=True)
    skin(parts,[(z,lo+.84,hi-.7) for z,lo,hi in fairing[1:-1]],11.48,11.86,"alloy",.9,mirrored=True)
    for cx, lip in ((-6.2,25.15),(2.3,27.7),(13.7,27.7),(22.2,25.15)):
        parts.append(part([cx-1.83,7.15,20.1],[cx+1.83,9.66,lip-.53],"alloy"))
        parts.append(part([cx-1.56,7.37,lip-.61],[cx+1.56,9.4,lip],"silver"))
        parts.append(part([cx-1.27,9.43,lip-3.1],[cx+1.27,9.69,lip-.85],"white"))
        intake(parts,cx,8.30,lip,2.78,1.55)
    for cx in (-6.6,22.6):
        intake(parts,cx,8.62,-14.76,4.3,1.74,-1)
        parts.append(part([cx-1.8,8.28,-15.02],[cx+1.8,8.63,-14.72],"thruster"))
    pair(parts,[-9.7,11.1,-13],[-8.98,16.8,-6.3],"alloy",([-9.38,11.1,-10.1],"z",22.5))
    pair(parts,[-9.63,16.58,-12.7],[-8.98,17.0,-7.12],"silver",([-9.38,11.1,-10.1],"z",22.5))
    pair(parts,[-5.5,9.7,-12.5],[-4.83,13.23,-8.1],"silver",([-5.17,9.7,-10.4],"z",22.5))
    for z in (-12,-10,-7.9,-5.7,-3.5,3.9,11.4):
        pair(parts,[-3.35,9.54,z],[4.1,9.67,z+.18],"deck")
    for z in (-8.5,-7,-5.5,-4):
        pair(parts,[1.25,9.61,z],[3.05,9.86,z+.27],"gold")
    seat(parts,8,9.57,"alloy")
    seat(parts,-3.32,9.57,"alloy")
    parts.extend([
        part([4,9.5,11.4],[12,10.72,16],"alloy"),
        part([5.1,10.55,14.4],[10.9,10.9,15.6],"deck"),
        part([6,10.74,15.5],[10,11.0,15.81],"gold"),
        part([7.52,7.78,20.4],[8.48,8.75,25.15],"deck"),
    ])
    return parts


def barrel(parts, cx, cy, r, start, end, material):
    for index in range(8):
        left = index / 4 - 1
        right = left + .25
        height = math.sqrt(1 - ((left + right) / 2) ** 2)
        pts=[cx+r*left,cy-r*height,start],[cx+r*right,cy+r*height,end]
        parts.append(part(*([round(x,4) for x in point] for point in pts),material))


def dendrobium():
    parts=[]
    # Deep center spine behind the pilot. From the front it sits below
    # the containers and leaves both the seat and the round unit visible.
    profile(parts,[(-16,2.2,13.8,5.7,15.3),(-10,-.35,16.35,5.4,18.9),
                   (-3,-1.6,17.6,5.45,18.0),(2.8,1.1,14.9,5.99,15.2),
                   (5.2,3,13,6.65,10.65)],"charcoal",1.0)
    profile(parts,[(-5,2.3,13.7,5.3,8.75),(5,2.55,13.45,5.0,9.16),
                   (12,3.5,12.5,5.2,8.4),(16,5.6,10.4,6.1,8.73)],"deck",.85)

    # Raised white containers with faceted fronts and a lowered outer section.
    # Each half leaves a dark seam between its inner and outer armor.
    inner=[(-13.8,-7.35,5.36,20,25.08),(-10.0,-8.6,5.1,19.8,26.25),
           (1,-8.83,5.25,19.6,26.55),(9.5,-8.9,4.85,19.7,26.92),
           (12.9,-8.03,4.1,19.95,26.0),(15.1,-6.91,3.62,21.28,25.02)]
    outer=[(-11.5,-11.04,-8.1,19.65,23.23),(-6.8,-14.65,-8.55,18.35,25.14),
           (2.6,-15.95,-9.03,18.12,24.97),(8.1,-15.3,-9.1,18.44,24.55),
           (11.97,-13.75,-8.7,19.1,23.75),(13.6,-11.26,-8.32,20.23,22.52)]
    profile(parts,inner,"white",.75,mirrored=True)
    profile(parts,outer,"white",.8,mirrored=True)
    for shell in (inner,outer):
        profile(parts,[(z,lo+.25,hi-.22,y0-1.25,y0+.11) for z,lo,hi,y0,_ in shell],
                "alloy",.95,mirrored=True)
        profile(parts,[(z,lo+.44,hi-.41,y1-.41,y1+.58) for z,lo,hi,_,y1 in shell],
                "white",.93,mirrored=True)
    pair(parts,[-9.14,18.45,-10.0],[-8.22,23.82,12.5],"deck")
    pair(parts,[-8.75,21.7,12.3],[-8.24,24.85,13.76],"metal")
    for x,z,y in ((-11.8,9.8,19.87),(-6.35,12.94,21.02),(-1.68,13.35,21.02)):
        pair(parts,[x-1.32,y-1.2,z-.64],[x+1.32,y+.36,z+.9],"navy",
             ([x,y,z],"x",-22.5))
        for dx in (-.68,-.23,.23,.68):
            pair(parts,[x+dx-.13,y-.77,z+.86],[x+dx+.13,y-.36,z+1.01],"gold",
                 ([x,y,z],"x",-22.5))
    pair(parts,[-8.20,26.23,-5.86],[-6.68,29.45,-1.66],"white",([-7.44,26.23,-3.76],"x",-22.5))
    pair(parts,[-8.03,28.47,-5.66],[-6.84,29.64,-2.04],"silver",([-7.44,26.23,-3.76],"x",-22.5))

    # Armor plates across the closed hatches give the weapon banks separate,
    # beveled faces and exposed hinge lines between the inner and outer shells.
    pair(parts,[-7.48,21.32,14.18],[3.71,24.61,15.04],"white",([-1.6,22.83,14.65],"z",-22.5))
    pair(parts,[-8.22,21.6,13.55],[-6.94,24.14,14.45],"silver",([-7.51,22.8,14.02],"x",-22.5))
    pair(parts,[-13.49,19.98,11.82],[-8.58,22.99,13.16],"white",([-10.87,21.55,12.58],"z",22.5))
    pair(parts,[-12.72,19.78,12.62],[-9,20.22,13.22],"alloy",([-10.87,21.55,12.58],"z",22.5))
    for x in (-6.55,-3.45,1.12):
        pair(parts,[x,25.56,11.12],[x+.22,25.76,12.02],"silver")

    # Angled pylons support the containers on either side of the open saddle.
    pair(parts,[-6.52,11.15,-10.66],[2.26,21.5,-1.26],"deck")
    pair(parts,[-7.12,13.75,-7.14],[-2.9,21.1,4.7],"alloy",([-5.0,17.2,-1.15],"z",22.5))
    pair(parts,[-6.49,14.74,-6.3],[-3.45,20.86,5.25],"white",([-4.97,17.8,-.53],"z",22.5))
    pair(parts,[.25,10.82,-4.81],[4.42,17.82,1.9],"white",([2.65,13.95,-1.45],"x",-22.5))
    pair(parts,[-5.35,9.44,2.76],[-1.48,15.62,11.43],"white",([-3.45,12.53,6.96],"x",22.5))
    pair(parts,[-6.06,9.05,8.7],[-2.49,12.18,15.67],"alloy",([-4.23,10.6,12.2],"y",-22.5))

    # The real Minecraft rider occupies this seat. The front rim and split
    # white plates hide the legs without covering the head or torso.
    seat(parts,8,8.10,"white")
    pair(parts,[4.28,8.54,6.02],[5.2,10.18,11.3],"navy")
    pair(parts,[3.68,7.61,8.04],[5.72,9.65,13.63],"white",([4.73,8.7,10.85],"y",22.5))
    pair(parts,[4.83,7.49,11.91],[7.44,9.75,15.5],"white",([6.1,8.62,13.72],"x",22.5))
    parts.extend([
        part([5.5,8.08,4.48],[10.5,13.08,5.64],"deck"),
        part([6.0,11.18,4.4],[10.0,13.28,5.71],"blue"),
        part([6.87,7.23,14.05],[9.13,9.2,15.6],"red"),
        part([7.26,9.04,14.34],[8.74,9.33,15.47],"gold"),
    ])

    # Armored rails and the folded lower manipulator claws frame the pilot.
    pair(parts,[1.0,8.72,7.3],[3.42,12.21,13.14],"white",([2.21,10.41,10.2],"y",-22.5))
    pair(parts,[2.18,9.04,10.65],[4.08,10.2,13.09],"silver")
    pair(parts,[-6.59,7.24,3.0],[-3.36,10.34,9.33],"white",([-4.98,8.9,6.2],"x",-22.5))
    pair(parts,[-7.05,5.78,8.12],[-5.43,8.26,12.61],"alloy",([-6.24,7.04,10.3],"x",-22.5))
    pair(parts,[-6.99,5.0,11.41],[-5.45,6.88,13.72],"white",([-6.22,6,12.39],"x",22.5))
    pair(parts,[-7.28,5.68,10.3],[-6.95,7.66,12.63],"deck",([-7.1,6.72,11.6],"x",-22.5))

    # Port cannon tip and center are shared with GroundHoverMounts.cannonMuzzle.
    barrel(parts,-9.65,12.3,2.42,-3.1,8.93,"silver")
    barrel(parts,-9.65,12.3,2.01,8.9,12.05,"white")
    barrel(parts,-9.65,12.3,1.13,11.98,31.66,"white")
    for z in (12.01,17.12,23.18,30.65):
        barrel(parts,-9.65,12.3,1.28,z,z+.31,"silver")
    barrel(parts,-9.65,12.3,1.27,31.23,31.91,"white")
    barrel(parts,-9.65,12.3,.78,31.9,31.96,"black")

    barrel(parts,23.2,12.1,3.5,-6.2,12.45,"alloy")
    barrel(parts,23.2,12.1,4.35,8.12,15.86,"white")
    barrel(parts,23.2,12.1,4.01,15.82,16.15,"silver")
    barrel(parts,23.2,12.1,3.49,16.09,16.3,"navy")
    barrel(parts,23.2,12.1,3.08,16.26,16.37,"deck")
    for angle in (0,45,-45):
        parts.append(part([19.96,11.98,16.33],[26.44,12.22,16.46],"metal",
                          ([23.2,12.1,16.4],"z",angle)))
    barrel(parts,23.2,12.1,.6,16.39,16.58,"silver")

    for x in (-5.74,21.74):
        barrel(parts,x,8.29,2.87,-14.46,-4.36,"white")
        barrel(parts,x,8.29,2.45,-14.68,-13.87,"silver")
        barrel(parts,x,8.29,1.68,-14.8,-14.62,"deck")
        barrel(parts,x,8.29,.72,-14.85,-14.72,"thruster")
    pair(parts,[-6.46,5.7,-13.5],[-3.68,8.37,-2.68],"white",([-5.06,6.83,-8.2],"x",22.5))
    pair(parts,[-8.32,5.36,-11.7],[-5.9,7.28,-1.74],"silver",([-7.12,6.31,-6.7],"y",-22.5))
    for x in (-7.38,23.38):
        barrel(parts,x,12.4,2.63,-14.83,-10.1,"alloy")
        barrel(parts,x,12.4,2.48,-15.11,-14.68,"red")
        barrel(parts,x,12.4,1.75,-15.32,-15.07,"charcoal")
        barrel(parts,x,12.4,.61,-15.45,-15.21,"thruster")
    # Vectored exhaust pods under the hull, angled aft and toward the ground.
    pivot = ([-4.7, 7.05, -4.9], "x", -45)
    pair(parts,[-6.7,5.21,-7.3],[-2.7,8.9,-2.10],"alloy",pivot)
    pair(parts,[-6.52,5.44,-7.65],[-2.88,8.66,-7.02],"white",pivot)
    pair(parts,[-6.14,5.85,-7.79],[-3.26,8.25,-7.60],"charcoal",pivot)
    pair(parts,[-5.65,6.29,-7.85],[-3.75,7.80,-7.76],"thruster",pivot)
    return parts


def encode(elements):
    textures = {"0": "funnel:item/hover_vehicle_palette", "particle": "#0"}
    model = {
        "parent": "minecraft:block/block", "textures": textures, "elements": elements,
        "display": {"fixed": {"rotation": [0, 180, 0]},
                    "gui": {"rotation": [25, 205, 0], "scale": [.7, .7, .7]}},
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
