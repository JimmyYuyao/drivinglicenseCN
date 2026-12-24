"""Render 18 original study diagrams from geometry into an explicit review folder."""
from argparse import ArgumentParser
from math import cos, pi, sin
from pathlib import Path

if __package__:
    from . import draw_scenes as g
else:
    import draw_scenes as g

PAPER = "#edf4f6"
DARK = "#193448"
GOLD = "#ffcb44"
SKIN = "#ffbd87"
MINT = "#139780"
GLASS = "#b6e1ec"
STEEL = "#90a5b4"
RED = "#cd4254"
ORANGE, BLUE, WHITE = g.ORANGE, g.BLUE, g.PAINT
rect, line, circ, car = g.rect, g.line, g.circ, g.car


def polygon(points, paint):
    g.pen.polygon([(round(x*g.S), round(y*g.S)) for x, y in points], fill=paint)


def ellipse(x, y, w, h, paint):
    g.pen.ellipse([(round(a*g.S), round(b*g.S))
                   for a, b in ((x-w, y-h), (x+w, y+h))], fill=paint)


def canvas(paint):
    g.lawn()
    rect(0, 0, g.W, g.H, paint)


def divide(x, paint=WHITE):
    for y in range(-15, 541, 88):
        rect(x-3, y, x+3, y+44, paint)


def cross_dimension(x, y, half):
    line([(x-half, y), (x+half, y)], WHITE, 5)
    for d in (-1, 1):
        point = x + d*half
        line([(point-d*13, y-10), (point, y), (point-d*13, y+10)], WHITE, 5)


def walker(x, y, coat, scale=1):
    # Upright pedestrian glyph enlarged on the map for small screens.
    def point(dx, dy):
        return x+dx*scale, y+dy*scale

    width = round(9*scale)
    line([point(-14, 33), point(-3, 5), point(15, 32)], DARK, width)
    line([point(-3, 9), point(3, -15)], coat, round(17*scale))
    line([point(-19, 2), point(3, -13), point(17, 2)], coat, width)
    circ(*point(4, -27), 10*scale, DARK)


def warnings(x, y, width, length):
    for i in (-1, 1):
        for j in (-1, 1):
            a, b = x+i*width, y+j*length
            circ(a, b, 10, "#ffb600")
            circ(a, b, 6, "#fff384")
            line([(a+9*i, b+10*j), (a+16*i, b+18*j)], "#ffe889", 5)


def school_bus(x):
    # The red octagon is the deployed left stop arm, shown enlarged and upright.
    rect(x-69, 32, x+71, 278, DARK, 22)
    rect(x-65, 26, x+65, 270, GOLD, 21)
    rect(x-57, 49, x+57, 246, DARK, 12)
    rect(x-51, 55, x+51, 81, "#417790", 7)
    rect(x-44, 86, x+44, 223, "#ffdc6a", 12)
    for t in (100, 174):
        rect(x-26, t, x+26, t+31, "#edaf30", 6)
        rect(x-23, t, x+23, t+27, "#ffedaf", 6)
    for y in range(90, 230, 29):
        for dx in (-57, 44):
            rect(x+dx, y, x+dx+13, y+5, GOLD)
    warnings(x, 148, 41, 110)
    rect(x-100, 118, x-65, 132, DARK)
    for r, shade in [(41, WHITE), (36, "#dd3340")]:
        polygon([(x-106+r*cos((i+.5)*pi/4), 125+r*sin((i+.5)*pi/4))
                 for i in range(8)], shade)
    # Draw the character 停, avoiding font dependencies.
    for a, b, c, d in [(-12, -20, -22, -2), (-16, -8, -16, 19),
                        (3, -21, 7, -16), (-9, -15, 21, -15),
                        (-5, -10, 16, -10), (-5, -3, 16, -3),
                        (-5, -10, -5, -3), (16, -10, 16, -3),
                        (-9, 7, -9, 2), (-9, 2, 21, 2), (21, 2, 21, 7),
                        (-4, 8, 16, 8), (6, 8, 6, 19), (6, 19, 0, 19)]:
        line([(x-106+a, 125+b), (x-106+c, 125+d)], WHITE, 4)
    for dx, y, coat in [(144, 80, RED), (198, 116, BLUE), (156, 168, MINT)]:
        walker(x+dx, y, coat, .83)


