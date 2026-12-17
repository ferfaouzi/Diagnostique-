#!/usr/bin/env python3
"""Generic component illustrations (drawn, not photos).

Each component of the generic library gets a schematic drawing of its usual shape. These are
ILLUSTRATIONS of a typical part, never pictures of the exact part of a vehicle; the app labels them so.
Output: SVG sources rendered to PNG with Chromium (Node + Playwright, render_illustrations.js), in
app/src/main/assets/wiring/illustrations/<componentId>.png
"""
import os, sys

W, H = 480, 320
OUT = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "assets", "wiring", "illustrations")

INK = "#263238"; METAL = "#B0BEC5"; METAL_D = "#78909C"; ALU = "#CFD8DC"; PLASTIC = "#37474F"; BLACK = "#212121"
BRASS = "#C8A24A"; COPPER = "#C77B3B"; GREEN = "#43A047"; YELLOW = "#FBC02D"; RED = "#E53935"; BLUE = "#1E88E5"; WHITE = "#FAFAFA"

def S(w=2.5): return f'stroke="{INK}" stroke-width="{w}" stroke-linejoin="round" stroke-linecap="round"'
def rect(x, y, w, h, fill, r=6, sw=2.5): return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{fill}" {S(sw)}/>'
def circ(cx, cy, r, fill, sw=2.5): return f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{fill}" {S(sw)}/>'
def ell(cx, cy, rx, ry, fill, sw=2.5): return f'<ellipse cx="{cx}" cy="{cy}" rx="{rx}" ry="{ry}" fill="{fill}" {S(sw)}/>'
def line(x1, y1, x2, y2, sw=2.5, c=INK): return f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{c}" stroke-width="{sw}" stroke-linecap="round"/>'
def path(d, fill="none", sw=2.5): return f'<path d="{d}" fill="{fill}" {S(sw)}/>'
def poly(pts, fill, sw=2.5): return f'<polygon points="{" ".join(f"{x},{y}" for x, y in pts)}" fill="{fill}" {S(sw)}/>'

def plug(x, y, w=60, h=40, pins=3, side="right", color=BLACK):
    """Connector socket with visible pin slots and a latch."""
    out = [rect(x, y, w, h, color, 5)]
    for i in range(pins):
        px = x + (i + 1) * w / (pins + 1)
        out.append(f'<rect x="{px-3}" y="{y+h/2-8}" width="6" height="16" rx="1" fill="{BRASS}"/>')
    out.append(rect(x + w / 2 - 10, y - 7, 20, 8, color, 2, 2))
    return "".join(out)

def harness(x1, y1, x2, y2, colors=(BLACK, "#5D4037", "#FFFFFF")):
    out = []
    for i, c in enumerate(colors):
        dy = (i - 1) * 5
        out.append(f'<path d="M{x1},{y1+dy} C{(x1+x2)/2},{y1+dy} {(x1+x2)/2},{y2+dy} {x2},{y2+dy}" fill="none" stroke="{INK}" stroke-width="6"/>')
        out.append(f'<path d="M{x1},{y1+dy} C{(x1+x2)/2},{y1+dy} {(x1+x2)/2},{y2+dy} {x2},{y2+dy}" fill="none" stroke="{c}" stroke-width="3.5"/>')
    return "".join(out)

def hexnut(cx, cy, r, fill=METAL):
    import math
    pts = [(cx + r * math.cos(math.pi / 3 * i), cy + r * math.sin(math.pi / 3 * i)) for i in range(6)]
    return poly([(round(a, 1), round(b, 1)) for a, b in pts], fill)

def thread(x, y, w, h, n=7):
    out = [rect(x, y, w, h, METAL, 2)]
    for i in range(1, n):
        xx = x + i * w / n
        out.append(line(xx, y + 2, xx - 6, y + h - 2, 1.8))
    return "".join(out)

# ---------------- archetypes ----------------

def maf():
    return (rect(60, 170, 360, 90, ALU, 40) + ell(60, 215, 22, 45, METAL_D) + ell(420, 215, 22, 45, ALU)
            + rect(180, 110, 120, 70, PLASTIC, 8) + rect(205, 170, 70, 20, PLASTIC, 2)
            + plug(300, 120, 70, 45, 5) + line(90, 215, 390, 215, 1.5, METAL_D)
            + path("M120,200 l20,15 -20,15", "none", 2) + path("M340,200 l20,15 -20,15", "none", 2))

