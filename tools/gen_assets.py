"""Generates every texture, model, sound and data file for the mod."""
import json, os, subprocess, wave
import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), 'src', 'main', 'resources')
A = ROOT + '/assets/incursion'
D = ROOT + '/data/incursion'
rng = np.random.default_rng(616)

def path(p):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p

def js(p, obj):
    with open(path(p), 'w') as f:
        json.dump(obj, f, indent=2)

def noise(size, cells):
    img = Image.fromarray((rng.random((cells, cells)) * 255).astype(np.uint8))
    return np.asarray(img.resize((size, size), Image.BICUBIC), float) / 255

def fractal(size):
    return sum(noise(size, c) * w for c, w in ((5, .5), (11, .25), (23, .15), (61, .1)))

def save(arr, p):
    Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), 'RGBA').save(path(p))

def rgba(h, w, color):
    a = np.zeros((h, w, 4)); a[..., :3] = color; a[..., 3] = 255
    return a

# ---------- planets ----------
def planet(name, sea, land, glow, level):
    n = 256
    y, x = np.mgrid[0:n, 0:n]
    nx, ny = (x - 127.5) / 110, (y - 127.5) / 110
    r = np.hypot(nx, ny)
    z = np.sqrt(np.clip(1 - r * r, 0, 1))
    terrain, cloud = fractal(n), fractal(n)
    col = np.where((terrain > level)[..., None], np.array(land, float), np.array(sea, float))
    col = col * (0.75 + terrain[..., None] * 0.5)
    c = np.clip((cloud - 0.55) * 4, 0, 1)[..., None]
    col = col * (1 - c) + 235 * c
    light = np.clip(-0.5 * nx - 0.45 * ny + 0.75 * z, 0.08, 1)[..., None]
    out = np.zeros((n, n, 4))
    out[..., :3] = col * light + np.array(glow) * (np.clip(r, 0, 1) ** 6)[..., None]
    out[..., 3] = 255
    halo = r > 1
    out[halo, :3] = glow
    out[halo, 3] = np.clip(1 - (r[halo] - 1) / 0.15, 0, 1) * 190
    save(out, f'{A}/textures/gui/planet_{name}.png')

planet('prime', (30, 80, 190), (70, 150, 60), (110, 180, 255), .52)
planet('verdant_204', (20, 110, 110), (60, 190, 70), (120, 255, 150), .45)
planet('ashen_731', (60, 35, 30), (170, 80, 35), (255, 130, 50), .48)
planet('frost_958', (70, 130, 190), (220, 240, 255), (160, 230, 255), .5)

