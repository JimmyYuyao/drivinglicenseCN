"""Render eight original teaching illustrations for the ninth bank review."""
from argparse import ArgumentParser
from math import cos, pi, sin
from pathlib import Path

if __package__:
    from . import draw_scenes as g
else:
    import draw_scenes as g

DARK, PAPER, MIST, GREY = "#1d394b", "#edf4f6", "#d4e4eb", "#63748a"
GLASS, CHROME, PANE = "#294b64", "#a6bfce", "#8dbed0"
ORANGE, BLUE, WHITE = g.ORANGE, g.BLUE, g.PAINT
rect, line, circ, car = g.rect, g.line, g.circ, g.car


def canvas(paint=PAPER):
    g.lawn()
    rect(0, 0, g.W, g.H, paint)


def polygon(points, color):
    g.pen.polygon([(round(x*g.S), round(y*g.S)) for x, y in points], fill=color)


def compare():
    line([(425, 270), (527, 270)], GREY, 19)
    line([(490, 229), (532, 270), (490, 311)], GREY, 19)


def step():
    canvas()
    car(461, 265, BLUE, scale=2.66)
    # Suppress mirrors so the width reference is unambiguous.
    rect(318, 172, 338, 204, PAPER)
    rect(584, 172, 608, 204, PAPER)
    rect(579, 206, 679, 385, DARK, 13)
    rect(585, 212, 673, 379, ORANGE, 10)
    for y in range(232, 370, 23):
        line([(601, y), (656, y)], "#a84810", 6)
    for x in (339, 583):
        for y in range(0, 541, 37):
            line([(x, y), (x, y+22)], DARK, 6)


def wheel(x, spokes, paint):
    for r, color in ((183, DARK), (163, "#344f60"), (148, DARK), (129, CHROME),
                     (119, "#193143"), (95, "#476174"), (85, GREY)):
        circ(x, 270, r, color)
    for n in range(spokes):
        a = n * 2*pi/spokes - pi/2
        points = [(x + r*cos(a+b), 270 + r*sin(a+b))
                  for r, b in ((22, -.43), (123, -.095), (123, .095), (22, .43))]
        polygon(points, paint)
    for r, color in ((37, paint), (28, DARK), (15, CHROME)):
        circ(x, 270, r, color)


def rims():
    canvas()
    wheel(211, 5, MIST)
    wheel(749, 8, CHROME)
    compare()


def end_view(x, rear=False, cracked=False):
    for off in (-158, 101):
        rect(x+off, 324, x+off+57, 414, DARK, 14)
    for off in (-193, 138):
        rect(x+off, 217, x+off+55, 243, "#307abb", 12)
    rect(x-135, 122, x+135, 284, BLUE, 48)
    polygon([(x-158, 282), (x-130, 158), (x+130, 158), (x+158, 282)], BLUE)
    polygon([(x-131, 238), (x-110, 142), (x+110, 142), (x+131, 238)], GLASS)
    polygon([(x-112, 222), (x-97, 157), (x-12, 157), (x-45, 222)], "#47718b")
    rect(x-172, 245, x+172, 381, BLUE, 33)
    rect(x-164, 332, x+164, 381, "#2673b7", 20)
    if rear:
        rect(x-40, 129, x+40, 139, "#e34445", 4)
        for dx in (-160, 70):
            rect(x+dx, 263, x+dx+90, 298, "#ce3a4c", 12)
            rect(x+dx+9, 270, x+dx+80, 278, "#ff9880", 3)
    else:
        rect(x-76, 268, x+76, 305, DARK, 17)
        for y in (279, 294):
            line([(x-57, y), (x+57, y)], CHROME, 4)
        for dx in (-159, 84):
            rect(x+dx, 265, x+dx+75, 300, "#fff5cc", 12)
    rect(x-61, 316, x+61, 361, GLASS, 6)
    for dx in (-47, 47):
        circ(x+dx, 330, 4, CHROME)
    if cracked:
        for tail in (((-22, 2), (-45, -22)), ((18, -17), (27, -13), (54, -30)),
                     ((4, 19), (-10, 30), (-8, 43)), ((23, 4), (39, 24)),
                     ((-25, 22), (-53, 29)), ((-9, -18), (-4, -37))):
            line([(x+42, 188)] + [(x+42+dx, 188+dy) for dx, dy in tail], WHITE, 6)