def pressure_sensor():
    return (rect(150, 120, 150, 90, PLASTIC, 10) + rect(195, 210, 50, 40, PLASTIC, 4) + rect(207, 250, 26, 35, METAL, 3)
            + rect(120, 150, 34, 30, PLASTIC, 4) + circ(137, 165, 7, METAL_D) + plug(300, 135, 75, 55, 3)
            + rect(165, 132, 26, 10, METAL_D, 2) + rect(260, 132, 26, 10, METAL_D, 2))

def temp_sensor():
    return (thread(120, 175, 90, 34) + rect(85, 182, 36, 20, BRASS, 6) + hexnut(240, 192, 36, BRASS)
            + rect(265, 160, 70, 64, PLASTIC, 8) + plug(335, 170, 70, 44, 2))

def position_sensor():
    import math
    teeth = []
    cx, cy, r = 120, 200, 85
    for i in range(30):
        if i in (0, 1): continue
        a = 2 * math.pi * i / 30
        teeth.append(f'<rect x="{cx-5}" y="{cy-r-12}" width="10" height="14" fill="{METAL_D}" {S(1.5)} transform="rotate({math.degrees(a):.1f} {cx} {cy})"/>')
    return (circ(cx, cy, r, METAL) + "".join(teeth) + circ(cx, cy, 25, METAL_D)
            + rect(215, 175, 120, 50, PLASTIC, 8) + rect(250, 140, 34, 40, PLASTIC, 6) + circ(267, 160, 8, METAL)
            + rect(205, 188, 14, 24, METAL_D, 3) + plug(335, 180, 70, 40, 3))

def o2():
    return (rect(50, 190, 80, 24, METAL, 4) + path("M50,190 l-15,12 15,12", METAL) + thread(130, 186, 60, 32, 5)
            + hexnut(215, 202, 30, METAL) + rect(240, 192, 40, 20, METAL_D, 4)
            + harness(280, 202, 360, 140, (BLACK, "#FFFFFF", "#9E9E9E")) + plug(360, 115, 80, 50, 4, color="#424242"))

def throttle():
    return (circ(190, 190, 95, ALU) + circ(190, 190, 70, WHITE) + ell(190, 190, 68, 12, METAL_D)
            + rect(285, 110, 90, 120, ALU, 12) + circ(330, 150, 25, METAL) + plug(320, 230, 70, 40, 6))

def valve():
    return (rect(90, 200, 220, 60, METAL, 6) + rect(60, 190, 40, 80, METAL_D, 4) + rect(300, 190, 40, 80, METAL_D, 4)
            + rect(140, 90, 120, 115, ALU, 12) + circ(200, 140, 30, METAL) + plug(260, 105, 70, 44, 5))

def injector(diesel=False):
    body = METAL if diesel else "#455A64"
    return (rect(80, 170, 60, 50, PLASTIC, 8) + plug(30, 172, 50, 44, 2) + rect(140, 175, 170, 40, body, 10)
            + rect(310, 182, 70, 26, METAL, 4) + path("M380,186 l40,9 -40,9 z", METAL)
            + (rect(200, 160, 22, 70, METAL_D, 3) if diesel else ell(160, 195, 8, 22, GREEN, 2)))

def coil():
    return (rect(70, 150, 110, 90, BLACK, 10) + plug(85, 120, 70, 40, 4) + rect(180, 172, 200, 46, PLASTIC, 14)
            + rect(380, 178, 50, 34, "#8D6E63", 8))

def glow():
    return (rect(60, 186, 70, 20, BRASS, 4) + circ(60, 196, 8, BRASS) + hexnut(160, 196, 28, METAL)
            + thread(185, 181, 70, 30, 5) + rect(255, 186, 110, 20, METAL, 3) + path("M365,186 q30,10 0,20", METAL)
            + rect(285, 189, 80, 14, "#FF7043", 3, 1.5))

def solenoid():
    return (rect(150, 120, 130, 120, METAL_D, 14) + rect(165, 135, 100, 90, METAL, 10) + rect(280, 160, 60, 40, METAL, 4)
            + rect(340, 150, 50, 60, ALU, 6) + circ(365, 180, 12, WHITE) + rect(105, 165, 45, 30, BRASS, 4) + plug(160, 80, 70, 42, 2))

def pump():
    return (rect(140, 90, 120, 190, METAL, 20) + ell(200, 90, 60, 18, ALU) + rect(185, 50, 30, 40, METAL_D, 6)
            + rect(150, 270, 100, 20, METAL_D, 4) + plug(255, 120, 60, 40, 2) + harness(315, 140, 400, 120))

