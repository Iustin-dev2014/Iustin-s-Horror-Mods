import zlib, struct, random, math, os

W = H = 128
BASE = 'src/main/resources/assets/monstervillager/textures/'
OUT = BASE + 'entity/'
os.makedirs(OUT, exist_ok=True)
os.makedirs(BASE + 'item/', exist_ok=True)
random.seed(1337)
img = [[(0, 0, 0, 0)] * W for _ in range(H)]
eyes = [[(0, 0, 0, 0)] * W for _ in range(H)]

def shade(c, n):
    d = random.randint(-n, n)
    return tuple(max(0, min(255, v + d)) for v in c) + (255,)

def put(t, x, y, c):
    if 0 <= y < len(t) and 0 <= x < len(t[0]):
        t[y][x] = c

def rect(x, y, w, h, c, n=8, t=None):
    for j in range(y, y + h):
        for i in range(x, x + w):
            put(img if t is None else t, i, j, shade(c, n))

def box(u, v, w, h, d, c, n=8, t=None):
    rect(u + d, v, w, d, c, n, t)
    rect(u + d + w, v, w, d, tuple(int(k * .6) for k in c), n, t)
    rect(u, v + d, 2 * d + 2 * w, h, c, n, t)
    for i in range(u, u + 2 * d + 2 * w):
        put(img if t is None else t, i, v + d + h - 1, shade(tuple(int(k * .65) for k in c), n))

def save(path, t):
    height, width = len(t), len(t[0])
    raw = b''.join(b'\x00' + b''.join(bytes(p) for p in row) for row in t)
    def chunk(k, d):
        return struct.pack('>I', len(d)) + k + d + struct.pack('>I', zlib.crc32(k + d) & 0xffffffff)
    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0))
                + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))

skin = (150, 128, 108)
robe = (78, 54, 40)
dark = (48, 34, 28)
flesh = (88, 76, 72)
bone = (196, 184, 158)
blood = (110, 14, 14)

# deghizarea de satean
box(0, 0, 8, 10, 8, skin, 9)
fx, fy = 8, 8
rect(fx + 1, fy + 3, 6, 1, (52, 36, 24), 4)
for ex in (1, 5):
    rect(fx + ex, fy + 4, 2, 2, (6, 4, 4), 2)
    put(img, fx + ex, fy + 6, (105, 70, 80, 255))
    put(img, fx + ex + 1, fy + 6, (105, 70, 80, 255))
put(eyes, fx + 2, fy + 4, (235, 235, 225, 255))
put(eyes, fx + 5, fy + 4, (235, 235, 225, 255))
rect(fx + 1, fy + 8, 6, 1, (40, 8, 8), 3)
for i in (1, 3, 5):
    put(img, fx + i, fy + 8, (205, 195, 165, 255))
for y in range(9, 17):
    put(img, fx + 6, y, shade(blood, 10))
box(32, 0, 2, 4, 2, (132, 108, 92), 7)
box(0, 20, 8, 12, 6, robe)
box(30, 20, 9, 18, 7, robe)
rect(30 + 7 + 3, 27, 3, 18, dark)
for _ in range(26):
    put(img, random.randint(37, 45), random.randint(36, 44), shade(blood, 14))
box(0, 46, 8, 4, 4, robe)
box(24, 46, 4, 8, 4, robe)
box(64, 20, 4, 12, 4, dark)

# creatura
box(64, 0, 8, 9, 8, flesh, 14)
mx, my = 72, 8
for ex in (1, 5):
    rect(mx + ex - 1, my + 2, 4 if ex == 1 else 3, 4, (10, 4, 4), 3)
for ex in (1, 2, 5, 6):
    put(eyes, mx + ex, my + 3, (255, 30, 20, 255))
    put(img, mx + ex, my + 3, (255, 30, 20, 255))
rect(mx, my + 6, 8, 3, (35, 0, 0), 4)
for i in range(0, 8, 2):
    rect(mx + i, my + 6, 1, 2, bone, 10)
box(96, 0, 7, 3, 7, (70, 30, 28), 10)
box(0, 64, 10, 18, 6, flesh, 16)
for k in range(6):
    rect(7, 72 + k * 2, 8, 1, (130, 116, 104), 10)
