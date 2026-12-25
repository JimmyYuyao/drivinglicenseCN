"""Original dashboard, vehicle and local-rule diagrams. Render into a review folder."""
from argparse import ArgumentParser
from math import pi, sin
from pathlib import Path

if __package__:
    from . import draw_scenes as g
    from .draw_visuals import polygon
else:
    import draw_scenes as g
    from draw_visuals import polygon


INK = "#101e30"
LIGHT = "#d9ebf3"
RED = "#ff5352"
YELLOW = "#ffc434"
rect, circ, line = g.rect, g.circ, g.line


def parking():
    g.lawn()
    rect(160, 0, 800, 540, "#ccd9dc")
    # Front points up on a one-way street. Parallel stalls are long in y.
    rect(176, 0, 784, 540, g.PAVEMENT)
    for x in (214, 409):
        rect(x - 4, 34, x + 4, 506, "white")
    for y in (34, 270, 506):
        rect(210, y - 4, 413, y + 4, "white")
    for y in (103, 426):
        g.arrow(596, y)
    g.car(312, 265, scale=1.15)


def meeting():
    g.lawn()
    rect(353, 0, 608, 540, "#b0c5cd")
    rect(608, 271, 827, 534, "#b0c5cd", 25)
    rect(367, 0, 594, 540, g.PAVEMENT)
    rect(560, 285, 812, 520, g.PAVEMENT, 16)
    g.car(480, 117, g.BLUE, pi, 1.05)
    g.car(480, 416, scale=1.05)


def cluster():
    rect(0, 0, 960, 540, INK)
    for x in (-203, 1163):
        for radius, color in [(414, "#2b4155"), (406, LIGHT), (400, INK)]:
            circ(x, 274, radius, color)
        for y in range(-6, 7):
            d = (386**2 - (y * 40)**2)**.5
            u = 1 if x < 0 else -1
            line([(x + u * d, 274 + y * 40), (x + u * .92 * d, 274 + y * 37)], "#6b8aa1", 8)


def belt():
    cluster()
    circ(480, 142, 41, RED)
    rect(398, 196, 562, 350, RED, 46)
    polygon([(432, 288), (528, 288), (574, 425), (523, 425),
             (480, 352), (437, 425), (386, 425)], RED)
    for w, color in [(46, INK), (23, RED)]:
        line([(629, 138), (370, 367)], color, w)
        line([(374, 364), (584, 364)], color, w)


def oil():
    cluster()
    line([(425, 244), (425, 183)], RED, 22)
    rect(357, 165, 494, 188, RED, 8)
    line([(379, 248), (301, 207), (288, 226), (381, 321)], RED, 19)
    polygon([(359, 229), (507, 229), (552, 270), (680, 210),
             (708, 256), (671, 246), (539, 361), (360, 361)], RED)
    polygon([(694, 290), (670, 344), (718, 344)], RED)
    circ(694, 344, 24, RED)


def coolant():
    cluster()
    rect(464, 106, 496, 296, RED, 16)
    for y in (124, 169, 214):
        rect(485, y, 550, y + 15, RED, 5)
    circ(480, 290, 51, RED)
    for y in (349, 405):
        points = [(x, y + 15 * sin((x-320) * pi / 56)) for x in range(311, 649, 2)]
        if y == 349:
            line(points, INK, 44)
        line(points, RED, 19)


def pressure():
    cluster()
    for sign in (-1, 1):
        line([(480 + sign * x, y) for x, y in
              [(99, 133), (133, 185), (150, 250), (149, 302), (119, 371)]], YELLOW, 32)
    rect(353, 352, 607, 382, YELLOW, 10)
    for x in range(367, 601, 32):
        rect(x, 379, x + 13, 401, YELLOW)
    rect(464, 172, 496, 274, YELLOW, 9)
    circ(480, 311, 17, YELLOW)


def lens():
    rect(0, 0, 960, 540, "#d4e8e9")
    rect(0, 441, 960, 540, "#7d929c")
    for x in (146, 716):
        rect(x, 348, x + 98, 481, INK, 22)
    polygon([(145, 249), (269, 67), (691, 67), (815, 249)], g.ORANGE)
    polygon([(190, 221), (277, 91), (683, 91), (770, 221)], "#254962")
    rect(115, 218, 845, 434, g.ORANGE, 43)
    rect(135, 378, 825, 419, "#97431c", 20)
    rect(325, 263, 635, 366, INK, 26)
    for y in range(279, 360, 19):
        rect(348, y, 612, y + 6, "#516c81", 3)
    rect(406, 357, 554, 407, LIGHT, 6)
    for x in (143, 651):
        rect(x, 259, x + 166, 344, INK, 22)
        rect(x + 8, 267, x + 158, 336, "#ffe87e", 18)
        rect(x + 22, 280, x + 144, 323, "#fffdf3", 15)
    for x, y, r in [(689, 305, 38), (731, 296, 33), (766, 317, 19), (673, 255, 8),
                    (746, 341, 10), (781, 284, 7), (693, 356, 8)]:
        circ(x, y, r, "#75482e")


def neutral():
    cluster()
    rect(212, 183, 748, 357, "#253f56", 26)
    rect(490, 198, 607, 342, "#80ebd5", 14)
    # Simplified selector lettering from strokes, no font dependency.
    for x in (261, 383, 650):
        line([(x, 316), (x, 224), (x + 46, 224), (x + 61, 240),
              (x + 61, 295 if x == 650 else 258), (x + 46, 316 if x == 650 else 272),
              (x, 316 if x == 650 else 272)], LIGHT, 13)
    line([(411, 272), (445, 316)], LIGHT, 13)
    line([(518, 316), (518, 224), (579, 316), (579, 224)], INK, 13)


SCENES = {"JS023": parking, "JS024": meeting, "B037": belt, "B038": oil,
          "B043": coolant, "B044": pressure, "B045": lens, "B046": neutral}


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--output", required=True, type=Path)
    out = parser.parse_args().output
    out.mkdir(exist_ok=True, parents=True)
    for key, draw in SCENES.items():
        g.lawn()
        draw()
        g.image.resize((g.W, g.H), g.Image.Resampling.LANCZOS).save(out / f"{key}.png", optimize=True)
