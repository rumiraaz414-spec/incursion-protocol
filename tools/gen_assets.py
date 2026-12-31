"""Generates every texture, model, sound, music track and data file for the mod (Forge 1.20.1)."""
import json, os, re, shutil, subprocess, tempfile, wave, zlib
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ROOT = os.path.join(REPO, 'src', 'main', 'resources')
A = ROOT + '/assets/incursion'
D = ROOT + '/data/incursion'
JAVA = REPO + '/src/main/java/net/incursion/'
for stale in (ROOT + '/assets', ROOT + '/data'):
    shutil.rmtree(stale, ignore_errors=True)


def path(p):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


def js(p, obj):
    with open(path(p), 'w') as f:
        json.dump(obj, f, indent=1)


def seeded(name):
    return np.random.default_rng(zlib.crc32(name.encode()))


def title(name):
    return name.replace('hq_', 'headquarters_').replace('_', ' ').title().replace(' Of ', ' of ')


# ---------------------------------------------------------------- names, read from the Java so they cannot drift
def java(f):
    return open(JAVA + f).read()


def strings(src, const):
    body = re.search(const + r'\s*=\s*\{(.*?)\};', src, re.S).group(1)
    return re.findall(r'"([a-z0-9_]+)"', body)


MATERIALS = strings(java('Content.java'), 'MATERIALS')
TRACKS = strings(java('Content.java'), 'TRACKS')
PARTICLES = strings(java('Content.java'), 'PARTICLE_NAMES')
DEVICES = [m.lower() for m in re.findall(r'^        ([A-Z_]+)\((?:true|false), \d+,', java('Device.java'), re.M)]
BEASTS = {}
for m in re.finditer(r'^    ([A-Z_]+)\(\d+, .*?Body\.([A-Z]+), .*?0x([0-9A-F]{6}), 0x([0-9A-F]{6})\)', java('BeastKind.java'), re.M):
    BEASTS[m.group(1).lower()] = (m.group(2), tuple(bytes.fromhex(m.group(3))), tuple(bytes.fromhex(m.group(4))))
assert len(DEVICES) >= 20 and len(BEASTS) >= 15

LANG = {'itemGroup.incursion': 'Incursion Protocol'}
ITEMS, BLOCKS = [], []


# ---------------------------------------------------------------- noise and images
def vnoise(h, w, cells, rng):
    img = Image.fromarray((rng.random((cells, cells)) * 255).astype(np.uint8))
    return np.asarray(img.resize((w, h), Image.BICUBIC), float) / 255


def fbm(h, w, rng, base=4, octaves=4):
    total, amp, norm = 0, 1.0, 0
    for o in range(octaves):
        total = total + vnoise(h, w, base * 2 ** o + 1, rng) * amp
        norm += amp
        amp *= .55
    return total / norm


def save(arr, p):
    arr = np.clip(arr, 0, 255).astype(np.uint8)
    Image.fromarray(arr, 'RGBA' if arr.shape[2] == 4 else 'RGB').save(path(p), optimize=True)


def solid(h, w, color, alpha=255):
    a = np.zeros((h, w, 4))
    a[..., :3] = color
    a[..., 3] = alpha
    return a


def mix(a, b, t):
    return tuple(int(x + (y - x) * t) for x, y in zip(a, b))


# ---------------------------------------------------------------- item icons (drawn large, shrunk for smooth edges)
S = 256


def P(*pts):
    return [(x * 8, y * 8) for x, y in pts]


def B(x0, y0, x1, y1):
    return [x0 * 8, y0 * 8, x1 * 8, y1 * 8]


def finish(im, name):
    im = im.resize((64, 64), Image.LANCZOS)
    a = np.asarray(im, float).copy()
    rng = seeded(name)
    yy, xx = np.mgrid[0:64, 0:64]
    shade = 1.18 - (xx + yy) / 340 + (vnoise(64, 64, 16, rng) - .5) * .16
    a[..., :3] *= shade[..., None]
    # dark outline so every icon reads on any slot
    alpha = Image.fromarray(a[..., 3].astype(np.uint8))
    grown = np.asarray(alpha.filter(ImageFilter.MaxFilter(3)), float)
    edge = (grown > 90) & (a[..., 3] < 90)
    a[edge] = (14, 10, 22, 235)
    save(a, f'{A}/textures/item/{name}.png')


def icon(name, painter, handheld=False):
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    painter(ImageDraw.Draw(im))
    finish(im, name)
    js(f'{A}/models/item/{name}.json', {'parent': 'minecraft:item/' + ('handheld' if handheld else 'generated'),
                                        'textures': {'layer0': f'incursion:item/{name}'}})
    ITEMS.append(name)


def lite(c, t=.55):
    return mix(c, (255, 255, 255), t)


def dim(c, t=.5):
    return mix(c, (0, 0, 0), t)


def gem(c):
    def f(d):
        d.polygon(P((16, 3), (27, 12), (21, 29), (9, 27), (5, 12)), fill=c)
        d.polygon(P((16, 3), (18, 15), (5, 12)), fill=lite(c))
        d.polygon(P((18, 15), (27, 12), (21, 29)), fill=dim(c, .35))
        d.ellipse(B(11, 8, 14, 11), fill=(255, 255, 255))
    return f


def ingot(c):
    def f(d):
        d.polygon(P((4, 20), (10, 9), (28, 11), (22, 22)), fill=lite(c, .3))
        d.polygon(P((4, 20), (22, 22), (22, 27), (4, 25)), fill=c)
        d.polygon(P((22, 22), (28, 11), (28, 16), (22, 27)), fill=dim(c, .3))
        d.line(P((10, 12), (24, 14)), fill=lite(c, .8), width=10)
    return f


def lumps(c, n, r, name):
    def f(d):
        rng = seeded(name)
        for _ in range(n):
            x, y = rng.uniform(8, 24), rng.uniform(9, 24)
            s = rng.uniform(r * .6, r * 1.3)
            d.ellipse(B(x - s, y - s, x + s, y + s), fill=mix(c, (0, 0, 0), rng.uniform(0, .35)))
            d.ellipse(B(x - s * .6, y - s * .6, x, y), fill=lite(c, .45))
    return f


def circuit(c):
    def f(d):
        d.rounded_rectangle(B(5, 5, 27, 27), 16, fill=(26, 70, 62))
        for k in (9, 16, 23):
            d.line(P((5, k), (11, k), (16, 16)), fill=(220, 170, 70), width=10)
            d.line(P((27, k), (21, k), (16, 16)), fill=(220, 170, 70), width=10)
        d.rectangle(B(11, 11, 21, 21), fill=(20, 22, 30))
        d.rectangle(B(14, 14, 18, 18), fill=c)
    return f


def coil(c):
    def f(d):
        d.rectangle(B(13, 3, 19, 29), fill=(90, 92, 105))
        for y in range(6, 26, 4):
            d.ellipse(B(7, y, 25, y + 5), outline=c, width=18)
        d.rectangle(B(11, 2, 21, 5), fill=(190, 195, 210))
        d.rectangle(B(11, 27, 21, 30), fill=(190, 195, 210))
    return f


def orb(c, rays=0):
    def f(d):
        for i in range(rays):
            a = i * 2 * np.pi / rays
            d.line(P((16, 16), (16 + 14 * np.cos(a), 16 + 14 * np.sin(a))), fill=lite(c, .3), width=12)
        d.ellipse(B(6, 6, 26, 26), fill=dim(c, .45))
        d.ellipse(B(8, 8, 23, 23), fill=c)
        d.ellipse(B(10, 10, 17, 17), fill=lite(c))
        d.ellipse(B(11, 11, 14, 14), fill=(255, 255, 255))
    return f


def thread(c):
    def f(d):
        for phase, col in ((0, c), (2.1, lite(c)), (4.2, dim(c, .25))):
            pts = [(x, 16 + 8 * np.sin(x * .45 + phase) * np.sin((x - 3) / 26 * np.pi)) for x in np.linspace(3, 29, 40)]
            d.line(P(*pts), fill=col, width=14)
    return f


def claw(c):
    def f(d):
        d.polygon(P((8, 27), (6, 18), (12, 8), (27, 3), (18, 12), (15, 20), (16, 27)), fill=c)
        d.line(P((9, 22), (13, 11), (24, 5)), fill=lite(c), width=12)
        d.rectangle(B(7, 25, 17, 30), fill=dim(c, .5))
    return f


def insignia(c, inner):
    def f(d):
        d.polygon(P((16, 2), (28, 8), (26, 21), (16, 30), (6, 21), (4, 8)), fill=c)
        d.polygon(P((16, 6), (24, 10), (22, 20), (16, 26), (10, 20), (8, 10)), fill=dim(c, .5))
        d.polygon(P((16, 9), (20, 16), (16, 23), (12, 16)), fill=inner)
    return f


MATERIAL_ART = {
    'raw_chronite': gem((52, 188, 176)), 'chronite_ingot': ingot((64, 206, 190)),
    'chronite_nugget': lumps((64, 206, 190), 3, 3.5, 'nug'), 'temporal_circuit': circuit((90, 255, 220)),
    'flux_coil': coil((235, 160, 60)), 'antimatter_dust': lumps((160, 80, 240), 14, 2.2, 'dust'),
    'stabilizer_core': orb((240, 190, 80), 6), 'void_scrap': lumps((100, 92, 120), 6, 4.2, 'scrap'),
    'void_alloy': ingot((92, 62, 140)), 'rift_shard': gem((236, 46, 96)), 'timeline_thread': thread((80, 225, 255)),
    'anomaly_residue': lumps((230, 60, 140), 8, 3, 'res'), 'maw_essence': orb((130, 50, 200), 9),
    'drone_chip': circuit((255, 90, 80)), 'agent_insignia': insignia((200, 160, 85), (60, 220, 200)),
    'raptor_claw': claw((214, 190, 130)), 'golem_core': orb((70, 220, 255), 4), 'wraith_ash': lumps((150, 130, 180), 18, 1.8, 'ash'),
    'stalker_fang': claw((210, 80, 110)), 'branch_sap': orb((120, 230, 130)), 'phase_crystal': gem((150, 130, 255)),
    'paradox_pearl': orb((250, 90, 200), 3), 'keeper_thread': thread((250, 200, 90)), 'pulse_bolt': orb((110, 245, 255), 8),
}
for n in MATERIALS:
    icon(n, MATERIAL_ART[n])


def ration(d):
    d.rounded_rectangle(B(5, 9, 27, 25), 24, fill=(150, 122, 78))
    d.rectangle(B(5, 14, 27, 19), fill=(46, 92, 96))
    d.ellipse(B(13, 13, 19, 20), fill=(230, 190, 90))


def fruit(d):
    d.ellipse(B(6, 9, 26, 29), fill=(46, 190, 170))
    d.ellipse(B(9, 12, 16, 19), fill=(190, 255, 235))
    d.line(P((16, 10), (18, 3)), fill=(120, 80, 45), width=18)
    d.polygon(P((18, 5), (27, 3), (22, 10)), fill=(240, 190, 70))


def meat(c):
    def f(d):
        d.ellipse(B(5, 5, 23, 23), fill=c)
        d.ellipse(B(9, 9, 18, 18), fill=lite(c, .3))
        d.line(P((19, 19), (27, 27)), fill=(232, 224, 204), width=34)
        d.ellipse(B(24, 24, 30, 30), fill=(232, 224, 204))
    return f


for n, f in (('ration_pack', ration), ('chrono_fruit', fruit), ('raptor_meat', meat((190, 72, 78))),
             ('cooked_raptor_meat', meat((150, 86, 46)))):
    icon(n, f)

BRASS, STEEL, DARK = (196, 152, 82), (146, 154, 172), (44, 48, 62)


def gadget(body, screen, glyph):
    def f(d):
        d.rounded_rectangle(B(5, 3, 27, 29), 40, fill=body)
        d.rounded_rectangle(B(8, 6, 24, 20), 16, fill=(10, 26, 32))
        glyph(d, screen)
        for x, c in ((9, screen), (14, (240, 190, 80)), (19, (230, 70, 90))):
            d.ellipse(B(x, 23, x + 4, 27), fill=c)
    return f


def g_ring(d, c):
    d.ellipse(B(11, 8, 21, 18), outline=c, width=10)
    d.line(P((16, 13), (16, 9)), fill=c, width=8)
    d.line(P((16, 13), (19, 15)), fill=c, width=8)


def g_tree(d, c):
    d.line(P((9, 13), (23, 13)), fill=c, width=8)
    d.line(P((12, 13), (16, 8), (22, 8)), fill=lite(c), width=7)
    d.line(P((15, 13), (19, 18), (23, 18)), fill=(255, 90, 110), width=7)


def g_radar(d, c):
    for r in (2, 4, 6):
        d.arc(B(16 - r, 17 - r, 16 + r, 17 + r), 190, 350, fill=c, width=7)
    d.ellipse(B(19, 9, 22, 12), fill=(255, 80, 100))


def g_arrow(d, c):
    d.polygon(P((16, 7), (21, 18), (16, 15), (11, 18)), fill=c)


def g_scan(d, c):
    for y in (9, 12, 15, 18):
        d.line(P((10, y), (22 - (y % 4), y)), fill=c, width=6)


def g_cross(d, c):
    d.rectangle(B(14, 8, 18, 18), fill=c)
    d.rectangle(B(11, 11, 21, 15), fill=c)


def device(name, painter, handheld=False):
    icon(name, painter, handheld)