def school(single=False, queue=False):
    g.lawn()
    g.road(106, 742)
    rect(742, 0, 876, g.H, PAPER)
    if single:
        divide(424, GOLD)
        g.arrow(265, 219, up=False)
    else:
        for x in (318, 530):
            divide(x)
        for x in (212, 424):
            g.arrow(x, 69)
    school_bus(653)
    if queue:
        car(637, 348, scale=.67)
        car(637, 476, BLUE, scale=.67)
    elif single:
        car(600, 424, scale=1.06)
    else:
        car(424, 368)
        car(212, 396, BLUE)


def construction():
    g.lawn()
    g.road(180, 764)
    divide(375)
    g.arrow(281, 80)
    for y in (-20, 383):
        rect(541, y, 825, y+177, "#ba7e4d", 11)
        rect(597, y+24, 802, y+150, "#744a37", 8)
        for x, dy, radius in [(643, 58, 21), (764, 100, 30), (689, 91, 15)]:
            circ(x, y+dy, radius, "#a26945")
        for dy in (1, 148):
            rect(539, y+dy, 818, y+dy+27, "#ec622b", 3)
            for a in range(549, 784, 40):
                line([(a, y+dy+23), (a+20, y+dy+4)], WHITE, 11)
        for dy in (46, 111):
            rect(506, y+dy-19, 544, y+dy+19, "#ed5929", 6)
            circ(525, y+dy, 14, WHITE)
            circ(525, y+dy, 8, "#ed5929")
    car(449, 279, scale=.98)
    walker(823, 285, BLUE, 1.12)


def bicycle(x, y, up):
    # An enlarged plan view. Long wheels, cranks and the handlebar indicate direction.
    d = -1 if up else 1
    for dy in (-49, 49):
        rect(x-8, y+dy-33, x+8, y+dy+33, "#102536", 8)
        rect(x-3, y+dy-28, x+3, y+dy+28, STEEL, 3)
    line([(x, y-51), (x, y+50)], "#ef5440", 7)
    line([(x-40, y+32*d), (x+40, y+32*d)], DARK, 8)
    line([(x-22, y+9*d), (x, y), (x+22, y-15*d)], DARK, 14)
    line([(x-31, y+31*d), (x-17, y+6*d), (x+17, y+6*d), (x+31, y+31*d)], GOLD, 11)
    ellipse(x, y, 21, 28, "#e9942c")
    circ(x, y+15*d, 17, DARK)
    circ(x, y+13*d, 15, WHITE)
    for i in (-1, 1):
        line([(x+6*i, y+5*d), (x+6*i, y+20*d)], STEEL, 4)


def separate_lanes():
    g.lawn()
    g.road(160, 792)
    rect(577, 0, 780, g.H, "#58938e")
    for x, paint, width in [(557, DARK, 22), (554, STEEL, 13), (550, WHITE, 4)]:
        line([(x, 0), (x, g.H)], paint, width)
    for y in range(30, 540, 89):
        rect(531, y, 578, y+17, DARK, 5)
        rect(532, y, 577, y+10, "#dbe4e9", 3)
    car(428, 319, scale=1.25)
    g.arrow(428, 92)
    bicycle(680, 244, True)


def dropping_off():
    g.lawn()
    g.road(199, 643)
    rect(643, 0, 815, g.H, PAPER)
    for y in range(0, 540, 65):
        rect(642, y, 669, y+63, STEEL, 3)
    car(516, 322, scale=1.95)
    g.arrow(516, 104, "#ffcd6f")
    for x in (468, 506, 544):
        line([(x, 505), (x, 535)], "#ffcd6f", 6)


def towing(passengers=False):
    g.lawn()
    g.road(214, 620)
    rect(408, 148, 424, 366, DARK)
    rect(410, 158, 415, 352, "#d1deea")
    if passengers:
        car(416, 109, scale=1.13)
        car(416, 415, BLUE)
        # Close-up of front seats just before towing.
        polygon([(464, 412), (655, 245), (655, 442)], "#e8f6ffbf")
        rect(629, 149, 932, 459, DARK, 27)
        rect(636, 156, 925, 452, PAPER, 23)
        rect(649, 169, 912, 432, BLUE, 33)
        rect(661, 184, 900, 426, DARK, 26)
        rect(671, 193, 890, 233, GLASS, 15)
        circ(724, 272, 28, WHITE)
        circ(724, 272, 20, DARK)
        for x, color in [(724, MINT), (837, RED)]:
            rect(x-48, 309, x+48, 406, STEEL, 16)
            ellipse(x, 345, 44, 28, color)
            for sign in (-1, 1):
                line([(x+32*sign, 345), (x+36*sign, 312), (x+26*sign, 276)], color, 14)
                circ(x+26*sign, 276, 8, SKIN)
            circ(x, 331, 25, SKIN)
            circ(x, 341, 25, DARK)
    else:
        car(416, 131, scale=1.05)
        car(416, 400, BLUE, scale=1.14)
        for y, half in [(22, 45), (516, 49)]:
            cross_dimension(416, y, half)
        for y, width, length in [(131, 29, 78), (400, 31, 84)]:
            warnings(416, y, width, length)