def plates():
    canvas()
    line([(480, 58), (480, 482)], MIST, 6)
    end_view(235)
    end_view(725, rear=True)


def marks():
    canvas(GREY)
    for y in range(20, 520, 126):
        rect(200, y, 207, y+56, WHITE)
    for y, paint in ((136, BLUE), (397, ORANGE)):
        car(485, y, paint, scale=1.5)
        for sx in (-1, 1):
            for sy in (-1, 1):
                x1, y1 = 485+82*sx, y+90*sy
                line([(x1, y1-18*sy), (x1, y1+18*sy),
                      (x1-13*sx, y1+18*sy)], "#ffe584", 7)


def contact():
    canvas(GREY)
    for x in range(34, 950, 140):
        rect(x, 77, x+68, 84, WHITE)
    car(323, 302, ORANGE, pi/2, 1.85)
    car(624, 302, BLUE, pi/2, 1.85)
    for s in (-1, 1):
        for dx in (-32, 0, 32):
            line([(477+dx, 302+s*48), (477+dx*2, 302+s*92)], "#ffdd72", 10)


def witness():
    canvas(GREY)
    for y in range(0, 540, 125):
        for x in (259, 700):
            rect(x, y, x+6, y+65, WHITE)
    car(477, 146, BLUE, scale=1.15)
    car(477, 426, ORANGE, scale=1.15)
    for y in range(241, 322, 27):
        line([(478, y), (478, y+14)], "#a6eaff", 10)
    line([(478, 18), (478, 47)], "#a6eaff", 10)
    line([(455, 35), (478, 13), (501, 35)], "#a6eaff", 10)


def u_turn():
    canvas(GREY)
    for y1, y2 in ((0, 60), (231, 540)):
        rect(444, y1, 516, y2, CHROME, 9)
        rect(453, y1+4, 507, y2-4, "#417e6f", 4)
        for x in (430, 530):
            line([(x, y1), (x, y2)], "#ffdb58", 6)
    for x in (184, 769):
        for y in range(0, 540, 116):
            rect(x, y, x+7, y+62, WHITE)
    car(631, 405, ORANGE, scale=1.12)
    g.arrow(860, 345)
    g.arrow(96, 345, up=False)
    route = [(631, 289), (631, 239)]
    route.extend((480+151*cos(a*pi/32), 239-101*sin(a*pi/32)) for a in range(33))
    route.append((329, 392))
    line(route, "#ffb24e", 13)
    line([(294, 362), (329, 401), (364, 362)], "#ffb24e", 13)


def damage():
    canvas()
    end_view(212)
    end_view(748, cracked=True)
    for x in (212, 748):
        rect(x-57, 320, x+57, 357, "#1b55a5", 6)
        for dx in range(-42, 44, 14):
            rect(x+dx-4, 330, x+dx+4, 347, MIST, 2)
    compare()


SCENES = {
    "M065": step, "M066": rims, "A037": plates, "A038": marks,
    "P087": u_turn, "P088": damage, "A045": contact, "A046": witness,
}


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("ids", nargs="*", help="Subset of the diagram IDs")
    parser.add_argument("--output", required=True, type=Path, help="Review folder")
    args = parser.parse_args()
    unknown = set(args.ids) - SCENES.keys()
    if unknown:
        parser.error("Unknown IDs: " + ", ".join(sorted(unknown)))
    args.output.mkdir(parents=True, exist_ok=True)
    for key in args.ids or SCENES:
        SCENES[key]()
        diagram = g.image.resize((g.W, g.H), g.Image.Resampling.LANCZOS)
        diagram.save(args.output / (key + ".png"), optimize=True)


if __name__ == "__main__":
    main()
