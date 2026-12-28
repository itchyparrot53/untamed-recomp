"""Draws the vehicles of the main screen: our own vector art, front to the right. Writes android/res/drawable/vehicle_*.xml
and a sheet to look at, port/out/vehicles.html.  Nothing here is traced from the game."""
import math
from pathlib import Path

root = Path(__file__).resolve().parent.parent
INK, EDGE = '#0A0705', '#553A17'   # the shape, and the light that falls on edges inside it
P = lambda *p: 'M' + ' L'.join(f'{x:.2f},{y:.2f}' for x, y in p) + ' z'


class Art:
    def __init__(self, w, h): self.w, self.h, self.items = w, h, []
    def fill(self, d, color=INK): self.items.append(('f', d, color, 0)); return self
    def line(self, d, width, color=INK): self.items.append(('s', d, color, width)); return self
    def poly(self, *p, color=INK): return self.fill(P(*p), color)
    def disc(self, x, y, r, color=INK): return self.fill(circle(x, y, r), color)
    def ring(self, x, y, r, width, color=INK): return self.line(circle(x, y, r), width, color)
    def limb(self, x1, y1, r1, x2, y2, r2, color=INK):
        """Two circles and what is between them: an arm, a leg, a fork."""
        a, d = math.atan2(y2 - y1, x2 - x1), math.hypot(x2 - x1, y2 - y1); b = math.acos(max(-1, min(1, (r1 - r2) / d)))
        arc = lambda x, y, r, f, t: [(x + r * math.cos(f + (t - f) * i / 14), y + r * math.sin(f + (t - f) * i / 14)) for i in range(15)]
        return self.poly(*arc(x2, y2, r2, a - b, a + b), *arc(x1, y1, r1, a + b, a + 2 * math.pi - b), color=color)
    def tube(self, width, *p, color=INK): return self.line('M' + ' L'.join(f'{x:.2f},{y:.2f}' for x, y in p), width, color)

    def tyre(self, x, y, r, knobs, tall, wide=.55, hole=0):
        """A knobbly tyre, with a hole of the given radius."""
        p, step = [], 2 * math.pi / knobs
        for i in range(knobs):
            a = i * step
            for t, q in ((0, r - tall), ((1 - wide) / 2, r - tall), ((1 - wide) / 2 + .04, r), ((1 + wide) / 2 - .04, r), ((1 + wide) / 2, r - tall)):
                p.append((x + q * math.cos(a + t * step), y + q * math.sin(a + t * step)))
        return self.fill(P(*p) + (' ' + circle(x, y, hole, True) if hole else ''))

    def truck_wheel(self, x, y, r, knobs, tall, rim=.52, bolts=10):
        self.tyre(x, y, r, knobs, tall, .6); self.ring(x, y, r * rim, r * .035, EDGE)
        for i in range(bolts):
            a = i * 2 * math.pi / bolts; self.disc(x + r * rim * .84 * math.cos(a), y + r * rim * .84 * math.sin(a), r * .022, EDGE)
        for i in range(5):
            a = i * 2 * math.pi / 5 - .3; c, s = math.cos(a), math.sin(a)
            self.poly((x + r * (.2 * c - .05 * s), y + r * (.2 * s + .05 * c)), (x + r * (.36 * c - .1 * s), y + r * (.36 * s + .1 * c)),
                      (x + r * (.36 * c + .1 * s), y + r * (.36 * s - .1 * c)), (x + r * (.2 * c + .05 * s), y + r * (.2 * s - .05 * c)), color=EDGE)
        return self.disc(x, y, r * .1, EDGE).disc(x, y, r * .055)

    def paddle(self, x, y, r, top, count):
        """A sand tyre: scoops that lean against the way it turns."""
        p = []
        for i in range(count):
            a = i * 2 * math.pi / count
            for t, q in ((0, r), (.3, r), (.34, top), (.5, top * .995), (.62, r + .5), (.7, r)): p.append((x + q * math.cos(a + t * 2 * math.pi / count), y + q * math.sin(a + t * 2 * math.pi / count)))
        return self.fill(P(*p))

    def shock(self, x1, y1, x2, y2, wide, turns=7):
        """A damper with its spring."""
        self.tube(wide * .32, (x1, y1), (x2, y2)); dx, dy = x2 - x1, y2 - y1; d = math.hypot(dx, dy); nx, ny = -dy / d * wide / 2, dx / d * wide / 2; p = []
        for i in range(turns * 2 + 1):
            t = .16 + .66 * i / (turns * 2); s = 1 if i % 2 else -1; p.append((round(x1 + dx * t + nx * s, 3), round(y1 + dy * t + ny * s, 3)))
        return self.tube(wide * .2, *p)