def side_car(x, y, paint, scale=1, driver=False):
    # Side profile. Local origin is at the rear wheel's contact patch, front points right.
    def pt(a, b):
        return x+a*scale, y+b*scale

    def path(points, color):
        polygon([pt(a, b) for a, b in points], color)

    path([(-62, -43), (-58, -123), (3, -174), (166, -174), (256, -115),
          (351, -96), (373, -72), (370, -34), (-50, -34)], paint)
    path([(-40, -117), (7, -165), (159, -165), (232, -117)], DARK)
    path([(-24, -123), (14, -159), (70, -159), (70, -123)], GLASS)
    path([(84, -123), (84, -159), (155, -159), (210, -123)], GLASS)
    path([(-60, -64), (367, -53), (367, -39), (-58, -39)], "#00000023")
    if driver:
        path([(116, -121), (120, -138), (141, -136), (169, -121)], MINT)
        circ(*pt(134, -145), 11*scale, SKIN)
        path([(122, -139), (123, -154), (135, -158), (145, -154),
              (146, -149), (134, -149), (129, -139)], DARK)
        circ(*pt(141, -145), 2*scale, DARK)
    for a in (0, 286):
        for r, color in [(40, DARK), (26, PAPER), (17, STEEL), (7, DARK)]:
            circ(*pt(a, -40), r*scale, color)
    for a in (6, 98):
        line([pt(a, -104), pt(a+23, -104)], DARK, round(5*scale))


def skyline():
    canvas("#d5eff8")
    for x, y in [(36, 102), (572, 67), (835, 147)]:
        for dx, dy, r in [(7, 20, 27), (42, 0, 38), (77, 15, 32)]:
            circ(x+dx, y+dy, r, WHITE)
        rect(x+8, y+12, x+78, y+47, WHITE)
    rect(0, 289, g.W, g.H, "#9ed6ba")
    for x, height in [(89, 70), (306, 40), (529, 64), (849, 54)]:
        rect(x-8, 291-height, x+8, 301, "#88604e")
        circ(x, 274-height, 52, "#75bf9c")
        circ(x-14, 256-height, 29, "#8dcfae")
    rect(0, 322, g.W, g.H, g.PAVEMENT)
    line([(0, 331), (960, 331)], WHITE, 4)
    for x in range(64, 960, 222):
        rect(x, 451, x+118, 459, WHITE)


def towing_lights():
    skyline()
    rect(344, 349, 591, 363, DARK, 4)
    rect(344, 350, 591, 355, STEEL)
    side_car(77, 396, BLUE, .8)
    side_car(584, 396, ORANGE, .92)


def passing(right=False):
    g.lawn()
    g.road(185, 775)
    divide(480)
    g.arrow(616 if right else 331, 67)
    if right:
        car(338, 444, scale=.86)
        car(337, 243, BLUE, scale=.86)
        points = [(338, 365), (574, 329), (607, 269), (607, 183), (558, 135), (338, 72)]
        for (x1, y1), (x2, y2) in zip(points, points[1:]):
            n = max(1, round(((x1-x2)**2+(y1-y2)**2)**.5 / 44))
            for i in range(n):
                line([(x1+(x2-x1)*t/n, y1+(y2-y1)*t/n) for t in (i, i+.68)], "#ffcb7f", 10)
        line([(391, 56), (341, 72), (373, 116)], "#ffcb7f", 11)
        g.arrow(686, 443)
    else:
        g.arrow(331, 458)
        car(620, 414, scale=1.11)
        car(620, 114, BLUE, scale=1.11)