rect(10, 70, 2, 18, (40, 14, 14), 6)
box(40, 64, 11, 1, 1, bone, 14)
box(40, 70, 1, 5, 1, bone, 14)
box(48, 72, 3, 13, 3, flesh, 16)
box(64, 72, 2, 13, 2, (72, 60, 58), 14)
box(72, 72, 1, 5, 1, (30, 20, 18), 6)
box(80, 72, 3, 11, 3, flesh, 14)
box(96, 72, 2, 11, 2, (70, 58, 56), 14)
box(104, 72, 1, 2, 1, bone, 10)
box(0, 90, 8, 3, 5, (60, 40, 38), 10)

for _ in range(90):
    x, y = random.randint(0, 100), random.randint(64, 97)
    for _ in range(random.randint(2, 6)):
        if img[y][x][3] and x < 40:
            img[y][x] = shade((96, 26, 34), 12)
        x = max(0, min(127, x + random.choice((-1, 0, 1))))
        y = max(0, min(127, y + 1))
for _ in range(120):
    x, y = random.randint(48, 75), random.randint(75, 87)
    if img[y][x][3]:
        img[y][x] = shade(blood, 20)

# zambetul: dinti albi si obrajori roz
rect(0, 100, 16, 3, (245, 242, 232), 3)
rect(0, 108, 8, 3, (225, 110, 120), 6)

save(OUT + 'monster_villager.png', img)
save(OUT + 'monster_villager_eyes.png', eyes)

# ------------------------------------------------------------ Gardianul Celest
g = [[(0, 0, 0, 0)] * W for _ in range(H)]
ge = [[(0, 0, 0, 0)] * W for _ in range(H)]
white = (226, 232, 246)
gold = (250, 196, 62)
cyan = (60, 236, 255)