def actuator():
    return (circ(170, 180, 85, METAL) + circ(170, 180, 60, ALU) + rect(255, 172, 150, 16, METAL_D, 4)
            + circ(410, 180, 14, METAL) + plug(120, 70, 70, 40, 5))

def alternator():
    import math
    fins = "".join(line(200 + 75 * math.cos(a), 180 + 75 * math.sin(a), 200 + 95 * math.cos(a), 180 + 95 * math.sin(a), 3)
                   for a in [i * math.pi / 9 for i in range(18)])
    return (circ(200, 180, 100, ALU) + fins + circ(200, 180, 70, METAL) + rect(90, 165, 40, 30, METAL_D, 4)
            + circ(60, 180, 30, BLACK) + circ(60, 180, 10, METAL) + rect(300, 140, 60, 30, BLACK, 4)
            + circ(330, 200, 12, RED) + plug(300, 230, 70, 40, 2))

def starter():
    return (rect(90, 170, 220, 90, BLACK, 14) + rect(310, 185, 60, 60, METAL, 6) + circ(390, 215, 22, METAL_D)
            + rect(120, 90, 180, 70, METAL, 30) + circ(140, 125, 12, RED) + plug(250, 100, 50, 35, 1))

def battery():
    return (rect(90, 110, 300, 170, "#263238", 10) + rect(90, 110, 300, 40, "#37474F", 10) + rect(130, 85, 40, 30, METAL, 4)
            + rect(310, 85, 40, 30, METAL, 4) + f'<text x="150" y="215" font-size="44" font-family="sans-serif" fill="{RED}" font-weight="bold">+</text>'
            + f'<text x="318" y="215" font-size="44" font-family="sans-serif" fill="{WHITE}" font-weight="bold">−</text>')

def fusebox():
    fuses, cols = [], [RED, BLUE, YELLOW, GREEN, "#FF9800", "#9E9E9E"]
    for r in range(3):
        for c in range(8):
            fuses.append(rect(115 + c * 32, 120 + r * 50, 20, 34, cols[(r * 8 + c) % 6], 3, 1.5))
    return rect(90, 90, 300, 190, BLACK, 12) + "".join(fuses) + rect(355, 110, 25, 150, PLASTIC, 4)

def relay():
    return (rect(150, 90, 150, 150, BLACK, 10) + rect(170, 240, 14, 40, METAL, 2) + rect(205, 240, 14, 40, METAL, 2)
            + rect(240, 240, 14, 40, METAL, 2) + rect(275, 240, 14, 40, METAL, 2)
            + path("M190,140 h60 M190,140 v40 h60 v-40", "none", 2))

def ecu(yellow=False):
    return (rect(90, 100, 300, 170, ALU, 10) + rect(110, 120, 260, 130, METAL, 6)
            + "".join(line(130 + i * 20, 130, 130 + i * 20, 240, 1.5, METAL_D) for i in range(12))
            + plug(160, 255, 90, 40, 6, color=YELLOW if yellow else BLACK) + plug(260, 255, 90, 40, 6, color=YELLOW if yellow else BLACK))

def hydraulic():
    return (rect(140, 140, 170, 120, ALU, 6) + "".join(circ(170 + i * 37, 160, 9, METAL) for i in range(4))
            + rect(310, 160, 90, 80, BLACK, 8) + plug(320, 240, 70, 38, 6) + rect(80, 160, 60, 80, METAL_D, 30))

def eps():
    return (rect(60, 190, 360, 30, METAL, 10) + rect(180, 150, 120, 110, ALU, 12) + rect(220, 60, 40, 95, METAL_D, 6)
            + circ(240, 205, 30, METAL) + plug(300, 160, 70, 40, 4))

def gearbox(kind="manual"):
    shape = path("M80,140 L200,90 L380,100 L410,160 L380,250 L200,260 L80,220 Z", ALU)
    extra = {"manual": rect(240, 60, 20, 45, METAL_D, 4) + circ(250, 55, 14, BLACK),
             "auto": rect(220, 230, 140, 40, METAL, 6) + plug(250, 175, 70, 40, 6),
             "dct": rect(260, 120, 110, 70, BLACK, 8) + plug(285, 190, 70, 38, 6)}[kind]
    return shape + ell(110, 180, 30, 50, METAL_D) + extra

