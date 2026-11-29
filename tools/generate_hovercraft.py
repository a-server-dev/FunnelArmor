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
    """Skin a set of transverse stations with contiguous, narrow sections."""
    add = pair if mirrored else lambda p, a, b, c: p.append(part(a, b, c))
    strips = []
    for (z0, x0, x1), (z1, y0, y1) in zip(stations, stations[1:]):
        count = max(1, math.ceil((z1 - z0) / pitch))
        for index in range(count):
            t = (index + .5) / count
            start = round(z0 + index * (z1 - z0) / count, 4)
            end = round(z0 + (index + 1) * (z1 - z0) / count, 4)
            left = round(x0 + (y0 - x0) * t, 4)
            right = round(x1 + (y1 - x1) * t, 4)
            if strips and strips[-1][0:2] == (left, right) and strips[-1][3] == start:
                strips[-1] = (left, right, strips[-1][2], end)
            else:
                strips.append((left, right, start, end))
    for left, right, start, end in strips:
        add(parts, [left, bottom, start], [right, top, end], material)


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
    skin(parts, [(-14,2.2,13.8),(-7,-1,17),(3,-2.5,18.5),(13,0,16),
                 (20,3,13),(25,5.1,10.9),(32,7.65,8.35)], 6.2, 8.3, "charcoal")
    skin(parts, [(10,1.6,14.4),(15,1.8,14.2),(19,3.1,12.9),(22,5.4,10.6)],
         8.0, 10.2, "blue", .85)
    skin(parts, [(15,4.2,11.8),(19,4.8,11.2),(24,5.75,10.25),(28,6.55,9.45),(32,7.65,8.35)],
         8.16, 9.0, "red", .65)
    skin(parts, [(19,5.2,10.8),(24,6.1,9.9),(29,7,9),(31.6,7.65,8.35)],
         9.0, 9.27, "redLight", .8)
    wing = [(-12.5,-16,-10),(-9,-15,-7),(-5,-11.8,-3.25),(1,-7.8,1),
            (6,-4.5,2.25),(10,-1,2.9)]
    skin(parts, wing, 7.04, 7.93, "charcoal", .7, mirrored=True)
    skin(parts, [(z, left, min(right, left+.63)) for z,left,right in wing],
         7.05, 8.02, "red", .7, mirrored=True)
    for xz in ((-12.9,-7.7),(-8.5,-2.7),(-5.0,2.0)):
        x,z=xz
        pair(parts,[x,7.94,z],[x+2.9,8.045,z+.29],"deck")
    skin(parts,[(-12.8,0.2,4.55),(-8.8,-1.2,4.7),(-2,-1.2,4.8),
                (3.5,-.5,4.75),(8,1.4,5.0),(11.4,3.15,5.05)],
         8.15,10.32,"white",.95,mirrored=True)
    skin(parts,[(-11.2,.5,4.36),(-8.4,-.48,4.62),(-2.4,-.45,4.46),
                (1.8,.66,4.4),(4.4,2.18,4.28)],
         10.2,13.02,"white",.8,mirrored=True)
    pair(parts,[-.13,12.76,-6],[3.95,13.63,-1],"white")
    pair(parts,[.34,10.24,4.48],[4.21,11.6,6.94],"charcoal")
    pair(parts,[.49,10.72,6.93],[4.13,11.25,7.12],"gold")
    pair(parts,[.36,9.25,-13.5],[4.46,12.15,-10.8],"charcoal")
    for x in (2.4,13.6):
        intake(parts,x,10.66,-13.52,3.0,1.7,-1)
        parts.append(part([x-1.25,10.6,-13.77],[x+1.25,10.91,-13.51],"thruster"))
    pair(parts,[.07,10.75,-13],[.67,16.45,-7.3],"charcoal",([.37,10.8,-11],"z",22.5))
    pair(parts,[.04,16.35,-13],[.69,16.89,-7.25],"redLight",([.37,10.8,-11],"z",22.5))
    # Port-side equipment stays outside the pilot's sightline.
    parts.extend([
        part([.9,10.48,7],[2.44,12.05,17.8],"charcoal"),
        part([1.26,10.92,17.8],[1.88,11.55,25.35],"metal"),
        part([1.16,10.81,24.9],[1.99,11.66,25.65],"charcoal"),
        part([1.1,12.01,9.4],[1.88,12.53,11.1],"blue"),
        part([2.16,9.88,10.1],[13.84,10.67,14.7],"blue"),
        part([4.05,10.65,13.09],[11.95,11.39,15.82],"blueLight"),
    ])
    # Continuous low fuselage in place of the open pilot recess.
    skin(parts, [(-8,5.35,10.65),(-4,4.5,11.5),(1,3.85,12.15),(6,3.1,12.9),
                 (10,2.15,13.85),(15,2.7,13.3),(20,4.85,11.15),(22,6.6,9.4)],
         9.5,11.32,"blue",.95)
    skin(parts, [(-4,5.8,10.2),(0,5.2,10.8),(5,4.4,11.6),
                 (11,3.75,12.25),(14,4.75,11.25),(16,6.1,9.9)],
         11.25,12.04,"blueLight",.85)
    parts.append(part([5.2,11.90,5.0],[10.8,12.36,10.2],"navy",([8,12.05,7.6],"x",22.5)))
    pair(parts,[2.45,10.43,15.10],[4.05,11.05,16.2],"gold",([3.25,10.74,15.65],"y",22.5))
    pair(parts,[-.8,8.95,4.1],[2.25,9.82,12.6],"white",([.72,9.39,8.35],"y",22.5))
    pair(parts,[.42,10.05,-13.76],[3.95,11.70,-12.58],"red")
    pair(parts,[.15,10.23,-13.89],[3.95,11.03,-13.65],"redLight")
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
    skin(parts,[(-16,2,14),(-12,-.9,16.9),(-3,-3.7,19.7),(8,-3.1,19.1),
                (14,-.7,16.7),(18,3.7,12.3)],6.02,9.1,"deck",1.0)
    skin(parts,[(-13,-2,18),(-7,-3.3,19.3),(0,-3.5,19.5),(9,-2.1,18.1),
                (16,.4,15.6)],8.92,11.43,"charcoal",1.15)
    # Each binder is a single swept shell. Its inboard shoulder sits high,
    # while the leading edge drops toward the outer tip.
    binder=[(-14,-9.8,5.05),(-10,-13.7,5.5),(-4,-15.75,5.7),
            (7,-15.85,5.8),(14,-14.15,5.9),(18,-10.75,5.8),(20,-6.9,4.7)]
    skin(parts,binder,13.15,17.02,"white",.83,mirrored=True)
    skin(parts,[(z,lo+.75,hi-.45) for z,lo,hi in binder],16.91,17.72,"white",.85,mirrored=True)
    skin(parts,[(z,lo+.5,hi-.15) for z,lo,hi in binder[1:-1]],12.35,13.25,"alloy",.95,mirrored=True)
    # Canted front faces and inset dark missile doors under the white lip.
    for x0,x1,z,y in ((-14.05,-9.8,16.35,13.48),(-9.8,-4.77,19.4,14.0),
                       (-4.77,.39,21.03,14.47),(.39,5.6,21.17,14.75)):
        origin=[(x0+x1)/2,y,z]
        rotation=(origin,"x",-22.5)
        pair(parts,[x0-.12,y-1.62,z-2.7],[x1+.12,y+1.72,z+.20],"alloy",rotation)
        pair(parts,[x0+.14,y-1.52,z+.19],[x1-.14,y+1.40,z+.44],"navy",rotation)
        pair(parts,[x0+.14,y-1.52,z+.42],[x1-.14,y-.94,z+.53],"deck",rotation)
        for x in (x0+.35,(x0+x1)/2,x1-.35):
            pair(parts,[x-.14,y-1.31,z+.43],[x+.14,y+1.31,z+.56],"silver",rotation)
        for x in (x0+.82,x0+1.32,x0+1.82):
            for dy in (-.52,.02):
                pair(parts,[x,y+dy,z+.44],[x+.21,y+dy+.26,z+.56],"gold",rotation)
        pair(parts,[x0-.12,y+1.24,z-2.6],[x1+.12,y+1.87,z+.56],"white",rotation)
    skin(parts,[(-12,-8.11,5),(-9,-11.6,5.19),(-2,-13.27,5.48),
                (6,-13.31,5.69),(12,-11.82,5.66),(17,-8.6,5.37)],
         17.63,18.22,"white",.92,mirrored=True)
    for x0,x1,z in ((-10.4,4.65,-8.55),(-12.32,4.95,.9),(-10.4,5.1,10.08)):
        pair(parts,[x0,18.20,z],[x1,18.28,z+.21],"silver")
    pair(parts,[2.72,17.96,-10.2],[5.62,19.09,16.0],"white",([4.1,17.96,2.6],"z",22.5))
    pair(parts,[-8.8,17.32,-7.6],[-7.2,20.34,-2.0],"white",([-8.0,17.32,-4.7],"x",-22.5))
    pair(parts,[-8.49,19.88,-7.23],[-7.51,20.55,-2.54],"silver",([-8.0,17.32,-4.7],"x",-22.5))
    pair(parts,[-11.7,7.1,-16],[-3.9,10.7,-11.5],"charcoal")
    for cx in (-7.7,23.7):
        intake(parts,cx,8.95,-15.79,6.1,2.4,-1)
        parts.append(part([cx-2.07,8.63,-16],[cx+2.07,9.1,-15.79],"thruster"))
    # Beveled white load-bearing armor joins the binders to the centerline
    # behind the pilot. Gray seams sit below the white skin.
    pair(parts,[-7.25,10.25,-8.35],[3.0,12.15,-1.25],"alloy")
    pair(parts,[-6.9,12.05,-8.12],[2.35,13.63,-1.82],"white")
    pair(parts,[-6.55,13.5,-7.88],[1.76,14.15,-3.14],"silver",
         ([-2.395,13.51,-5.51],"z",-22.5))
    pair(parts,[-2.8,11.86,-4.9],[.54,13.85,.56],"deck")
    pair(parts,[-2.43,13.61,-4.45],[.16,14.42,-.38],"white")
    pair(parts,[-6.15,10.7,10.9],[-1.27,12.5,17.9],"alloy")
    pair(parts,[-4.45,11.28,13.19],[-.82,12.52,18.30],"white")
    pair(parts,[-1.62,9.41,14.8],[1.01,10.96,19.26],"white")
    parts.extend([
        part([3.95,10.3,-10.5],[12.05,11.36,-6.5],"silver"),
        part([5.21,11.31,-10.1],[10.79,12.56,-6.82],"white"),
        part([6.16,12.44,-9.68],[9.84,13.02,-7.11],"navy"),
    ])
    # A long port-side cannon and an off-center cylindrical I-field unit.
    barrel(parts,-9,8.1,2.5,-1.1,9.2,"alloy")
    barrel(parts,-9,8.1,2.15,9.15,12.0,"silver")
    barrel(parts,-9,8.1,1.52,11.95,27.65,"white")
    barrel(parts,-9,8.1,1.85,26.95,29.58,"metal")
    barrel(parts,-9,8.1,1.12,29.55,29.83,"black")
    for z in (13.1,18.95,24.7):
        barrel(parts,-9,8.1,1.62,z,z+.33,"silver")
    barrel(parts,23.2,10.15,3.31,-3.0,12.0,"alloy")
    barrel(parts,23.2,10.15,3.68,11.92,18.1,"white")
    barrel(parts,23.2,10.15,4.15,17.75,19.96,"white")
    barrel(parts,23.2,10.15,3.82,19.83,20.06,"silver")
    barrel(parts,23.2,10.15,3.11,20.03,20.22,"navy")
    barrel(parts,23.2,10.15,1.95,20.20,20.34,"charcoal")
    barrel(parts,23.2,10.15,.65,20.31,20.43,"alloy")
    for offset in (-1.6,0,1.6):
        parts.append(part([23.08+offset,9.91,20.29],[23.32+offset,10.49,20.44],"silver"))
    # Light underslung booster casings give the white upper hull a second tier.
    for x in (-3.5,19.5):
        barrel(parts,x,8.0,1.95,-13.15,-3.55,"white")
        barrel(parts,x,8.0,1.64,-13.42,-12.85,"metal")
        barrel(parts,x,8.0,1.00,-13.53,-13.40,"navy")
        barrel(parts,x,8.0,.47,-13.58,-13.50,"thruster")
    pair(parts,[-7.6,8.85,1.2],[2.85,11.96,11.7],"white")
    pair(parts,[-6.6,7.97,3.1],[-4.6,9.25,13.4],"silver",([-5.6,8.9,8.25],"y",-22.5))
    pair(parts,[-1.95,6.4,-10],[-.44,9.42,2.55],"white")
    pair(parts,[.64,8.2,2],[3.12,11.45,12],"white")
    pair(parts,[1.8,9.2,10],[4.35,11.31,14.84],"white")
    parts.extend([
        part([3.4,9.35,9.8],[12.6,11.38,15.8],"white"),
        part([4.5,10.36,13.77],[11.5,11.55,16.58],"blue"),
        part([6.57,9.9,16.15],[9.43,10.77,17.24],"red"),
        part([6.7,11.39,15.6],[9.3,11.78,16.65],"navy"),
        part([1.8,9.1,-7.7],[14.2,11.38,2.35],"alloy"),
    ])
    skin(parts,[(-11,4.7,11.3),(-5,3.2,12.8),(3,2.7,13.3),(9,3.0,13.0),
                (13,4.5,11.5),(17,5.1,10.9)],10.6,12.64,"white",.88)
    skin(parts,[(3,5.5,10.5),(8,4.9,11.1),(12,4.6,11.4),(15.3,5.65,10.35)],
         12.20,13.45,"blue",.84)
    pair(parts,[2.33,10.43,12.78],[6.52,12.74,16.85],"white",([4.42,11.58,14.81],"y",22.5))
    parts.append(part([6.67,11.44,15.85],[9.33,12.27,17.14],"red"))
    parts.append(part([7.02,12.20,14.66],[8.98,12.84,16.93],"gold"))
    # The small central craft sits between the tall white binders.
    skin(parts,[(13.9,4.6,11.4),(16.9,4.9,11.1),(19.8,5.1,10.9),(22,6.5,9.5)],
         11.5,13.45,"white",.9)
    skin(parts,[(14.7,5.8,10.2),(17.5,5.55,10.45),(20.6,6.18,9.82),(21.3,6.8,9.2)],
         13.3,14.98,"blue",.8)
    parts.append(part([6.88,13.52,19.36],[9.12,14.28,21.1],"navy",([8,13.9,20.1],"x",-22.5)))
    parts.append(part([7.0,11.35,21.15],[9.0,12.03,22.43],"red"))
    pair(parts,[5.32,12.85,19.96],[6.42,13.17,21.23],"gold",([5.9,13,20.59],"y",-22.5))
    return parts


def encode(elements):
    textures = {"0": "funnel:item/hover_vehicle_palette"}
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