def grenade(c):
    def f(d):
        d.rectangle(B(12, 4, 20, 9), fill=STEEL)
        d.line(P((19, 5), (26, 3), (25, 12)), fill=BRASS, width=14)
        d.ellipse(B(6, 8, 26, 29), fill=DARK)
        d.rectangle(B(6, 16, 26, 21), fill=c)
        d.ellipse(B(13, 14, 19, 23), fill=lite(c))
    return f


def band(c, gem_color):
    def f(d):
        d.ellipse(B(4, 8, 28, 27), outline=c, width=42)
        d.ellipse(B(11, 3, 21, 13), fill=c)
        d.ellipse(B(13, 5, 19, 11), fill=gem_color)
    return f


def syringe(d):
    d.line(P((6, 26), (11, 21)), fill=STEEL, width=12)
    d.line(P((11, 21), (22, 10)), fill=(220, 235, 240), width=54)
    d.line(P((12, 20), (18, 14)), fill=(230, 60, 90), width=34)
    d.line(P((21, 11), (27, 5)), fill=BRASS, width=18)
    d.line(P((24, 3), (29, 8)), fill=BRASS, width=18)


def hook(d):
    d.line(P((6, 27), (19, 13)), fill=DARK, width=34)
    d.arc(B(14, 3, 29, 18), 160, 60, fill=STEEL, width=22)
    d.ellipse(B(8, 20, 14, 26), outline=BRASS, width=10)


def cloak(d):
    d.polygon(P((16, 2), (24, 10), (28, 29), (16, 25), (4, 29), (8, 10)), fill=(66, 40, 112))
    d.polygon(P((16, 5), (21, 12), (16, 16), (11, 12)), fill=(10, 8, 20))
    d.line(P((8, 24), (16, 20), (24, 24)), fill=(150, 240, 255), width=9)


def beacon(d):
    d.polygon(P((7, 29), (11, 20), (21, 20), (25, 29)), fill=DARK)
    d.rectangle(B(13, 10, 19, 20), fill=BRASS)
    d.ellipse(B(10, 2, 22, 13), fill=(230, 40, 80))
    d.ellipse(B(13, 4, 18, 9), fill=(255, 190, 200))


def matter(d):
    for a, c in ((0, (80, 225, 255)), (60, (250, 90, 200)), (120, (245, 200, 90))):
        r = np.radians(a)
        d.ellipse(B(16 + 9 * np.cos(r) - 7, 16 + 9 * np.sin(r) - 7, 16 + 9 * np.cos(r) + 7, 16 + 9 * np.sin(r) + 7), outline=c, width=14)
    orb((255, 255, 255))(d) if False else d.ellipse(B(11, 11, 21, 21), fill=(255, 250, 235))


DEVICE_ART = {
    'chrono_dial': gadget(BRASS, (90, 255, 220), g_ring), 'holo_monitor': gadget(DARK, (80, 225, 255), g_tree),
    'variant_detector': gadget((70, 100, 92), (120, 255, 140), g_radar), 'branch_pruner': gadget((140, 66, 52), (255, 160, 60), g_scan),
    'rift_compass': gadget(STEEL, (255, 70, 110), g_arrow), 'stasis_grenade': grenade((90, 220, 255)),
    'prune_grenade': grenade((255, 140, 40)), 'gravity_grenade': grenade((170, 80, 255)), 'time_collar': band(STEEL, (90, 255, 220)),
    'loop_band': band(BRASS, (250, 90, 200)), 'timeline_anchor': gadget((86, 72, 130), (245, 200, 90), g_arrow),
    'door_remote': gadget((60, 90, 110), (190, 140, 255), g_ring), 'phase_cloak': cloak, 'chrono_grapple': hook,
    'blink_shard': gem((180, 120, 255)), 'med_injector': syringe, 'rewind_watch': band((110, 84, 60), (235, 225, 200)),
    'shield_emitter': gadget(STEEL, (100, 190, 255), g_cross), 'incursion_beacon': beacon, 'matter_device': matter,
    'nexus_capacitor': coil((240, 60, 120)),
}
for n in DEVICES:
    device(n, DEVICE_ART[n])


# original core equipment
def pad(body, screen, glyph):
    return gadget(body, screen, glyph)


def baton(d):
    d.line(P((5, 27), (13, 19)), fill=(86, 58, 40), width=44)
    d.line(P((13, 19), (27, 5)), fill=STEEL, width=34)
    d.line(P((18, 14), (27, 5)), fill=(255, 150, 30), width=26)
    d.line(P((21, 11), (27, 5)), fill=(255, 238, 180), width=10)


def detonator(d):
    d.line(P((21, 11), (27, 2)), fill=STEEL, width=16)
    d.rounded_rectangle(B(7, 9, 24, 30), 30, fill=DARK)
    d.ellipse(B(10, 12, 21, 23), fill=(225, 35, 55))
    d.ellipse(B(12, 14, 17, 19), fill=(255, 150, 160))
    d.rectangle(B(10, 25, 21, 28), fill=(70, 240, 130))


def cell(d):
    d.rectangle(B(11, 2, 21, 7), fill=STEEL)
    d.rounded_rectangle(B(8, 6, 24, 27), 24, fill=(48, 22, 84))
    d.ellipse(B(10, 9, 22, 24), fill=(180, 80, 255))
    d.ellipse(B(13, 13, 19, 20), fill=(245, 215, 255))
    d.rectangle(B(11, 26, 21, 30), fill=STEEL)


def heart(d):
    d.polygon(P((16, 30), (3, 15), (4, 6), (11, 3), (16, 9), (21, 3), (28, 6), (29, 15)), fill=(36, 196, 166))
    d.polygon(P((16, 26), (8, 15), (9, 8), (16, 14), (23, 8), (24, 15)), fill=(150, 255, 225))
    d.line(P((16, 30), (16, 9)), fill=(245, 205, 100), width=16)
    d.line(P((16, 19), (8, 10)), fill=(245, 205, 100), width=10)
    d.line(P((16, 17), (25, 9)), fill=(245, 205, 100), width=10)


def ship_kit(d):
    d.polygon(P((16, 1), (21, 15), (30, 24), (20, 22), (16, 30), (12, 22), (2, 24), (11, 15)), fill=STEEL)
    d.ellipse(B(13, 9, 19, 19), fill=(80, 220, 255))
    d.line(P((5, 23), (12, 19)), fill=(230, 80, 60), width=12)
    d.line(P((27, 23), (20, 19)), fill=(230, 80, 60), width=12)


def reset(d):
    d.rectangle(B(12, 2, 20, 8), fill=STEEL)
    d.rounded_rectangle(B(8, 7, 24, 29), 24, fill=DARK)
    d.rectangle(B(8, 13, 24, 22), fill=(255, 150, 30))
    d.ellipse(B(12, 14, 20, 21), fill=(255, 235, 180))


def scanner(d):
    d.line(P((8, 29), (15, 19)), fill=(90, 66, 46), width=40)
    d.ellipse(B(8, 2, 29, 23), fill=BRASS)
    d.ellipse(B(11, 5, 26, 20), fill=(16, 48, 42))
    d.line(P((18, 13), (25, 8)), fill=(90, 255, 160), width=14)
    d.ellipse(B(14, 14, 17, 17), fill=(255, 90, 90))


def core_item(d):
    orb((50, 196, 176), 8)(d)
    d.ellipse(B(7, 7, 25, 25), outline=BRASS, width=20)


CORE_ART = {'raw_antimatter': gem((140, 60, 220)), 'antimatter_cell': cell, 'salvage_core': core_item,
            'variant_token': insignia((150, 110, 200), (240, 210, 255)), 'verdant_bloom': orb((110, 220, 90), 6),
            'ember_iron': ingot((228, 96, 44)), 'rime_crystal': gem((150, 215, 255)), 'world_heart': heart,
            'detonator': detonator, 'temporal_pad': pad(BRASS, (255, 176, 60), g_tree),
            'salvage_pad': pad((106, 112, 104), (90, 255, 190), g_scan), 'ship_kit': ship_kit,
            'officer_badge': insignia((224, 176, 66), (90, 60, 34)), 'reset_charge': reset, 'temporal_scanner': scanner}
for n, f in CORE_ART.items():
    icon(n, f)
icon('prune_baton', baton, True)


# tools and weapons
def sword(blade, hilt):
    def f(d):
        d.line(P((5, 27), (10, 22)), fill=hilt, width=36)
        d.line(P((6, 18), (15, 27)), fill=BRASS, width=30)
        d.polygon(P((9, 20), (24, 4), (29, 3), (28, 8), (12, 23)), fill=blade)
        d.line(P((12, 19), (26, 5)), fill=lite(blade, .7), width=10)
    return f


def tool(head, kind):
    def f(d):
        d.line(P((5, 28), (21, 12)), fill=(96, 68, 48), width=32)
        d.line(P((7, 26), (10, 23)), fill=BRASS, width=36)
        if kind == 'pickaxe':
            d.line(P((9, 7), (19, 5), (26, 10), (28, 22)), fill=head, width=40, joint='curve')
            d.line(P((11, 6), (19, 5), (25, 10)), fill=lite(head), width=10)
        elif kind == 'axe':
            d.polygon(P((17, 6), (24, 2), (30, 10), (27, 18), (21, 13), (17, 14)), fill=head)
            d.line(P((24, 3), (29, 10), (27, 16)), fill=lite(head), width=12)
        elif kind == 'shovel':
            d.polygon(P((18, 9), (24, 2), (30, 8), (23, 14)), fill=head)
            d.line(P((22, 10), (27, 5)), fill=lite(head), width=10)
        else:
            d.line(P((13, 7), (22, 5), (27, 10)), fill=head, width=40)
    return f


for tier, color in (('chronite', (58, 200, 186)), ('voidforged', (112, 70, 176))):
    icon(tier + '_sword', sword(color, (80, 56, 44)), True)
    for kind in ('pickaxe', 'axe', 'shovel', 'hoe'):
        icon(f'{tier}_{kind}', tool(color, kind), True)


def staff(d):
    d.line(P((4, 29), (21, 12)), fill=(110, 80, 52), width=30)
    d.arc(B(16, 2, 30, 16), 40, 320, fill=BRASS, width=22)
    d.ellipse(B(19, 5, 27, 13), fill=(80, 235, 255))
    d.ellipse(B(21, 7, 24, 10), fill=(255, 255, 255))


def carbine(d):
    d.line(P((5, 27), (10, 22)), fill=(86, 62, 46), width=48)
    d.line(P((9, 22), (23, 8)), fill=DARK, width=60)
    d.line(P((19, 10), (28, 2)), fill=STEEL, width=24)
    d.line(P((12, 18), (20, 10)), fill=(90, 255, 220), width=14)
    d.line(P((13, 21), (17, 26)), fill=DARK, width=28)


icon('chrono_staff', staff, True)
icon('pulse_carbine', carbine, True)
icon('void_blade', sword((120, 40, 200), (30, 20, 44)), True)
icon('entropy_edge', sword((235, 50, 100), (44, 24, 34)), True)


# armour: icons and worn layers
def helmet(c, t):
    def f(d):
        d.pieslice(B(5, 5, 27, 29), 180, 360, fill=c)
        d.rectangle(B(5, 17, 10, 26), fill=c)
        d.rectangle(B(22, 17, 27, 26), fill=c)
        d.rectangle(B(9, 16, 23, 19), fill=t)
    return f


def chest(c, t):
    def f(d):
        d.polygon(P((4, 6), (12, 4), (16, 8), (20, 4), (28, 6), (30, 15), (24, 16), (24, 29), (8, 29), (8, 16), (2, 15)), fill=c)
        d.ellipse(B(13, 12, 19, 18), fill=t)
        d.rectangle(B(8, 24, 24, 26), fill=t)
    return f


def legs(c, t):
    def f(d):
        d.rectangle(B(8, 4, 24, 10), fill=t)
        d.rectangle(B(8, 10, 14, 29), fill=c)
        d.rectangle(B(18, 10, 24, 29), fill=c)
        d.rectangle(B(14, 10, 18, 15), fill=c)
    return f


def boots(c, t):
    def f(d):
        for x in (5, 19):
            d.rectangle(B(x, 10, x + 8, 26), fill=c)
            d.rectangle(B(x - 2 if x < 10 else x, 22, x + (8 if x < 10 else 10), 27), fill=c)
            d.rectangle(B(x, 12, x + 8, 14), fill=t)
    return f


ARMORS = {'variance': ((62, 74, 82), (214, 166, 80), ('variance_cap', 'variance_jacket', 'variance_trousers', 'variance_boots'))}
for n, c, t in (('chronite', (54, 186, 174), (236, 196, 100)), ('voidforged', (84, 56, 130), (190, 130, 255)),
                ('antimatter', (60, 26, 88), (255, 90, 200))):
    ARMORS[n] = (c, t, tuple(f'{n}_{p}' for p in ('helmet', 'chestplate', 'leggings', 'boots')))


