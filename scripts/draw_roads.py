"""Render independent study situations T107–118 and T131–142 with geometric primitives."""
from argparse import ArgumentParser
from math import pi
from pathlib import Path

if __package__:
    from . import draw_scenes as g
else:
    import draw_scenes as g

W, H = g.W, g.H
line, rect, dot, car = g.line, g.rect, g.circ, g.car
ROAD, EDGE, WHITE = "#566979", "#d7e2dd", "#ffffff"
YELLOW, SHADE, GLASS = "#ffdb52", "#213847", "#456072"
RED, BLUE = "#d81922", "#0058af"
MINT, GREEN = "#53b88e", "#24ef9a"


def polygon(points, fill):
    g.pen.polygon([(round(x * g.S), round(y * g.S)) for x, y in points], fill=fill)


def tree(x, y, r):
    dot(x + 3, y + 6, r + 3, "#489e8144")
    dot(x, y, r, "#5db892")
    dot(x - r * .2, y - r * .18, r * .68, "#87caa0")


def street(left=210, right=750):
    g.lawn()
    rect(left - 26, 0, right + 26, H, EDGE)
    rect(left, 0, right, H, ROAD)


def edge(left=210, right=750, divided=True):
    line([(left + 12, 0), (left + 12, H)], YELLOW if divided else WHITE, 8)
    line([(right - 12, 0), (right - 12, H)], WHITE, 8)


def dashed(x, color=WHITE, length=80, gap=120, start=-20, end=H, width=8):
    for y in range(start, end, length + gap):
        line([(x, y), (x, min(y + length, end))], color, width)


def forward(x, y):
    polygon([(x - 8, y + 50), (x - 8, y - 13), (x - 24, y - 13),
             (x, y - 56), (x + 24, y - 13), (x + 8, y - 13), (x + 8, y + 50)], WHITE)


def backdrop(island):
    g.lawn()
    rect(0, 0, W, 325, "#d5edfb")
    for x, y in ((45, 68), (800, 101)):
        for dx, dy, r in ((0, 0, 19), (31, -11, 30), (60, -3, 22)):
            dot(x + dx, y + dy, r, "#f9fcff")
        rect(x, y - 12, x + 60, y + 18, "#f9fcff")
    polygon([(0, 307), (135, 210), (338, 309), (665, 238), (960, 319),
             (960, 405), (0, 405)], "#98c9bc")
    rect(0, 330, W, 540, "#bfdcc3")
    for x, y, r in ((90, 290, 70), (168, 311, 45), (228, 323, 25), (843, 305, 64),
                    (931, 267, 85), (774, 316, 32)):
        rect(x - 8, y, x + 8, 392, "#8b7262")
        tree(x, y, r)
    end = 923 if island else 717
    for dx, color in ((37, EDGE), (0, ROAD)):
        polygon([(392 - dx * .25, 330), (568 + dx * .25, 330),
                 (end + dx, H), (W - end - dx, H)], color)


def sign(kind):
    # Driver's view of a single sign. Context, road and support are illustrative.
    island = kind == "divider"
    backdrop(island)
    x, y = (480 if island else 720), 194
    if island:
        polygon([(473, 330), (487, 330), (541, 464), (419, 464)], EDGE)
        rect(419, 425, 541, 483, EDGE, 28)
        rect(427, 428, 533, 471, "#9db7b5", 20)
        rect(436, 431, 524, 462, "#71968c", 15)
    elif kind != "entry":
        line([(480, 342), (480, 359)], WHITE, 4)
        line([(480, 385), (480, 424)], WHITE, 8)
        line([(480, 478), (480, H)], WHITE, 13)
    rect(x - 13, y, x + 13, 448, "#61798a", 5)
    rect(x - 10, y, x + 1, 446, "#bdccd6", 5)
    rect(x - 23, 444, x + 23, 451, GLASS, 3)
    dot(x + 1, y + 2, 165, SHADE)
    dot(x, y, 162, WHITE)
    dot(x, y, 155, BLUE if kind in ("divider", "turns") else RED)
    if kind == "entry":
        rect(x - 114, y - 28, x + 114, y + 28, WHITE)
    elif kind == "park":
        dot(x, y, 130, BLUE)
        for direction in (1, -1):
            line([(x - 97, y - 97 * direction), (x + 97, y + 97 * direction)], RED, 26)
    elif island:
        polygon([(x - 95, y - 65), (x - 65, y - 95), (x + 44, y + 14), (x + 84, y - 26),
                 (x + 87, y + 87), (x - 26, y + 84), (x + 14, y + 44)], WHITE)
    elif kind == "closed":
        dot(x, y, 128, WHITE)
    elif kind == "short":
        dot(x, y, 130, BLUE)
        line([(x - 97, y - 97), (x + 97, y + 97)], RED, 26)
    elif kind == "turns":
        rect(x - 19, y - 56, x + 19, y + 103, WHITE)
        polygon([(x, y - 124), (x + 55, y - 42), (x - 55, y - 42)], WHITE)
        rect(x, y + 3, x + 66, y + 40, WHITE)
        polygon([(x + 128, y + 21), (x + 49, y - 31), (x + 49, y + 73)], WHITE)
    else:
        raise ValueError(kind)


