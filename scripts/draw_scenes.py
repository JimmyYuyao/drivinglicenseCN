"""Draw the project's schematic road scenes from primitives. Optional author tool: Pillow."""
from argparse import ArgumentParser
from math import cos, sin, pi
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1] / "shared/src/commonMain/assets/bank"
S = 3
W, H = 960, 540
PAINT = "#ffffff"
PAVEMENT = "#63748a"
ORANGE = "#ff9034"
BLUE = "#3997f3"


def rect(x1, y1, x2, y2, color, r=0):
    pen.rounded_rectangle(tuple(int(a*S) for a in (x1,y1,x2,y2)), int(r*S), fill=color)


def circ(x, y, r, color):
    pen.ellipse(tuple(int(a*S) for a in (x-r,y-r,x+r,y+r)), fill=color)


def line(points, color, width):
    pen.line([(int(x*S), int(y*S)) for x,y in points], fill=color, width=width*S, joint="curve")


def arrow(x, y, color=PAINT, up=True):
    dy = 1 if up else -1
    line([(x, y+29*dy), (x,y-23*dy)], color, 7)
    line([(x-17,y-6*dy), (x,y-26*dy), (x+17,y-6*dy)], color, 7)


def car(x,y,paint=ORANGE,angle=0,scale=1):
    def piece(a,b,c,d,color,r=0):
        def rotate(h,v):
            return (x+round(scale*(h*cos(angle)-v*sin(angle))),
                    y+round(scale*(h*sin(angle)+v*cos(angle))))
        left,top=rotate(a,b)
        right,bottom=rotate(c,d)
        rect(min(left,right),min(top,bottom),max(left,right),max(top,bottom),color,r*scale)
    piece(-46,-78,46,86,"#455468",21)
    for t in (-50,32):
        piece(-46,t,46,t+24,"#23344a",5)
    piece(-43,-83,43,80,paint,19)
    piece(-35,-48,35,51,"#163b57",11)
    piece(-31,-45,31,-27,"#376480",8)
    piece(-29,-21,29,33,paint,6)
    piece(-26,-18,26,27,"#ffffff35",5)
    for p in (-1,1):
        piece(p*17,-79,p*33,-71,"#fffbd0",3)
        piece(p*15,69,p*34,77,"#e64249",3)
        piece(p*42,-33,p*50,-23,paint,3)


def lawn():
    global image,pen
    image=Image.new("RGB",(W*S,H*S),"#cfe8d9")
    pen=ImageDraw.Draw(image,"RGBA")
    for x in (55,161,803,912):
        for y in (36,194,382,537):
            if (x+y)%3:
                circ(x+6,y+7,31,"#aaccbd")
                circ(x,y,30,"#6bbb96")
                circ(x-7,y-9,18,"#8ccfa6")


def road(left=256,right=704):
    rect(left-26,0,right+26,H,"#eaf1f5")
    rect(left,0,right,H,PAVEMENT)
    for x in (left+10,right-10):
        rect(x-2,0,x+2,H,PAINT)


def crossing():
    rect(0,11,W,233,"#edf3f7")
    rect(0,30,W,212,PAVEMENT)
    rect(256,0,704,225,PAVEMENT)
    for x in range(277,697,34):
        rect(x,226,x+19,277,PAINT)
    rect(268,293,692,304,PAINT)


def light(x,y,active=0):
    rect(x-48,y-11,x+48,y+244,"#102b46",26)
    for i,c in enumerate(("#ff3434","#ffbb00","#25e29a")):
        circ(x,y+38+77*i,34,"#0a1c31")
        circ(x,y+38+77*i,28,c if i==active else "#37495e")
        if i==active:
            circ(x-7,y+31+77*i,14,"#ffffff38")


def save(key):
    if selected and key not in selected:
        return
    OUT.mkdir(exist_ok=True,parents=True)
    image.resize((W,H),Image.Resampling.LANCZOS).save(OUT / (key+".png"),optimize=True)


def pilot():
    lawn()
    road()
    crossing()
    car(480,426)
    light(806,73)
    arrow(480,122)
    save("T001")
    lawn()
    road()
    rect(476,0,484,H,PAINT)
    for x in (368,592):
        arrow(x,97)
    car(368,377)
    save("T002")


def crossroad():
    lawn()
    rect(0,120,W,416,"#edf3f7")
    rect(0,136,W,400,PAVEMENT)
    road(326,634)
    rect(289,136,671,400,PAVEMENT)