def circle(x, y, r, back=False):
    f = 0 if back else 1
    return f'M{x - r:.2f},{y:.2f} A{r:.2f},{r:.2f} 0 1,{f} {x + r:.1f},{y:.2f} A{r:.2f},{r:.2f} 0 1,{f} {x - r:.2f},{y:.2f} z'


# All vehicles: units of about a hundredth of the length. The stance and the proportions of the kinds of vehicle in the game.

def bike():
    a = Art(86, 61)
    for x, y, r in ((11.9, 47.6, 11.8), (73, 48.1, 11.6)):
        a.tyre(x, y, r, 30, .75, .55, hole=r * .66); a.ring(x, y, r * .62, .5)
        for n in range(14): t = n * math.pi / 7; u = t + (.35 if n % 2 else -.35); a.tube(.32, (x + r * .3 * math.cos(u), y + r * .3 * math.sin(u)), (x + r * .62 * math.cos(t), y + r * .62 * math.sin(t)))
        a.disc(x, y, r * .36)
    a.limb(31.4, 40.6, 2, 11.9, 47.6, 1.2).tube(.5, (12, 44.4), (32, 37.6)).tube(.5, (12, 50.6), (32, 43))
    a.shock(31.2, 27.6, 27, 39.4, 3, 6)
    a.fill('M5.2,15 L13,18.7 L8.3,19.3 C6.6,20.4 6.6,22.2 8.2,23.4 L15,26.2 L17.8,28.7 L44,28.6 L52,30.2 L57,26.8 L60.4,28.2 L62.4,27 L60.6,17.6 C59,17.8 58,18.8 57.2,20.4 L52.8,14.4 C51.6,12.4 48.4,12.2 47.2,14.2 L46,16.2 C38,17.2 24,17.2 16.4,16 L13.6,16.9 z')
    a.tube(.35, (17, 19.4), (44, 19.6), (52, 24), color=EDGE).tube(.35, (10, 21), (20, 24.4), color=EDGE)
    a.fill('M29.4,37 L34.4,30.6 L39,29 L49.4,29.4 L50.4,35 L48.6,38.4 L42.6,43.4 L36.4,45 L29.4,44.8 z M40,31.4 L48.6,31.8 L48.6,32.4 L40,32 z M40,33.2 L48.8,33.6 L48.8,34.2 L40,33.8 z M34.4,34.2 L37.4,32.2 L37.8,33.8 L35,35.6 z')
    a.ring(36.4, 40.2, 2.7, .35, EDGE).ring(43, 38.6, 1.6, .35, EDGE)
    a.line('M49.6,33.4 C52.4,30.2 57.6,31 56.9,35.6 C56.4,38.8 52,40.4 49,43', 2.3)                    # exhaust
    a.tube(1.1, (58.6, 26.6), (51.2, 38.6), (44, 44.6), (30, 44.6)).tube(1.1, (37.4, 43.6), (43, 45.6)); a.tube(.8, (28, 27), (33, 38))
    a.limb(61.2, 16.6, 1.3, 68.6, 36.6, 1.4).limb(67.6, 34, 1.1, 73, 48.1, 1.1); a.tube(1.4, (59.6, 1.4), (61.4, 17))
    a.tube(1.9, (55, 1.5), (59.4, 1.1)).tube(.6, (55.6, 3.6), (59.6, 2.2)); a.tube(1.2, (64.4, 17.4), (65.9, 24.4)).tube(.5, (61.6, 18.4), (64.6, 18)).tube(.5, (63.2, 23.8), (65.6, 23.4))
    a.fill('M59.6,33.8 C62.6,29.4 66.4,27.6 70.4,27.6 C75,27.8 78.4,29.2 81.4,31.8 C77.4,30.4 74,30 70.4,30 C66.4,30.2 63,31.4 59.6,33.8 z'); return a