class Skin:
    """Paints box-UV textures at a multiple of the model's texture size, with a matching glow layer."""

    def __init__(self, w, h, scale, name):
        self.s = scale
        self.a = np.zeros((h * scale, w * scale, 4))
        self.g = np.zeros_like(self.a)
        self.rng = seeded(name)
        self.grain = fbm(h * scale, w * scale, self.rng, 12, 4)

    def faces(self, u, v, w, h, d):
        return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h),
                'front': (u + d, v + d, w, h), 'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}

    def rect(self, x0, y0, x1, y1, color, glow=False, shade=True):
        s = self.s
        xa, ya, xb, yb = int(round(x0 * s)), int(round(y0 * s)), int(round(x1 * s)), int(round(y1 * s))
        xb, yb = min(xb, self.a.shape[1]), min(yb, self.a.shape[0])
        if xb <= xa or yb <= ya:
            return
        region = self.a[ya:yb, xa:xb]
        region[..., :3] = color
        region[..., 3] = 255
        if shade:
            region[..., :3] *= (.8 + .42 * self.grain[ya:yb, xa:xb])[..., None]
            region[..., :3] *= np.linspace(1.12, .82, yb - ya)[:, None, None]
        if glow:
            self.g[ya:yb, xa:xb] = (*color, 255)

    def cube(self, u, v, w, h, d, color):
        for name, (x, y, fw, fh) in self.faces(u, v, w, h, d).items():
            k = {'top': 1.15, 'bottom': .6, 'front': 1.0, 'back': .85}.get(name, .75)
            self.rect(x, y, x + fw, y + fh, tuple(min(255, c * k) for c in color))
            self.rect(x, y + fh - .25, x + fw, y + fh, tuple(c * k * .55 for c in color), shade=False)

    def on(self, u, v, w, h, d, face, x0, y0, x1, y1, color, glow=False):
        x, y, _, _ = self.faces(u, v, w, h, d)[face]
        self.rect(x + x0, y + y0, x + x1, y + y1, color, glow, shade=not glow)

    def save(self, name):
        save(self.a, f'{A}/textures/entity/{name}.png')
        save(self.g, f'{A}/textures/entity/{name}_glow.png')


HUMAN = {'head': (0, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4), 'arm_r': (40, 16, 4, 12, 4), 'arm_l': (32, 48, 4, 12, 4),
         'leg_r': (0, 16, 4, 12, 4), 'leg_l': (16, 48, 4, 12, 4)}


def humanoid(name, face, suit, pants, trim, eyes, hair=None, mask=False):
    k = Skin(64, 64, 4, name)
    for part, box in HUMAN.items():
        k.cube(*box, face if part == 'head' else suit if part in ('body', 'arm_r', 'arm_l') else pants)
    h = HUMAN['head']
    top = hair or dim(suit, .4)
    k.on(*h, 'top', 0, 0, 8, 8, top)
    k.on(*h, 'back', 0, 0, 8, 6, top)
    for side in ('left', 'right'):
        k.on(*h, side, 0, 0, 8, 2.5, top)
    k.on(*h, 'front', 0, 0, 8, 1.5, top)
    if mask:
        k.on(*h, 'front', 0, 1.5, 8, 8, dim(suit, .35))
        k.on(*h, 'front', .75, 3.5, 7.25, 4.75, eyes, True)
    else:
        for x in (1.25, 5.25):
            k.on(*h, 'front', x, 3.75, x + 1.5, 4.5, (235, 240, 245))
            k.on(*h, 'front', x + .5, 3.75, x + 1.25, 4.5, eyes, True)
        k.on(*h, 'front', 2.75, 6.25, 5.25, 6.6, dim(face, .45))
    b = HUMAN['body']
    k.on(*b, 'front', 3.5, 0, 4.5, 12, dim(suit, .45))
    for x in (0, 6.5):
        k.on(*b, 'front', x, 0, x + 1.5, .75, trim)
    k.on(*b, 'front', 1, 2.25, 2.75, 4, trim, True)
    for y in (2, 4.5, 7):
        k.on(*b, 'front', 4.75, y, 5.25, y + .5, lite(trim, .2))
    k.on(*b, 'front', 0, 9.5, 8, 10.75, dim(pants, .4))
    k.on(*b, 'front', 3.25, 9.5, 4.75, 10.75, trim)
    k.on(*b, 'back', 1, 2, 7, 2.5, trim)
    k.on(*b, 'back', 3.75, 2.5, 4.25, 9, trim, True)
    for part in ('arm_r', 'arm_l'):
        for f in ('front', 'back', 'left', 'right'):
            k.on(*HUMAN[part], f, 0, 9, 4, 10, trim)
            k.on(*HUMAN[part], f, 0, 10, 4, 12, face if not mask else dim(suit, .55))
    for part in ('leg_r', 'leg_l'):
        for f in ('front', 'back', 'left', 'right'):
            k.on(*HUMAN[part], f, 0, 9, 4, 12, (30, 24, 24))
            k.on(*HUMAN[part], f, 0, 9, 4, 9.5, trim)
    k.save(name)


humanoid('agent', (196, 150, 116), (58, 74, 84), (38, 44, 54), (214, 166, 80), (90, 230, 255))
humanoid('keeper', (196, 148, 112), (38, 76, 72), (24, 40, 44), (240, 196, 92), (120, 255, 220), (214, 208, 196))
humanoid('variant_verdant_204', (184, 138, 102), (46, 112, 62), (72, 54, 34), (170, 224, 90), (90, 255, 120), (38, 66, 30))
humanoid('variant_ashen_731', (150, 100, 76), (122, 50, 30), (40, 32, 32), (255, 152, 40), (255, 140, 30), (22, 14, 12))
humanoid('variant_frost_958', (224, 204, 198), (148, 188, 224), (60, 82, 122), (240, 250, 255), (60, 180, 255), (226, 236, 246))


def quadruped(name, main, accent):
    k = Skin(64, 64, 4, name)
    parts = [(0, 0, 10, 10, 18), (0, 28, 8, 7, 8), (32, 28, 5, 3, 6), (32, 38, 5, 2, 8), (0, 44, 4, 11, 4), (16, 44, 4, 4, 9), (42, 50, 2, 2, 8)]
    for p in parts:
        k.cube(*p, main)
    for p in ((56, 0, 1, 4, 3), (56, 8, 2, 5, 2)):
        k.cube(*p, accent)
    body = parts[0]
    for i in range(6):
        for face in ('left', 'right'):
            k.on(*body, face, 2 + i * 2.7, 0, 3.2 + i * 2.7, 4 + i % 3, dim(main, .45))
        k.on(*body, 'top', 3, 1.5 + i * 2.7, 7, 2.4 + i * 2.7, accent, True)
    k.on(*body, 'bottom', 1, 0, 9, 18, lite(main, .35))
    head = parts[1]
    for x in (.8, 5.6):
        k.on(*head, 'front', x, 1.5, x + 1.6, 2.8, accent, True)
    for face in ('left', 'right'):
        k.on(*head, face, 2, 1.5, 4, 2.6, accent, True)
    for x in np.arange(0, 5, 1.25):
        k.on(*parts[2], 'front', x, 2, x + .5, 3, (236, 230, 214))
    for f in ('front', 'left', 'right', 'back'):
        k.on(*parts[4], f, 0, 9.5, 4, 11, dim(main, .6))
    k.save(name)


def floater(name, main, accent):
    k = Skin(64, 64, 4, name)
    core = (0, 0, 10, 10, 10)
    k.cube(*core, main)
    k.cube(40, 0, 4, 4, 2, accent)
    k.cube(0, 20, 2, 8, 2, lite(main, .2))
    k.cube(8, 20, 6, 6, 6, dim(main, .25))
    k.cube(32, 20, 3, 7, 3, dim(main, .45))
    for face in ('front', 'back', 'left', 'right', 'top', 'bottom'):
        for a, b in ((1.5, 2), (8, 8.5)):
            k.on(*core, face, a, 1, b, 9, accent, True)
            k.on(*core, face, 1, a, 9, b, accent, True)
    k.on(40, 0, 4, 4, 2, 'front', .5, .5, 3.5, 3.5, lite(accent, .3), True)
    k.on(40, 0, 4, 4, 2, 'front', 1.5, .75, 2.5, 3.25, (10, 6, 16))
    for f in ('front', 'back', 'left', 'right'):
        k.on(0, 20, 2, 8, 2, f, .5, 1, 1.5, 7, accent, True)
    k.save(name)


def golem(name, main, accent):
    k = Skin(128, 128, 2, name)
    parts = {'body': (0, 0, 22, 16, 12), 'waist': (0, 28, 12, 8, 8), 'heart': (68, 0, 6, 6, 2), 'spike': (84, 0, 6, 8, 6),
             'head': (40, 28, 10, 9, 10), 'arm_l': (0, 48, 7, 24, 8), 'arm_r': (30, 48, 7, 24, 8), 'leg_l': (60, 48, 7, 12, 7), 'leg_r': (88, 48, 7, 12, 7)}
    for n, p in parts.items():
        k.cube(*p, dim(main, .3) if n in ('waist', 'spike') else main)
    b = parts['body']
    for x in (2, 19):
        k.on(*b, 'front', x, 1, x + 1, 15, BRASS)
    for y in (3, 12):
        k.on(*b, 'front', 3, y, 19, y + .5, accent, True)
    k.on(*parts['heart'], 'front', 0, 0, 6, 6, accent, True)
    k.on(*parts['heart'], 'front', 2, 2, 4, 4, (255, 255, 255), True)
    h = parts['head']
    k.on(*h, 'front', 1, 3, 9, 4.5, accent, True)
    k.on(*h, 'front', 2, 6.5, 8, 7, dim(main, .6))
    for n in ('arm_l', 'arm_r'):
        for f in ('front', 'back', 'left', 'right'):
            k.on(*parts[n], f, 0, 6, 8, 7, BRASS)
            k.on(*parts[n], f, 0, 18, 8, 19, accent, True)
    for n in ('leg_l', 'leg_r'):
        for f in ('front', 'back', 'left', 'right'):
            k.on(*parts[n], f, 0, 9, 7, 12, dim(main, .5))
    k.save(name)


LOOKS = {  # face, trim, mask
    'hunter': ((150, 116, 92), (240, 170, 70), True), 'enforcer': ((120, 100, 90), (63, 224, 197), True),
    'judge': ((214, 196, 180), (240, 199, 94), False), 'clerk': ((206, 164, 130), (70, 90, 120), False),
    'scavenger': ((170, 128, 96), (200, 110, 50), False), 'revenant': ((110, 96, 130), (155, 77, 255), False),
    'rift_stalker': ((50, 24, 60), (255, 36, 72), True)}
for name, (body, c1, c2) in BEASTS.items():
    if body == 'HUMANOID':
        face, trim, mask = LOOKS[name]
        suit = c1 if name != 'clerk' else c1
        humanoid(name, face, suit, dim(suit, .35), trim, c2, mask=mask)
    elif body == 'QUADRUPED':
        quadruped(name, c1, c2)
    elif body == 'FLOATER':
        floater(name, c1, c2)
    else:
        golem(name, c1, c2)

# the storm, the courier ship and the doorway
rng = seeded('maw')
f = fbm(512, 512, rng, 8, 6)
m = solid(512, 512, (36, 12, 60))
m[..., :3] += (np.clip(f - .42, 0, 1) * 300)[..., None] * np.array((1, .35, 1.3))
veins = np.abs(fbm(512, 512, rng, 10, 3) - .5) < .012
m[veins, :3] = (232, 150, 255)
m[96:112, 92:116, :3] = m[96:112, 140:164, :3] = (255, 240, 255)
for x in range(84, 160, 12):
    m[328:340, x:x + 6, :3] = (236, 226, 242)
save(m, A + '/textures/entity/null_maw.png')

ship = solid(512, 512, STEEL)
ship[..., :3] *= (.7 + .6 * fbm(512, 512, seeded('ship'), 20, 4))[..., None]
ship[::32, :, :3] *= .5
ship[:, ::48, :3] *= .6
for y in range(16, 512, 32):
    for x in range(12, 512, 48):
        ship[y:y + 3, x:x + 3, :3] = 225
ship[176:296, :, :3] *= .62
ship[296:368, :, :3] = ship[296:368, :, :3] * .45 + np.array((150, 52, 42)) * .55
ship[80:96, :, :3] = (228, 176, 34)
ship[368:400, 304:512, :3] = (90, 230, 255)
save(ship, A + '/textures/entity/ship.png')


def swirl(size, c1, c2, c3, seed):
    y, x = np.mgrid[0:size, 0:size]
    nx, ny = (x - size / 2 + .5) / (size / 2), (y - size / 2 + .5) / (size / 2)
    r, a = np.hypot(nx, ny), np.arctan2(ny, nx)
    n = fbm(size, size, seeded(seed), 6, 4)
    arms = .5 + .5 * np.sin(a * 4 + r * 16 + n * 6)
    out = np.zeros((size, size, 4))
    out[..., :3] = np.array(c1) + (np.array(c2) - np.array(c1)) * arms[..., None]
    out[..., :3] += (np.exp(-((r - .82) / .07) ** 2) + np.exp(-(r / .18) ** 2))[..., None] * np.array(c3)
    out[..., 3] = np.clip((1 - r) * 6, 0, 1) * (150 + 105 * arms)
    return out


save(swirl(256, (20, 90, 110), (110, 90, 220), (255, 200, 130), 'portal'), A + '/textures/entity/portal.png')