def extra():
    # Orange is the learner's vehicle throughout the diagrams.
    lawn()
    road(150,810)
    for x in (370,590):
        for y in range(-25,541,91):
            rect(x-3,y,x+3,y+46,PAINT)
    car(260,391)
    car(700,391,BLUE)
    for x in (260,480,700):
        arrow(x,79)
    for x,delta in [(260,1),(700,-1)]:
        a=x+delta*160
        line([(x,287),(x,249),(a,175)],"#ffedac",7)
        line([(a-delta*32,170),(a,175),(a-delta*17,205)],"#ffedac",7)
    save("JS001")

    lawn()
    rect(0,116,W,424,"#edf3f7")
    rect(0,130,W,410,PAVEMENT)
    for y in (130,340):
        rect(249,y,709,y+70,"#34475d",7)
        for x in range(266,697,36):
            line([(x,y+56),(x+19,y+18)],"#fcce74",10)
    car(119,323,ORANGE,pi/2)
    car(532,270,BLUE,-pi/2)
    save("JS004")

    crossroad()
    # Four arms of an uncontrolled junction, both cars keeping right.
    car(550,445)
    car(782,203,BLUE,-pi/2)
    arrow(550,293)
    line([(667,203),(596,203)],PAINT,7)
    line([(618,182),(596,203),(618,224)],PAINT,7)
    save("T005")

    lawn()
    road(395,565)
    rect(0,199,W,303,"#edf3f7")
    rect(0,212,W,290,PAVEMENT)
    rect(397,196,562,310,PAVEMENT)
    rect(405,310,555,320,PAINT)
    car(480,102,BLUE)
    car(480,-78,"#dddddd")
    car(480,439)
    light(696,85,2)
    save("T003")

    lawn()
    road()
    for y in range(18,542,94):
        rect(477,y,483,y+44,PAINT)
    rect(216,76,746,99,"#394f67")
    for x in (368,592):
        rect(x-69,25,x+69,151,"#0d192a",13)
    for i in (-1,1):
        line([(368+i*40,47),(368-i*40,127)],"#ff3e3e",14)
    line([(592,47),(592,128)],"#14e492",12)
    line([(560,96),(592,128),(624,96)],"#14e492",12)
    car(368,410)
    save("T017")

    lawn()
    road()
    crossing()
    rect(742,60,881,199,"#101d29",18)
    line([(811,177),(811,83)],"#21e699",13)
    line([(776,119),(811,83),(846,119)],"#21e699",13)
    car(481,434)
    save("T018")

    lawn()
    road(316,644)
    for x in range(332,634,36):
        rect(x,151,x+20,255,PAINT)
    car(478,408)
    # Walking pedestrian on the right-hand side of the crossing.
    circ(592,176,12,"#12354d")
    line([(592,193),(592,217)],"#035585",13)
    for i in (-1,1):
        line([(592,213),(592+i*15,238)],"#12354d",8)
    line([(571,207),(592,191),(611,207)],"#035585",8)
    line([(552,202),(501,202)],"#112b4d",6)
    line([(520,187),(500,202),(520,217)],"#112b4d",6)
    save("T034")

    lawn()
    road(304,656)
    car(566,441)
    car(397,91,BLUE,pi)
    rect(518,182,657,306,"#e1a75e",5)
    for y in (188,271):
        rect(519,y,652,y+29,"#e66229",4)
        for x in range(525,632,36):
            line([(x,y+23),(x+14,y+5)],PAINT,9)
    save("T039")

    lawn()
    road(285,675)
    car(545,181)
    # Top view of a cyclist approaching the right rear door.
    line([(623,327),(623,455)],"#102b4f",10)
    line([(598,354),(648,354)],"#193c59",7)
    line([(599,355),(607,388),(639,388),(648,355)],"#1c75bb",8)
    rect(605,370,641,408,"#1165ba",11)
    circ(623,370,15,"#ffc45f")
    arrow(623,261)
    save("T044")

    # Side elevation. Show the vertical reference from roof to luggage top.
    lawn()
    rect(0,0,960,424,"#e1effa")
    rect(0,408,960,540,PAVEMENT)
    rect(0,482,960,493,PAINT)
    rect(134,287,818,399,ORANGE,36)
    pen.polygon([(x*S,y*S) for x,y in [(194,311),(282,190),(553,190),(698,313)]],fill=ORANGE)
    pen.polygon([(x*S,y*S) for x,y in [(237,280),(298,209),(537,209),(628,280)]],fill="#214764")
    rect(403,204,421,292,ORANGE)
    rect(292,180,545,190,"#223b50",4)
    rect(320,85,508,180,"#287bba",11)
    for x in (348,468):
        rect(x,85,x+10,180,"#17344c")
    for x in (266,689):
        circ(x,397,62,"#14314b")
        circ(x,397,34,"#e1effa")
        circ(x,397,18,"#788da4")
    rect(769,309,816,335,"#fff4ce",5)
    for y in (85,190):
        line([(556,y),(733,y)],"#22526a",4)
    line([(678,86),(678,189)],"#1763c3",6)
    for y,dy in [(87,17),(188,-17)]:
        line([(666,y+dy),(678,y),(690,y+dy)],"#1763c3",6)
    save("T056")