def quad():
    a = Art(100, 61); a.tyre(18.3, 47.2, 12.2, 22, 1.5, .58).tyre(86.8, 47.2, 12.4, 22, 1.5, .58)
    for x in (18.3, 86.8):
        a.ring(x, 47.2, 5.6, .45, EDGE).disc(x, 47.2, 1.1, EDGE)
        for n in range(8): t = n * math.pi / 4; a.disc(x + 4 * math.cos(t), 47.2 + 4 * math.sin(t), .42, EDGE)
    a.fill('M3,11.2 C4.4,10.4 5.8,10.8 6.8,12.2 L11.4,12.6 L14,10.2 C24,10.6 33,13.4 43,12.8 C47,12 50,10.8 52.4,9.4 L57,5.4 C58.6,4.2 60.6,4.6 61.8,5.8 L64.4,7.2 C68,6.6 71.4,6.6 74.4,7.4 C80,9.2 84,10.6 88,12.4 C91.4,14 92.4,15.8 91.6,17.6 L94,19.8 L90.4,19.4 C87,17.6 83.6,17 79.6,17 L83.6,27 L84,31 L81.6,36.4 L78,33 L72,30.4 L69.4,27.4 L68.4,21 L61.8,20.8 L55,20.4 L44,21.8 L40,26.8 L24,27.2 L8.4,25.9 C5,25.2 4.2,23 5.2,20.8 L6.6,19.8 L19,20.6 L15,16.8 L5.4,14.8 z')
    a.tube(.35, (13, 12.6), (32, 15.4), (52, 13), (60, 8.8), color=EDGE).tube(.35, (66, 9.6), (78, 12), (88, 15.6), color=EDGE).tube(.35, (9, 22.4), (38, 23.4), color=EDGE)
    a.tube(.9, (.6, 17.3), (14, 17.2), (19.4, 20.2)).tube(.8, (26, 27), (37.4, 35.4)); a.poly((39.6, 25), (44.6, 24), (40.6, 32), (37.6, 41), (34, 41))
    a.fill('M45,23 L61.4,20.6 L61.6,25 L60,32 L57.6,37 L56,41.6 L44.6,41.8 L43.6,34 z M49.6,22.6 L54.4,20.9 L53,22.8 L50,23.8 z M50.6,25.4 L53,25 L53,26.4 L50.8,26.6 z'); a.ring(51.6, 34, 3.4, .35, EDGE)
    a.limb(39, 40.4, 1.9, 18.3, 47.2, 1.5).tube(1.4, (36, 41), (77, 41.2)); a.tube(1.3, (55, 41), (62.4, 35.4), (83, 31.8)).tube(1.3, (61, 24), (62.4, 35.4)).tube(1.2, (68.4, 22), (61.4, 28.6)).tube(1.1, (61.4, 28.6), (72.4, 33.4)).tube(1.1, (62.4, 35.4), (66, 41)).line('M54,24 C60,22.6 66,25 65.4,29.4 C64.8,33.6 60,33.6 57,37', 1.7).tube(.9, (72.4, 30), (75.4, 41)).tube(.9, (76.4, 33), (80.4, 38.6))
    a.tube(1.3, (76, 41.2), (86.8, 46.6)).tube(1.1, (80, 32.6), (87.4, 40)); a.shock(71.6, 21.6, 83.8, 41, 3.8, 8); a.tube(.9, (50, 42), (56, 44), (63, 42.6))
    a.tube(1, (79.8, 18.6), (90, 31.2), (97.4, 23.6), (95.4, 36.4)).tube(1.1, (82.6, 31.6), (90, 31.2)).tube(.8, (90, 31.2), (95.8, 33.6))
    a.tube(2, (66.6, 7.4), (67.2, 2.4)); a.fill('M62,.5 L70.4,.3 C72,.6 72.6,2.6 71.8,4.2 L70,4.8 L68.4,2.9 L62,2.9 z'); a.tube(.6, (60, 3.6), (66, 2.8)); return a


def net(a, x0, y0, x1, y1, n, m, slant=0):
    """The net in a race truck's window."""
    for k in range(1, n): x = x0 + (x1 - x0) * k / n; a.tube(.28, (x, y0), (x + slant, y1))
    for k in range(1, m): y = y0 + (y1 - y0) * k / m; a.tube(.28, (x0, y), (x1, y))


def body(a, shape, *windows): a.fill(shape + ' ' + ' '.join(windows))