# armour worn layers
for name, (c, t, pieces) in ARMORS.items():
    for piece, painter in zip(pieces, (helmet, chest, legs, boots)):
        icon(piece, painter(c, t))
    for layer in (1, 2):
        k = Skin(64, 32, 4, f'{name}{layer}')
        if layer == 1:
            h = (0, 0, 8, 8, 8)
            k.cube(*h, c)
            k.on(*h, 'front', 1, 3, 7, 8, (0, 0, 0))
            x0, y0, w, hh = k.faces(*h)['front']
            k.a[(y0 + 3) * 4:(y0 + 8) * 4, (x0 + 1) * 4:(x0 + 7) * 4] = 0
            k.on(*h, 'front', 0, 2, 8, 2.75, t, True)
            b, arm, leg = (16, 16, 8, 12, 4), (40, 16, 4, 12, 4), (0, 16, 4, 12, 4)
            k.cube(*b, c)
            k.cube(*arm, c)
            k.cube(*leg, c)
            k.on(*b, 'front', 3, 3, 5, 5, t, True)
            k.on(*b, 'back', 3.5, 1, 4.5, 11, t, True)
            for face in ('front', 'back', 'left', 'right'):
                k.on(*b, face, 0, 10, 8 if face in ('front', 'back') else 4, 11, t)
                k.on(*arm, face, 0, 2, 4, 3, t)
                k.on(*leg, face, 0, 9, 4, 10, t)
                x, y, w, hh = k.faces(*leg)[face]
                k.a[y * 4:(y + 6) * 4, x * 4:(x + w) * 4] = 0
        else:
            b, leg = (16, 16, 8, 12, 4), (0, 16, 4, 12, 4)
            k.cube(*b, dim(c, .15))
            k.cube(*leg, dim(c, .15))
            for face in ('front', 'back', 'left', 'right'):
                x, y, w, hh = k.faces(*b)[face]
                k.a[y * 4:(y + 8) * 4, x * 4:(x + w) * 4] = 0
                k.on(*b, face, 0, 9, w, 10, t)
                k.on(*leg, face, 1.5, 0, 2.5, 9, t)
        save(k.a, f'{A}/textures/models/armor/{name}_layer_{layer}.png')

for n in BEASTS:
    js(f'{A}/models/item/{n}_spawn_egg.json', {'parent': 'minecraft:item/template_spawn_egg'})
    ITEMS.append(n + '_spawn_egg')
print('items and creatures done')


# ---------------------------------------------------------------- block textures (64px)
N = 64


def tex(name, arr, frametime=None):
    save(arr, f'{A}/textures/block/{name}.png')
    if frametime:
        js(f'{A}/textures/block/{name}.png.mcmeta', {'animation': {'frametime': frametime, 'interpolate': True}})


def rock(name, color, contrast=60):
    a = solid(N, N, color)
    a[..., :3] += ((fbm(N, N, seeded(name), 6, 4) - .5) * contrast * 2)[..., None]
    return a


def plate(name, color, seam=2, rivets=True, cells=1):
    a = rock(name, color, 14)
    step = N // cells
    for i in range(0, N, step):
        a[i:i + seam, :, :3] *= 1.35
        a[:, i:i + seam, :3] *= 1.22
        a[i + step - seam:i + step, :, :3] *= .55
        a[:, i + step - seam:i + step, :3] *= .65
    if rivets:
        for i in range(0, N, step):
            for j in range(0, N, step):
                for y in (i + 5, i + step - 8):
                    for x in (j + 5, j + step - 8):
                        a[y:y + 3, x:x + 3, :3] = lite(color, .5)
                        a[y + 3, x:x + 3, :3] *= .5
    return a


def crystals(base, color, name, count=7):
    rng = seeded(name)
    im = Image.fromarray(np.clip(base, 0, 255).astype(np.uint8), 'RGBA')
    d = ImageDraw.Draw(im)
    for _ in range(count):
        x, y, s = rng.uniform(8, 56), rng.uniform(8, 56), rng.uniform(4, 9)
        d.polygon([(x, y - s), (x + s * .7, y), (x, y + s), (x - s * .7, y)], fill=(*color, 255), outline=(*dim(color, .55), 255))
        d.polygon([(x, y - s), (x, y + s * .2), (x - s * .7, y)], fill=(*lite(color), 255))
    return np.asarray(im, float)


def bricks(name, color, mortar, rows=4):
    a = rock(name, color, 22)
    h = N // rows
    for r in range(rows):
        a[r * h:r * h + 2, :, :3] = mortar
        for x in range((r % 2) * 16, N, 32):
            a[r * h:(r + 1) * h, x:x + 2, :3] = mortar
    return a


def energy(name, color, frames=16):
    yy, xx = np.mgrid[0:N, 0:N]
    n = fbm(N, N, seeded(name), 6, 3)
    strips = []
    for f in range(frames):
        w = .5 + .5 * np.sin((yy + xx * .35) / N * 4 * np.pi + n * 5 - f / frames * 2 * np.pi)
        a = solid(N, N, color)
        a[..., :3] = a[..., :3] * (.4 + .6 * w[..., None]) + (w ** 5 * 200)[..., None]
        strips.append(a)
    tex(name, np.vstack(strips), 2)