def compressor():
    return (circ(140, 180, 75, BLACK) + circ(140, 180, 30, METAL) + rect(200, 130, 190, 100, ALU, 20)
            + rect(260, 95, 30, 40, METAL_D, 4) + rect(320, 95, 30, 40, METAL_D, 4) + plug(330, 230, 60, 36, 2))

def fan():
    import math
    blades = "".join(f'<ellipse cx="240" cy="120" rx="22" ry="55" fill="{PLASTIC}" {S(2)} transform="rotate({a} 240 175)"/>' for a in range(0, 360, 60))
    return circ(240, 175, 120, "#ECEFF1") + blades + circ(240, 175, 30, METAL_D) + plug(370, 260, 60, 36, 2)

def radiator():
    fins = "".join(line(110 + i * 12, 105, 110 + i * 12, 255, 1.5, METAL_D) for i in range(23))
    return rect(80, 90, 320, 180, ALU, 6) + fins + rect(60, 100, 25, 160, BLACK, 6) + rect(395, 100, 25, 160, BLACK, 6) + rect(30, 120, 35, 22, BLACK, 6)

def airbag():
    return (circ(240, 180, 120, "#424242") + rect(165, 120, 150, 120, BLACK, 30)
            + f'<text x="190" y="190" font-size="28" font-family="sans-serif" fill="{WHITE}" font-weight="bold">AIRBAG</text>'
            + plug(205, 280, 70, 30, 2, color=YELLOW))

def ultrasonic():
    return (circ(200, 180, 70, "#90A4AE") + circ(200, 180, 50, ALU) + rect(260, 150, 80, 60, BLACK, 8) + plug(340, 160, 60, 40, 3)
            + path("M100,130 q-30,50 0,100", "none", 2) + path("M80,110 q-45,70 0,140", "none", 2))

def motor_regulator():
    return (rect(80, 80, 300, 200, "none", 4, 1.5) + line(100, 100, 360, 260, 4) + line(100, 260, 360, 100, 4)
            + circ(230, 180, 45, BLACK) + circ(230, 180, 15, METAL) + plug(280, 200, 60, 36, 2))

def door_lock():
    return (rect(150, 100, 150, 170, BLACK, 10) + rect(130, 130, 30, 60, METAL, 4) + rect(300, 160, 90, 14, METAL_D, 4)
            + circ(225, 220, 25, METAL) + plug(190, 70, 70, 36, 5))

def headlamp():
    return (path("M90,120 Q240,60 390,120 L390,250 Q240,290 90,250 Z", "#E3F2FD") + circ(170, 185, 50, WHITE) + circ(170, 185, 20, YELLOW)
            + circ(310, 185, 40, WHITE) + circ(310, 185, 15, YELLOW) + plug(210, 250, 60, 36, 3))

def cluster():
    return (rect(70, 100, 340, 160, BLACK, 40) + circ(160, 180, 55, "#263238") + circ(320, 180, 55, "#263238")
            + line(160, 180, 190, 145, 3, RED) + line(320, 180, 290, 150, 3, RED) + rect(215, 150, 50, 60, "#1B5E20", 6))

def range_switch():
    return (circ(220, 180, 90, BLACK) + circ(220, 180, 40, METAL) + rect(205, 140, 30, 80, METAL_D, 4)
            + "".join(f'<text x="{x}" y="{y}" font-size="22" font-family="sans-serif" fill="{WHITE}">{t}</text>' for x, y, t in [(168, 135, "P"), (212, 120, "R"), (258, 135, "N"), (276, 180, "D")])
            + plug(310, 220, 70, 40, 6))

def fusebox_like_cabin():
    return ecu() + rect(330, 110, 40, 30, RED, 3, 1.5)

# ---------------- mechanical parts (diagnostic knowledge base) ----------------

def belt():
    return (path("M120,110 A60,60 0 0 0 120,250 L330,270 A45,45 0 0 0 330,180 L330,180 L360,120 A35,35 0 0 0 300,95 Z", "none", 10)
            + circ(120, 180, 55, METAL) + circ(345, 225, 40, METAL) + circ(330, 115, 30, ALU) + circ(230, 160, 18, METAL_D)
            + circ(120, 180, 12, METAL_D) + circ(345, 225, 10, METAL_D) + circ(330, 115, 8, METAL_D))