def street(top, bottom, left=None, right=None):
    """Plan view. The paving outside the road is a sidewalk, with no edge paint."""
    lawn()
    paving = "#eaf1f5"
    rect(0, top-20, W, bottom+20, paving)
    if left is not None:
        rect(left-20, 0, right+20, H, paving)
        rect(left, 0, right, H, PAVEMENT)
    rect(0, top, W, bottom, PAVEMENT)


def zebra(x, y, count):
    for i in range(count):
        rect(x, y+i*36, x+114, y+i*36+19, PAINT)


def intended_turn(x, y, radius, end, direction):
    # Both vehicles' intentions use the same colour. These are not pavement arrows.
    path = [(x, y+24)]
    for i in range(25):
        theta = i*pi/48
        path.append((x+direction*radius*(1-cos(theta)), y-radius*sin(theta)))
    finish = y-radius
    path.append((end, finish))
    line(path, "#ffedac", 8)
    line([(end-22*direction, finish-21), (end, finish),
          (end-22*direction, finish+21)], "#ffedac", 8)


def right_turn_pedestrian():
    street(43, 276, 206, 532)
    zebra(595, 60, 6)
    rect(740, 56, 750, 151, PAINT)
    rect(376, 311, 519, 321, PAINT)
    car(448, 434)
    intended_turn(448, 270, 71, 570, 1)
    # Walking figure over the crossing, distinct from the signal and car.
    circ(653, 158, 17, "#122f49")
    line([(653, 180), (653, 216)], "#044d80", 19)
    line([(624, 204), (651, 180), (680, 203)], "#044d80", 11)
    for sign in (-1, 1):
        line([(653, 209), (653+sign*20, 244)], "#122f49", 11)
    light(818, 32)
    save("T065")


def unmarked_stop():
    street(90, 288, 307, 659)
    car(569, 433)
    arrow(569, 208, "#ffedac")
    light(787, 54)
    save("T066")


def waiting_in_line():
    street(10, 123, 301, 640)
    rect(480, 141, 627, 151, PAINT)
    car(553, 248, BLUE)
    car(553, 442)
    arrow(553, 75, "#ffedac")
    light(762, 33)
    save("T067")


def left_turn():
    street(182, 352, 242, 640)
    rect(254, 166, 434, 174, PAINT)
    rect(448, 361, 628, 369, PAINT)
    car(540, 455, scale=0.84)
    car(341, 81, BLUE, pi, scale=0.84)
    intended_turn(540, 304, 77, 398, -1)
    arrow(341, 258, "#ffedac", up=False)
    light(775, 67, 2)
    save("T070")


def queue_at_crossing():
    street(96, 440)
    zebra(344, 113, 9)
    rect(292, 278, 304, 428, PAINT)
    rect(498, 108, 510, 258, PAINT)
    car(185, 355, ORANGE, pi/2)
    for x in (577, 794):
        car(x, 355, BLUE, pi/2)
    save("T074")


def alongside_obstruction():
    street(92, 448)
    rect(307, 273, 617, 448, "#e1a75e", 5)
    for x in (309, 578):
        rect(x, 276, x+36, 445, "#e66229", 4)
        for y in range(289, 433, 40):
            line([(x+6, y+14), (x+30, y)], PAINT, 10)
    car(456, 182, ORANGE, pi/2)
    car(833, 182, BLUE, -pi/2)
    for x, d in ((580, 1), (704, -1)):
        line([(x-d*21, 182), (x+d*20, 182)], "#ffedac", 7)
        line([(x+d*3, 164), (x+d*21, 182), (x+d*3, 200)], "#ffedac", 7)
    save("T077")


selected = set()
new_scenes = {
    "T065": right_turn_pedestrian,
    "T066": unmarked_stop,
    "T067": waiting_in_line,
    "T070": left_turn,
    "T074": queue_at_crossing,
    "T077": alongside_obstruction,
}
if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("ids", nargs="*", help="Only render these question IDs (default: all)")
    parser.add_argument("--output", type=Path, default=OUT, help="Directory for the generated PNG files")
    args = parser.parse_args()
    OUT = args.output
    selected = set(args.ids)
    batches = [(pilot, {"T001", "T002"}),
               (extra, {"JS001", "JS004", "T003", "T005", "T017", "T018",
                        "T034", "T039", "T044", "T056"})]
    unknown = selected.difference(new_scenes, *(keys for _, keys in batches))
    if unknown:
        parser.error("unknown question IDs: " + ", ".join(sorted(unknown)))
    for draw, keys in batches:
        if not selected or selected & keys:
            draw()
    for key, draw in new_scenes.items():
        if not selected or key in selected:
            draw()