def tidal():
    street(101, 859)
    edge(101, 859, False)
    for x in (343, 359, 601, 617):
        dashed(x, YELLOW, start=27)
    car(231, 131, g.BLUE, pi, .9)
    car(725, 391, scale=.96)


def diamond():
    street()
    edge()
    dashed(480)
    for x in (352, 608):
        path = [(x, 40), (x - 25, 160), (x, 280), (x + 25, 160), (x, 40)]
        line(path, WHITE, 9)
    car(608, 409, scale=.97)


def gate():
    street(275, 685)
    rect(0, 70, 282, 243, ROAD)
    # Unobstructed driveway. A dashed yellow centre line separates opposing flows.
    rect(9, 6, 230, 54, GLASS, 9)
    rect(9, 258, 230, 306, GLASS, 9)
    for y in (12, 264):
        for x in range(21, 231, 27):
            rect(x, y, x + 8, y + 36, "#a6b5b7", 3)
    dashed(480, YELLOW, start=27)
    car(583, 359, scale=1.12)


def gantry():
    street()
    edge()
    dashed(480)
    car(607, 380, scale=1.12)
    rect(158, 99, 802, 143, "#91a8ac", 8)
    rect(158, 140, 802, 159, "#33465255", 8)
    for x in (158, 802):
        rect(x - 17, 82, x + 17, 157, SHADE, 7)
    for x in (351, 607):
        rect(x - 91, 22, x + 91, 204, "#162d40", 17)
        rect(x - 83, 30, x + 83, 196, "#081b26", 12)
    for side in (1, -1):
        line([(301, 115 - side * 50), (401, 115 + side * 50)], "#ff474d", 19)
    line([(607, 50), (607, 165)], GREEN, 19)
    line([(555, 109), (607, 161), (659, 109)], GREEN, 19)


def pedestrian():
    street()
    dashed(480, YELLOW)
    rect(182, 119, 778, 236, ROAD)
    rect(465, 236, 495, 269, ROAD)
    for x in range(211, 750, 45):
        rect(x, 121, x + 18, 235, WHITE)
    rect(484, 270, 743, 284, WHITE)
    car(617, 408, scale=1.08)
    # Top view of pedestrian on the crossing.
    line([(584, 158), (555, 200)], SHADE, 15)
    line([(571, 154), (571, 202)], "#432156", 23)
    dot(571, 178, 17, "#ffba70")
    dot(574, 177, 14, "#2f2733")
    # Inset pedestrian lamp pictured from the walking person's perspective.
    rect(36, 48, 179, 316, SHADE, 26)
    for y in (121, 245):
        dot(107, y, 59, "#132333")
    dot(107, 91, 10, "#ff4e55")
    for x, y1, y2, width in ((107, 104, 133, 22), (89, 105, 130, 7), (125, 105, 130, 7),
                              (100, 132, 161, 9), (114, 132, 161, 9)):
        line([(x, y1), (x, y2)], "#ff4e55", width)


def amber():
    street()
    rect(0, 55, W, 158, ROAD)
    rect(226, 191, 735, 209, WHITE)
    car(481, 440, scale=.90)
    g.light(845, 27, 1)


def straddle():
    street()
    edge()
    dashed(480, length=135, gap=202, start=19)
    car(480, 274, scale=1.32)


def passing():
    street(153, 807)
    edge(153, 807)
    for x in (373, 587):
        dashed(x, start=28)
    car(480, 98, g.BLUE, scale=.86)
    car(480, 430, scale=.91)


def kerb():
    street(135, 673)
    edge(135, 673)
    dashed(408)
    rect(717, 0, W, H, "#ccdbd6")
    for y in range(0, H, 50):
        line([(715, y), (W, y)], "#afc6bf", 3)
    car(564, 282, scale=1.53)
    forward(265, 137)


def shoulder():
    street(157, 803)
    edge(157, 803)
    dashed(480, length=84, gap=168, start=15)
    car(323, 348, scale=1.23)
    car(628, 114, g.BLUE, scale=1.14)


def changes():
    street()
    edge()
    line([(480, 0), (480, 176)], WHITE, 9)
    dashed(480, length=46, gap=46, start=222, width=9)
    forward(352, 93)
    line([(593, 143), (593, 100), (626, 64), (649, 64)], WHITE, 15)
    polygon([(639, 42), (683, 64), (639, 86)], WHITE)
    car(607, 395, scale=1.24)


def asymmetric():
    street()
    edge(divided=False)
    dashed(471, YELLOW, start=28)
    line([(489, 0), (489, H)], YELLOW, 9)
    car(617, 337, scale=1.38)