def spark_plug():
    return (rect(50, 188, 60, 24, METAL, 6) + rect(110, 175, 120, 50, WHITE, 18) + "".join(line(130 + i * 18, 180, 130 + i * 18, 220, 2, ALU) for i in range(5))
            + hexnut(255, 200, 32, METAL) + thread(285, 186, 80, 28, 6) + rect(365, 194, 30, 12, METAL_D, 2) + path("M395,194 h12 v20", "none", 3))

def fuel_filter():
    return (rect(140, 110, 200, 140, METAL, 30) + rect(170, 110, 140, 140, ALU, 10) + rect(90, 165, 50, 30, BLACK, 8) + rect(340, 165, 50, 30, BLACK, 8)
            + path("M200,140 l25,40 l-25,40 M240,140 l25,40 l-25,40", "none", 2))

def hose():
    return (path("M70,240 C150,240 140,110 240,110 C340,110 330,240 410,240", "none", 44) + path("M70,240 C150,240 140,110 240,110 C340,110 330,240 410,240", "none", 0)
            + f'<path d="M70,240 C150,240 140,110 240,110 C340,110 330,240 410,240" fill="none" stroke="{BLACK}" stroke-width="38"/>'
            + rect(60, 222, 30, 36, METAL, 4) + rect(390, 222, 30, 36, METAL, 4))

def turbo():
    import math
    snail = path("M240,180 m-100,0 a100,100 0 1,0 100,-100 l0,40 a60,60 0 1,1 -60,60 Z", ALU)
    blades = "".join(line(240, 180, 240 + 50 * math.cos(a), 180 + 50 * math.sin(a), 3, METAL_D) for a in [i * math.pi / 6 for i in range(12)])
    return snail + circ(240, 180, 52, WHITE) + blades + circ(240, 180, 12, METAL_D) + rect(240, 60, 120, 40, ALU, 6) + rect(330, 150, 80, 60, METAL, 8)