def monster():
    a = Art(91, 62)
    a.tube(1.3, (34, 37.8), (42.4, 32.4)).tube(1.3, (35, 40.2), (45, 35.6), (52.4, 35.6), (62, 40.2)).tube(1.3, (55, 32.4), (63, 37.8)).tube(1, (44.4, 32.6), (45, 35.6)).tube(1, (56, 32.4), (52.4, 35.6))
    for x in (22, 25.4): a.shock(x, 14.4, x, 33, 2.3, 9)
    for x in (72.8, 76.2): a.shock(x, 24, x, 33, 2.3, 5)
    a.tube(1.2, (.8, 19), (3.8, 23.2), (10, 25.8), (22, 27.3)).tube(1, (3.8, 23), (33, 23.8)).tube(.9, (15, 27.6), (38, 28.6)).tube(1, (60, 27.8), (73, 27.8), (79, 24))
    body(a, 'M5.2,9.8 L42.2,9.8 L41.7,3 L43.6,.6 L57,.8 C58.4,1.2 58.2,2.2 57.2,2.7 L63.6,7.2 L66,7.1 L67.6,8.7 C75,8.8 79,9.6 82,10.9 C85.2,12.2 86,13.6 86,15.6 L86.4,19 L80.6,23.2 C77,25.2 72,25.6 62.4,26.2 L56.4,32.8 L44,33 L38.4,30.4 L32.4,27 C33.4,18 28.4,14.2 22.8,14.2 C17,14.2 13,17.2 11.4,22.3 L5.2,22 z',
         'M48,3.2 L55.2,3.2 L55.2,9.6 L48,9.6 z', 'M44.8,3.6 L46.6,3.4 L46.4,9.6 L43.8,9.6 z', 'M56.6,4.8 L60,7.4 L57.8,8.8 L56.6,8.6 z')
    net(a, 48, 3.2, 55.2, 9.6, 6, 5); a.tube(1.1, (25, 9.7), (42.6, 2.5)).tube(.9, (36.4, 9.7), (42.4, 2.8)); a.tube(.35, (7, 12.4), (40, 12.6), (66, 11.6), (83, 13.4), color=EDGE).tube(.35, (44, 11.4), (44.6, 29), color=EDGE).tube(.35, (60, 11.6), (59.4, 25), color=EDGE).tube(.6, (78.6, 13), (81.6, 15.4), color=EDGE)
    for x in (22, 75): a.truck_wheel(x, 45.4, 15.6, 22, 1.7, .5, 10)
    return a


def trophy():
    a = Art(132, 61)
    a.shock(44.6, 28, 40.6, 38.4, 2.8, 6).poly((65, 37), (57, 40.4), (46, 44.4), (38, 46), (35, 42.6), (44, 39.6), (60, 36.6)).tube(1, (46, 33.6), (62, 34.4))
    a.shock(106.4, 28, 108, 41, 2.6, 7).shock(111.8, 28, 110.6, 41, 2.6, 7).tube(1.1, (99.6, 32.4), (104.6, 37.4)).tube(1.1, (120.4, 29.4), (113.6, 35.4)).tube(1.4, (94, 37.4), (109, 46))
    body(a, 'M6.4,17.4 L8.6,14 L18.6,10 L24.4,7.5 L27.8,8.1 L29.2,11.9 L33,13.4 L38,11.9 L60,2.5 L61.8,.6 L80,.7 L83.8,2.3 L83,3.2 L81.6,3.2 L92.6,11.9 L95,10.7 L98.6,12.5 C108,12.6 114,13.2 118.8,15 C122.4,16.4 125,17.4 125.8,19 L125.4,26 C121,30.4 116.4,31.6 112,31.8 L100,32.2 L93.4,37.8 L64,37.8 L61,34 L47,33.8 L42.4,29.4 C38,27.4 33,27.6 28.8,28 L27,30.5 L21,31 L20.2,32.6 L9.6,31.4 L7,27.6 z',
         'M69.6,4.6 L79,4.6 L80.4,13.4 L69,13.4 z', 'M66,4.8 L67.8,4.7 L67.4,13.4 L64.8,13.4 z', 'M81.6,6.6 L86.6,11 L84,12.2 L82.2,12 z', 'M59.4,6.4 L60.6,13.6 L54,13.4 z')
    net(a, 69.4, 4.6, 80, 13.4, 7, 5, .4); a.tube(.35, (9, 19.6), (30, 18), (62, 16.6), (100, 15.8), (122, 20.4), color=EDGE).tube(.35, (64, 16.4), (65.4, 36), color=EDGE).tube(.35, (84, 16), (84.6, 36), color=EDGE).tube(.35, (98, 16), (97.6, 31), color=EDGE).tube(.6, (114.6, 18.6), (118.4, 21.4), color=EDGE)
    a.ring(18.4, 18.6, 7, .4, EDGE).ring(18.4, 18.6, 3.4, .4, EDGE)
    a.tube(1.1, (.8, 20.6), (3.8, 27.4), (9.4, 30)).tube(1, (3, 24.8), (7.4, 21.8)).tube(1, (3.8, 27.2), (8, 25.6)).tube(1.1, (125.4, 25.6), (130.6, 19)).tube(.9, (125, 20), (129.6, 21)); a.fill('M126.4,15.4 C127.6,13.4 130.4,12.6 131.4,14 L131.2,18.6 C130,19.8 128,19.4 126.8,17.8 z')
    a.truck_wheel(34, 44.2, 12.5, 24, 1.3, .52, 10).truck_wheel(109, 47.4, 12.5, 24, 1.3, .52, 10); return a


