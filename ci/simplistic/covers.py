#!/usr/bin/env python3
# The covers the website's Simplistic mode pictures are taken with: 100 made-up ones, each a main colour with two or
# three sub-colours, drawn ten different ways (nobody's artwork). The phone's and the PC's pictures use the same ones.
#   covers.py OUT [how many]   OUT/001.jpg … and OUT/list.tsv (number, name, the colours)
#   covers.py --wallpaper FILE WxH   the desktop behind the see-through window (made up too)
import sys, os, numpy as np
from PIL import Image, ImageFilter

# name : main, sub, sub, sub
P = """
Coral, teal and gold:FF5A5F 0FB5AE FFC857 3A1C71
Electric blue and hot pink:1746FF FF2E93 7A00FF 00E0FF
Tangerine and violet:FF7A00 7B2FF7 FF3D68 2A0A5E
Lime and deep green:B6F500 0B8A4B 00D1A0 04382B
Magenta, orange and plum:F0128B FF8A00 6A0572 FFD166
Aqua and royal blue:00E5D0 1B4DFF 7DF9FF 0B1E6B
Crimson and midnight:E0123C 1A1B4B FF6B4A 5B0E2D
Sunflower and turquoise:FFC400 00B8C4 FF6F3C 075E6B
Orchid and mint:C65BFF 4DFFC3 5B3BFF 12806A
Peach, rose and lilac:FF9E7A FF4F8B B892FF 7A2E8E
Emerald and gold:00B368 FFC233 007A5E 143D2B
Ultraviolet and cyan:6A00FF 00F0FF FF00C8 1B0052
Cherry and amber:D8002F FFB000 FF5C00 4A0014
Ice blue and lavender:7CD8FF B9A2FF 3C7BFF 22336E
Flamingo and sky:FF5FA2 4CC9FF FFB3D1 1D6FB8
Rust and teal:C8451B 008C95 F2A65A 0B3C49
Neon green and purple:39FF6A 8A2BFF 00C2A8 2C0A57
Ruby and pink:B80042 FF6FB5 FF2D55 3D0024
Cobalt and orange:0A3DFF FF7B1C 4FA3FF 081A5E
Grape and coral:7A1FA2 FF6F61 C04DFF 2B0B45
Turquoise and coral:12D3C5 FF6B6B FFE66D 0A5C63
Sunset red and indigo:FF3B2F 3F1DCB FF9F1C 1A0B52
Honey and burgundy:F7A600 7D0A2B FF6A3D 3B0716
Seafoam and navy:5FE3B0 0C2D6B 2FA4D7 06183A
Violet and gold:8E2DE2 FFC72C 4A00E0 FF7AC6
Hot pink and lime:FF1E8E A8F000 FF7A59 5E0B4A
Cyan and scarlet:00C8F0 F5233B 0067C7 FFD36B
Bronze and forest:C07A2C 1E6B3C F0B35B 12331F
Candy pink and aqua:FF7AC8 35E0D8 A56BFF 2A5BD7
Midnight blue and lemon:14218C FFE93B 3E7BFA 0B0F3D
Orange, pink and blue:FF8C1A FF3E8A 2F6BFF 611B8A
Jade and violet:00B894 8C4BFF 41E2BA 23115C
Fire and ash:FF4500 FFB627 8C1C13 2E1A1A
Raspberry and peach:D61C62 FFAC81 8E1550 FFD8B8
Royal purple and teal:5A1FC9 00BFA6 9D5CFF 0E3B57
Azure and white gold:2D9CFF FFE3A3 0F5FD1 9FD6FF
Vermilion and turquoise:F03A17 17C3B2 FFA62B 14506B
Mint and rose:6EF2C0 FF6F91 2BB7A3 B83B5E
Indigo and apricot:3D1FA8 FFB07C 7D5BFF FF6E7F
Chartreuse and blue:C6F432 1D5CFF 12B886 0C2461
Lava and purple:FF3A1F 6C12B8 FF9A3C 23063F
Teal and tangerine:008F8C FF8A3D 36D6C3 07383F
Bubblegum and blue:FF66B3 2E86FF FFC1E3 5A2CA0
Pine and sunrise:0F6B45 FF9A56 F9D56E 0B2F25
Plum and electric green:6B1766 3BFF8F B0379B 1B0A2A
Sapphire and ruby:1337C9 E01E5A 5C8BFF 23094F
Papaya and lagoon:FF7E47 00A6C0 FFD27A 034B6B
Lilac and sunflower:B48CFF FFCF33 7A55E0 FF8FA3
Wine and rose gold:7A0F3A F2A08C C23B68 2C0718
Neon orange and cyan:FF6200 00E8FF FF2A6D 123A6B
Spring green and pink:2EE66B FF5DB1 B8FF6A 0F6B52
Deep teal and magenta:04606B F61C9A 14A7A0 2B0A3D
Marigold and purple:FFAA00 6622CC FF5E3A 2D0B59
Glacier and coral:8BE3F5 FF7360 3D9BE0 1C3F75
Scarlet and gold:F01414 FFC93C FF7236 4F0A0A
Periwinkle and peach:7C8CFF FFB48A 5148E0 FF7FA8
Emerald and royal blue:00C16A 1E3AFF 6BF0B0 0A1A5C
Fuchsia and midnight:FF12B0 15104A 9A1CFF FF7BD5
Amber and ocean:FFB31A 0A6FB8 FF7C2B 052F5F
Watermelon:FF3D62 23C06B FF9AA8 0D5C3A
Purple haze:9B3BFF FF5ACD 3B28CC FFA3E0
Arctic green:3CFFB4 20A4F3 B4FFE4 0A3D62
Blood orange and pink:FF4B1A FF8FC0 D11149 6B0F3A
Tropical punch:FF2F6D FFB400 00C9A7 6F1AB6
Blue lagoon:00A8E8 00F5B8 0057D9 052B66
Cinnamon and cream:B5502A FFDDB0 E88E4F 4B1D10
Galaxy:4B1FE0 F037A5 12B5FF 14063D
Kiwi and strawberry:8FD626 FF3F5E E3F56B 2C6B1C
Denim and copper:2F5D9B E07A3F 78A9E6 162C52
Dragon fruit:FF1F7D 7AE03A FFD0E6 8A0F55
Opal:7FE9DC FFA8D8 9EB4FF FFE6A0
Volcano:E8320A FF9D00 6B0F1A 1F0A12
Aurora:12E29B 7038FF 14B8E8 0A1B4A
Pacific sunset:FF6B35 F72585 7209B7 3A0CA3
Lemon and lavender:FFE640 A98BFF FFB86B 5A3FBF
Jungle and mango:12813F FFAE2B 6FD14A 0A3A22
Cotton candy:FF9BD2 8FD0FF D6A4FF 5D7BE8
Garnet and teal:9E0B34 14B3A6 E8476A 0B3A48
Hyper violet:B200FF 4D00FF FF4DE3 FF9C41
Ocean and coral reef:0579C4 FF7F6A 1FD1D1 05305F
Olive and tangerine:8A9A1B FF7B2E D9D04A 3B420F
Pink lemonade:FF6E9C FFE35A FFA14D D12E77
Steel blue and crimson:4682D9 DC143C 9CC4FF 1B2A56
Peacock:007F9E 23D18B 5B2BE0 0A2F55
Apricot and berry:FFA766 B0126A FF6F7F 4F0B47
Neon mint and hot pink:1CFFC0 FF2EA6 25A7FF 38107A
Saffron and royal:FF9E0B 2136D9 FFD34F 120E5C
Rose and emerald:FF4979 009F6B FFA5B8 063F34
Moonlit violet:5F4BE8 C7B5FF 2C3FA8 140F47
Paprika and mint:E2431E 7CF2C8 FFA45C 1C5E55
Lake and gold:0E86B8 FFC54D 54D0E8 0A3553
Magenta and teal:E5129A 00A9A5 FF7BC0 26124F
Sherbet:FF8A5B FFD23F FF5D8F 7FDBDA
Black cherry and blue:6E0635 2F7BFF D21F5B 12061F
Tiger lily:FF6A13 D9103F FFC23D 5C0B2E
Ivy and lilac:1F8A4C C9A0FF 7DDC8A 26305E
Laser red and blue:FF1744 2979FF FF80AB 14104F
Pistachio and plum:A9E07A 7B1E7A E6F7A8 3A1246
Deep sea glow:013C7A 00FFC6 0091FF 1B0F54
Rainbow sherbet:FF4E50 F9D423 21D4FD B721FF
""".strip().splitlines()
N = 720