def bridge():
    canvas("#163e57")
    for x in (68, 711):
        for y in range(45, 541, 66):
            if y < 162 and x < 200:
                continue
            line([(x, y), (x+37, y-11), (x+81, y), (x+128, y-13)], "#3e7d96", 8)
    circ(129, 92, 54, "#ffe9ae")
    circ(150, 74, 48, "#163e57")
    rect(287, 0, 673, g.H, "#43536a")
    for x in (273, 687):
        rect(x-15, 0, x+15, g.H, STEEL)
        for y in range(10, 540, 63):
            rect(x-22, y, x+22, y+17, "#e2ecf0", 3)
    car(573, 391, scale=1.10)
    bicycle(394, 122, False)
    g.arrow(394, 265, up=False)
    g.arrow(573, 241)


def homes():
    g.lawn()
    g.road(337, 623)
    # No markings on this narrow residential path.
    rect(337, 0, 623, g.H, g.PAVEMENT)
    for x in [60, 680]:
        for y in [13, 279]:
            rect(x+12, y+93, x+212, y+233, "#779d8b", 5)
            rect(x, y+89, x+200, y+218, "#fff3de")
            rect(x+81, y+165, x+119, y+218, "#875241")
            for dx in (16, 78, 139):
                rect(x+dx, y+112, x+dx+42, y+150, DARK)
                rect(x+dx+3, y+115, x+dx+39, y+147, GLASS)
                rect(x+dx+20, y+113, x+dx+24, y+149, DARK)
            for dx in (16, 139):
                rect(x+dx, y+168, x+dx+42, y+200, "#4784a6")
            polygon([(x-13, y+101), (x+101, y+10), (x+213, y+101)], "#9e5144")
            polygon([(x, y+94), (x+102, y+22), (x+200, y+94)], "#dc7752")
    walker(550, 156, "#ecae3e", 1.72)
    car(482, 390, scale=1.30)
    g.arrow(550, 57)
    g.arrow(478, 220)


def roof_load():
    skyline()
    rect(0, 435, 960, 475, g.PAVEMENT)
    for x in (327, 635):
        rect(x-30, 354, x+30, 460, DARK, 13)
    polygon([(292, 270), (332, 135), (628, 135), (668, 270)], ORANGE)
    polygon([(309, 267), (345, 147), (615, 147), (652, 267)], DARK)
    polygon([(323, 248), (354, 157), (606, 157), (640, 248)], GLASS)
    for x in (274, 686):
        rect(x-31, 218, x+31, 251, ORANGE, 14)
    rect(280, 256, 680, 421, ORANGE, 38)
    rect(360, 304, 600, 377, DARK, 24)
    for y in (320, 338, 356):
        rect(377, y, 583, y+6, STEEL, 3)
    for dx in (302, 587):
        rect(dx, 272, dx+71, 304, "#fff4bd", 12)
    rect(302, 388, 657, 407, DARK, 7)
    rect(309, 114, 651, 136, DARK)
    for y in (31, 59, 87):
        rect(114, y, 846, y+25, "#81422b", 3)
        rect(115, y, 845, y+19, "#e5ac6a", 3)
        for a in (126, 401, 719):
            rect(a, y+8, a+97, y+12, "#b57644", 2)
    for x in (350, 609):
        rect(x-13, 29, x+13, 132, "#c93745", 6)
        rect(x+4, 30, x+9, 131, "#f27765", 2)
    for x in (279, 681):
        for y in range(21, 208, 40):
            rect(x-3, y, x+3, y+20, DARK)


def blind_spot():
    skyline()
    side_car(137, 419, ORANGE, 1.14, driver=True)
    # Eye at (298, 254). Dotted ray skims the leading edge of the bonnet.
    for x in range(307, 947, 36):
        line([(x, 254+(x-298)*.231), (x+22, 254+(x-276)*.231)], DARK, 5)
    ellipse(634, 418, 54, 10, "#46566b")
    circ(624, 385, 34, "#c7304c")
    circ(615, 373, 14, "#f55862")
    line([(596, 369), (610, 389), (633, 401), (649, 401)], "#ffdfa6", 7)

def cabin():
    canvas("#d9f0f7")
    rect(0, 176, g.W, g.H, "#bce4d1")
    rect(0, 318, g.W, g.H, "#9bb5c1")
    line([(-20, 111), (155, 21), (590, 21), (893, 224)], "#32526b", 42)
    line([(158, 28), (584, 28), (866, 219)], "#54748b", 15)
    polygon([(884, 214), (960, 214), (960, 540), (792, 540), (792, 400),
             (682, 319), (682, 244)], "#39586b")
    rect(640, 253, 712, 283, DARK, 7)
    line([(626, 192), (660, 360)], DARK, 25)
    for x, y in [(626, 192), (660, 360)]:
        circ(x, y, 12, DARK)
    line([(0, 444), (960, 444)], STEEL, 5)
    line([(0, 517), (960, 517)], "#274962", 46)