def scales(u, v, w, h, d, c):
    box(u, v, w, h, d, c, 6, g)
    for y in range(v + d, v + d + h):
        for x in range(u, u + 2 * d + 2 * w):
            if (x + (y // 2) * 2) % 4 == 0 and y % 2 == 0:
                put(g, x, y, shade((180, 192, 232), 5))

scales(0, 0, 14, 11, 24, white)
rect(24 + 14, 0, 14, 24, (255, 224, 140), 8, g)        # burta aurie
rect(0, 24, 76, 2, gold, 14, g)                          # dunga aurie
for x in range(2, 76, 7):
    put(g, x, 30, cyan + (255,))
    put(ge, x, 30, cyan + (255,))
    put(g, x, 31, cyan + (255,))
    put(ge, x, 31, (30, 150, 190, 255))
scales(76, 0, 6, 6, 10, white)
scales(76, 16, 10, 8, 10, white)
# fata (partea din fata a capului incepe la u+d, v+d)
hx, hy = 86, 26
rect(hx, hy, 10, 1, gold, 8, g)
for ex in (1, 7):
    rect(hx + ex, hy + 2, 2, 2, cyan, 4, g)
    rect(hx + ex, hy + 2, 2, 2, cyan, 4, ge)
    put(g, hx + ex, hy + 2, (255, 255, 255, 255))
# ochi si pe lateralele capului
for sx in (80, 100):
    rect(sx, 28, 3, 2, cyan, 4, g)
    rect(sx, 28, 3, 2, cyan, 4, ge)
scales(0, 36, 6, 4, 8, white)
put(g, 9, 45, (90, 70, 110, 255))
put(g, 12, 45, (90, 70, 110, 255))
box(28, 36, 6, 2, 8, (255, 214, 130), 8, g)
box(56, 36, 2, 2, 10, gold, 16, g)
for x in range(56, 80, 3):
    rect(x, 46, 1, 2, (180, 130, 30), 6, g)
scales(80, 36, 5, 11, 5, white)
box(100, 36, 6, 3, 7, gold, 14, g)
scales(0, 50, 8, 7, 12, white)
scales(40, 50, 5, 5, 12, white)
scales(0, 70, 3, 3, 12, (200, 214, 250))
box(74, 54, 2, 6, 2, cyan, 20, g)
box(74, 54, 2, 6, 2, cyan, 30, ge)
box(30, 72, 9, 1, 8, cyan, 20, g)
box(30, 72, 9, 1, 8, (30, 160, 200), 20, ge)
box(80, 56, 22, 2, 2, gold, 14, g)
box(80, 62, 10, 1, 1, (255, 234, 120), 6, g)
box(80, 62, 10, 1, 1, (255, 220, 90), 6, ge)
box(104, 62, 1, 1, 10, (255, 234, 120), 6, g)
box(104, 62, 1, 1, 10, (255, 220, 90), 6, ge)
box(80, 74, 10, 2, 9, (150, 40, 60), 10, g)
rect(80, 83, 38, 1, gold, 8, g)

def membrane(v, w, d):
    """Membrana cosmica: gradient violet-albastru, stele luminoase, margine zimtata."""
    for face in (d, d + w):
        for x in range(w):
            cut = int(4 * abs(math.sin(x * math.pi / 7)))
            for y in range(d):
                if y < cut:
                    continue
                k = x / w
                c = (int(70 + 110 * k), int(60 + 40 * (y / d)), int(200 + 40 * (1 - k)))
                put(g, face + x, v + y, shade(c, 8))
                if y == cut:
                    put(g, face + x, v + y, cyan + (255,))
                    put(ge, face + x, v + y, (40, 170, 210, 255))
                elif x % 6 == 0:
                    put(g, face + x, v + y, shade(gold, 10))
        for _ in range(26):
            x, y = face + random.randrange(w), v + random.randrange(5, d)
            put(g, x, y, (255, 255, 255, 255))
            put(ge, x, y, (200, 230, 255, 255))

membrane(88, 20, 20)
membrane(110, 22, 16)
save(OUT + 'guardian.png', g)
save(OUT + 'guardian_eyes.png', ge)

# ------------------------------------------------------------ Command Block blestemat (animat)
FRAMES = 6
cursed = [[(0, 0, 0, 255)] * 16 for _ in range(16 * FRAMES)]
random.seed(666)
base = [[shade(random.choice([(30, 8, 40), (44, 10, 54), (20, 4, 26)]), 6) for _ in range(16)] for _ in range(16)]
cracks = []
for start in ((1, 2), (14, 3), (3, 14), (13, 13), (8, 1)):
    x, y = start
    for _ in range(7):
        cracks.append((x, y))
        x = max(0, min(15, x + random.choice((-1, 0, 1))))
        y = max(0, min(15, y + (1 if y < 8 else -1)))
for f in range(FRAMES):
    pulse = 0.5 + 0.5 * math.sin(f / FRAMES * 2 * math.pi)
    for y in range(16):
        for x in range(16):
            c = base[y][x]
            if x in (0, 15) or y in (0, 15):
                c = (int(60 + 40 * pulse), 10, int(80 + 60 * pulse), 255)
            cursed[f * 16 + y][x] = c
    for x, y in cracks:
        cursed[f * 16 + y][x] = (int(150 + 105 * pulse), int(20 * pulse), int(40 + 40 * pulse), 255)
    # ochiul care se uita in alta parte la fiecare cadru
    for y in range(5, 11):
        half = 5 if y in (7, 8) else 4 if y in (6, 9) else 2
        for x in range(8 - half, 8 + half):
            cursed[f * 16 + y][x] = (232, 220, 196, 255)
    look = (-2, -1, 0, 2, 1, 0)[f]
    for y in range(6, 10):
        for x in range(7 + look, 9 + look):
            cursed[f * 16 + y][x] = (220, 20, 30, 255) if y in (6, 9) else (10, 0, 0, 255)
    # patratelele de command block, corupte
    for cx, cy in ((2, 2), (12, 2), (2, 12), (12, 12)):
        for y in range(2):
            for x in range(2):
                on = random.random() < 0.7
                cursed[f * 16 + cy + y][cx + x] = (255, 120, 20, 255) if on else (90, 255, 140, 255)
    for _ in range(5):
        x, y = random.randrange(16), random.randrange(16)
        cursed[f * 16 + y][x] = (200, 60, 255, 255)
save(BASE + 'item/cursed_command_block.png', cursed)
with open(BASE + 'item/cursed_command_block.png.mcmeta', 'w') as f:
    f.write('{"animation":{"frametime":5,"interpolate":false}}')