def alternate():
    street(336, 624)
    rect(0, 44, W, 270, EDGE)
    rect(0, 58, W, 254, ROAD)
    rect(336, 38, 624, 278, ROAD)
    for y, color in ((328, g.ORANGE), (464, "#a3c2dd")):
        car(552, y, color, scale=.69)
    for x in (715, 867):
        car(x, 106, g.BLUE, -pi / 2, .78)


def walking():
    street()
    rect(757, 0, 922, 34, EDGE)
    rect(0, 25, W, 320, ROAD)
    for y in range(40, 316, 42):
        rect(750, y, 849, y + 13, WHITE)
    rect(495, 333, 738, 347, WHITE)
    car(612, 442, scale=.90)
    rect(752, 320, 922, H, EDGE)
    g.light(144, 46, 0)
    # Pedestrian waiting on the pavement. The pedestrian signal is absent.
    line([(782, 383), (817, 400)], SHADE, 15)
    line([(775, 395), (823, 395)], "#64234d", 21)
    dot(799, 390, 17, "#ffbd76")
    dot(799, 394, 14, "#2f2733")


def railway():
    street(209, 672)
    rect(0, 41, W, 156, "#85949f")
    for x in range(11, 960, 37):
        rect(x, 47, x + 13, 150, "#655c5b", 3)
    rect(209, 40, 672, 157, "#7f8d95")
    for y in (61, 134):
        rect(0, y - 7, W, y + 8, SHADE)
        rect(0, y - 4, W, y + 3, "#d8dee7")
    dashed(440, YELLOW, length=68, gap=102, start=183)
    rect(456, 275, 663, 288, WHITE)
    car(553, 407, scale=1.11)
    # Signal detail viewed head on. Both lenses are dark.
    rect(812, 271, 830, 477, GLASS)
    rect(699, 168, 944, 300, "#0c2536", 56)
    for x in (763, 880):
        dot(x, 234, 52, "#778a94")
        dot(x, 234, 46, "#15202b")
        dot(x, 234, 36, "#4c3339")


def same_direction():
    street(93, 867)
    edge(93, 867)
    for x in (354, 606):
        dashed(x, length=106, gap=212, start=59)
    car(739, 141, g.BLUE, scale=1.03)
    car(480, 395, scale=1.08)


def turning():
    g.lawn()
    rect(0, 35, W, 356, EDGE)
    rect(0, 51, W, 340, ROAD)
    rect(244, 0, 716, H, ROAD)
    rect(0, 233, 244, 241, YELLOW)
    line([(418, 350), (418, H)], YELLOW, 7)
    rect(424, 334, 708, 345, WHITE)
    line([(566, 350), (566, H)], WHITE, 8)
    line([(0, 144), (208, 144)], WHITE, 8)
    # Guide between two left turns. Straight approach and exit lines stop at the junction.
    for offset in range(0, 180, 72):
        path = [(382 + 184 * g.sin(i * pi / 360), 328 - 184 * g.cos(i * pi / 360))
                for i in range(offset, offset + 37)]
        line(path, WHITE, 8)
    line([(266, 144), (324, 144)], WHITE, 8)
    car(491, 435, scale=.91)
    car(637, 435, g.BLUE, scale=.91)


def works():
    street(157, 803)
    line([(174, 0), (174, H)], YELLOW, 9)
    line([(457, 0), (457, 118), (705, 490), (705, H)], "#ff8021", 15)
    car(316, 371, scale=1.16)
    for x, y in [(520, 44), (520, 143), (591, 244), (662, 345), (733, 446)]:
        rect(x - 24, y - 24, x + 24, y + 24, SHADE, 6)
        for radius, paint in ((22, "#ff662e"), (15, WHITE), (10, "#ff662e")):
            dot(x, y, radius, paint)


SCENES = {
    "T107": lambda: sign("entry"),
    "T108": lambda: sign("park"),
    "T109": lambda: sign("divider"),
    "T110": tidal,
    "T111": diamond,
    "T112": gate,
    "T113": gantry,
    "T114": pedestrian,
    "T115": amber,
    "T116": straddle,
    "T117": passing,
    "T118": kerb,
    "T131": lambda: sign("closed"),
    "T132": lambda: sign("short"),
    "T133": lambda: sign("turns"),
    "T134": shoulder,
    "T135": changes,
    "T136": asymmetric,
    "T137": alternate,
    "T138": walking,
    "T139": railway,
    "T140": same_direction,
    "T141": turning,
    "T142": works,
}


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("ids", nargs="*", help="Optional subset of diagram IDs")
    parser.add_argument("--output", type=Path, required=True, help="Review directory")
    args = parser.parse_args()
    unknown = set(args.ids) - SCENES.keys()
    if unknown:
        parser.error("Unknown IDs: " + ", ".join(sorted(unknown)))
    args.output.mkdir(parents=True, exist_ok=True)
    for key in args.ids or SCENES:
        SCENES[key]()
        diagram = g.image.resize((W, H), g.Image.Resampling.LANCZOS)
        diagram.save(args.output / (key + ".png"), optimize=True)


if __name__ == "__main__":
    main()