def chair(hip, shoulder, headrest):
    x, y = hip
    u, v = shoulder
    a, b = headrest
    line([(u-33, v+62), (a, b)], STEEL, 18)
    line([(x-64, y+21), (u-59, v+6)], DARK, 82)
    line([(x-56, y+26), (u-57, v)], "#315169", 64)
    circ(u-58, v+4, 33, "#315169")
    rect(x-102, y+21, x+207, y+77, DARK, 25)
    rect(x-70, y+28, x+196, y+52, "#45667b", 12)
    rect(a-30, b-51, a+29, b+50, DARK, 18)
    ellipse(a+18, b, 31, 49, "#25455a")
    circ(x-54, y+31, 18, STEEL)
    circ(x-54, y+31, 11, DARK)


def head(x, y):
    # Simplified rightward profile with visible eye, ear and neck.
    rect(x-20, y+25, x+20, y+86, SKIN, 9)
    ellipse(x, y, 49, 54, SKIN)
    polygon([(x+32, y-6), (x+58, y+14), (x+41, y+20), (x+33, y+47),
             (x+2, y+47), (x-16, y+33)], SKIN)
    polygon([(x+43, y-23), (x+14, y-22), (x+7, y-5), (x-9, y+1),
             (x-17, y+41), (x-41, y+31), (x-52, y+4), (x-45, y-30),
             (x-19, y-50), (x+8, y-55), (x+37, y-47), (x+51, y-29)], DARK)
    circ(x-9, y+9, 10, SKIN)
    circ(x+32, y, 5, DARK)
    line([(x+26, y-11), (x+37, y-12)], DARK, 4)
    line([(x+31, y+27), (x+41, y+27)], "#9c5437", 3)


def seat(mode):
    cabin()
    if mode == "reclined":
        hip, shoulder, headrest = (363, 404), (213, 279), (108, 203)
        face, elbow, wrist = (196, 199), (356, 274), (513, 269)
    else:
        high = mode == "high"
        hip, shoulder = (397, 334 if high else 408), (350, 184 if high else 258)
        headrest = (236, 101 if high else 233)
        face, elbow, wrist = (345, 104 if high else 178), (465, 286 if high else 343), (633, 240)
    x, y = hip
    chair(hip, shoulder, headrest)
    line([(x+161, y-6), (x+296, y+159)], DARK, 57)
    if mode == "high":
        line([(x+281, y+142), (x+319, y+130)], DARK, 35)
        circ(x+319, y+130, 17, DARK)
    line([hip, (x+169, y-7)], DARK, 77)
    circ(x+164, y-6, 37, DARK)
    line([hip, shoulder], MINT, 102)
    circ(*hip, 50, MINT)
    circ(*shoulder, 50, MINT)
    head(*face)
    line([(x-9, y-12), (shoulder[0]+26, shoulder[1]-18)], "#1a504d", 15)
    line([shoulder, elbow, wrist], SKIN, 30)
    circ(*elbow, 15, SKIN)
    circ(*wrist, 19, SKIN)
    line([shoulder, elbow], "#146c68", 46)
    circ(*shoulder, 25, "#146c68")
    if mode == "low":
        # Trace the headrest protrusion at neck height, with no suggested target.
        line([(195, 233), (287, 233)], "#fde584", 6)
        circ(284, 233, 7, "#f3bb50")


SCENES = {
    "T089": lambda: school(single=True),
    "T090": school,
    "T091": lambda: school(queue=True),
    "T092": construction,
    "T093": separate_lanes,
    "T094": dropping_off,
    "T095": towing,
    "T096": lambda: towing(passengers=True),
    "T097": towing_lights,
    "T098": passing,
    "T099": bridge,
    "T100": homes,
    "P067": lambda: passing(right=True),
    "P068": roof_load,
    "B029": blind_spot,
    "B030": lambda: seat("high"),
    "B031": lambda: seat("reclined"),
    "B032": lambda: seat("low"),
}


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("ids", nargs="*", help="Subset of diagram IDs to regenerate")
    parser.add_argument("--output", type=Path, required=True, help="Review folder")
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