# ---------- reality cracks ----------
img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
d = ImageDraw.Draw(img)
def crack(x, y, angle, length, width):
    for i in range(length):
        angle += rng.normal(0, .45)
        nx, ny = x + np.cos(angle) * 8, y + np.sin(angle) * 8
        d.line([(x, y), (nx, ny)], fill=(150, 50, 255, 150), width=width + 2)
        d.line([(x, y), (nx, ny)], fill=(255, 225, 245, 255), width=max(1, width - 1))
        x, y = nx, ny
        if width > 1 and rng.random() < .18:
            crack(x, y, angle + rng.choice([-1, 1]) * .9, (length - i) // 2, width - 1)
for sx, sy, ang in ((0, 0, .8), (256, 30, 2.7), (10, 256, -.9), (256, 230, 3.7)):
    crack(sx, sy, ang, 14, 3)
img.save(path(A + '/textures/gui/cracks.png'))

# ---------- block textures (32px) ----------
def metal(base):
    a = rgba(32, 32, base)
    a[..., :3] += ((noise(32, 16) - .5) * 30)[..., None]
    for i in (0, 16):
        a[i, :, :3] *= 1.45; a[:, i, :3] *= 1.3
        a[i + 15, :, :3] *= .55; a[:, i + 15, :3] *= .65
    for px in (3, 12, 19, 28):
        for py in (3, 12, 19, 28):
            a[py, px, :3] = 190
    return a

save(metal((58, 62, 78)), A + '/textures/block/dark_alloy.png')
save(metal((150, 156, 172)), A + '/textures/block/light_alloy.png')
h = metal((45, 42, 48))
yy, xx = np.mgrid[0:32, 0:32]
h[((xx + yy) // 5) % 2 == 0, :3] = (225, 175, 30)
save(h, A + '/textures/block/hazard.png')

def animated(name, color, frames=8, frametime=2):
    strips = []
    yy, xx = np.mgrid[0:32, 0:32]
    base = noise(32, 8)
    for f in range(frames):
        wavev = .5 + .5 * np.sin((yy + xx * .3) / 32 * 4 * np.pi - f / frames * 2 * np.pi)
        a = rgba(32, 32, color)
        a[..., :3] = a[..., :3] * (.45 + .55 * wavev[..., None]) + (wavev ** 4 * base * 190)[..., None]
        strips.append(a)
    save(np.vstack(strips), f'{A}/textures/block/{name}.png')
    js(f'{A}/textures/block/{name}.png.mcmeta', {'animation': {'frametime': frametime, 'interpolate': True}})

animated('core_red', (255, 40, 70))
animated('core_cyan', (50, 225, 255))
animated('core_off', (70, 60, 90), frametime=8)

ore = rgba(32, 32, (72, 72, 80))
ore[..., :3] += ((noise(32, 10) - .5) * 45)[..., None]
for cx, cy in ((7, 8), (22, 6), (15, 18), (6, 25), (25, 23)):
    yy, xx = np.mgrid[0:32, 0:32]
    m = np.abs(xx - cx) + np.abs(yy - cy)
    ore[m <= 4, :3] = (90, 30, 140)
    ore[m <= 2, :3] = (200, 110, 255)
    ore[m == 0, :3] = (255, 240, 255)
save(ore, A + '/textures/block/antimatter_ore.png')

# ---------- item textures ----------
def item(name, draw):
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    draw(ImageDraw.Draw(im))
    im.save(path(f'{A}/textures/item/{name}.png'))

def raw(d):
    d.polygon([(16, 3), (26, 12), (22, 27), (9, 25), (5, 13)], fill=(120, 45, 190), outline=(40, 10, 70))
    d.polygon([(16, 3), (18, 15), (5, 13)], fill=(190, 110, 255))
    d.polygon([(18, 15), (26, 12), (22, 27)], fill=(90, 30, 150))
    d.point([(14, 9), (15, 9), (14, 10)], fill=(255, 255, 255))
def cell(d):
    d.rectangle([11, 3, 20, 6], fill=(170, 176, 195), outline=(40, 40, 55))
    d.rectangle([9, 7, 22, 25], fill=(45, 20, 80), outline=(40, 40, 55))
    d.ellipse([11, 10, 20, 22], fill=(180, 80, 255))
    d.ellipse([13, 13, 18, 19], fill=(240, 210, 255))
    d.rectangle([11, 26, 20, 29], fill=(170, 176, 195), outline=(40, 40, 55))
def det(d):
    d.line([(21, 11), (26, 2)], fill=(180, 180, 190), width=2)
    d.rounded_rectangle([8, 10, 23, 29], 3, fill=(55, 58, 72), outline=(15, 15, 22))
    d.ellipse([11, 13, 20, 22], fill=(225, 35, 55), outline=(255, 150, 160))
    d.rectangle([11, 24, 20, 26], fill=(70, 240, 130))
def jumper(d):
    d.rounded_rectangle([5, 7, 26, 27], 5, fill=(70, 75, 95), outline=(20, 20, 30))
    d.ellipse([8, 9, 23, 24], fill=(15, 40, 70), outline=(70, 230, 255), width=2)
    d.arc([11, 12, 20, 21], 20, 290, fill=(190, 120, 255), width=2)
    d.point([(15, 16), (16, 16), (15, 17), (16, 17)], fill=(255, 255, 255))
    d.rectangle([13, 3, 18, 6], fill=(225, 175, 30))
for n, f in (('raw_antimatter', raw), ('antimatter_cell', cell), ('detonator', det), ('rift_jumper', jumper)):
    item(n, f)
    js(f'{A}/models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'incursion:item/{n}'}})
    js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'incursion:item/{n}'}})

# ---------- 3D block models ----------
def box(fr, to, tex, glow=False, rot=None):
    e = {'from': fr, 'to': to, 'faces': {
        f: {'texture': '#' + tex, 'uv': [0, 0, 16, 16]} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if glow:
        e['light_emission'] = 15
    if rot:
        e['rotation'] = rot
    return e

def model(name, core, elements, display=None):
    m = {'textures': {'particle': 'incursion:block/dark_alloy', 'dark': 'incursion:block/dark_alloy',
                      'light': 'incursion:block/light_alloy', 'haz': 'incursion:block/hazard',
                      'core': 'incursion:block/' + core},
         'elements': elements}
    if display:
        m['display'] = display
    js(f'{A}/models/block/{name}.json', m)

def bomb():
    els = [box([2, 0, 2], [14, 2, 14], 'haz'), box([5, 2, 5], [11, 12, 11], 'core', True),
           box([4, 12, 4], [12, 14, 12], 'dark'), box([6, 14, 6], [10, 15, 10], 'light'),
           box([7.5, 15, 7.5], [8.5, 19, 8.5], 'light'), box([7, 19, 7], [9, 21, 9], 'core', True)]
    for x in (3, 11):
        for z in (3, 11):
            els.append(box([x, 2, z], [x + 2, 12, z + 2], 'dark'))
    for y in (4, 9):
        els += [box([3, y, 4], [4, y + 1, 12], 'light'), box([12, y, 4], [13, y + 1, 12], 'light'),
                box([4, y, 3], [12, y + 1, 4], 'light'), box([4, y, 12], [12, y + 1, 13], 'light')]
    return els

model('incursion_bomb', 'core_off', bomb())
model('incursion_bomb_armed', 'core_red', bomb())
js(f'{A}/blockstates/incursion_bomb.json', {'variants': {
    'lit=false': {'model': 'incursion:block/incursion_bomb'},
    'lit=true': {'model': 'incursion:block/incursion_bomb_armed'}}})

def cannon(charge):
    core = 'core_cyan'
    els = [box([-8, 0, -8], [24, 3, 24], 'dark'), box([-6, 3, -6], [22, 4, 22], 'haz'),
           box([-2, 4, -2], [18, 9, 18], 'light'), box([1, 9, 1], [15, 14, 15], 'dark'),
           box([4, 14, 4], [12, 30, 12], 'dark'), box([6, 30, 6], [10, 32, 10], core, charge == 4)]
    for y in (17, 22, 27):
        els.append(box([2, y, 2], [14, y + 2, 14], 'light'))
    for x, z in ((-7, -7), (19, -7), (-7, 19), (19, 19)):
        els += [box([x, 3, z], [x + 4, 12, z + 4], 'dark'), box([x + 1, 12, z + 1], [x + 3, 14, z + 3], 'light')]
    # one lamp per loaded cell, on the four sides of the turret
    lamps = ([[6, 10, 0], [10, 13, 1]], [[15, 10, 6], [16, 13, 10]],
             [[6, 10, 15], [10, 13, 16]], [[0, 10, 6], [1, 13, 10]])
    for i, (fr, to) in enumerate(lamps):
        els.append(box(fr, to, core if i < charge else 'dark', i < charge))
    return els

gui = {'gui': {'rotation': [30, 225, 0], 'translation': [0, -2, 0], 'scale': [.36, .36, .36]},
       'ground': {'translation': [0, 2, 0], 'scale': [.2, .2, .2]},
       'thirdperson_righthand': {'rotation': [75, 45, 0], 'scale': [.2, .2, .2]},
       'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [.2, .2, .2]}}
for c in range(5):
    model(f'world_cannon_{c}', 'core_cyan', cannon(c), gui)
js(f'{A}/blockstates/world_cannon.json', {'variants': {
    f'charge={c}': {'model': f'incursion:block/world_cannon_{c}'} for c in range(5)}})

js(f'{A}/models/block/antimatter_ore.json', {'parent': 'minecraft:block/cube_all',
                                             'textures': {'all': 'incursion:block/antimatter_ore'}})
js(f'{A}/blockstates/antimatter_ore.json', {'variants': {'': {'model': 'incursion:block/antimatter_ore'}}})
for n, m in (('antimatter_ore', 'antimatter_ore'), ('incursion_bomb', 'incursion_bomb'), ('world_cannon', 'world_cannon_4')):
    js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'incursion:block/{m}'}})

js(A + '/lang/en_us.json', {
    'itemGroup.incursion': 'Incursion Protocol',
    'block.incursion.antimatter_ore': 'Antimatter Ore', 'block.incursion.incursion_bomb': 'Incursion Bomb',
    'block.incursion.world_cannon': 'World Cannon', 'item.incursion.raw_antimatter': 'Raw Antimatter',
    'item.incursion.antimatter_cell': 'Antimatter Cell', 'item.incursion.detonator': 'Remote Detonator',
    'item.incursion.rift_jumper': 'Rift Jumper'})

# ---------- sounds ----------
SR = 44100
def t(sec): return np.arange(int(SR * sec)) / SR
def sweep(f0, f1, sec):
    f = np.linspace(f0, f1, int(SR * sec))
    return np.sin(2 * np.pi * np.cumsum(f) / SR)
def low_noise(sec, k):
    x = np.convolve(rng.normal(0, 1, int(SR * sec)), np.ones(k) / k, 'same')
    return x / np.abs(x).max()

s = {}
x = t(3)
s['alarm'] = np.sin(2 * np.pi * np.cumsum(520 + 180 * np.sign(np.sin(2 * np.pi * 1.5 * x))) / SR) * .6 + .2 * np.sin(2 * np.pi * 130 * x)
x = t(5)
s['rumble'] = (low_noise(5, 300) * .8 + .4 * np.sin(2 * np.pi * 34 * x)) * np.sin(np.pi * x / 5)
x = t(1.2)
s['jump'] = (sweep(150, 1800, 1.2) * .5 + sweep(230, 2400, 1.2) * .3 + low_noise(1.2, 12) * .3) * np.sin(np.pi * x / 1.2)
x = t(1.4)
s['charge'] = (sweep(90, 700, 1.4) + .4 * sweep(180, 1400, 1.4)) * (x / 1.4) * np.minimum(1, (1.4 - x) * 8)
x = t(3.5)
s['cannon_fire'] = sweep(900, 40, 3.5) * np.exp(-x) + low_noise(3.5, 40) * np.exp(-x * 1.6)
x = t(6)
s['collapse'] = (low_noise(6, 120) + sweep(80, 22, 6)) * np.exp(-x * .55) + low_noise(6, 4) * np.exp(-x * 6)

events = {}
for name, data in s.items():
    data = data / np.abs(data).max() * .85
    fade = np.minimum(1, np.minimum(np.arange(len(data)), np.arange(len(data))[::-1]) / 400)
    with wave.open('/tmp/s.wav', 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((data * fade * 32767).astype(np.int16).tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', '/tmp/s.wav', '-c:a', 'libvorbis', '-q:a', '5',
                    path(f'{A}/sounds/{name}.ogg')], check=True)
    events[name] = {'sounds': [f'incursion:{name}']}
js(A + '/sounds.json', events)

# ---------- recipes, loot, tags ----------
def shaped(name, pattern, key, count=1):
    js(f'{D}/recipe/{name}.json', {'type': 'minecraft:crafting_shaped', 'pattern': pattern, 'key': key,
                                   'result': {'id': 'incursion:' + name, 'count': count}})
I, R, G = 'minecraft:iron_ingot', 'minecraft:redstone', 'minecraft:glass'
M, C = 'incursion:raw_antimatter', 'incursion:antimatter_cell'
shaped('antimatter_cell', ['IGI', 'GMG', 'IGI'], {'I': I, 'G': G, 'M': M})
shaped('incursion_bomb', ['ITI', 'TCT', 'ITI'], {'I': I, 'T': 'minecraft:tnt', 'C': C})
shaped('detonator', [' R ', 'IBI', 'IRI'], {'I': I, 'R': R, 'B': 'minecraft:stone_button'})
shaped('rift_jumper', ['ICI', 'DED', 'IRI'], {'I': I, 'C': 'minecraft:copper_ingot', 'D': 'minecraft:diamond', 'E': 'minecraft:ender_pearl', 'R': R})
shaped('world_cannon', [' O ', 'IDI', 'OBO'], {'I': I, 'O': 'minecraft:obsidian', 'D': 'minecraft:diamond_block', 'B': 'minecraft:iron_block'})

def self_drop(n):
    js(f'{D}/loot_table/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1,
        'entries': [{'type': 'minecraft:item', 'name': 'incursion:' + n}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
self_drop('incursion_bomb'); self_drop('world_cannon')
js(f'{D}/loot_table/blocks/antimatter_ore.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1,
    'entries': [{'type': 'minecraft:item', 'name': M}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
js(ROOT + '/data/minecraft/tags/block/mineable/pickaxe.json', {'values': ['incursion:antimatter_ore', 'incursion:incursion_bomb', 'incursion:world_cannon']})
js(ROOT + '/data/minecraft/tags/block/needs_iron_tool.json', {'values': ['incursion:antimatter_ore']})

# ---------- ore generation ----------
js(D + '/worldgen/configured_feature/antimatter_ore.json', {'type': 'minecraft:ore', 'config': {
    'size': 4, 'discard_chance_on_air_exposure': 0.3, 'targets': [
        {'target': {'predicate_type': 'minecraft:tag_match', 'tag': tag}, 'state': {'Name': 'incursion:antimatter_ore'}}
        for tag in ('minecraft:stone_ore_replaceables', 'minecraft:deepslate_ore_replaceables')]}})
js(D + '/worldgen/placed_feature/antimatter_ore.json', {'feature': 'incursion:antimatter_ore', 'placement': [
    {'type': 'minecraft:count', 'count': 3}, {'type': 'minecraft:in_square'},
    {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:trapezoid',
        'min_inclusive': {'absolute': -64}, 'max_inclusive': {'absolute': 16}}},
    {'type': 'minecraft:biome'}]})

# ---------- alternate Earths ----------
def earth(name, settings, biomes):
    js(f'{D}/dimension/{name}.json', {'type': 'minecraft:overworld', 'generator': {
        'type': 'minecraft:noise', 'settings': 'minecraft:' + settings,
        'biome_source': {'type': 'minecraft:checkerboard', 'scale': 4,
                         'biomes': ['minecraft:' + b for b in biomes]}}})
earth('verdant_204', 'large_biomes', ['jungle', 'mangrove_swamp', 'mushroom_fields', 'flower_forest'])
earth('ashen_731', 'amplified', ['badlands', 'eroded_badlands', 'desert', 'savanna_plateau'])
earth('frost_958', 'overworld', ['ice_spikes', 'snowy_taiga', 'frozen_peaks', 'snowy_plains'])


# ---------- headquarters blocks ----------
def panel(base, seam, rivet=False):
    a = rgba(32, 32, base)
    a[..., :3] += ((noise(32, 14) - .5) * 14)[..., None]
    a[0, :, :3] = a[:, 0, :3] = seam
    a[1, 1:, :3] *= 1.18; a[31, :, :3] *= .75; a[1:, 31, :3] *= .8
    if rivet:
        for px in (4, 27):
            for py in (4, 27):
                a[py:py+2, px:px+2, :3] = (205, 165, 90)
    return a
wood = panel((126, 82, 48), (60, 36, 20), True)
wood[..., :3] += (np.sin(np.arange(32) * .9 + noise(32, 4) * 5) * 10)[..., None]
save(wood, A + '/textures/block/hq_panel.png')
tile = panel((168, 140, 104), (92, 72, 52))
tile[2:16, 2:16, :3] *= .86; tile[16:30, 16:30, :3] *= .86
save(tile, A + '/textures/block/hq_floor.png')
trim = panel((62, 48, 40), (28, 20, 16))
trim[14:18, :, :3] = (196, 140, 62); trim[15, :, :3] = (244, 196, 110)
save(trim, A + '/textures/block/hq_trim.png')
lamp = panel((255, 190, 90), (100, 70, 35))
yy, xx = np.mgrid[0:32, 0:32]
lamp[..., :3] += (np.clip(1 - np.hypot(xx - 15.5, yy - 15.5) / 20, 0, 1) * 120)[..., None]
lamp[::8, :, :3] *= .6
save(lamp, A + '/textures/block/hq_lamp.png')
frames = []
for f in range(16):
    a = rgba(32, 32, (10, 26, 22))
    for k, amp in ((10, 4), (21, 3)):
        for x in range(2, 30):
            y = int(k + amp * np.sin(x * .45 + f * np.pi / 8 + k) * np.sin(x * .13 + k))
            a[y, x, :3] = (255, 176, 60)
    a[2:30, 2 + f * 28 // 16, :3] = (90, 255, 190)
    a[:2, :, :3] = a[30:, :, :3] = a[:, :2, :3] = a[:, 30:, :3] = (60, 50, 42)
    frames.append(a)
save(np.vstack(frames), A + '/textures/block/monitor.png')
js(A + '/textures/block/monitor.png.mcmeta', {'animation': {'frametime': 3}})
new_blocks = ('hq_panel', 'hq_floor', 'hq_trim', 'hq_lamp', 'monitor')
for n in new_blocks:
    js(f'{A}/models/block/{n}.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'incursion:block/' + n}})
    js(f'{A}/blockstates/{n}.json', {'variants': {'': {'model': 'incursion:block/' + n}}})
    js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': 'incursion:block/' + n}})
    self_drop(n)

# ---------- new items ----------
def baton(d):
    d.line([(6, 26), (13, 19)], fill=(70, 45, 30), width=5)
    d.line([(13, 19), (27, 5)], fill=(150, 155, 170), width=4)
    d.line([(18, 14), (27, 5)], fill=(255, 150, 30), width=3)
    d.line([(21, 11), (27, 5)], fill=(255, 235, 170), width=1)
def pad(screen, body):
    def draw(d):
        d.rounded_rectangle([6, 4, 25, 28], 3, fill=body, outline=(30, 20, 14))
        d.rectangle([9, 7, 22, 18], fill=(10, 30, 24))
        d.ellipse([12, 9, 19, 16], outline=screen)
        d.line([(9, 13), (22, 13)], fill=screen)
        for x in (10, 15, 20):
            d.rectangle([x, 22, x + 2, 24], fill=screen)
    return draw
def core(d):
    d.ellipse([6, 6, 25, 25], fill=(120, 90, 60), outline=(40, 30, 20))
    d.ellipse([10, 10, 21, 21], fill=(40, 190, 170))
    d.ellipse([13, 13, 18, 18], fill=(215, 255, 245))
    for a in range(0, 360, 45):
        r = np.radians(a)
        d.line([(15.5 + 9 * np.cos(r), 15.5 + 9 * np.sin(r)), (15.5 + 14 * np.cos(r), 15.5 + 14 * np.sin(r))], fill=(170, 130, 80), width=2)
for n, f in (('prune_baton', baton), ('variance_pad', pad((255, 176, 60), (150, 105, 60))),
             ('salvage_pad', pad((90, 255, 190), (100, 105, 100))), ('salvage_core', core)):
    item(n, f)
    parent = 'minecraft:item/handheld' if n == 'prune_baton' else 'minecraft:item/generated'
    js(f'{A}/models/item/{n}.json', {'parent': parent, 'textures': {'layer0': f'incursion:item/{n}'}})
    js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'incursion:item/{n}'}})

# ---------- entity skins ----------
skin = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); d = ImageDraw.Draw(skin)
def cube(u, v, w, h, dp, color):
    d.rectangle([u + dp, v, u + dp + 2 * w - 1, v + dp - 1], fill=color)
    d.rectangle([u, v + dp, u + 2 * dp + 2 * w - 1, v + dp + h - 1], fill=color)
suit, dark, face, gold = (112, 92, 62), (52, 42, 32), (196, 148, 112), (224, 174, 70)
cube(0, 0, 8, 8, 8, face)
d.rectangle([0, 8, 31, 9], fill=dark); d.rectangle([8, 0, 15, 7], fill=dark); d.rectangle([24, 8, 31, 14], fill=dark)
d.rectangle([9, 11, 14, 12], fill=(30, 40, 50)); d.point([(10, 11), (13, 11)], fill=(120, 220, 255))
cube(16, 16, 8, 12, 4, suit)
d.line([(23, 20), (23, 30)], fill=dark, width=2); d.rectangle([20, 29, 27, 31], fill=dark)
d.rectangle([21, 22, 22, 23], fill=gold); d.rectangle([20, 20, 27, 20], fill=(180, 160, 120))
for u, v in ((40, 16), (32, 48)):
    cube(u, v, 4, 12, 4, suit)
    d.rectangle([u, v + 13, u + 15, v + 13], fill=gold); d.rectangle([u, v + 14, u + 15, v + 15], fill=dark)
for u, v in ((0, 16), (16, 48)):
    cube(u, v, 4, 12, 4, dark)
    d.rectangle([u, v + 12, u + 15, v + 15], fill=(25, 20, 18))
skin.save(path(A + '/textures/entity/agent.png'))
f = fractal(128)
m = np.zeros((128, 128, 4)); m[..., 3] = 255
m[..., :3] = np.array((38, 14, 62)) + (np.clip(f - .4, 0, 1) * 220)[..., None] * np.array((1, .35, 1.3))
veins = np.abs(noise(128, 14) - .5) < .025
m[veins, :3] = (232, 150, 255)
# glowing eyes and teeth on the front of the head and jaw
m[24:28, 23:29, :3] = m[24:28, 35:41, :3] = (255, 240, 255)
for x in range(21, 40, 3):
    m[82:85, x:x+2, :3] = (235, 225, 240)
save(m, A + '/textures/entity/null_maw.png')

# ---------- dimensions and biomes ----------
def void_world(name, biome, sky, fog, feature):
    js(f'{D}/worldgen/configured_feature/{name}.json', {'type': 'incursion:' + feature, 'config': {}})
    js(f'{D}/worldgen/placed_feature/{name}.json', {'feature': 'incursion:' + name, 'placement': []})
    js(f'{D}/worldgen/biome/{biome}.json', {'has_precipitation': False, 'temperature': 0.8, 'downfall': 0.0,
        'effects': {'water_color': '#3f76e4'},
        'attributes': {'minecraft:visual/sky_color': sky, 'minecraft:visual/fog_color': fog},
        'carvers': [], 'features': [['incursion:' + name]], 'spawners': {}, 'spawn_costs': {}})
    js(f'{D}/dimension/{biome}.json', {'type': 'minecraft:overworld', 'generator': {'type': 'minecraft:flat',
        'settings': {'biome': 'incursion:' + biome, 'features': True, 'lakes': False, 'structure_overrides': [],
                     'layers': [{'block': 'minecraft:bedrock', 'height': 1}]}}})
void_world('hq_module', 'headquarters', '#2a1c12', '#8a5a2c', 'headquarters')
void_world('hollow_ruins', 'hollow', '#5b4a68', '#9b7f8c', 'ruins')

# ---------- loot and recipes ----------
def chest(name, entries, rolls):
    js(f'{D}/loot_table/chests/{name}.json', {'type': 'minecraft:chest', 'pools': [{'rolls': rolls, 'entries': [
        {'type': 'minecraft:item', 'name': n, 'weight': w} for n, w in entries]}]})
chest('armory', [('incursion:prune_baton', 2), ('incursion:variance_pad', 1), ('incursion:antimatter_cell', 3),
                 ('minecraft:iron_ingot', 8), ('minecraft:bread', 6)], 4)
chest('wreck', [('incursion:salvage_core', 4), ('incursion:raw_antimatter', 3), ('minecraft:iron_ingot', 6),
                ('minecraft:redstone', 6), ('minecraft:copper_ingot', 5), ('minecraft:bread', 4)], 6)
shaped('salvage_pad', ['IRI', 'RSR', 'ICI'], {'I': I, 'R': R, 'S': 'incursion:salvage_core', 'C': 'minecraft:copper_ingot'})
shaped('variance_pad', ['GCG', 'IEI', 'IRI'], {'I': 'minecraft:gold_ingot', 'G': G, 'C': C, 'E': 'minecraft:ender_eye', 'R': R})
shaped('prune_baton', ['  C', ' I ', 'S  '], {'C': C, 'I': I, 'S': 'minecraft:blaze_rod'})
js(ROOT + '/data/minecraft/tags/block/mineable/pickaxe.json', {'values': ['incursion:' + n for n in
   ('antimatter_ore', 'incursion_bomb', 'world_cannon') + new_blocks]})

lang = json.load(open(A + '/lang/en_us.json'))
for n in new_blocks:
    lang['block.incursion.' + n] = n.replace('hq_', 'headquarters ').replace('_', ' ').title()
for n in ('prune_baton', 'variance_pad', 'salvage_pad', 'salvage_core'):
    lang['item.incursion.' + n] = n.replace('_', ' ').title()
lang['entity.incursion.agent'] = 'Variance Agent'
lang['entity.incursion.null_maw'] = 'Null Maw'
js(A + '/lang/en_us.json', lang)
print('assets ok')

# ---------- tree, statue, storyline items ----------
animated('timeline_bough', (90, 200, 255), frames=16, frametime=3)
js(A + '/models/block/timeline_bough.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'incursion:block/timeline_bough'}})
statue = panel((120, 84, 50), (70, 46, 26))
statue[..., :3] += (np.sin(np.arange(32) * .8 + noise(32, 5) * 6) * 18)[..., None]
save(statue, A + '/textures/block/statue_wood.png')
def plain(fr, to):
    return {'from': fr, 'to': to, 'faces': {f: {'texture': '#w', 'uv': [0, 0, 16, 16]} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
js(A + '/models/block/keeper_statue.json', {'textures': {'w': 'incursion:block/statue_wood', 'particle': 'incursion:block/statue_wood'},
    'elements': [plain([1, 0, 1], [15, 3, 15]), plain([4, 3, 6], [7.5, 13, 10]), plain([8.5, 3, 6], [12, 13, 10]),
                 plain([4, 13, 5], [12, 23, 11]), plain([1, 13, 6], [4, 23, 10]), plain([12, 13, 6], [15, 23, 10]),
                 plain([4.5, 23, 4.5], [11.5, 30, 11.5])]})
for n in ('timeline_bough', 'keeper_statue'):
    js(f'{A}/blockstates/{n}.json', {'variants': {'': {'model': 'incursion:block/' + n}}})
    js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': 'incursion:block/' + n}})
self_drop('timeline_bough')

def heart(d):
    d.polygon([(16, 29), (4, 15), (5, 7), (11, 5), (16, 10), (21, 5), (27, 7), (28, 15)], fill=(40, 200, 170), outline=(10, 70, 70))
    d.line([(16, 29), (16, 10)], fill=(190, 255, 235), width=2); d.line([(16, 18), (8, 9)], fill=(190, 255, 235)); d.line([(16, 16), (25, 9)], fill=(190, 255, 235))
def token(d):
    d.ellipse([5, 5, 26, 26], fill=(190, 140, 60), outline=(70, 45, 20)); d.ellipse([10, 10, 21, 21], fill=(60, 40, 90)); d.line([(16, 11), (16, 20)], fill=(230, 200, 255), width=2)
def kit(d):
    d.polygon([(16, 2), (21, 15), (29, 24), (19, 22), (16, 29), (13, 22), (3, 24), (11, 15)], fill=(160, 170, 190), outline=(40, 45, 60))
    d.ellipse([13, 10, 18, 18], fill=(80, 220, 255))
def dial(d):
    d.ellipse([4, 4, 27, 27], fill=(120, 85, 45), outline=(50, 30, 15)); d.ellipse([8, 8, 23, 23], fill=(235, 220, 180))
    d.line([(16, 16), (16, 9)], fill=(40, 25, 10), width=2); d.line([(16, 16), (21, 19)], fill=(190, 40, 30), width=2)
def badge(d):
    d.polygon([(16, 3), (27, 8), (25, 21), (16, 29), (7, 21), (5, 8)], fill=(215, 165, 65), outline=(80, 55, 15))
    d.polygon([(16, 9), (19, 15), (16, 23), (13, 15)], fill=(70, 50, 30))
def reset(d):
    d.rectangle([9, 8, 22, 27], fill=(70, 72, 85), outline=(25, 25, 35)); d.rectangle([9, 14, 22, 20], fill=(255, 150, 30)); d.rectangle([13, 3, 18, 8], fill=(180, 180, 190))
def scan(d):
    d.rectangle([13, 18, 18, 29], fill=(80, 60, 40)); d.ellipse([5, 3, 26, 22], fill=(20, 45, 40), outline=(200, 160, 90), width=2)
    d.line([(15, 12), (22, 7)], fill=(90, 255, 160), width=2); d.point([(10, 15), (11, 15), (10, 16)], fill=(255, 90, 90))
for n, f in (('world_heart', heart), ('variant_token', token), ('ship_kit', kit), ('chrono_dial', dial),
             ('officer_badge', badge), ('reset_charge', reset), ('temporal_scanner', scan)):
    item(n, f)
    js(f'{A}/models/item/{n}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'incursion:item/{n}'}})
    js(f'{A}/items/{n}.json', {'model': {'type': 'minecraft:model', 'model': f'incursion:item/{n}'}})

# ---------- people and ship skins ----------
def person(name, skin_tone, shirt, legs, accent, hair, eyes):
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    def cube(u, v, w, h, dp, c):
        d.rectangle([u + dp, v, u + dp + 2 * w - 1, v + dp - 1], fill=c)
        d.rectangle([u, v + dp, u + 2 * dp + 2 * w - 1, v + dp + h - 1], fill=c)
    cube(0, 0, 8, 8, 8, skin_tone)
    d.rectangle([0, 8, 31, 9], fill=hair); d.rectangle([8, 0, 15, 7], fill=hair); d.rectangle([24, 8, 31, 15], fill=hair)
    d.point([(10, 12), (13, 12)], fill=eyes)
    cube(16, 16, 8, 12, 4, shirt)
    d.line([(20, 20), (27, 31)], fill=accent, width=2); d.rectangle([20, 29, 27, 31], fill=accent)
    for u, v in ((40, 16), (32, 48)):
        cube(u, v, 4, 12, 4, shirt); d.rectangle([u, v + 13, u + 15, v + 15], fill=accent)
    for u, v in ((0, 16), (16, 48)):
        cube(u, v, 4, 12, 4, legs); d.rectangle([u, v + 13, u + 15, v + 15], fill=accent)
    im.save(path(f'{A}/textures/entity/{name}.png'))
person('variant_verdant_204', (184, 138, 102), (46, 110, 60), (70, 52, 34), (170, 220, 90), (40, 70, 30), (90, 255, 120))
person('variant_ashen_731', (150, 100, 75), (120, 48, 28), (38, 32, 32), (255, 150, 40), (20, 14, 12), (255, 140, 30))
person('variant_frost_958', (220, 200, 195), (150, 190, 225), (60, 80, 120), (240, 250, 255), (225, 235, 245), (60, 180, 255))
person('keeper', (196, 148, 112), (40, 70, 66), (26, 40, 44), (232, 190, 90), (210, 205, 190), (120, 255, 220))
hull = panel((150, 156, 172), (80, 84, 100), True)
ship = np.tile(hull, (4, 4, 1))
ship[44:74, :, :3] *= .6
ship[74:92, :, :3] = ship[74:92, :, :3] * .5 + np.array((140, 50, 40)) * .5
ship[20:24, :, :3] = (225, 175, 30)
ship[92:100, 76:128, :3] = (80, 225, 255)
save(ship, A + '/textures/entity/ship.png')

# ---------- new worlds ----------
void_world('space_module', 'space', '#000008', '#04020c', 'space')
void_world('end_module', 'times_end', '#12062e', '#2a1260', 'times_end')
js(D + '/worldgen/configured_feature/outpost.json', {'type': 'incursion:outpost', 'config': {}})
js(D + '/worldgen/placed_feature/outpost.json', {'feature': 'incursion:outpost', 'placement': []})
earth('primordial', 'large_biomes', ['jungle', 'bamboo_jungle', 'swamp', 'old_growth_taiga', 'savanna'])

# ---------- loot and recipes ----------
chest('armory', [('incursion:prune_baton', 2), ('incursion:variance_pad', 2), ('incursion:antimatter_cell', 3),
                 ('incursion:officer_badge', 3), ('incursion:reset_charge', 3), ('incursion:chrono_dial', 1),
                 ('minecraft:iron_ingot', 6), ('minecraft:bread', 4)], 5)
chest('outpost', [('minecraft:emerald', 6), ('minecraft:iron_ingot', 6), ('incursion:raw_antimatter', 3),
                  ('minecraft:golden_apple', 1), ('minecraft:bread', 5)], 5)
def drop(name, item_name):
    js(f'{D}/loot_table/entities/{name}.json', {'type': 'minecraft:entity', 'pools': [{'rolls': 1, 'entries': [
        {'type': 'minecraft:item', 'name': 'incursion:' + item_name}]}]})
drop('variant', 'variant_token'); drop('keeper', 'world_heart')
shaped('ship_kit', ['IGI', 'CDC', 'IBI'], {'I': I, 'G': G, 'C': C, 'D': 'minecraft:diamond', 'B': 'minecraft:blast_furnace'})
shaped('chrono_dial', [' A ', 'AKA', ' C '], {'A': 'minecraft:gold_ingot', 'K': 'minecraft:clock', 'C': C})
shaped('officer_badge', [' A ', 'AIA', ' A '], {'A': 'minecraft:gold_ingot', 'I': I})
shaped('reset_charge', [' I ', 'RCR', ' I '], {'I': I, 'R': R, 'C': C})
shaped('temporal_scanner', ['IGI', 'RKR', ' I '], {'I': I, 'G': G, 'R': R, 'K': 'minecraft:compass'})

lang = json.load(open(A + '/lang/en_us.json'))
for kind, names in (('block', ('timeline_bough', 'keeper_statue')), ('item', ('world_heart', 'variant_token', 'ship_kit',
        'chrono_dial', 'officer_badge', 'reset_charge', 'temporal_scanner')), ('entity', ('ship', 'variant', 'keeper'))):
    for n in names:
        lang[f'{kind}.incursion.{n}'] = n.replace('_', ' ').title()
js(A + '/lang/en_us.json', lang)
print('stage 3 assets ok')