def rail():
    a = Art(117, 61); a.poly((30, 35), (44, 35.4), (35, 40.4), (22, 47), (20, 44))
    a.fill('M6,14 L20,14.6 L24,10.9 L30.6,10.5 L32,15 L31.4,23.7 L42.8,23.8 L70,25.5 L76.6,26.8 L82,28.3 L89.2,27.9 L90,30.4 L98.4,30.8 L98.4,35.2 L95,36.8 L80,36.8 L60,35.6 L31,35.6 L12,35 L4.8,30 L4.8,18 z M22.8,17 L25,16.6 L25.2,19.4 L23,19.8 z')
    for w, *t in ((1, (6, 13.6), (2.7, 13.8), (2.6, 30), (5.4, 33.8), (12, 34.7)), (1.15, (6, 13.6), (33.4, 1), (36.4, .9), (57, 4.5), (60, 7), (76.4, 26.8)), (1.15, (35.6, 1), (31.7, 23.6)), (1, (30.8, 2.4), (21, 14.4)), (.9, (23.6, 5.6), (27.4, 10.8)),
                  (1, (89, 28), (96, 26.2), (103, 25.2), (110.4, 30.2)), (1.1, (90, 30.5), (114.6, 30.5), (109.6, 35.8)), (1.2, (96, 35), (103.6, 45)), (.8, (57.4, 20.8), (71, 24.8)), (.8, (57, 18), (55.6, 23.8)), (1, (3, 20.6), (8, 20.6))): a.tube(w, *t)
    a.fill('M36.9,10.6 C38.4,10.6 39.4,12 40,14 L43,24 L36.8,24.2 L35.4,17 C35.2,14 35.6,11.4 36.9,10.6 z'); a.limb(1.2, 20.6, 1.1, 5, 20.6, 1.1); a.shock(100.6, 25.6, 102.4, 38, 2.4, 7).shock(105.4, 27, 104.6, 38, 2.4, 6)
    a.ring(13.6, 22.6, 4.6, .4, EDGE).ring(13.6, 22.6, 2, .4, EDGE).tube(.35, (34, 28), (62, 28.6), (88, 31.6), color=EDGE).tube(.35, (24, 30), (30, 30), color=EDGE)
    a.paddle(20.6, 46, 11.9, 14.4, 13).ring(20.6, 46, 6.2, .5, EDGE).ring(20.6, 46, 3.6, .4, EDGE).disc(20.6, 46, 1.4, EDGE); a.tyre(103.6, 45, 11.6, 44, .5, .6).ring(103.6, 45, 6.6, .5, EDGE).ring(103.6, 45, 5.4, .3, EDGE).disc(103.6, 45, 1.2, EDGE)
    for n in range(6): t = n * math.pi / 3; a.tube(.7, (103.6 + 1.8 * math.cos(t), 45 + 1.8 * math.sin(t)), (103.6 + 5.2 * math.cos(t), 45 + 5.2 * math.sin(t)), color=EDGE)
    return a