def rgb(h): return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], float) / 255
def smooth(a, b, x): t = np.clip((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t)
Y, X = np.mgrid[0:N, 0:N].astype(float) / N
def noise(r, k):   # soft noise, k bumps across
    g = r.random((k + 3, k + 3)); im = Image.fromarray((g * 255).astype('uint8')).resize((N + 200, N + 200), Image.BICUBIC)
    return np.asarray(im.filter(ImageFilter.GaussianBlur(6)), float)[100:100 + N, 100:100 + N] / 255
def mix(a, b, t): t = t[..., None]; return a * (1 - t) + b * t
def flat(c): return np.ones((N, N, 3)) * c

def blobs(r, c):
    im = flat(c[0])
    for k, (px, py, s) in enumerate([(.18, .2, .42), (.85, .25, .4), (.75, .88, .46), (.2, .85, .3)]):
        px += r.uniform(-.08, .08); py += r.uniform(-.08, .08)
        im = mix(im, c[[1, 2, 3, 1][k]], np.exp(-(((X - px) ** 2 + (Y - py) ** 2) / (s * s * .5))) * .95)
    return im
def waves(r, c):
    im = mix(flat(c[1]), flat(c[0]), smooth(0, .8, Y)); p = r.uniform(0, 6)
    for k, col in enumerate([c[2], c[0], c[1], c[3], c[3] * .6]):
        e = .22 + k * .165 + .06 * np.sin(X * (5 + k) + p + k * 1.7) + .03 * np.sin(X * 11 + k)
        im = mix(im * (1 - .25 * np.exp(-np.clip(e - Y, 0, 1) * 26)[..., None] * (Y < e)[..., None]), mix(flat(col), flat(col * .7), smooth(0, .3, Y - e)), smooth(0, .004, Y - e))
    return im
def sun(r, c):
    im = mix(flat(c[3]), flat(c[0]), smooth(0, .62, Y)); d = np.hypot(X - .5, Y - .5)
    im = mix(im, c[2], np.exp(-d * 5) * .8)
    s = mix(flat(c[2]), flat(c[1]), smooth(.27, .75, Y)); cut = ((Y * 26) % 1 > np.clip((Y - .45) * 2.4, 0, .7)) | (Y < .47)
    im = mix(im, s, smooth(.262, .258, d) * cut)
    return mix(im, mix(flat(c[1] * .55), flat(c[3] * .5), smooth(.72, 1, Y)), smooth(0, .003, Y - .74 - .05 * np.abs(((X * 3.2 + .3) % 1) - .5) - .02 * np.sin(X * 9)))
def ribbons(r, c):
    t = X * .75 + Y * .9 + .07 * np.sin(X * 6 + r.uniform(0, 6)) - .05 * np.sin(Y * 7); cs = [c[3], c[0], c[1], c[2], c[0], c[1], c[3]]
    im = flat(c[3]); 
    for k, col in enumerate(cs):
        e = .1 + k * .235; u = np.clip((t - e) / .235, 0, 1)
        im = mix(im, col * (.72 + .5 * np.sin(u * 3.1416))[..., None], smooth(0, .006, t - e))
    return im
def rings(r, c):
    cx, cy = r.uniform(.35, .65), r.uniform(.35, .65); d = np.hypot(X - cx, Y - cy); im = flat(c[3])
    for k in range(9, 0, -1):
        col = c[[0, 1, 2, 0, 3, 1, 0, 2, 1][k - 1]]; R = k * .095
        im = mix(im, col * (.78 + .3 * smooth(R - .095, R, d))[..., None], smooth(R + .003, R - .001, d))
    return im
def petals(r, c):
    d = np.hypot(X - .5, Y - .5); a = np.arctan2(Y - .5, X - .5); im = mix(flat(c[3]), flat(c[0] * .75), smooth(.75, 0, d))
    for k, (n, R, col) in enumerate([(8, .62, c[0]), (8, .5, c[1]), (6, .36, c[2]), (6, .22, c[0])]):
        e = R * (.62 + .38 * np.abs(np.cos((a + k * .35) * n / 2))); im = mix(im, col * (.55 + .6 * np.clip(d / R, 0, 1))[..., None], smooth(e + .003, e - .003, d))
    return im
def liquid(r, c):
    a, b = noise(r, 3), noise(r, 3); t = np.sin((X * 1.3 + a * 2.6) * 3 + np.cos((Y * 1.4 + b * 2.8) * 3.2) * 1.6) * .5 + .5; u = np.sin((Y + a * b * 5) * 5) * .5 + .5
    im = mix(flat(c[0]), flat(c[1]), smooth(.25, .75, t)); im = mix(im, c[2], smooth(.6, .95, u) * .85); im = mix(im, c[3], smooth(.55, 1, (1 - t) * (1 - u) * 1.7) * .8)
    return im * (.88 + .24 * np.abs(np.sin(t * 9)))[..., None]
def discs(r, c):
    im = mix(flat(c[3]), flat(c[0]), smooth(0, 1.3, X + Y * .7))
    for k in range(7):
        px, py, R = r.uniform(.1, .9), r.uniform(.1, .9), r.uniform(.16, .34); d = np.hypot(X - px, Y - py); im = mix(im, c[[1, 2, 0, 1, 2, 0, 1][k]], smooth(R + .003, R - .003, d) * .72)
    return im
def rays(r, c):
    a = np.arctan2(Y - 1.05, X - .5); d = np.hypot(X - .5, Y - 1.05); k = np.floor((a + np.pi) / np.pi * 22).astype(int) % 4
    im = np.stack([c[0], c[1], c[0] * .75, c[2]])[k]; im = mix(im, c[3], smooth(.55, 1.35, d) * .75); return mix(im, c[2], smooth(.36, .355, d))
def hills(r, c):
    im = mix(flat(c[1]), flat(c[2]), smooth(0, .6, Y)); d = np.hypot(X - .68, Y - .27); im = mix(im, np.clip(c[2] * 1.25 + .12, 0, 1), smooth(.105, .1, d))
    for k in range(5):
        e = .4 + k * .125 + .07 * np.sin(X * (3.5 + k * 1.3) + r.uniform(0, 6)) + .025 * np.sin(X * 13 + k); im = mix(im, mix(flat(c[0]), flat(c[3]), np.full((N, N), k / 4.)) * (1.05 - .1 * k), smooth(0, .003, Y - e))
    return im
def field(r, c):   # the cover's colours in big soft areas, each at its fullest: what is left of it once it is blurred
    f = c[:3] / c[:3].max(1, keepdims=True); f = np.clip(f.mean(1, keepdims=True) + (f - f.mean(1, keepdims=True)) * 1.25, 0, 1)
    a = r.uniform(0, 6.283); u = np.cos(a) * (X - .5) + np.sin(a) * (Y - .5); v = -np.sin(a) * (X - .5) + np.cos(a) * (Y - .5)
    im = mix(flat(f[0]), flat(f[1]), smooth(.0, .3, u + .1 * np.sin(v * 5))); return mix(im, f[2], smooth(.12, .42, v - u * .35))
def graded(r, im, c, k):   # the drawing kept (its light and dark), its colours leaning to those areas
    L = (im @ np.array([.3, .59, .11]))[..., None]; L = L / max(L.mean(), .05)
    return im * (1 - k) + np.clip(field(r, c) * (.16 + .62 * np.clip(L, 0, 1.6)), 0, 1) * k
HOW = [.72, .25, .3, .3, .5, .62, .3, .72, .4, .72]
WAYS = [liquid, blobs, waves, sun, ribbons, petals, hills, rings, discs, rays]

def wallpaper(path, size):
    # a mountain lake at dusk, cool greys and blues with a bright moon and lit windows: plain to see through any colour
    global N, X, Y
    w, h = map(int, size.lower().split('x')); y, x = np.mgrid[0:h, 0:w].astype(float); x /= h; y /= h; W = w / h; r = np.random.default_rng(7)
    m = lambda a, b, t: a * (1 - t[..., None]) + b * t[..., None]; C = lambda s: rgb(s)
    im = m(C('0B1B3F') * np.ones((h, w, 3)), C('6FA8DC'), smooth(0, .45, y)); im = m(im, C('FFC9A0'), smooth(.28, .52, y) * .85)
    st = r.random((h, w)) > .9998; st = np.asarray(Image.fromarray((st * 255).astype('uint8')).filter(ImageFilter.MaxFilter(3)), float) / 255; im = m(im, np.ones(3), st * smooth(.4, .05, y) * .9)
    d = np.hypot(x - W * .235, y - .27); im = m(im, np.ones(3), np.exp(-d * 9) * .35); im = m(im, C('FFFDF2'), smooth(.062, .059, d))
    def ridge(base, amp, seed, rough=1.0):
        q = np.random.default_rng(seed); e = np.full(w, base); xs = x[0]
        for o in range(1, 8): k = 2 ** o * .9; e = e - amp / o ** 1.25 * np.abs(((xs * k * .5 + q.random()) % 1) - .5) * rough + amp * .1
        return e
    for base, amp, col, sn, seed in [(.45, .30, '7F95B8', .15, 3), (.49, .26, '4B6186', .12, 11), (.535, .17, '26395C', 0, 5)]:
        e = ridge(base, amp, seed); t = y - e[None, :]; body = m(C(col) * np.ones((h, w, 3)), C(col) * 1.35, smooth(0, .25, t))
        if sn: body = m(body, C('F2F7FF'), smooth(sn, sn * .3, t + .03 * np.sin(x * 60 + seed) + .02 * np.sin(x * 131)) * .9)
        im = m(im, body, smooth(0, .0015, t))
    q = np.random.default_rng(2); tree = np.full((h, w), 9.)
    for cx in np.arange(-.02, W + .02, .021):
        cx += q.uniform(-.008, .008); H = q.uniform(.05, .12); top = .562 - H; k = (y - top) / H; half = .017 * k * (.62 + .38 * ((k * 5) % 1)); tree = np.minimum(tree, np.where((k > 0) & (y < .58), np.abs(x - cx) - half, 9))
    im = m(im, C('0D1B2E'), smooth(.001, -.0005, tree)); hor = int(.575 * h); lake = im[max(0, 2 * hor - h):hor][::-1]; k = h - hor; lake = lake[:k]
    if lake.shape[0] < k: lake = np.concatenate([lake, np.repeat(lake[-1:], k - lake.shape[0], 0)])
    sh = (np.sin(np.arange(k) * .5) * np.linspace(1, 9, k)).astype(int); lake = np.stack([np.roll(lake[i], sh[i], 0) for i in range(k)]); dk = np.linspace(.25, .8, k)[:, None, None]; im[hor:] = lake * (1 - dk) + C('123A6B') * dk
    Image.fromarray((np.clip(im, 0, 1) * 255).astype('uint8')).save(path, quality=95)

if __name__ == '__main__':
    if sys.argv[1] == '--wallpaper': wallpaper(sys.argv[2], sys.argv[3]); sys.exit()
    out = sys.argv[1]; os.makedirs(out, exist_ok=True); some = int(sys.argv[2]) if len(sys.argv) > 2 else len(P)
    assert len(P) == 100 and len({l.split(':')[0] for l in P}) == 100
    with open(os.path.join(out, 'list.tsv'), 'w', newline='\n') as f:
        for i, l in enumerate(P[:some]):
            name, cols = l.split(':'); c = [rgb(h) for h in cols.split()]
            c = np.stack(c); im = graded(np.random.default_rng(500 + i), WAYS[i % 10](np.random.default_rng(100 + i), c), c, HOW[i % 10])
            im = Image.fromarray((np.clip(im, 0, 1) * 255).astype('uint8'))
            im.save(os.path.join(out, '%03d.jpg' % (i + 1)), quality=92); f.write('%03d\t%s\t%s\n' % (i + 1, name, cols))