def canister(dpf=False):
    cells = "".join(rect(170 + (i % 6) * 24, 150 + (i // 6) * 24, 18, 18, "#ECEFF1" if dpf else BRASS, 2, 1) for i in range(18))
    return (rect(150, 120, 190, 120, METAL, 40) + path("M150,150 L80,170 L80,190 L150,210 Z", METAL_D) + path("M340,150 L410,170 L410,190 L340,210 Z", METAL_D)
            + cells + rect(55, 170, 30, 20, METAL_D, 3) + rect(405, 170, 30, 20, METAL_D, 3))

def hp_pump():
    return (rect(140, 110, 170, 140, ALU, 14) + circ(110, 180, 45, METAL) + circ(110, 180, 15, METAL_D) + rect(200, 70, 50, 45, METAL, 6)
            + rect(310, 140, 60, 40, METAL_D, 6) + solenoid_small(300, 200))

def solenoid_small(x, y):
    return rect(x, y, 60, 40, BLACK, 6) + plug(x + 60, y + 4, 40, 32, 2)

def thermostat():
    return (rect(150, 120, 180, 30, BRASS, 4) + path("M200,150 L200,250 Q240,280 280,250 L280,150", METAL) + rect(225, 70, 30, 55, BRASS, 4)
            + "".join(line(205, 170 + i * 16, 275, 170 + i * 16, 2, METAL_D) for i in range(5)))

def water_pump():
    import math
    blades = "".join(f'<path d="M240,180 q{50*math.cos(a):.0f},{50*math.sin(a):.0f} {70*math.cos(a+0.6):.0f},{70*math.sin(a+0.6):.0f}" fill="none" {S(4)}/>' for a in [i * math.pi / 4 for i in range(8)])
    return circ(240, 180, 100, ALU) + circ(240, 180, 80, METAL) + blades + circ(240, 180, 18, METAL_D) + rect(330, 160, 80, 40, METAL_D, 8)

def head_gasket():
    holes = "".join(circ(140 + i * 70, 180, 30, "#F5F7F8") for i in range(4))
    bolts = "".join(circ(105 + i * 70, y, 7, "#F5F7F8", 1.5) for i in range(5) for y in (130, 230))
    return rect(70, 110, 350, 140, METAL_D, 20) + holes + bolts

def timing_kit():
    teeth = "".join(line(180 + i * 12, 105, 180 + i * 12, 112, 2) for i in range(10))
    return (path("M120,160 A60,60 0 0 1 240,110 L340,110 A45,45 0 0 1 340,250 L180,250 A60,60 0 0 1 120,160", "none", 10)
            + circ(160, 180, 55, METAL) + circ(340, 180, 45, METAL) + circ(250, 230, 18, ALU) + teeth + circ(160, 180, 12, METAL_D) + circ(340, 180, 10, METAL_D))

def clutch():
    import math
    springs = "".join(rect(230 + 40 * math.cos(a) - 8, 180 + 40 * math.sin(a) - 5, 16, 10, METAL_D, 2, 1.5) for a in [i * math.pi / 3 for i in range(6)])
    return circ(230, 180, 110, METAL) + circ(230, 180, 85, "#8D6E63") + circ(230, 180, 60, ALU) + springs + circ(230, 180, 18, METAL_D) + rect(350, 150, 70, 60, METAL, 30)

def brake_pads():
    return (path("M90,130 Q240,80 390,130 L390,170 Q240,125 90,170 Z", "#5D4037") + path("M90,170 Q240,125 390,170 L390,185 Q240,140 90,185 Z", METAL)
            + path("M90,215 Q240,170 390,215 L390,230 Q240,185 90,230 Z", METAL) + path("M90,230 Q240,185 390,230 L390,270 Q240,225 90,270 Z", "#5D4037"))

ARCH = {
    "maf": maf, "map": pressure_sensor, "boost_sensor": pressure_sensor, "rail_sensor": pressure_sensor,
    "iat": temp_sensor, "ect": temp_sensor, "trans_temp": temp_sensor,
    "ckp": position_sensor, "cmp": position_sensor, "speed_sensor": position_sensor,
    "o2": o2, "throttle": throttle, "egr": valve,
    "inj_petrol": lambda: injector(False), "inj_diesel": lambda: injector(True),
    "coil": coil, "glow": glow, "fuel_reg": solenoid, "boost_valve": solenoid, "gear_solenoids": solenoid, "tcc": solenoid,
    "fuel_pump": pump, "turbo_actuator": actuator, "trans_actuator": actuator,
    "alternator": alternator, "starter": starter, "battery": battery, "fusebox": fusebox, "relay": relay,
    "ecu": ecu, "bcm": ecu, "cabin_unit": fusebox_like_cabin, "tcu": ecu, "airbag_ecu": lambda: ecu(True),
    "abs_ecu": hydraulic, "abs_esp": hydraulic, "eps": eps, "range_sensor": range_switch,
    "gearbox_manual": lambda: gearbox("manual"), "gearbox_auto": lambda: gearbox("auto"), "gearbox_dct": lambda: gearbox("dct"),
    "ac": compressor, "fan": fan, "cooling": radiator, "airbag": airbag,
    "park_radar": ultrasonic, "park_sensors": ultrasonic, "windows": motor_regulator, "locking": door_lock,
    "lighting": headlamp, "dashboard": cluster,
    # mechanical parts of the diagnostic knowledge base
    "aux_belt": belt, "spark_plug": spark_plug, "fuel_filter": fuel_filter, "boost_hose": hose, "turbo": turbo,
    "dpf": lambda: canister(True), "catalyst": lambda: canister(False), "hp_pump": hp_pump, "thermostat": thermostat,
    "water_pump": water_pump, "head_gasket": head_gasket, "timing_kit": timing_kit, "clutch_kit": clutch, "brake_pads": brake_pads,
}

def all_ids():
    return list(ARCH.keys())

def svg(body):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">'
            f'<rect width="{W}" height="{H}" fill="#F5F7F8"/><g transform="translate(0,-10)">{body}</g>'
            f'<text x="{W-12}" y="{H-12}" text-anchor="end" font-size="13" font-family="sans-serif" fill="#90A4AE">ILLUSTRATION</text></svg>')

def main(component_ids):
    """Writes the SVG sources, then renders them to PNG with render_illustrations.js (Node + Playwright)."""
    import subprocess, tempfile
    os.makedirs(OUT, exist_ok=True)
    missing = [c for c in component_ids if c not in ARCH]
    if missing: sys.exit(f"no illustration for {missing}")
    tmp = tempfile.mkdtemp(prefix="illus_")
    for cid in component_ids:
        with open(os.path.join(tmp, f"{cid}.svg"), "w") as f:
            f.write(svg(ARCH[cid]()))
    subprocess.run(["node", os.path.join(os.path.dirname(os.path.abspath(__file__)), "render_illustrations.js"), tmp, os.path.abspath(OUT), str(W), str(H)], check=True)

if __name__ == "__main__":
    main(sys.argv[1:] or all_ids())