def racer():
    a = Art(125, 61); a.shock(33, 34, 28.4, 43, 2.6, 6).poly((52, 40), (40, 42.8), (30, 47), (20, 49), (18, 45.6), (34, 41), (46, 38)); a.tube(1.3, (92, 39.4), (103.6, 46)).shock(101.4, 27, 102.8, 41, 2.5, 8).shock(107, 28, 105.4, 41, 2.5, 7)
    body(a, 'M8.8,9.6 L12,7 L27.6,.6 L32.4,.5 L35,7.4 L39.4,7.3 L41,6.5 L43,7.3 L52,7.4 L64.8,9.2 L67.8,12 L73.4,19 L80,22.5 L98,23.5 C103,24 107,26 110.8,28.6 L112.6,30 L112.4,37 L104,33 L93.4,40 L80,39.8 L52,41.4 L42,42 L37,38.6 L28.6,35.6 C25,32.6 21,31.8 15,31.6 L2.2,29.6 L1.4,22.4 L8.2,16.4 z',
         'M43,9.2 L51,9.7 L49.6,18.6 L41,16.6 z', 'M55.6,10.5 L62.4,11.2 L59.4,19.4 L55,18.7 z', 'M65,12.2 L69.6,20.3 L61.4,19.8 z', 'M94,30 C95.2,27.8 97.4,27.4 99,27.8 L99.4,30 z', 'M95,31.8 L99.6,31.2 L99.6,35.4 L97,36.8 z', 'M109.4,30 L111,30.8 L111,35.2 L109.2,34.2 z')
    net(a, 42, 9.4, 50.4, 17.6, 5, 4, -.6); a.tube(.8, (67.4, 11.6), (75.4, 21)).tube(.7, (43.4, 4.3), (51, 6.2)).tube(.6, (46, 5), (46, 7.4))
    a.fill('M112,29.4 L119,26.4 L120.8,29.2 L113.2,37.8 z'); a.tube(1.1, (113, 37.4), (121, 29), (124.2, 23.2)).tube(1, (1, 25.8), (4, 25.8)).tube(1, (1.6, 12.6), (3.4, 16.4), (7, 16.8)).tube(1, (3.2, 19.4), (8, 18.6)); a.disc(2, 13, 1.1)
    a.tube(.35, (4, 23.4), (36, 22), (76, 24.8), (104, 27), color=EDGE).tube(.35, (39, 9), (39, 37), color=EDGE).tube(.35, (76, 25), (76, 39), color=EDGE).ring(17.4, 14.4, 6.6, .4, EDGE).ring(17.4, 14.4, 3.2, .4, EDGE).ring(28.4, 9.4, 6, .4, EDGE).ring(28.4, 9.4, 2.9, .4, EDGE)
    a.truck_wheel(17.4, 47, 13.3, 22, 1.4, .52, 10).truck_wheel(103.6, 47, 12.6, 22, 1.4, .52, 10); return a


ALL = dict(bike=bike, quad=quad, monster=monster, trophy=trophy, rail=rail, racer=racer)
sheet = ''
for name, make in ALL.items():
    a = make(); xml, svg, last = [], [], None
    items = []
    for kind, d, color, width in a.items:       # windows are cut out of the shape before them
        if color == 'HOLE': k, e, c, w = items[-1]; items[-1] = (k, e + ' ' + d, c, w)
        else: items.append((kind, d, color, width))
    for kind, d, color, width in items:
        if kind == 'f':
            xml.append(f'    <path android:fillColor="{color}" android:fillType="evenOdd" android:pathData="{d}" />'); svg.append(f'<path fill="{color}" fill-rule="evenodd" d="{d}"/>')
        else:
            xml.append(f'    <path android:strokeColor="{color}" android:strokeWidth="{width:.2f}" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{d}" />')
            svg.append(f'<path fill="none" stroke="{color}" stroke-width="{width:.2f}" stroke-linecap="round" stroke-linejoin="round" d="{d}"/>')
    (root / f'android/res/drawable/vehicle_{name}.xml').write_text('<?xml version="1.0" encoding="utf-8"?>\n<!-- Drawn by scripts/draw-vehicles.py. -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        f'    android:width="{a.w * 4}dp" android:height="{a.h * 4}dp" android:viewportWidth="{a.w}" android:viewportHeight="{a.h}">\n' + '\n'.join(xml) + '\n</vector>\n', encoding='utf-8', newline='\n')
    sheet += f'<svg viewBox="0 0 {a.w} {a.h}" width="{a.w * 3.75:.0f}">{"".join(svg)}</svg>'
(root / 'port/out').mkdir(parents=True, exist_ok=True)
(root / 'port/out/vehicles.html').write_text(f'<!doctype html><meta charset=utf-8><style>body{{margin:8px;background:radial-gradient(#FFF3CC,#D9A62E 70%);display:flex;flex-wrap:wrap;gap:8px;align-items:end}}</style>{sheet}', encoding='utf-8')
print(', '.join(ALL))