tex('dark_alloy', plate('dark', (56, 60, 78), cells=2))
tex('light_alloy', plate('light', (150, 156, 172), cells=2))
hz = plate('haz', (46, 42, 48), rivets=False)
yy, xx = np.mgrid[0:N, 0:N]
hz[((xx + yy) // 10) % 2 == 0, :3] = (228, 176, 30)
tex('hazard', hz)
energy('core_red', (255, 40, 70))
energy('core_cyan', (50, 225, 255))
energy('core_violet', (165, 70, 245))
energy('core_off', (78, 66, 98))
energy('timeline_bough', (90, 200, 255))
energy('rift_glass', (150, 90, 220))
g = np.asarray(Image.open(A + '/textures/block/rift_glass.png').convert('RGBA'), float).copy()
g[..., 3] = 90
for f in range(16):
    g[f * N:f * N + 3, :, 3] = g[f * N + N - 3:(f + 1) * N, :, 3] = g[f * N:(f + 1) * N, :3, 3] = g[f * N:(f + 1) * N, -3:, 3] = 235
tex('rift_glass', g, 3)

stone = (108, 108, 114)
tex('antimatter_ore', crystals(rock('s1', (72, 72, 82)), (176, 84, 250), 'am'))
tex('chronite_ore', crystals(rock('s2', stone), (58, 208, 190), 'ch'))
tex('deepslate_chronite_ore', crystals(rock('s3', (66, 66, 74)), (58, 208, 190), 'chd'))
tex('verdant_bloom_ore', crystals(rock('s4', stone), (110, 220, 80), 'vb'))
tex('ember_iron_ore', crystals(rock('s5', (110, 84, 74)), (240, 108, 40), 'ei'))
tex('rime_crystal_ore', crystals(rock('s6', (140, 160, 184)), (170, 230, 255), 'rc'))
tex('chronite_block', plate('cb', (56, 190, 176), 3, cells=2))
tex('void_alloy_block', plate('vab', (82, 56, 126), 3, cells=2))
tex('antimatter_block', crystals(plate('amb', (44, 20, 70), rivets=False), (190, 100, 255), 'amb', 12))
tex('anomaly_crystal', crystals(rock('ac', (60, 14, 46), 40), (255, 60, 120), 'anom', 16))
tex('citadel_bricks', bricks('cbr', (62, 46, 86), (24, 16, 38)))
tile = plate('ct', (78, 66, 98), 2, False, 2)
tile[14:18, 14:50, :3] = tile[46:50, 14:50, :3] = tile[14:50, 14:18, :3] = tile[14:50, 46:50, :3] = (214, 170, 84)
tex('citadel_tiles', tile)
lamp = plate('cl', (90, 70, 52))
yy, xx = np.mgrid[0:N, 0:N]
glow = np.clip(1 - np.hypot(xx - 31.5, yy - 31.5) / 26, 0, 1)
lamp[..., :3] += glow[..., None] * np.array((255, 220, 140))
tex('citadel_lantern', lamp)
wp = plate('wp', (116, 102, 92), cells=2)
rust = fbm(N, N, seeded('rust'), 5, 4) > .56
wp[rust, :3] = wp[rust, :3] * .4 + np.array((150, 78, 40)) * .6
tex('wreck_plating', wp)
tex('ashen_sand', rock('as', (122, 108, 112), 40))

wood = plate('wood', (112, 84, 62), 2, False)
wood[..., :3] += (np.sin(np.arange(N) * .45 + fbm(N, N, seeded('grain'), 4, 3) * 9) * 18)[..., None]
tex('hq_panel', wood)
tex('statue_wood', wood * np.array((1.08, 1.0, .9, 1)))
floor = plate('floor', (86, 104, 108), 2, False, 2)
floor[4:28, 4:28, :3] *= .88
floor[36:60, 36:60, :3] *= .88
tex('hq_floor', floor)
trim = plate('trim', (42, 52, 60))
trim[28:36, :, :3] = (182, 138, 66)
trim[30:32, :, :3] = (246, 204, 120)
tex('hq_trim', trim)
hl = plate('hl', (242, 196, 120), rivets=False)
hl[..., :3] += glow[..., None] * 110
hl[::16, :, :3] *= .6
tex('hq_lamp', hl)


def screen(name, line, bg, frames=16, branching=False):
    out = []
    for f in range(frames):
        a = solid(N, N, bg)
        a[::3, :, :3] *= .8
        for k, amp in ((20, 7), (42, 5)):
            for x in range(4, 60):
                y = int(k + amp * np.sin(x * .25 + f * 2 * np.pi / frames + k) * np.sin(x * .07 + k))
                a[y - 1:y + 2, x, :3] = line
        if branching:
            a[31:34, 4:60, :3] = (240, 248, 255)
            for x in range(20, 58):
                a[32 - int(((x - 20) / 38) ** 2 * 22), x, :3] = (255, 60, 90)
        x = 4 + f * 56 // frames
        a[4:60, x, :3] = (90, 255, 190)
        a[:4, :, :3] = a[60:, :, :3] = a[:, :4, :3] = a[:, 60:, :3] = (62, 66, 80)
        out.append(a)
    tex(name, np.vstack(out), 3)


screen('monitor', (255, 176, 60), (10, 28, 30))
screen('terminal', (80, 225, 255), (8, 20, 34))
screen('timeline_console', (80, 160, 255), (14, 8, 30), branching=True)

# ---------------------------------------------------------------- block models
FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def box(fr, to, t):
    return {'from': fr, 'to': to, 'faces': {f: {'texture': '#' + t, 'uv': [0, 0, 16, 16]} for f in FACES}}


TEXMAP = {'particle': 'incursion:block/dark_alloy', 'dark': 'incursion:block/dark_alloy', 'light': 'incursion:block/light_alloy',
          'haz': 'incursion:block/hazard', 'wood': 'incursion:block/statue_wood', 'trim': 'incursion:block/hq_trim'}
BIG = {'gui': {'rotation': [30, 225, 0], 'translation': [0, -2, 0], 'scale': [.36, .36, .36]},
       'ground': {'translation': [0, 2, 0], 'scale': [.2, .2, .2]},
       'thirdperson_righthand': {'rotation': [75, 45, 0], 'scale': [.2, .2, .2]},
       'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [.2, .2, .2]}}


def model(name, elements, textures, display=None, render=None):
    m = {'parent': 'minecraft:block/block', 'textures': dict(TEXMAP, **textures), 'elements': elements}
    if display:
        m['display'] = display
    if render:
        m['render_type'] = render
    js(f'{A}/models/block/{name}.json', m)


def block(name, variants=None, item_model=None):
    js(f'{A}/blockstates/{name}.json', {'variants': variants or {'': {'model': 'incursion:block/' + name}}})
    js(f'{A}/models/item/{name}.json', {'parent': 'incursion:block/' + (item_model or name)})
    BLOCKS.append(name)
    ITEMS.append(name)


def cube(name, texture=None, render=None):
    m = {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'incursion:block/' + (texture or name)}}
    if render:
        m['render_type'] = render
    js(f'{A}/models/block/{name}.json', m)
    block(name)


for n in ('antimatter_ore', 'chronite_ore', 'deepslate_chronite_ore', 'verdant_bloom_ore', 'ember_iron_ore', 'rime_crystal_ore',
          'chronite_block', 'void_alloy_block', 'antimatter_block', 'anomaly_crystal', 'citadel_bricks', 'citadel_tiles',
          'citadel_lantern', 'wreck_plating', 'ashen_sand', 'hq_panel', 'hq_floor', 'hq_trim', 'hq_lamp', 'monitor', 'timeline_bough'):
    cube(n)
cube('rift_glass', render='minecraft:translucent')


def bomb(core):
    els = [box([2, 0, 2], [14, 2, 14], 'haz'), box([5, 2, 5], [11, 12, 11], 'core'), box([4, 12, 4], [12, 14, 12], 'dark'),
           box([6, 14, 6], [10, 15, 10], 'light'), box([7.5, 15, 7.5], [8.5, 19, 8.5], 'light'), box([7, 19, 7], [9, 21, 9], 'core')]
    els += [box([x, 2, z], [x + 2, 12, z + 2], 'dark') for x in (3, 11) for z in (3, 11)]
    for y in (4, 9):
        els += [box([3, y, 4], [4, y + 1, 12], 'light'), box([12, y, 4], [13, y + 1, 12], 'light'),
                box([4, y, 3], [12, y + 1, 4], 'light'), box([4, y, 12], [12, y + 1, 13], 'light')]
    return els


model('incursion_bomb', bomb('core_off'), {'core': 'incursion:block/core_off'})
model('incursion_bomb_armed', bomb('core_red'), {'core': 'incursion:block/core_red'})
block('incursion_bomb', {'lit=false': {'model': 'incursion:block/incursion_bomb'}, 'lit=true': {'model': 'incursion:block/incursion_bomb_armed'}})

for c in range(5):
    els = [box([-8, 0, -8], [24, 3, 24], 'dark'), box([-6, 3, -6], [22, 4, 22], 'haz'), box([-2, 4, -2], [18, 9, 18], 'light'),
           box([1, 9, 1], [15, 14, 15], 'dark'), box([4, 14, 4], [12, 30, 12], 'dark'), box([6, 30, 6], [10, 32, 10], 'core')]
    els += [box([2, y, 2], [14, y + 2, 14], 'light') for y in (17, 22, 27)]
    for x, z in ((-7, -7), (19, -7), (-7, 19), (19, 19)):
        els += [box([x, 3, z], [x + 4, 12, z + 4], 'dark'), box([x + 1, 12, z + 1], [x + 3, 14, z + 3], 'light')]
    for i, (fr, to) in enumerate((([6, 10, 0], [10, 13, 1]), ([15, 10, 6], [16, 13, 10]), ([6, 10, 15], [10, 13, 16]), ([0, 10, 6], [1, 13, 10]))):
        els.append(box(fr, to, 'core' if i < c else 'dark'))
    model(f'world_cannon_{c}', els, {'core': 'incursion:block/core_cyan'}, BIG)
block('world_cannon', {f'charge={c}': {'model': f'incursion:block/world_cannon_{c}'} for c in range(5)}, 'world_cannon_4')

model('antimatter_refinery', [box([0, 0, 0], [16, 4, 16], 'dark'), box([1, 4, 1], [6, 13, 6], 'light'), box([10, 4, 10], [15, 13, 15], 'light'),
      box([5, 4, 5], [11, 12, 11], 'core'), box([4, 12, 4], [12, 14, 12], 'haz'), box([2, 13, 2], [5, 16, 5], 'dark'),
      box([11, 13, 11], [14, 16, 14], 'dark'), box([5, 7, 1], [11, 9, 3], 'trim'), box([13, 7, 5], [15, 9, 11], 'trim')],
      {'core': 'incursion:block/core_violet'})
block('antimatter_refinery')

for fill in range(5):
    els = [box([2, 0, 2], [14, 2, 14], 'haz'), box([2, 14, 2], [14, 16, 14], 'dark')]
    els += [box([x, 2, z], [x + 2, 14, z + 2], 'light') for x in (2, 12) for z in (2, 12)]
    els += [box([5, 2, 5], [11, 2 + fill * 3, 11], 'core')] if fill else []
    model(f'containment_tank_{fill}', els, {'core': 'incursion:block/core_violet'})
block('containment_tank', {f'fill={i}': {'model': f'incursion:block/containment_tank_{i}'} for i in range(5)}, 'containment_tank_4')

model('terminal', [box([2, 0, 3], [14, 2, 13], 'dark'), box([6, 2, 8], [10, 6, 11], 'dark'), box([1, 6, 8], [15, 16, 11], 'light'),
      box([2, 7, 7.5], [14, 15, 8], 'screen'), box([3, 2, 3], [13, 3, 7], 'trim')], {'screen': 'incursion:block/terminal'})
block('terminal')
model('timeline_console', [box([0, 0, 0], [16, 3, 16], 'dark'), box([2, 3, 2], [14, 10, 14], 'trim'), box([0, 10, 0], [16, 12, 16], 'light'),
      box([1, 12, 1], [15, 12.5, 15], 'screen'), box([1, 12, 13], [3, 16, 15], 'core'), box([13, 12, 13], [15, 16, 15], 'core')],
      {'screen': 'incursion:block/timeline_console', 'core': 'incursion:block/core_cyan'})
block('timeline_console')
model('branch_stabilizer', [box([3, 0, 3], [13, 3, 13], 'dark'), box([6, 3, 6], [10, 12, 10], 'core'), box([3, 3, 3], [5, 14, 5], 'trim'),
      box([11, 3, 11], [13, 14, 13], 'trim'), box([11, 3, 3], [13, 14, 5], 'trim'), box([3, 3, 11], [5, 14, 13], 'trim'),
      box([3, 14, 3], [13, 16, 13], 'light')], {'core': 'incursion:block/core_cyan'})
block('branch_stabilizer')
model('checkpoint_gate', [box([0, 0, 6], [3, 16, 10], 'trim'), box([13, 0, 6], [16, 16, 10], 'trim'), box([3, 13, 7], [13, 16, 9], 'dark'),
      box([3, 4, 7.5], [13, 5, 8.5], 'core'), box([3, 9, 7.5], [13, 10, 8.5], 'core')], {'core': 'incursion:block/core_red'})
block('checkpoint_gate')
model('interrogation_chair', [box([3, 0, 3], [5, 7, 5], 'dark'), box([11, 0, 3], [13, 7, 5], 'dark'), box([3, 0, 11], [5, 7, 13], 'dark'),
      box([11, 0, 11], [13, 7, 13], 'dark'), box([2, 7, 2], [14, 9, 14], 'wood'), box([2, 9, 12], [14, 24, 14], 'wood'),
      box([2, 9, 4], [3.5, 12, 12], 'light'), box([12.5, 9, 4], [14, 12, 12], 'light')], {})
block('interrogation_chair')
model('conduit', [box([5, 0, 5], [11, 16, 11], 'dark'), box([4, 2, 4], [12, 4, 12], 'trim'), box([4, 12, 4], [12, 14, 12], 'trim'),
      box([4.5, 6, 4.5], [11.5, 10, 11.5], 'core')], {'core': 'incursion:block/core_cyan'})
block('conduit')
model('transit_pad', [box([0, 0, 0], [16, 3, 16], 'trim'), box([2, 3, 2], [14, 4, 14], 'core'), box([4, 4, 4], [12, 4.5, 12], 'dark')],
      {'core': 'incursion:block/core_cyan'})
block('transit_pad')
model('keeper_statue', [box([1, 0, 1], [15, 3, 15], 'wood'), box([4, 3, 6], [7.5, 13, 10], 'wood'), box([8.5, 3, 6], [12, 13, 10], 'wood'),
      box([4, 13, 5], [12, 23, 11], 'wood'), box([1, 13, 6], [4, 23, 10], 'wood'), box([12, 13, 6], [15, 23, 10], 'wood'),
      box([4.5, 23, 4.5], [11.5, 30, 11.5], 'wood'), box([6.5, 17, 4.5], [9.5, 20, 5], 'dark')], {}, BIG)
block('keeper_statue')
model('first_monolith', [box([2, 0, 5], [14, 4, 11], 'dark'), box([4, 4, 6], [12, 30, 10], 'dark'), box([6, 9, 5.5], [10, 25, 6], 'core'),
      box([6, 9, 10], [10, 25, 10.5], 'core'), box([5, 30, 7], [11, 32, 9], 'dark')], {'core': 'incursion:block/timeline_bough'}, BIG)
block('first_monolith')

# ---------------------------------------------------------------- particles
for i, (n, c) in enumerate(zip(PARTICLES, ((110, 240, 255), (255, 60, 110), (255, 160, 40), (110, 50, 170), (200, 120, 255), (90, 255, 210), (240, 210, 120)))):
    for f in range(4):
        y, x = np.mgrid[0:32, 0:32]
        nx, ny = (x - 15.5) / 16, (y - 15.5) / 16
        r = np.hypot(nx, ny)
        k = 1 - f * .2
        if n == 'void_smoke':
            al = np.clip(1 - r / k, 0, 1) * (fbm(32, 32, seeded(n + str(f)), 4, 3) * 1.8) * 230
        elif n == 'rift_shard':
            al = np.clip(1 - (np.abs(nx) * 3 + np.abs(ny)) / k, 0, 1) * 500
        elif n == 'timeline_thread':
            al = np.clip(1 - np.abs(ny - .4 * np.sin(nx * 4 + f)) * 6, 0, 1) * np.clip(1 - np.abs(nx) / k, 0, 1) * 500
        else:
            al = np.exp(-(r / (.3 * k)) ** 2) * 255 + np.clip(1 - np.minimum(np.abs(nx), np.abs(ny)) * 14, 0, 1) * np.clip(1 - r / k, 0, 1) * 200
        a = solid(32, 32, c)
        a[..., :3] += (np.exp(-(r / .18) ** 2) * 180)[..., None]
        a[..., 3] = np.clip(al, 0, 255)
        save(a, f'{A}/textures/particle/{n}_{f}.png')
    js(f'{A}/particles/{n}.json', {'textures': [f'incursion:{n}_{f}' for f in range(4)]})

# ---------------------------------------------------------------- screen overlays
y, x = np.mgrid[0:512, 0:512]
r = np.hypot(x - 255.5, y - 255.5) / 362
v = solid(512, 512, (130, 0, 18))
v[..., 3] = np.clip((r - .42) * 1.9, 0, 1) ** 1.4 * 255
v[..., 0] += fbm(512, 512, seeded('vig'), 6, 4) * 60
save(v, A + '/textures/gui/vignette.png')
img = Image.new('RGBA', (512, 512), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
crng = seeded('cracks')


def crack(x, y, angle, length, width):
    for i in range(length):
        angle += crng.normal(0, .4)
        nx, ny = x + np.cos(angle) * 14, y + np.sin(angle) * 14
        d.line([(x, y), (nx, ny)], fill=(150, 50, 255, 140), width=width + 4)
        d.line([(x, y), (nx, ny)], fill=(255, 228, 248, 255), width=max(1, width - 1))
        x, y = nx, ny
        if width > 1 and crng.random() < .2:
            crack(x, y, angle + crng.choice([-1, 1]) * .9, (length - i) // 2, width - 1)


for sx, sy, ang in ((0, 0, .8), (512, 60, 2.7), (20, 512, -.9), (512, 460, 3.7), (250, 0, 1.6)):
    crack(sx, sy, ang, 15, 4)
img.save(path(A + '/textures/gui/cracks.png'))


# ---------------------------------------------------------------- planets and painted skies (2048 x 1024)
def noise3(x, y, z, freq, lattice):
    n = lattice.shape[0]
    xf, yf, zf = (x * freq) % n, (y * freq) % n, (z * freq) % n
    xi, yi, zi = xf.astype(np.int32), yf.astype(np.int32), zf.astype(np.int32)
    tx, ty, tz = [(f - i) ** 2 * (3 - 2 * (f - i)) for f, i in ((xf, xi), (yf, yi), (zf, zi))]
    out = 0
    for dx, wx in ((0, 1 - tx), (1, tx)):
        for dy, wy in ((0, 1 - ty), (1, ty)):
            for dz, wz in ((0, 1 - tz), (1, tz)):
                out = out + lattice[(xi + dx) % n, (yi + dy) % n, (zi + dz) % n] * wx * wy * wz
    return out


W, H = 2048, 1024
theta = (np.arange(H, dtype=np.float32) + .5) / H * np.pi
phi = (np.arange(W, dtype=np.float32) + .5) / W * 2 * np.pi
SX = (np.sin(theta)[:, None] * np.cos(phi)[None, :]).astype(np.float32)
SY = np.broadcast_to(np.cos(theta)[:, None], (H, W)).astype(np.float32)
SZ = (np.sin(theta)[:, None] * np.sin(phi)[None, :]).astype(np.float32)


def sphere_fbm(seed, freq, octaves, offset=0.0):
    lattice = seeded(seed).random((64, 64, 64)).astype(np.float32)
    total, amp, norm = 0, 1.0, 0
    for o in range(octaves):
        k = freq * 2 ** o
        total = total + noise3(SX + 7 + offset, SY + 11 + offset, SZ + 13 + offset, k, lattice) * amp
        norm += amp
        amp *= .56
    return total / norm


def planet(name, deep, shallow, low, high, peak, sea, clouds):
    h = sphere_fbm(name, 2.2, 8)
    lat = np.abs(SY)
    t = np.clip((h - sea) / .22, 0, 1)[..., None]
    land = np.where(t < .6, np.array(low) + (np.array(high) - low) * (t / .6), np.array(high) + (np.array(peak) - high) * ((t - .6) / .4))
    water = np.array(deep) + (np.array(shallow) - deep) * np.clip((h - sea + .12) / .12, 0, 1)[..., None]
    col = np.where((h > sea)[..., None], land, water)
    col = col * (.88 + .24 * sphere_fbm(name + 'd', 24, 3))[..., None]
    ice = np.clip((lat + (h - .5) * .4 - .9) * 12, 0, 1)[..., None]
    col = col * (1 - ice) + 232 * ice
    c = np.clip((sphere_fbm(name + 'c', 3, 6) - clouds) * 4, 0, .9)[..., None]
    col = col * (1 - c) + 245 * c
    save(col, f'{A}/textures/sky/{name}.png')


planet('prime', (10, 34, 92), (36, 110, 180), (66, 134, 62), (146, 126, 84), (236, 238, 242), .5, .55)
planet('verdant_204', (6, 60, 74), (30, 150, 140), (52, 176, 66), (30, 110, 50), (180, 240, 130), .46, .57)
planet('ashen_731', (38, 18, 18), (110, 44, 24), (150, 74, 34), (78, 52, 48), (255, 150, 50), .46, .6)
planet('frost_958', (26, 74, 128), (110, 180, 220), (196, 222, 244), (150, 184, 216), (255, 255, 255), .5, .56)


def nebula(name, base, c1, c2, stars, thread=None):
    a = sphere_fbm(name + 'a', 2.0, 7)
    b = sphere_fbm(name + 'b', 3.0, 6, .37)
    col = np.zeros((H, W, 3), np.float32) + np.array(base, np.float32)
    col += (np.clip((a - .46) * 3.2, 0, 1) ** 1.5)[..., None] * np.array(c1, np.float32)
    col += (np.clip((b - .52) * 3.8, 0, 1) ** 1.7)[..., None] * np.array(c2, np.float32)
    if thread:
        band = np.exp(-((SY + (a - .5) * .5) / .03) ** 2)
        col += band[..., None] * np.array(thread, np.float32)
        for k, amp in ((3, .34), (5, -.26), (7, .5)):
            line = np.exp(-((SY - amp * np.sin(phi[None, :] * k + k) * (b * 1.6)) / .006) ** 2)
            col += line[..., None] * np.array(thread, np.float32) * .6
    srng = seeded(name + 's')
    for size, count in ((1, stars), (2, stars // 12)):
        ys = (np.arccos(srng.uniform(-1, 1, count)) / np.pi * (H - 3)).astype(int)
        xs = srng.integers(0, W - 3, count)
        bright = srng.uniform(90, 255, count)
        for dy in range(size):
            for dx in range(size):
                col[ys + dy, xs + dx] = np.maximum(col[ys + dy, xs + dx], bright[:, None])
    save(col, f'{A}/textures/sky/{name}.png')


nebula('space', (3, 3, 12), (50, 30, 110), (20, 90, 120), 9000)
nebula('times_end', (16, 6, 34), (130, 50, 170), (60, 170, 190), 5000, (250, 214, 130))
nebula('hollow', (52, 38, 62), (110, 76, 100), (70, 50, 120), 800)
nebula('branch', (20, 2, 10), (150, 14, 56), (190, 90, 20), 2500, (255, 70, 90))
nebula('patchwork', (16, 26, 54), (40, 130, 130), (170, 110, 40), 3000)
print('skies done')

# ---------------------------------------------------------------- sound effects and original music
SR = 44100
TMP = tempfile.mkdtemp()


def t(sec):
    return np.arange(int(SR * sec)) / SR


def sweep(f0, f1, sec):
    return np.sin(2 * np.pi * np.cumsum(np.linspace(f0, f1, int(SR * sec))) / SR)


def low_noise(sec, k, rng):
    x = rng.normal(0, 1, int(SR * sec))
    c = np.cumsum(np.concatenate([[0], x]))
    x = (c[k:] - c[:-k]) / k
    x = np.pad(x, (0, int(SR * sec) - len(x)), 'edge')
    return x / np.abs(x).max()


def encode(name, data, quality):
    """data is (samples,) or (samples, 2) in -1..1."""
    channels = 1 if data.ndim == 1 else 2
    wav = f'{TMP}/{name}.wav'
    with wave.open(wav, 'wb') as w:
        w.setnchannels(channels)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((np.clip(data, -1, 1) * 32000).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', *quality,
                    path(f'{A}/sounds/{name}.ogg')], check=True)
    os.remove(wav)


events = {}
srng = seeded('sfx')
fx = {}
x = t(3)
fx['alarm'] = np.sin(2 * np.pi * np.cumsum(520 + 180 * np.sign(np.sin(2 * np.pi * 1.5 * x))) / SR) * .6 + .2 * np.sin(2 * np.pi * 130 * x)
x = t(5)
fx['rumble'] = (low_noise(5, 300, srng) * .8 + .4 * np.sin(2 * np.pi * 34 * x)) * np.sin(np.pi * x / 5)
x = t(1.2)
fx['jump'] = (sweep(150, 1800, 1.2) * .5 + sweep(230, 2400, 1.2) * .3 + low_noise(1.2, 12, srng) * .3) * np.sin(np.pi * x / 1.2)
x = t(1.4)
fx['charge'] = (sweep(90, 700, 1.4) + .4 * sweep(180, 1400, 1.4)) * (x / 1.4) * np.minimum(1, (1.4 - x) * 8)
x = t(3.5)
fx['cannon_fire'] = sweep(900, 40, 3.5) * np.exp(-x) + low_noise(3.5, 40, srng) * np.exp(-x * 1.6)
x = t(6)
fx['collapse'] = (low_noise(6, 120, srng) + sweep(80, 22, 6)) * np.exp(-x * .55) + low_noise(6, 4, srng) * np.exp(-x * 6)
for name, base in (('ambient_headquarters', 110), ('ambient_hollow', 55), ('ambient_space', 82), ('ambient_times_end', 65)):
    x = t(8)
    fx[name] = (np.sin(2 * np.pi * base * x) * .3 + low_noise(8, 200, srng) * .5) * np.sin(np.pi * x / 8)
for name, data in fx.items():
    data = data / np.abs(data).max() * .85
    fade = np.minimum(1, np.minimum(np.arange(len(data)), np.arange(len(data))[::-1]) / 400)
    encode(name, data * fade, ['-q:a', '5'])
    events[name] = {'sounds': [f'incursion:{name}']}

MINOR, DORIAN, MAJOR, PHRYGIAN, LYDIAN = [0, 2, 3, 5, 7, 8, 10], [0, 2, 3, 5, 7, 9, 10], [0, 2, 4, 5, 7, 9, 11], \
    [0, 1, 3, 5, 7, 8, 10], [0, 2, 4, 6, 7, 9, 11]
SCORE = {  # root midi, scale, chord degrees, seconds per chord, bells per chord, wind, pulse
    'earth_verdant': (50, MAJOR, [0, 4, 5, 3, 0, 2, 3, 4], 7, 8, .05, 0),
    'earth_ashen': (45, PHRYGIAN, [0, 1, 0, 5, 3, 1, 6, 0], 7, 4, .16, 1),
    'earth_frost': (52, LYDIAN, [0, 1, 4, 0, 5, 1, 3, 4], 8, 6, .12, 0),
    'headquarters': (48, DORIAN, [0, 3, 6, 2, 0, 3, 4, 3], 6, 8, .0, 1),
    'hollow': (38, MINOR, [0, 5, 3, 4, 0, 6, 5, 4], 9, 3, .22, 0),
    'space': (43, LYDIAN, [0, 4, 1, 5, 0, 2, 1, 4], 10, 5, .02, 0),
    'times_end': (41, MINOR, [0, 5, 2, 6, 3, 0, 5, 6], 9, 6, .04, 0),
    'primordial': (40, DORIAN, [0, 0, 3, 0, 6, 0, 3, 4], 6, 3, .1, 2),
    'branch': (44, PHRYGIAN, [0, 1, 4, 1, 0, 6, 1, 0], 7, 7, .09, 1),
    'patchwork': (47, MAJOR, [0, 3, 5, 4, 2, 5, 3, 4], 7, 8, .06, 1),
    'incursion': (37, MINOR, [0, 0, 5, 6, 0, 0, 3, 4], 4, 8, .1, 3),
}


def freq(midi):
    return 440 * 2 ** ((midi - 69) / 12)


def note(scale, root, degree):
    return root + scale[degree % 7] + 12 * (degree // 7)


def add(buf, start, sig, pan):
    n = len(buf)
    i = int(start * SR) % n
    stereo = np.stack([sig * np.sqrt(1 - pan), sig * np.sqrt(pan)], 1)
    first = min(len(sig), n - i)
    buf[i:i + first] += stereo[:first]
    if first < len(sig):
        buf[:len(sig) - first] += stereo[first:first + n]


def pad_tone(f, sec, rng):
    x = t(sec)
    out = 0
    for detune in (.997, 1.0, 1.004):
        for h, a in ((1, 1), (2, .42), (3, .2), (4, .09), (6, .04)):
            out = out + a * np.sin(2 * np.pi * f * detune * h * x + rng.uniform(0, 6.3))
    env = np.clip(x / (sec * .3), 0, 1) * np.clip((sec - x) / (sec * .35), 0, 1)
    return out * env ** 1.4 / 5


def bell(f, sec=3.0):
    x = t(sec)
    mod = np.sin(2 * np.pi * f * 3.01 * x) * np.exp(-x * 3) * 1.6
    return np.sin(2 * np.pi * f * x + mod) * np.exp(-x * 1.7) * np.clip(x * 300, 0, 1)


def drum(f, sec, noise, rng):
    x = t(sec)
    return (np.sin(2 * np.pi * np.cumsum(f * (1 + 2 * np.exp(-x * 30))) / SR) + noise * rng.normal(0, 1, len(x)) * np.exp(-x * 25)) * np.exp(-x * 9)


def reverb(buf, rng):
    n = len(buf)
    ir = np.zeros((n, 2))
    length = int(SR * 2.8)
    env = np.exp(-np.arange(length) / SR * 2.3)[:, None]
    ir[:length] = rng.normal(0, 1, (length, 2)) * env
    ir /= np.sqrt((ir ** 2).sum(0))
    # circular convolution, so the tail of the end flows into the beginning and the loop is seamless
    wet = np.fft.irfft(np.fft.rfft(buf, axis=0) * np.fft.rfft(ir, axis=0), n, axis=0)
    return buf * .65 + wet * .55


def compose(name, root, scale, chords, beat, bells, wind, pulse):
    rng = seeded('music' + name)
    total = 144 if pulse != 3 else 96
    n = int(total * SR)
    buf = np.zeros((n, 2))
    count = int(np.ceil(total / beat))
    melody = 7
    for c in range(count):
        degree = chords[c % len(chords)]
        start = c * beat
        for i, step in enumerate((0, 2, 4, 6 if c % 3 == 2 else 7)):
            add(buf, start, pad_tone(freq(note(scale, root + 12, degree + step)), beat * 1.35, rng) * .16, .2 + .2 * i)
        add(buf, start, pad_tone(freq(note(scale, root - 12, degree)), beat * 1.1, rng) * .34, .5)
        for b in range(bells):
            if rng.random() < (.25 if c < 2 else .7):
                melody = int(np.clip(melody + rng.choice([-2, -1, -1, 1, 1, 2, 4, -4]), 3, 14))
                tone = note(scale, root + 24, degree + [0, 2, 4, 6, 7][melody % 5] + 7 * (melody // 10))
                add(buf, start + b * beat / bells, bell(freq(tone)) * rng.uniform(.05, .1), rng.uniform(.15, .85))
        if pulse == 1:
            for b in range(8):
                add(buf, start + b * beat / 8, bell(freq(note(scale, root, degree + (4 if b % 2 else 0))), .5) * .07, .35 + .3 * (b % 2))
        elif pulse >= 2 and c >= 1:
            hits = 16 if pulse == 3 else 8
            for b in range(hits):
                if b % (hits // 4) == 0 or (pulse == 3 and b % 4 == 3) or rng.random() < .15:
                    add(buf, start + b * beat / hits, drum(52 if b % 8 else 40, .5, .25, rng) * (.3 if pulse == 3 else .2), .5)
            if pulse == 3:
                for b in range(8):
                    x = t(beat / 8)
                    stab = sum(np.sin(2 * np.pi * freq(note(scale, root + 12, degree)) * h * x) / h for h in range(1, 7))
                    add(buf, start + b * beat / 8, stab * np.exp(-x * 9) * .09, .5)
    if wind:
        for side, pan in enumerate((.12, .88)):
            air = low_noise(total, 60, rng) * (0.5 + 0.5 * np.sin(2 * np.pi * t(total) * (3 + side) / total))
            add(buf, 0, air * wind, pan)
    buf = reverb(buf, rng)
    return buf / np.abs(buf).max() * .8


for name in TRACKS:
    encode('music_' + name, compose(name, *SCORE[name]), ['-b:a', '192k'])
    events['music_' + name] = {'sounds': [{'name': f'incursion:music_{name}', 'stream': True}]}
    print('composed', name)
js(A + '/sounds.json', events)

# ---------------------------------------------------------------- recipes
MC = 'minecraft:'


def rid(x):
    return x if ':' in x else 'incursion:' + x


RECIPES, SEEN = [], {}


def check(sig, name):
    assert sig not in SEEN, f'recipes {name} and {SEEN[sig]} collide'
    SEEN[sig] = name


def shaped(result, pattern, key, count=1, name=None):
    name = name or result
    cells = tuple(''.join(rid(key[ch]) + ';' if ch != ' ' else '.;' for ch in row) for row in pattern)
    check(cells, name)
    js(f'{D}/recipes/{name}.json', {'type': 'minecraft:crafting_shaped', 'pattern': pattern,
                                    'key': {k: {'item': rid(v)} for k, v in key.items()}, 'result': {'item': rid(result), 'count': count}})
    RECIPES.append(name)


def shapeless(result, ingredients, count=1, name=None):
    name = name or result
    check(tuple(sorted(rid(i) for i in ingredients)), name)
    js(f'{D}/recipes/{name}.json', {'type': 'minecraft:crafting_shapeless', 'ingredients': [{'item': rid(i)} for i in ingredients],
                                    'result': {'item': rid(result), 'count': count}})
    RECIPES.append(name)


def cook(result, source, xp=.7):
    for kind, ticks in (('smelting', 200), ('blasting', 100)):
        name = f'{result}_from_{kind}_{source}'
        js(f'{D}/recipes/{name}.json', {'type': 'minecraft:' + kind, 'ingredient': {'item': rid(source)}, 'result': rid(result),
                                        'experience': xp, 'cookingtime': ticks})
        RECIPES.append(name)


I, G, R, Au, Cu, Di = MC + 'iron_ingot', MC + 'glass', MC + 'redstone', MC + 'gold_ingot', MC + 'copper_ingot', MC + 'diamond'
CH, TC, FC, SC, VA, AD, RS, TT = 'chronite_ingot', 'temporal_circuit', 'flux_coil', 'stabilizer_core', 'void_alloy', 'antimatter_dust', 'rift_shard', 'timeline_thread'
cook(CH, 'raw_chronite')
cook(CH, 'chronite_ore', 1)
cook(CH, 'deepslate_chronite_ore', 1)
cook('cooked_raptor_meat', 'raptor_meat', .35)
cook('citadel_bricks', 'ashen_sand', .1)
shapeless('chronite_nugget', [CH], 9)
shaped(CH, ['NNN', 'NNN', 'NNN'], {'N': 'chronite_nugget'}, name='chronite_ingot_from_nuggets')
for blk, part in (('chronite_block', CH), ('void_alloy_block', VA), ('antimatter_block', 'antimatter_cell')):
    shaped(blk, ['XXX', 'XXX', 'XXX'], {'X': part})
    shapeless(part, [blk], 9, name=part + '_from_block')
shaped(TC, ['NRN', 'RCR', 'NRN'], {'N': 'chronite_nugget', 'R': R, 'C': CH}, 2)
shaped(FC, [' C ', 'CIC', ' C '], {'C': Cu, 'I': CH}, 2)
shaped(AD, ['R'], {'R': 'raw_antimatter'}, 3)
shaped(SC, ['ACA', 'CDC', 'ACA'], {'A': AD, 'C': CH, 'D': Di})
shapeless(VA, ['void_scrap', 'void_scrap', 'void_scrap', 'wraith_ash', MC + 'netherite_scrap'], 2)
shapeless(VA, ['void_scrap', 'void_scrap', 'void_scrap', 'maw_essence'], 4, name='void_alloy_from_essence')
shapeless(RS, ['anomaly_residue', 'anomaly_residue', MC + 'amethyst_shard'])
shapeless(TT, ['branch_sap', MC + 'string', 'chronite_nugget'], 3)
shapeless('phase_crystal', [RS, MC + 'ender_pearl', MC + 'quartz'], 2)
shapeless('paradox_pearl', ['phase_crystal', 'stalker_fang', MC + 'ender_eye'])
shapeless('branch_sap', ['verdant_bloom', MC + 'honey_bottle'], 2)
shaped('keeper_thread', ['TTT', 'TPT', 'TTT'], {'T': TT, 'P': 'paradox_pearl'})
shapeless('ration_pack', [MC + 'bread', MC + 'cooked_beef', MC + 'paper'], 3)
shaped('chrono_fruit', [' T ', 'TAT', ' T '], {'T': TT, 'A': MC + 'apple'})

shaped('antimatter_cell', ['IGI', 'GMG', 'IGI'], {'I': I, 'G': G, 'M': 'raw_antimatter'})
shaped('incursion_bomb', ['ITI', 'TCT', 'ITI'], {'I': I, 'T': MC + 'tnt', 'C': 'antimatter_cell'})
shaped('detonator', [' R ', 'IBI', 'IRI'], {'I': I, 'R': R, 'B': MC + 'stone_button'})
shaped('world_cannon', [' O ', 'IDI', 'OBO'], {'I': I, 'O': MC + 'obsidian', 'D': MC + 'diamond_block', 'B': MC + 'iron_block'})
shaped('antimatter_refinery', ['IGI', 'CFC', 'III'], {'I': I, 'G': G, 'C': Cu, 'F': MC + 'blast_furnace'})
shaped('containment_tank', ['IGI', 'G G', 'IGI'], {'I': I, 'G': G})
shaped('terminal', ['GGG', 'GTG', 'III'], {'G': G, 'T': TC, 'I': I})
shaped('timeline_console', ['GPG', 'TCT', 'III'], {'G': G, 'P': 'phase_crystal', 'T': TC, 'C': CH, 'I': I})
shaped('branch_stabilizer', ['CSC', ' C ', 'III'], {'C': CH, 'S': SC, 'I': I})
shaped('checkpoint_gate', ['I I', 'IRI', 'I I'], {'I': I, 'R': R}, 2)
shaped('interrogation_chair', ['P  ', 'PPP', 'I I'], {'P': MC + 'dark_oak_planks', 'I': I})
shaped('transit_pad', ['FFF', 'ITI'], {'F': FC, 'I': I, 'T': TC}, 2)
shaped('conduit', ['I', 'F', 'I'], {'I': I, 'F': FC}, 6)
shaped('hq_panel', ['PI', 'IP'], {'P': MC + 'spruce_planks', 'I': MC + 'iron_nugget'}, 8)
shaped('hq_floor', ['SI', 'IS'], {'S': MC + 'smooth_stone', 'I': MC + 'iron_nugget'}, 8)
shaped('hq_trim', ['GD', 'DG'], {'G': MC + 'gold_nugget', 'D': MC + 'polished_deepslate'}, 8)
shaped('hq_lamp', [' G ', 'GLG', ' G '], {'G': MC + 'gold_nugget', 'L': MC + 'glowstone'}, 2)
shaped('monitor', ['III', 'IGI', 'IRI'], {'I': MC + 'iron_nugget', 'G': G, 'R': R}, 4)
shaped('citadel_tiles', ['BB', 'BB'], {'B': 'citadel_bricks'}, 4)
shaped('citadel_lantern', [' B ', 'BGB', ' B '], {'B': 'citadel_bricks', 'G': MC + 'glowstone'}, 4)
shaped('rift_glass', ['GGG', 'GSG', 'GGG'], {'G': G, 'S': RS}, 8)
shaped('anomaly_crystal', ['AA', 'AA'], {'A': 'anomaly_residue'})
shaped('wreck_plating', ['SS', 'SS'], {'S': 'void_scrap'}, 4)

shaped('salvage_pad', ['IRI', 'RSR', 'ICI'], {'I': I, 'R': R, 'S': 'salvage_core', 'C': Cu})
shaped('temporal_pad', ['GCG', 'IEI', 'IRI'], {'I': Au, 'G': G, 'C': 'antimatter_cell', 'E': MC + 'ender_eye', 'R': R})
shaped('prune_baton', ['  C', ' I ', 'S  '], {'C': 'antimatter_cell', 'I': I, 'S': MC + 'blaze_rod'})
shaped('ship_kit', ['IGI', 'CDC', 'IBI'], {'I': I, 'G': G, 'C': 'antimatter_cell', 'D': Di, 'B': MC + 'blast_furnace'})
shaped('officer_badge', [' A ', 'AIA', ' A '], {'A': Au, 'I': I})
shaped('reset_charge', [' I ', 'RCR', ' I '], {'I': I, 'R': R, 'C': 'antimatter_cell'}, 2)
shaped('temporal_scanner', ['IGI', 'RKR', ' I '], {'I': I, 'G': G, 'R': R, 'K': MC + 'compass'})

shaped('chrono_dial', [' A ', 'AKA', ' T '], {'A': Au, 'K': MC + 'clock', 'T': TC})
shaped('holo_monitor', ['CGC', 'CTC', 'CRC'], {'C': CH, 'G': G, 'T': TC, 'R': R})
shaped('variant_detector', [' E ', 'CTC', ' C '], {'E': MC + 'ender_eye', 'C': CH, 'T': TC})
shaped('branch_pruner', ['  S', ' T ', 'C  '], {'S': RS, 'T': TC, 'C': CH})
shapeless('rift_compass', [MC + 'compass', RS, TC])
shaped('stasis_grenade', [' N ', 'NSN', ' N '], {'N': 'chronite_nugget', 'S': MC + 'snowball'}, 4)
shaped('prune_grenade', [' N ', 'NDN', ' N '], {'N': 'chronite_nugget', 'D': AD}, 2)
shaped('gravity_grenade', [' N ', 'NDN', ' N '], {'N': I, 'D': 'phase_crystal'}, 3)
shaped('time_collar', [' C ', 'C C', ' T '], {'C': CH, 'T': TC}, 2)
shaped('loop_band', [' C ', 'CPC', ' C '], {'C': CH, 'P': 'phase_crystal'})
shaped('timeline_anchor', [' T ', ' C ', 'CCC'], {'T': TT, 'C': CH})
shaped('door_remote', ['CBC', 'CTC', 'CCC'], {'C': CH, 'B': MC + 'stone_button', 'T': TC})
shaped('phase_cloak', ['WPW', 'WWW', 'W W'], {'W': 'wraith_ash', 'P': 'phase_crystal'})
shaped('chrono_grapple', ['CC ', 'CF ', '  I'], {'C': CH, 'F': FC, 'I': I})
shaped('blink_shard', [' P ', 'PEP', ' P '], {'P': 'phase_crystal', 'E': MC + 'ender_pearl'})
shaped('med_injector', ['N', 'G', 'M'], {'N': MC + 'iron_nugget', 'G': G, 'M': MC + 'glistering_melon_slice'}, 2)
shaped('rewind_watch', [' C ', 'TKT', ' C '], {'C': CH, 'T': TT, 'K': MC + 'clock'})
shaped('shield_emitter', ['CFC', 'FSF', 'CFC'], {'C': CH, 'F': FC, 'S': SC})
shaped('incursion_beacon', ['ASA', 'RBR', 'III'], {'A': AD, 'S': SC, 'R': RS, 'B': MC + 'beacon', 'I': I})
shaped('matter_device', ['VKV', 'SPS', 'VKV'], {'V': VA, 'K': 'keeper_thread', 'S': SC, 'P': 'paradox_pearl'})
shaped('nexus_capacitor', ['FRF', 'RTR', 'FRF'], {'F': FC, 'R': RS, 'T': TC})

for tier, m in (('chronite', CH), ('voidforged', VA)):
    k = {'X': m, 'S': MC + 'stick' if tier == 'chronite' else MC + 'blaze_rod'}
    for suffix, pattern in (('sword', ['X', 'X', 'S']), ('pickaxe', ['XXX', ' S ', ' S ']), ('axe', ['XX', 'XS', ' S']),
                            ('shovel', ['X', 'S', 'S']), ('hoe', ['XX', ' S', ' S'])):
        shaped(f'{tier}_{suffix}', pattern, {c: k[c] for c in ''.join(pattern) if c != ' '})
for name, m in (('variance', 'agent_insignia'), ('chronite', CH), ('voidforged', VA), ('antimatter', SC)):
    for piece, pattern in zip(ARMORS[name][2], (['XXX', 'X X'], ['X X', 'XXX', 'XXX'], ['XXX', 'X X', 'X X'], ['X X', 'X X'])):
        shaped(piece, pattern, {'X': m})
shaped('chrono_staff', ['  G', ' T ', 'S  '], {'G': 'golem_core', 'T': TT, 'S': MC + 'blaze_rod'})
shaped('pulse_carbine', ['CCF', ' TI', '  I'], {'C': CH, 'F': FC, 'T': 'drone_chip', 'I': I})
shaped('void_blade', [' V ', 'VMV', ' S '], {'V': VA, 'M': 'maw_essence', 'S': MC + 'blaze_rod'})
shaped('entropy_edge', [' R ', ' R ', 'VSV'], {'R': RS, 'V': VA, 'S': MC + 'netherite_scrap'})

# ---------------------------------------------------------------- loot
def entry(name, weight=1, low=1, high=1):
    e = {'type': 'minecraft:item', 'name': rid(name), 'weight': weight}
    if high > 1:
        e['functions'] = [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': low, 'max': high}}]
    return e


def block_loot(name, drop, low=1, high=1):
    js(f'{D}/loot_tables/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [entry(drop, 1, low, high)],
                                               'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


ORE_DROPS = {'antimatter_ore': ('raw_antimatter', 1, 1), 'chronite_ore': ('raw_chronite', 1, 2), 'deepslate_chronite_ore': ('raw_chronite', 1, 2),
             'verdant_bloom_ore': ('verdant_bloom', 1, 3), 'ember_iron_ore': ('ember_iron', 1, 2), 'rime_crystal_ore': ('rime_crystal', 1, 3)}
for n in BLOCKS:
    if n != 'keeper_statue':
        block_loot(n, *ORE_DROPS.get(n, (n,)))


def chest_loot(name, rolls, entries):
    js(f'{D}/loot_tables/chests/{name}.json', {'type': 'minecraft:chest', 'pools': [{'rolls': rolls, 'entries': [entry(*e) for e in entries]}]})


chest_loot('armory', 6, [('prune_baton', 2), ('temporal_pad', 2), ('antimatter_cell', 3), ('officer_badge', 3), ('reset_charge', 3, 1, 3),
                         ('chrono_dial', 1), ('pulse_carbine', 1), ('variance_cap', 1), ('variance_jacket', 1), ('temporal_circuit', 4, 1, 3),
                         ('holo_monitor', 1), ('branch_pruner', 1), ('agent_insignia', 3, 1, 2), (MC + 'iron_ingot', 6, 2, 6), ('ration_pack', 5, 1, 4)])
chest_loot('outpost', 6, [(MC + 'emerald', 6, 1, 4), (MC + 'iron_ingot', 6, 1, 5), ('raw_antimatter', 3), ('raw_chronite', 6, 2, 5),
                          ('branch_sap', 3, 1, 3), ('phase_crystal', 2), (MC + 'golden_apple', 1), ('med_injector', 2), (MC + 'diamond', 2, 1, 2)])
chest_loot('wreck', 7, [('salvage_core', 4), ('raw_antimatter', 3, 1, 2), ('void_scrap', 6, 1, 4), ('flux_coil', 3, 1, 3), ('drone_chip', 2),
                        (MC + 'redstone', 6, 2, 8), (MC + 'copper_ingot', 5, 2, 6), ('ration_pack', 4, 1, 3), (MC + 'netherite_scrap', 1)])

DROPS = {'variant': [('variant_token', 1, 1)], 'keeper': [('world_heart', 1, 1)], 'agent': [('agent_insignia', 0, 1)],
         'null_maw': [('maw_essence', 3, 6)], 'hunter': [('agent_insignia', 1, 2), ('temporal_circuit', 0, 1)],
         'enforcer': [('agent_insignia', 1, 3), ('flux_coil', 0, 2)], 'judge': [('stabilizer_core', 1, 2), ('paradox_pearl', 1, 1)],
         'clerk': [(MC + 'paper', 0, 3)], 'scavenger': [('void_scrap', 1, 3)], 'revenant': [('variant_token', 1, 1), ('anomaly_residue', 0, 2)],
         'rift_stalker': [('stalker_fang', 1, 2), ('rift_shard', 0, 2)], 'void_wraith': [('wraith_ash', 1, 3)],
         'surveillance_drone': [('drone_chip', 1, 2)], 'anomaly': [('anomaly_residue', 1, 3), ('timeline_thread', 0, 2)],
         'primal_raptor': [('raptor_meat', 1, 2), ('raptor_claw', 0, 2)], 'temporal_hound': [('phase_crystal', 0, 1)],
         'brontoth': [('raptor_meat', 4, 8), (MC + 'leather', 2, 6)], 'chrono_golem': [('golem_core', 1, 1), ('chronite_ingot', 2, 5)],
         'citadel_warden': [('keeper_thread', 1, 1), ('golem_core', 2, 3), ('void_alloy', 3, 6)]}
for mob, drops in DROPS.items():
    pools = []
    for item, low, high in drops:
        e = {'type': 'minecraft:item', 'name': rid(item), 'functions': [
            {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': low, 'max': high}}]}
        pools.append({'rolls': 1, 'entries': [e]})
    js(f'{D}/loot_tables/entities/{mob}.json', {'type': 'minecraft:entity', 'pools': pools})


def tag(p, values):
    js(f'{ROOT}/data/{p}.json', {'replace': False, 'values': values})


tag('minecraft/tags/blocks/mineable/pickaxe', [rid(b) for b in BLOCKS if b not in ('ashen_sand', 'keeper_statue')])
tag('minecraft/tags/blocks/mineable/shovel', [rid('ashen_sand')])
tag('minecraft/tags/blocks/needs_iron_tool', [rid(b) for b in ('antimatter_ore', 'chronite_ore', 'deepslate_chronite_ore', 'void_alloy_block')])
tag('forge/tags/blocks/ores', [rid(b) for b in ORE_DROPS])

# ---------------------------------------------------------------- world generation
def configured(name, kind, config):
    js(f'{D}/worldgen/configured_feature/{name}.json', {'type': kind, 'config': config})


def ore(name, blocks, size, count, lo, hi):
    configured(name, 'minecraft:ore', {'size': size, 'discard_chance_on_air_exposure': 0.2, 'targets': [
        {'target': {'predicate_type': 'minecraft:tag_match', 'tag': tg}, 'state': {'Name': rid(b)}} for tg, b in blocks]})
    js(f'{D}/worldgen/placed_feature/{name}.json', {'feature': rid(name), 'placement': [
        {'type': 'minecraft:count', 'count': count}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:trapezoid', 'min_inclusive': {'absolute': lo}, 'max_inclusive': {'absolute': hi}}},
        {'type': 'minecraft:biome'}]})


ST, DS = 'minecraft:stone_ore_replaceables', 'minecraft:deepslate_ore_replaceables'
ore('antimatter_ore', [(ST, 'antimatter_ore'), (DS, 'antimatter_ore')], 4, 3, -64, 16)
ore('chronite_ore', [(ST, 'chronite_ore'), (DS, 'deepslate_chronite_ore')], 7, 10, -48, 72)


def modifier(name, biomes, feature, step):
    js(f'{D}/forge/biome_modifier/{name}.json', {'type': 'forge:add_features', 'biomes': biomes, 'features': rid(feature), 'step': step})


modifier('antimatter_ore', '#minecraft:is_overworld', 'antimatter_ore', 'underground_ores')
modifier('chronite_ore', '#minecraft:is_overworld', 'chronite_ore', 'underground_ores')

EARTHS = {'verdant_204': ('large_biomes', ['jungle', 'mangrove_swamp', 'mushroom_fields', 'flower_forest']),
          'ashen_731': ('amplified', ['badlands', 'eroded_badlands', 'desert', 'savanna_plateau']),
          'frost_958': ('overworld', ['ice_spikes', 'snowy_taiga', 'frozen_peaks', 'snowy_plains']),
          'primordial': ('large_biomes', ['jungle', 'bamboo_jungle', 'swamp', 'old_growth_pine_taiga', 'savanna']),
          'branch': ('amplified', ['dark_forest', 'crimson_forest', 'deep_dark', 'badlands', 'ice_spikes']),
          'patchwork': ('large_biomes', ['plains', 'ice_spikes', 'badlands', 'jungle', 'mushroom_fields', 'cherry_grove', 'desert', 'dark_forest'])}
configured('outpost', 'incursion:outpost', {})
js(f'{D}/worldgen/placed_feature/outpost.json', {'feature': 'incursion:outpost', 'placement': []})
modifier('outpost', sorted({'minecraft:' + b for n, (_, bs) in EARTHS.items() if n not in ('branch', 'patchwork') for b in bs}),
         'outpost', 'surface_structures')


def dim_type(name, ambient, skylight, fixed=None, effects='minecraft:the_end'):
    o = {'ultrawarm': False, 'natural': False, 'coordinate_scale': 1.0, 'has_skylight': skylight, 'has_ceiling': False,
         'ambient_light': ambient, 'monster_spawn_light_level': 0, 'monster_spawn_block_light_limit': 0, 'piglin_safe': False,
         'bed_works': False, 'respawn_anchor_works': False, 'has_raids': False, 'logical_height': 384, 'min_y': -64,
         'height': 384, 'infiniburn': '#minecraft:infiniburn_overworld', 'effects': effects}
    if fixed is not None:
        o['fixed_time'] = fixed
    js(f'{D}/dimension_type/{name}.json', o)


for n, (settings, biomes) in EARTHS.items():
    kind = 'minecraft:overworld'
    if n == 'branch':
        dim_type(n, .25, True, 18000, 'minecraft:overworld')
        kind = rid(n)
    js(f'{D}/dimension/{n}.json', {'type': kind, 'generator': {'type': 'minecraft:noise', 'settings': 'minecraft:' + settings,
       'biome_source': {'type': 'minecraft:checkerboard', 'scale': 3, 'biomes': ['minecraft:' + b for b in biomes]}}})


def void_world(dimension, module, feature, sky, fog, ambient, fixed, effects='minecraft:the_end', floor=False):
    configured(module, 'incursion:' + feature, {})
    js(f'{D}/worldgen/placed_feature/{module}.json', {'feature': rid(module), 'placement': []})
    js(f'{D}/worldgen/biome/{dimension}.json', {'has_precipitation': False, 'temperature': 0.8, 'downfall': 0.0,
       'effects': {'sky_color': sky, 'fog_color': fog, 'water_color': 4159204, 'water_fog_color': 329011},
       'carvers': {}, 'features': [[rid(module)]], 'spawners': {}, 'spawn_costs': {}})
    dim_type(dimension, ambient, True, fixed, effects)
    js(f'{D}/dimension/{dimension}.json', {'type': rid(dimension), 'generator': {'type': 'minecraft:flat', 'settings': {
        'biome': rid(dimension), 'features': True, 'lakes': False, 'structure_overrides': [],
        'layers': [{'block': 'minecraft:bedrock', 'height': 1}] if floor else []}}})


void_world('headquarters', 'hq_module', 'headquarters', 0x2a1c12, 0x3a2a1c, .45, 6000, 'minecraft:overworld')
void_world('hollow', 'hollow_ruins', 'ruins', 0x5b4a68, 0x6b5468, .25, 12800, floor=True)
void_world('space', 'space_module', 'space', 0x000008, 0x04020c, .35, 18000)
void_world('times_end', 'end_module', 'times_end', 0x12062e, 0x1a0c3a, .4, 18000)

# ---------------------------------------------------------------- advancements
def adv(name, parent, icon_item, heading, text, criteria, frame='task'):
    o = {'display': {'icon': {'item': rid(icon_item)}, 'title': {'text': heading}, 'description': {'text': text}, 'frame': frame,
                     'show_toast': True, 'announce_to_chat': name != 'root'}, 'criteria': criteria}
    if parent:
        o['parent'] = rid(parent)
    else:
        o['display']['background'] = 'incursion:textures/block/citadel_bricks.png'
    js(f'{D}/advancements/{name}.json', o)


def has(*items):
    return {'done': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': [rid(i) for i in items]}]}}}


def visit(dimension):
    return {'done': {'trigger': 'minecraft:changed_dimension', 'conditions': {'to': rid(dimension)}}}


def kill(mob):
    return {'done': {'trigger': 'minecraft:player_killed_entity', 'conditions': {'entity': {'type': rid(mob)}}}}


STORY = {'done': {'trigger': 'minecraft:impossible'}}
adv('root', None, 'incursion_bomb', 'Incursion Protocol', 'Universes are on a collision course', {'done': {'trigger': 'minecraft:tick'}})
for row in (
        ('chronite', 'root', 'chronite_ingot', 'Time in a Bar', 'Refine chronite', has(CH)),
        ('circuit', 'chronite', 'temporal_circuit', 'Temporal Engineering', 'Build a temporal circuit', has(TC)),
        ('antimatter', 'root', 'raw_antimatter', 'Handle With Care', 'Mine antimatter', has('raw_antimatter')),
        ('cannon', 'antimatter', 'world_cannon', 'Heavy Artillery', 'Build a World Cannon', has('world_cannon')),
        ('pad', 'circuit', 'temporal_pad', 'Door to Anywhere', 'Get a Temporal Pad', has('temporal_pad', 'salvage_pad')),
        ('headquarters', 'pad', 'hq_panel', 'Paperwork', 'Reach agency headquarters', visit('headquarters')),
        ('hollow', 'root', 'void_scrap', 'Pruned', 'Arrive in the Hollow', visit('hollow')),
        ('space', 'root', 'ship_kit', 'Escape Velocity', 'Fly into space', visit('space')),
        ('verdant', 'pad', 'verdant_bloom', 'Greener Grass', 'Visit Verdant-204', visit('verdant_204')),
        ('ashen', 'pad', 'ember_iron', 'Scorched', 'Visit Ashen-731', visit('ashen_731')),
        ('frost', 'pad', 'rime_crystal', 'Cold Open', 'Visit Frost-958', visit('frost_958')),
        ('primordial', 'pad', 'raptor_claw', 'Before History', 'Travel to the Primordial Age', visit('primordial')),
        ('timesend', 'hollow', 'world_heart', 'The End of Time', 'Stand before the tree', visit('times_end')),
        ('branchwalk', 'nexus', 'holo_monitor', 'Off the Line', 'Step inside a branch', visit('branch')),
        ('maw', 'hollow', 'maw_essence', 'Through the Storm', 'Destroy a Null Maw', kill('null_maw')),
        ('golem', 'root', 'golem_core', 'Clockwork Titan', 'Fell a Chrono Golem', kill('chrono_golem')),
        ('judge', 'headquarters', 'stabilizer_core', 'Overruled', 'Defeat a Judge', kill('judge')),
        ('warden', 'timesend', 'keeper_thread', 'Last Door', 'Defeat the Citadel Warden', kill('citadel_warden')),
        ('voidforged', 'hollow', 'voidforged_chestplate', 'Void Smith', 'Forge voidforged armour', has('voidforged_chestplate')),
        ('antiarmor', 'antimatter', 'antimatter_chestplate', 'Walking Reactor', 'Wear the unwearable', has('antimatter_chestplate'))):
    adv(*row)
for name, parent, icon_item, heading, text in (
        ('nexus', 'root', 'rift_shard', 'Nexus Event', 'Split a branch off the sacred line'),
        ('pruner', 'nexus', 'branch_pruner', 'Gardener', 'Prune a branch'),
        ('repelled', 'cannon', 'antimatter_cell', 'Not Today', 'Repel an incursion'),
        ('destroyer', 'antimatter', 'detonator', 'One of Us', 'Destroy a universe to save your own'),
        ('betrayer', 'timesend', 'keeper_statue', 'What Have You Done', 'Strike down the Keeper'),
        ('restored', 'betrayer', 'world_heart', 'Forgiven', 'Return the World Heart'),
        ('patchwork', 'destroyer', 'matter_device', 'Patchwork World', 'Make one world from two')):
    adv(name, parent, icon_item, heading, text, STORY, 'challenge' if name in ('restored', 'patchwork', 'repelled') else 'task')

# ---------------------------------------------------------------- names
for n in ITEMS:
    LANG[('block' if n in BLOCKS else 'item') + '.incursion.' + n] = title(n)
LANG.update({'item.incursion.temporal_pad': 'Temporal Pad', 'item.incursion.pulse_bolt': 'Pulse Cell'})
for n in list(BEASTS) + ['agent', 'variant', 'keeper', 'null_maw', 'ship', 'time_portal', 'energy_beam', 'thrown_charge']:
    LANG['entity.incursion.' + n] = 'Variance Agent' if n == 'agent' else title(n)
js(A + '/lang/en_us.json', LANG)

# every registered name must have an item model
missing = [n for n in MATERIALS + DEVICES + list(CORE_ART) if not os.path.exists(f'{A}/models/item/{n}.json')]
assert not missing, missing
size = sum(os.path.getsize(os.path.join(d, f)) for d, _, fs in os.walk(ROOT) for f in fs)
print(f'assets ok: {len(ITEMS)} items, {len(BLOCKS)} blocks, {len(RECIPES)} recipes, {len(BEASTS) + 4} creatures, {size / 1e6:.1f} MB')
