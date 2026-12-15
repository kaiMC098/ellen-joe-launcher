"""Wallpapers v2 -- Ellen Joe Launcher (1280x720 JPEG, voxel style).

Programmatic paintings (Pillow only, no copyrighted character art):
inspired by a black/pink-neon palette, a maid ribbon + bow, a stylized
shark fin and thin branching neon cracks -- all pushed to the frame
edges so the centre stays dark and calm behind the launcher UI.

Design rules learned from v1 (wp_*.jpg):
  * no big round moon (read as a beer bubble) -> small *square* pixel
    moon tucked in a corner, Minecraft-style;
  * no single sharp lightning polyline across the sky -> cracks are
    short, tapered, branching and hug rocks/walls at the edges;
  * no bright daytime sky (white UI text unreadable) -> every scene is
    dusk/night with a deliberately dark, low-contrast centre;
  * no floating decoration in mid-air -> diamonds are embedded in cave
    rock, crystals sit on pillars / the cave floor.

Rendering: drawn at 2x supersampling (2560x1440) in logical 1280x720
coordinates, downscaled with Lanczos, then vignette + faint grain.
JPEG quality auto-lowers so each file stays < 180 KB.
"""
import io
import math
import os
import random

from PIL import Image, ImageDraw, ImageEnhance, ImageFilter

SS = 2                       # supersampling factor
W, H = 1280, 720             # logical canvas
IW, IH = W * SS, H * SS      # internal canvas

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app/src/main/res/drawable-nodpi")


def X(v):
    return int(round(v * SS))


def L(c, a=255):
    """color tuple (r,g,b) -> rgba"""
    return (c[0], c[1], c[2], a)


def mix(c1, c2, t):
    return tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3))


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)


# ---------------------------------------------------------------- sky --
def vgrad(stops):
    """vertical gradient from [(pos0to1, (r,g,b)), ...] at internal res."""
    img = Image.new("RGBA", (1, IH))
    for y in range(IH):
        t = y / (IH - 1)
        for i in range(len(stops) - 1):
            p0, c0 = stops[i]
            p1, c1 = stops[i + 1]
            if p0 <= t <= p1:
                f = 0 if p1 == p0 else (t - p0) / (p1 - p0)
                img.putpixel((0, y), L(mix(c0, c1, f)))
                break
    return img.resize((IW, IH))


def glow_dot(img, cx, cy, r, color, alpha=110, blur=26):
    """soft radial halo centred at logical (cx,cy), radius r (logical)."""
    rad = r + blur * 1.8
    bx0, by0 = max(0, int(cx - rad)), max(0, int(cy - rad))
    bx1, by1 = min(W, int(cx + rad) + 1), min(H, int(cy + rad) + 1)
    if bx1 <= bx0 or by1 <= by0:
        return
    bw, bh = X(bx1 - bx0), X(by1 - by0)
    ov = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    d = ImageDraw.Draw(ov)
    ccx, ccy, rr = X(cx - bx0), X(cy - by0), X(r)
    d.ellipse([ccx - rr, ccy - rr, ccx + rr, ccy + rr], fill=L(color, alpha))
    ov = ov.filter(ImageFilter.GaussianBlur(X(blur)))
    region = img.crop((X(bx0), X(by0), X(bx1), X(by1)))
    region.alpha_composite(ov)
    img.paste(region, (X(bx0), X(by0)))


def glow_polyline(img, pts, color, width, alpha=90, blur=7, core_alpha=255):
    ov = Image.new("RGBA", (IW, IH), (0, 0, 0, 0))
    d = ImageDraw.Draw(ov)
    sp = [(X(x), X(y)) for x, y in pts]
    d.line(sp, fill=L(color, alpha), width=X(width * 3), joint="curve")
    img.alpha_composite(ov.filter(ImageFilter.GaussianBlur(X(blur))))
    d2 = ImageDraw.Draw(img)
    d2.line(sp, fill=L(color, core_alpha), width=max(1, X(width)), joint="curve")


def stars(img, n, seed, ymax=460, alpha=(70, 200), size=(2, 4), tint=(255, 240, 246)):
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    for _ in range(n):
        x = rnd.uniform(0, W)
        y = rnd.uniform(0, ymax)
        s = rnd.uniform(*size)
        a = rnd.randint(*alpha)
        d.rectangle([X(x), X(y), X(x + s), X(y + s)], fill=L(tint, a))


def sparkle(img, cx, cy, r, color, alpha=200):
    """4-point pixel sparkle (concave diamond star)."""
    d = ImageDraw.Draw(img)
    k = 0.22
    pts = [(cx, cy - r), (cx + r * k, cy - r * k), (cx + r, cy),
           (cx + r * k, cy + r * k), (cx, cy + r), (cx - r * k, cy + r * k),
           (cx - r, cy), (cx - r * k, cy - r * k)]
    d.polygon([(X(x), X(y)) for x, y in pts], fill=L(color, alpha))


def square_moon(img, x, y, size, color, crater, glow_color, glow_alpha=95):
    glow_dot(img, x + size / 2, y + size / 2, size * 0.95, glow_color,
             alpha=glow_alpha, blur=30)
    d = ImageDraw.Draw(img)
    d.rectangle([X(x), X(y), X(x + size), X(y + size)], fill=L(color))
    d.rectangle([X(x), X(y), X(x + size), X(y + size * 0.3)],
                fill=L(mix(color, (255, 255, 255), 0.14), 110))
    rnd = random.Random(int(x + y))
    for _ in range(2):  # faint square pixel craters (must not read as a face)
        s = size * rnd.uniform(0.09, 0.15)
        cx = x + rnd.uniform(size * 0.18, size * 0.72)
        cy = y + rnd.uniform(size * 0.3, size * 0.78)
        d.rectangle([X(cx), X(cy), X(cx + s), X(cy + s)], fill=L(crater, 62))


# ------------------------------------------------------------- blocks --
def _speckles(d, x0, y0, b, rnd, n, tone_dark, tone_light, amax=70):
    for _ in range(n):
        s = rnd.uniform(3, 6)
        sx = x0 + rnd.uniform(2, max(3, b - s - 2))
        sy = y0 + rnd.uniform(2, max(3, b - s - 2))
        c = tone_dark if rnd.random() < 0.55 else tone_light
        d.rectangle([X(sx), X(sy), X(sx + s), X(sy + s)],
                    fill=L(c, rnd.randint(30, amax)))


def block_mass(img, x0, y0, x1, y1, block, palette, seed,
               outline_alpha=55, speckles=3, top_colors=None, top_frac=0.4):
    """filled rectangle of textured voxel blocks."""
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    y = y0
    while y < y1:
        x = x0
        while x < x1:
            c = rnd.choice(palette)
            d.rectangle([X(x), X(y), X(min(x + block, x1)), X(min(y + block, y1))],
                        fill=L(c), outline=L((8, 6, 10), outline_alpha), width=max(1, X(1)))
            if top_colors and y == y0:
                tc = rnd.choice(top_colors)
                d.rectangle([X(x), X(y), X(min(x + block, x1)), X(y + block * top_frac)],
                            fill=L(tc))
            if speckles:
                _speckles(d, x, y, block, rnd, speckles,
                          shade(c, 0.62), shade(c, 1.4))
            x += block
        y += block


def _profile_y(top_pts, x):
    if x <= top_pts[0][0]:
        return top_pts[0][1]
    for i in range(len(top_pts) - 1):
        x0, y0 = top_pts[i]
        x1, y1 = top_pts[i + 1]
        if x0 <= x <= x1:
            return y0 + (y1 - y0) * (x - x0) / max(1, x1 - x0)
    return top_pts[-1][1]


def terrain(img, top_pts, block, palette, seed, top_colors=None, top_frac=0.4,
            outline_alpha=60, speckles=3, depth_darkening=0.05, top_prob=0.9):
    """stepped voxel ground: top edge follows snapped profile points."""
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    x = 0
    while x < W:
        top = int(round(_profile_y(top_pts, x + block / 2) / block) * block)
        top = max(0, min(H - block, top))
        y, row = top, 0
        while y < H:
            c = rnd.choice(palette)
            c = shade(c, 1.0 - min(0.22, row * depth_darkening) * rnd.uniform(0.5, 1.3))
            d.rectangle([X(x), X(y), X(x + block), X(y + block)],
                        fill=L(c), outline=L((6, 5, 9), outline_alpha), width=max(1, X(1)))
            if row == 0 and top_colors and rnd.random() < top_prob:
                th = block * top_frac * rnd.uniform(0.7, 1.3)  # broken, uneven edge
                d.rectangle([X(x), X(y), X(x + block), X(y + th)],
                            fill=L(rnd.choice(top_colors)))
            if speckles:
                _speckles(d, x, y, block, rnd, speckles,
                          shade(c, 0.6), shade(c, 1.45))
            y += block
            row += 1
        x += block


def block_column(img, x, y_top, y_bot, wdt, block, palette, seed, cap=True):
    y = y_top
    rnd = random.Random(seed)
    body = []
    while y < y_bot:
        body.append(y)
        y += block
    block_mass(img, x, y_top, x + wdt, y_bot, block, palette, seed)
    if cap and body:
        d = ImageDraw.Draw(img)
        d.rectangle([X(x - 6), X(y_top - 10), X(x + wdt + 6), X(y_top + 8)],
                    fill=L(shade(rnd.choice(palette), 0.8)))


def floating_island(img, x0, x1, top_y, block, top_colors, body_palette, seed,
                    tip_x=None, drop_rows=6):
    """voxel island: flat top, stepped underside tapering to a tip."""
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    cx = (x0 + x1) / 2 if tip_x is None else tip_x
    for r in range(drop_rows):
        f = r / max(1, drop_rows - 1)
        half = (x1 - x0) / 2 * (1 - f ** 1.55) + block * 0.7
        lx, hx = cx - half, cx + half
        y = top_y + r * block
        x = lx
        while x < hx:
            c = rnd.choice(body_palette) if r else rnd.choice(top_colors)
            c = shade(c, 1.0 - 0.16 * f)
            d.rectangle([X(x), X(y), X(min(x + block, hx)), X(y + block)],
                        fill=L(c), outline=L((8, 6, 12), 70), width=max(1, X(1)))
            if r == 0:
                d.rectangle([X(x), X(y), X(min(x + block, hx)), X(y + block * 0.38)],
                            fill=L(mix(c, (255, 255, 255), 0.05)))
            _speckles(d, x, y, block, rnd, 3, shade(c, 0.6), shade(c, 1.4))
            x += block
    # (no dangling pebbles: they read as stray detached pixels at this size)


def pixel_cloud(img, x, y, w, color, hi_color, seed=1):
    """Minecraft-style flat cloud slabs with stepped ends, semi-transparent."""
    d = ImageDraw.Draw(img)
    # main slab
    d.rectangle([X(x), X(y + 22), X(x + w), X(y + 42)], fill=L(color, 150))
    # offset upper slab
    d.rectangle([X(x + w * 0.16), X(y + 6), X(x + w * 0.78), X(y + 24)],
                fill=L(hi_color, 135))
    # smaller lower slab, offset the other way
    d.rectangle([X(x + w * 0.34), X(y + 42), X(x + w * 0.72), X(y + 56)],
                fill=L(color, 115))
    # stepped pixel ends
    for ex, ey, es in [(x - 12, y + 28, 14), (x + w - 2, y + 28, 14),
                       (x + w * 0.16 - 10, y + 12, 12), (x + w * 0.78 - 2, y + 12, 12)]:
        d.rectangle([X(ex), X(ey), X(ex + es), X(ey + es)], fill=L(color, 130))


# ------------------------------------------------------------- shapes --
def quad_bezier(p0, p1, p2, n=28):
    pts = []
    for i in range(n + 1):
        t = i / n
        x = (1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t ** 2 * p2[0]
        y = (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t ** 2 * p2[1]
        pts.append((x, y))
    return pts


def chaikin(pts, iters=3):
    pts = list(pts)
    for _ in range(iters):
        out = [pts[0]]
        for i in range(len(pts) - 1):
            (ax, ay), (bx, by) = pts[i], pts[i + 1]
            out.append((ax * 0.75 + bx * 0.25, ay * 0.75 + by * 0.25))
            out.append((ax * 0.25 + bx * 0.75, ay * 0.25 + by * 0.75))
        out.append(pts[-1])
        pts = out
    return pts


def silk_ribbon(img, raw_pts, color_a, color_b, w0=7, w1=15):
    """smooth flowing ribbon strip with soft glow and a highlight thread."""
    pts = chaikin(raw_pts, 4)
    n = len(pts)
    widths = []
    for i in range(n):
        t = i / (n - 1)
        widths.append(w0 + (w1 - w0) * math.sin(math.pi * min(1.0, t)) ** 0.7)
    # soft glow underlay
    glow_polyline(img, pts, color_a, 9, alpha=65, blur=13, core_alpha=0)
    d = ImageDraw.Draw(img)
    for y_off, wd_scale, col, al in ((5, 0.55, (10, 4, 10), 110),
                                     (0, 1.0, None, 235),
                                     (-3, 0.34, (255, 220, 232), 115)):
        for i in range(n - 1):
            t = i / (n - 1)
            base = mix(color_a, color_b, t) if col is None else col
            a = al
            if col is None:  # keep the middle of the trail calmer
                a = int(118 + 112 * abs(t - 0.5) * 2)
            quad_pts = []
            for j in (i, i + 1):
                x, y = pts[j]
                x2, y2 = pts[min(n - 1, j + 1)]
                x1, y1 = pts[max(0, j - 1)]
                dx, dy = x2 - x1, y2 - y1
                ln = math.hypot(dx, dy) or 1.0
                nx, ny = -dy / ln, dx / ln
                hw = widths[j] * wd_scale / 2
                quad_pts.append((x + nx * hw, y + ny * hw + y_off))
            for j in (i + 1, i):
                x, y = pts[j]
                x2, y2 = pts[min(n - 1, j + 1)]
                x1, y1 = pts[max(0, j - 1)]
                dx, dy = x2 - x1, y2 - y1
                ln = math.hypot(dx, dy) or 1.0
                nx, ny = -dy / ln, dx / ln
                hw = widths[j] * wd_scale / 2
                quad_pts.append((x - nx * hw, y - ny * hw + y_off))
            d.polygon([(X(x), X(y)) for x, y in quad_pts], fill=L(base, a))


def neon_crack(img, start, length, color, seed, branches=2):
    """short tapered branching crack glowing softly -- NOT a lightning bolt."""
    rnd = random.Random(seed)
    sx, sy = start

    def walk(x, y, ang, total, w_start):
        pts = [(x, y)]
        remaining = total
        while remaining > 0:
            step = rnd.uniform(13, 22)
            ang += rnd.uniform(-0.42, 0.42)
            ang = max(0.25, min(1.45, ang))  # mostly downward
            x += math.cos(ang) * step
            y += abs(math.sin(ang)) * step
            pts.append((x, y))
            remaining -= step
        glow_polyline(img, pts, color, max(2.0, w_start), alpha=95, blur=8)
        d = ImageDraw.Draw(img)
        for i in range(len(pts) - 1):
            t = i / max(1, len(pts) - 1)
            wd = max(1, X(w_start * (1 - t) * 0.8 + 0.8))
            d.line([(X(pts[i][0]), X(pts[i][1])), (X(pts[i + 1][0]), X(pts[i + 1][1]))],
                   fill=L(mix(color, (255, 255, 255), 0.18), 212), width=wd)
        return pts

    main = walk(sx, sy, rnd.uniform(0.9, 1.35), length, 3.0)
    for b in range(branches):
        idx = rnd.randint(2, max(2, len(main) - 2))
        bx, by = main[idx]
        side = 1 if rnd.random() < 0.5 else -1
        walk(bx, by, 1.15 + side * rnd.uniform(0.4, 0.75),
             length * rnd.uniform(0.3, 0.5), 1.8)


def diamond_gem(img, cx, cy, s, color, glow=True, alpha=255):
    if glow:
        glow_dot(img, cx, cy, s * 1.15, color, alpha=95, blur=16)
    d = ImageDraw.Draw(img)
    pts = [(cx, cy - s), (cx + s, cy), (cx, cy + s), (cx - s, cy)]
    d.polygon([(X(x), X(y)) for x, y in pts],
              fill=L(mix(color, (255, 255, 255), 0.18), alpha))
    inner = [(cx, cy - s * 0.55), (cx + s * 0.55, cy), (cx, cy + s * 0.55), (cx - s * 0.55, cy)]
    d.polygon([(X(x), X(y)) for x, y in inner],
              fill=L(mix(color, (255, 255, 255), 0.38), alpha))
    top = [(cx, cy - s), (cx + s * 0.4, cy - s * 0.2), (cx, cy)]
    d.polygon([(X(x), X(y)) for x, y in top],
              fill=L(mix(color, (255, 255, 255), 0.65), int(alpha * 0.55)))


def crystal(img, cx, base_y, hgt, wid, color, lean=0, glow_alpha=90):
    tip = (cx + lean, base_y - hgt)
    glow_dot(img, cx, base_y - hgt * 0.55, hgt * 0.55, color, alpha=glow_alpha, blur=22)
    d = ImageDraw.Draw(img)
    pts = [tip, (cx + wid / 2, base_y - hgt * 0.45), (cx + wid / 2, base_y),
           (cx - wid / 2, base_y), (cx - wid / 2, base_y - hgt * 0.45)]
    d.polygon([(X(x), X(y)) for x, y in pts], fill=L(shade(color, 0.66)))
    left = [tip, (cx, base_y - hgt * 0.4), (cx, base_y), (cx - wid / 2, base_y),
            (cx - wid / 2, base_y - hgt * 0.45)]
    d.polygon([(X(x), X(y)) for x, y in left],
              fill=L(mix(color, (255, 255, 255), 0.14)))
    d.line([(X(tip[0]), X(tip[1])), (X(cx + lean * 0.3), X(base_y - 4))],
           fill=L(mix(color, (255, 255, 255), 0.5), 140), width=max(1, X(1.6)))


# ------------------------------------------------------------ finish --
def finish(img, seed=5):
    """vignette + top/bottom calm-down gradients + faint grain."""
    sw, sh = 320, 180
    vig = Image.new("RGBA", (sw, sh), (0, 0, 0, 0))
    px = vig.load()
    for yy in range(sh):
        for xx in range(sw):
            dx = (xx / sw - 0.5) * 2
            dy = (yy / sh - 0.47) * 2
            dist = math.sqrt(dx * dx * 0.72 + dy * dy)
            a = max(0.0, (dist - 0.62) / 0.75)
            alpha = int(125 * a ** 1.4)
            if yy > sh * 0.86:  # calm the very bottom (dock area)
                alpha = min(200, alpha + int(70 * (yy / sh - 0.86) / 0.14))
            if yy < sh * 0.1:   # calm the very top (status area)
                alpha = min(200, alpha + int(45 * (1 - yy / (sh * 0.1))))
            px[xx, yy] = (8, 5, 10, alpha)
    img = img.convert("RGBA")
    img.alpha_composite(vig.resize((IW, IH), Image.BICUBIC))
    out = img.convert("RGB").resize((W, H), Image.LANCZOS)
    noise = Image.effect_noise((W, H), 16).convert("RGB")
    out = Image.blend(out, noise, 0.022)
    out = ImageEnhance.Color(out).enhance(1.04)
    out = ImageEnhance.Contrast(out).enhance(1.02)
    return out


def save_jpeg(img, name):
    path = os.path.join(OUT, name)
    buf = io.BytesIO()
    q = 86
    while True:
        buf.seek(0)
        buf.truncate()
        img.save(buf, format="JPEG", quality=q, optimize=True)
        if buf.tell() < 175 * 1024 or q <= 62:
            break
        q -= 6
    with open(path, "wb") as f:
        f.write(buf.getvalue())
    # centre readability check: mean luminance where UI text sits
    crop = img.crop((440, 220, 840, 500)).convert("L")
    hist = crop.histogram()
    lum = sum(i * n for i, n in enumerate(hist)) / sum(hist)
    print(f"{name}: {buf.tell() // 1024} KB q={q} centre-lum={lum:.0f}")
    assert img.size == (1280, 720)
    assert buf.tell() < 180 * 1024


# ============================================================ ELLEN ===
def art_ellen():
    img = vgrad([(0.0, (24, 12, 22)), (0.45, (38, 18, 30)),
                 (0.75, (52, 27, 37)), (1.0, (33, 19, 26))])
    stars(img, 100, 7, ymax=430)
    # small square pixel moon, top-right corner (never a big round disc)
    square_moon(img, 1066, 50, 56, (255, 188, 208), (226, 146, 172), (255, 120, 165))
    sparkle(img, 1028, 132, 13, (255, 196, 216), 180)
    sparkle(img, 1168, 148, 9, (255, 214, 228), 140)
    glow_dot(img, 640, 520, 330, (255, 96, 140), alpha=26, blur=70)  # faint horizon blush

    # far burgundy mountains
    terrain(img, [(0, 532), (180, 456), (360, 516), (560, 440), (760, 522),
                  (980, 466), (1150, 526), (1280, 482)], 32,
            [(52, 30, 43), (59, 35, 47), (46, 26, 39)], 3, speckles=1, outline_alpha=28)
    # mid hill
    terrain(img, [(0, 576), (220, 546), (430, 582), (650, 550), (860, 586),
                  (1080, 556), (1280, 582)], 32,
            [(37, 25, 35), (43, 29, 39), (31, 21, 31)], 4,
            top_colors=[(65, 46, 53), (71, 51, 55)], speckles=2)

    # ruined watchtower silhouette on the left hill (balances the manor)
    block_mass(img, 202, 482, 268, 568, 22, [(29, 20, 31), (35, 24, 36), (25, 17, 27)], 43)
    block_mass(img, 194, 460, 276, 484, 20, [(24, 16, 27), (29, 20, 32)], 44, speckles=1)
    d = ImageDraw.Draw(img)
    d.rectangle([X(238), X(460), X(254), X(476)], fill=L((33, 19, 26)))  # broken notch
    glow_dot(img, 230, 512, 15, (255, 110, 160), alpha=85, blur=12)
    d.rectangle([X(223), X(503), X(237), X(519)], fill=L((232, 104, 146)))
    neon_crack(img, (248, 498), 34, (255, 110, 162), 73, branches=1)

    # --- blocky manor silhouette on the right hill ---
    mx0, mx1, mtop, mbot = 876, 1066, 448, 574
    block_mass(img, mx0, mtop, mx1, mbot, 24, [(30, 21, 32), (36, 25, 37), (26, 18, 28)], 41)
    d = ImageDraw.Draw(img)
    # apron-lace scallops along the eave (maid hint): mostly hidden under
    # the roof so only a soft lower arc row shows (drawn before the roof)
    x = mx0 + 10
    while x < mx1 - 12:
        d.ellipse([X(x), X(mtop - 15), X(x + 13), X(mtop + 2)], fill=L((233, 211, 222), 128))
        x += 15
    # stepped roof
    for i, (rw, ry) in enumerate([(206, 32), (164, 24), (112, 24), (56, 20)]):
        block_mass(img, mx0 - 8 + (206 - rw) // 2, mtop - 8 - ry - i * 20,
                   mx0 - 8 + (206 - rw) // 2 + rw, mtop - 6 - i * 20, 20,
                   [(21, 15, 26), (26, 18, 31)], 40 + i, outline_alpha=40)
    # chimney (no smoke puffs: dotted diagonals read as a glitch staircase)
    block_mass(img, 1026, mtop - 96, 1050, mtop - 30, 24, [(30, 22, 32)], 49)
    # lit pink windows (asymmetric heights, cross frames) + door
    for wx, wy, ws in [(900, 480, 22), (1000, 516, 20)]:
        glow_dot(img, wx + ws / 2, wy + ws / 2, 19, (255, 110, 160), alpha=100, blur=15)
        d.rectangle([X(wx), X(wy), X(wx + ws), X(wy + ws + 4)], fill=L((250, 140, 172)))
        d.rectangle([X(wx + ws / 2 - 2), X(wy), X(wx + ws / 2 + 2), X(wy + ws + 4)],
                    fill=L((122, 44, 66)))
        d.rectangle([X(wx), X(wy + ws / 2 - 2), X(wx + ws), X(wy + ws / 2 + 2)],
                    fill=L((122, 44, 66)))
    d.rectangle([X(950), X(520), X(975), X(mbot)], fill=L((16, 11, 20)))
    d.ellipse([X(948), X(514), X(977), X(536)], fill=L((16, 11, 20)))
    d.rectangle([X(966), X(546), X(970), X(550)], fill=L((255, 170, 198)))

    # --- stylized shark fin rising behind the foreground, far right ---
    # swept-back tip, convex leading edge, concave trailing edge
    fin_base_l, fin_base_r, fin_tip = (1078, 672), (1304, 672), (1194, 448)
    lead = quad_bezier(fin_base_l, (1102, 520), fin_tip, 30)
    trail = quad_bezier(fin_tip, (1224, 582), fin_base_r, 30)
    d.polygon([(X(px), X(py)) for px, py in lead + trail], fill=L((15, 13, 23)))
    # ONE rim light only (v1 had three parallel arcs reading as a rainbow)
    glow_polyline(img, lead, (255, 105, 155), 3.0, alpha=105, blur=7)
    glow_polyline(img, lead, (255, 196, 218), 1.5, alpha=210, blur=1)

    # --- foreground voxel ground ---
    terrain(img, [(0, 620), (240, 601), (480, 625), (720, 605), (960, 627),
                  (1280, 609)], 32,
            [(32, 22, 31), (39, 27, 35), (27, 19, 28), (45, 31, 39)], 5,
            top_colors=[(74, 51, 57), (66, 46, 52)], speckles=4)

    # --- lantern post with a maid bow tied low on it, left edge ---
    block_column(img, 104, 506, 644, 15, 15, [(24, 17, 26), (30, 21, 31)], 61)
    block_mass(img, 76, 494, 154, 506, 12, [(24, 17, 26)], 62, speckles=0)
    glow_dot(img, 141, 530, 24, (255, 120, 165), alpha=115, blur=17)
    d.rectangle([X(128), X(514), X(154), X(542)], fill=L((255, 158, 190)))
    d.rectangle([X(138), X(514), X(144), X(542)], fill=L((150, 52, 82)))
    d.polygon([(X(126), X(514)), (X(130), X(504)), (X(154), X(504)), (X(158), X(514))],
              fill=L((18, 12, 22)))
    # bow tied around the post, well below the lantern; loops angled up,
    # long tails hanging down the post (not a bowtie face)
    bow_c = (111, 586)
    pink, pink_d = (246, 96, 140), (196, 58, 104)
    for sgn in (-1, 1):
        loop = [(bow_c[0], bow_c[1]), (bow_c[0] + sgn * 36, bow_c[1] - 28),
                (bow_c[0] + sgn * 50, bow_c[1] - 6), (bow_c[0] + sgn * 38, bow_c[1] + 20)]
        d.polygon([(X(x), X(y)) for x, y in loop], fill=L(pink), outline=L(pink_d), width=X(2))
        tail = [(bow_c[0] + sgn * 7, bow_c[1] + 9), (bow_c[0] + sgn * 16, bow_c[1] + 46),
                (bow_c[0] + sgn * 26, bow_c[1] + 40), (bow_c[0] + sgn * 13, bow_c[1] + 15)]
        d.polygon([(X(x), X(y)) for x, y in tail], fill=L(pink_d))
        d.rectangle([X(bow_c[0] + sgn * 26 - 4), X(bow_c[1] - 14), X(bow_c[0] + sgn * 26 + 4),
                     X(bow_c[1] - 5)], fill=L((255, 205, 226), 185))
    d.rectangle([X(bow_c[0] - 10), X(bow_c[1] - 10), X(bow_c[0] + 10), X(bow_c[1] + 10)],
                fill=L(mix(pink, (255, 255, 255), 0.25)), outline=L(pink_d), width=X(2))

    # --- silky ribbon of neon light flowing along the foreground ---
    silk_ribbon(img, [(-30, 662), (170, 638), (360, 672), (560, 644),
                      (760, 674), (960, 648), (1120, 664), (1310, 644)],
                (255, 84, 136), (255, 150, 188), w0=6, w1=12)
    sparkle(img, 96, 622, 10, (255, 190, 214), 170)
    sparkle(img, 1186, 630, 9, (255, 190, 214), 150)

    # --- subtle neon crack in the foreground rock, bottom-left corner
    # (the tower crack above is the second one; manor stays clean) ---
    neon_crack(img, (118, 660), 42, (255, 96, 150), 71, branches=1)
    return finish(img)


# ============================================================ GRASS ===
def art_grass():
    # dusk (NOT daytime): deep teal sky -> muted warm horizon, dark centre
    img = vgrad([(0.0, (15, 36, 47)), (0.5, (29, 56, 61)),
                 (0.82, (56, 70, 61)), (1.0, (70, 76, 56))])
    stars(img, 38, 12, ymax=240, alpha=(30, 90), size=(2, 3), tint=(220, 240, 245))
    # small square Minecraft-style sun setting at the left horizon
    glow_dot(img, 82, 424, 66, (238, 150, 84), alpha=68, blur=28)
    d = ImageDraw.Draw(img)
    d.rectangle([X(48), X(390), X(116), X(458)], fill=L((233, 168, 96)))
    d.rectangle([X(60), X(402), X(104), X(446)],
                fill=L(mix((233, 168, 96), (255, 255, 255), 0.16), 170))
    # broken pixel dusk clouds in the top corners only (semi-transparent)
    pixel_cloud(img, 140, 58, 290, (54, 72, 80), (92, 104, 100), 13)
    pixel_cloud(img, 858, 42, 320, (50, 68, 78), (86, 100, 98), 14)
    glow_dot(img, 640, 520, 300, (240, 170, 110), alpha=20, blur=80)

    terrain(img, [(0, 472), (200, 414), (420, 466), (640, 404), (860, 462),
                  (1080, 424), (1280, 466)], 40,
            [(34, 66, 60), (41, 75, 65), (30, 59, 55)], 15,
            top_colors=[(49, 85, 73)], speckles=1, outline_alpha=30)
    terrain(img, [(0, 526), (260, 492), (520, 531), (800, 498), (1060, 533),
                  (1280, 506)], 32,
            [(30, 62, 46), (37, 71, 51), (26, 54, 42)], 16,
            top_colors=[(50, 86, 53), (57, 95, 58)], speckles=2)

    # --- blocky oak tree cropped by the right edge ---
    # wider trunk with roots, stepped diagonal branches into the canopy
    block_mass(img, 1146, 352, 1184, 586, 19, [(58, 42, 30), (66, 48, 34), (50, 36, 26)], 17)
    block_mass(img, 1124, 566, 1152, 590, 14, [(52, 38, 27)], 27, speckles=0)
    block_mass(img, 1180, 566, 1210, 590, 14, [(52, 38, 27)], 28, speckles=0)
    for (bx0, by0, bx1, by1) in [(1152, 372, 1092, 322), (1178, 366, 1222, 322),
                                (1158, 390, 1062, 352)]:
        steps = 4
        for si in range(steps + 1):
            fx = bx0 + (bx1 - bx0) * si / steps
            fy = by0 + (by1 - by0) * si / steps
            block_mass(img, fx - 9, fy - 9, fx + 9, fy + 9, 18, [(56, 41, 29)], 29, speckles=0)
    # canopy: overlapping leaf cubes in a rounded blob silhouette
    leaf_cols = [(27, 68, 38), (35, 82, 44), (23, 60, 34), (42, 95, 49)]
    canopy_squares = [
        (1108, 208, 44), (1152, 200, 44), (1196, 210, 42),
        (1046, 246, 44), (1094, 242, 46), (1142, 238, 46), (1190, 242, 45), (1234, 252, 42),
        (1012, 292, 44), (1060, 288, 46), (1108, 284, 46), (1156, 284, 46), (1204, 288, 44),
        (1044, 334, 42), (1092, 330, 44), (1140, 330, 44), (1188, 334, 42),
        (1084, 372, 40), (1128, 368, 40), (1172, 372, 38),
    ]
    for ci, (cx_, cy_, cs_) in enumerate(canopy_squares):
        front = [(39, 90, 47), (33, 80, 42), (46, 100, 52)]
        block_mass(img, cx_, cy_, cx_ + cs_, cy_ + cs_, 22,
                   front if ci % 3 else leaf_cols, 90 + ci, speckles=2)
    rnd = random.Random(22)
    d = ImageDraw.Draw(img)
    for _ in range(70):  # sunlit leaf pixels, kept INSIDE the canopy blob
        lx = rnd.uniform(1010, 1265)
        ly = rnd.uniform(205, 405)
        if ((lx - 1140) / 150) ** 2 + ((ly - 300) / 108) ** 2 > 0.82:
            continue
        s = rnd.uniform(4, 7)
        d.rectangle([X(lx), X(ly), X(lx + s), X(ly + s)],
                    fill=L(rnd.choice([(96, 140, 72), (80, 124, 62), (110, 154, 80)]),
                           rnd.randint(80, 150)))
    for vx in (1058, 1126):  # hanging vines from the canopy underside
        vy = 406
        while vy < 406 + rnd.randint(34, 58):
            d.rectangle([X(vx), X(vy), X(vx + 6), X(vy + 12)], fill=L((30, 70, 40)))
            d.rectangle([X(vx + 14), X(vy + 8), X(vx + 20), X(vy + 20)], fill=L((36, 82, 46)))
            vy += 18

    # --- foreground: grass strip over dark dirt ---
    terrain(img, [(0, 594), (280, 574), (560, 599), (840, 579), (1100, 601),
                  (1280, 585)], 32,
            [(62, 46, 34), (71, 53, 37), (54, 40, 30)], 23,
            top_colors=[(53, 97, 53), (61, 109, 59), (45, 85, 49)], top_frac=0.42,
            speckles=4, top_prob=1.0)
    # (no stone clusters in the dirt: rectangles read as little vents/panels)

    # little wooden fence on the left grass
    for fx in (54, 124, 194):
        block_mass(img, fx, 540, fx + 14, 592, 14, [(74, 55, 38), (64, 47, 32)], 24 + fx)
    d.rectangle([X(48), X(552), X(216), X(560)], fill=L((66, 48, 34)))
    d.rectangle([X(48), X(570), X(216), X(578)], fill=L((58, 42, 30)))

    # grass tufts + tiny flowers, hugging the edges
    rnd = random.Random(25)
    for _ in range(34):
        gx = rnd.choice([rnd.uniform(228, 330), rnd.uniform(1015, 1270)])  # keep off the fence
        gy = 596 + rnd.uniform(-24, 8)
        for b in range(3):
            lean = rnd.uniform(-5, 5)
            d.line([(X(gx + b * 5), X(gy)), (X(gx + b * 5 + lean), X(gy - rnd.uniform(10, 18)))],
                   fill=L(rnd.choice([(52, 100, 54), (44, 88, 48)]), 210), width=X(2.5))
    for _ in range(16):
        gx = rnd.choice([rnd.uniform(10, 280), rnd.uniform(1000, 1265)])
        gy = rnd.uniform(575, 605)
        c = rnd.choice([(240, 160, 190), (245, 240, 220), (246, 204, 110)])
        d.rectangle([X(gx), X(gy), X(gx + 5), X(gy + 5)], fill=L(c, 220))
    # fireflies drifting near the edges
    for _ in range(15):
        fx = rnd.choice([rnd.uniform(20, 330), rnd.uniform(950, 1260)])
        fy = rnd.uniform(380, 630)
        glow_dot(img, fx, fy, 7, (196, 232, 130), alpha=rnd.randint(60, 120), blur=7)
    return finish(img)


# ========================================================== DIAMOND ===
def art_diamond():
    img = vgrad([(0.0, (7, 15, 25)), (0.6, (10, 24, 36)), (1.0, (14, 36, 48))])
    # deep cave back wall: big, very faint blocks (depth without tile-grid glare)
    block_mass(img, 0, 0, W, H, 64, [(11, 25, 36), (12, 28, 39), (10, 23, 33)], 31,
               outline_alpha=9, speckles=0)
    glow_dot(img, 640, 380, 330, (0, 0, 0), alpha=44, blur=85)  # calm the centre tiles
    glow_dot(img, 170, 660, 250, (70, 190, 225), alpha=52, blur=60)
    glow_dot(img, 1120, 660, 230, (70, 190, 225), alpha=42, blur=60)
    glow_dot(img, 640, 660, 300, (90, 200, 235), alpha=18, blur=80)

    rock = [(20, 43, 57), (27, 53, 69), (16, 36, 48), (23, 47, 62)]
    # ceiling slab across the top, close in tone to the back wall
    block_mass(img, -20, -20, 1300, 92, 32, [(13, 29, 42), (17, 36, 50), (11, 24, 36)], 32,
               speckles=2, outline_alpha=30)
    # ONE stepped stalactite fused to the ceiling at each top corner
    for base_x in (92, 1150):
        for i, wdt in enumerate([70, 54, 38, 22]):
            block_mass(img, base_x - wdt / 2, 62 + i * 28, base_x + wdt / 2,
                       62 + (i + 1) * 28, 28, [(18, 39, 53), (22, 46, 60)], 33 + int(base_x) + i,
                       speckles=1, outline_alpha=42)
    # plain side walls (protruding steps read as stuck-on picture frames)
    block_mass(img, -20, 170, 140, 620, 32, rock, 35)
    block_mass(img, 1140, 150, 1300, 620, 32, rock, 36)
    d = ImageDraw.Draw(img)

    # cave floor
    terrain(img, [(0, 588), (320, 568), (640, 592), (960, 572), (1280, 592)], 32,
            [(18, 40, 54), (25, 51, 67), (14, 34, 46)], 39,
            top_colors=[(34, 68, 84), (29, 61, 77)], speckles=4)

    # diamond ore EMBEDDED in the rock (walls + floor), never floating:
    # small saturated gems clustered inside single rock cells
    ore = (92, 200, 232)
    for gx, gy in [(52, 252), (96, 368), (58, 486), (1220, 286), (1176, 424),
                   (1234, 524), (60, 200), (1214, 196)]:
        for dx, dy, s in [(0, 0, 10), (19, 11, 7), (-3, 23, 6)]:
            diamond_gem(img, gx + dx, gy + dy, s, ore)
    # (no loose floor gems: they read as stray sparkles/buttons on the dirt)

    # small dim crystal cluster on the distant centre horizon (depth cue,
    # low and faint so the centre text area stays calm)
    for cx, hgt, wid, lean in [(632, 36, 17, -4), (656, 26, 13, 5), (614, 20, 11, -7)]:
        crystal(img, cx, 598, hgt, wid, (52, 148, 188), lean=lean, glow_alpha=42)

    # glowing crystal clusters seated on the floor corners:
    # wide, saturated, gentle lean (not white sails/teeth)
    for cx, hgt, wid, lean, col in [(130, 88, 34, -6, (80, 202, 238)),
                                    (166, 58, 26, 6, (64, 186, 226)),
                                    (100, 44, 22, -9, (72, 194, 232))]:
        crystal(img, cx, 638, hgt, wid, col, lean=lean)
    for cx, hgt, wid, lean, col in [(1150, 60, 28, 6, (72, 194, 232)),
                                    (1184, 40, 20, 9, (58, 176, 216))]:
        crystal(img, cx, 642, hgt, wid, col, lean=lean)
    # faint light pools under the clusters
    for cx in (130, 1150):
        ov = Image.new("RGBA", (X(220), X(56)), (0, 0, 0, 0))
        od = ImageDraw.Draw(ov)
        od.ellipse([X(8), X(10), X(212), X(46)], fill=L((90, 200, 232), 66))
        ov = ov.filter(ImageFilter.GaussianBlur(X(12)))
        img.alpha_composite(ov, (X(cx - 110), X(618)))

    # sparkling cave dust near the glows, sparse in the centre
    rnd = random.Random(84)
    for _ in range(52):
        if rnd.random() < 0.72:
            dx = rnd.choice([rnd.uniform(0, 320), rnd.uniform(960, 1280)])
        else:
            dx = rnd.uniform(320, 960)
        dy = rnd.uniform(140, 640)
        s = rnd.uniform(2, 3.5)
        a = rnd.randint(30, 110) if 320 < dx < 960 else rnd.randint(60, 170)
        d.rectangle([X(dx), X(dy), X(dx + s), X(dy + s)],
                    fill=L((190, 240, 252), a))
    return finish(img)


# ============================================================ ENDER ===
def art_ender():
    img = vgrad([(0.0, (16, 8, 30)), (0.55, (26, 14, 44)),
                 (0.82, (38, 22, 58)), (1.0, (29, 18, 45))])
    stars(img, 170, 41, ymax=560, alpha=(60, 210), size=(2, 4), tint=(232, 220, 255))
    square_moon(img, 52, 46, 52, (214, 194, 240), (178, 156, 214), (190, 140, 255))
    sparkle(img, 132, 118, 11, (224, 196, 255), 170)
    glow_dot(img, 640, 560, 340, (150, 90, 220), alpha=30, blur=80)

    end_top = [(88, 81, 100), (96, 88, 108), (80, 74, 94)]
    body = [(50, 41, 68), (58, 47, 78), (43, 35, 59)]
    # distant floating islands, cropped by the frame edges and kept clear
    # of the crystal pillars below (no overlapping silhouettes)
    floating_island(img, -50, 300, 268, 28, end_top, body, 44, tip_x=122, drop_rows=5)
    floating_island(img, 990, 1330, 196, 28, end_top, body, 45, tip_x=1180, drop_rows=4)

    # chorus-plant silhouettes: stem with short diagonal stepped branches
    def chorus(bx, base_y, top_y, seed):
        rnd = random.Random(seed)
        d = ImageDraw.Draw(img)
        stem = (36, 25, 60)
        y = base_y
        while y > top_y:
            d.rectangle([X(bx - 9), X(y - 18), X(bx + 9), X(y)], fill=L(stem))
            if rnd.random() < 0.38 and y - top_y > 34:
                side = rnd.choice([-1, 1])
                for sidx in range(1, 4):  # diagonal branch, square by square
                    sx_ = bx + side * sidx * 12
                    sy_ = y - sidx * 11
                    d.rectangle([X(sx_ - 7), X(sy_ - 7), X(sx_ + 7), X(sy_ + 7)],
                                fill=L(stem))
                tx_, ty_ = bx + side * 48, y - 40
                d.rectangle([X(tx_ - 5), X(ty_ - 5), X(tx_ + 5), X(ty_ + 5)],
                            fill=L((226, 164, 252), 205))
            if rnd.random() < 0.3:  # pale bud on the stem (offset chosen ONCE)
                off = rnd.choice([-14, 9])
                d.rectangle([X(bx + off), X(y - 13), X(bx + off + 6), X(y - 7)],
                            fill=L((208, 146, 246), 180))
            y -= 18

    chorus(100, 270, 152, 46)
    chorus(1212, 198, 86, 47)

    # --- main floating island: tapers to a real tip inside the frame ---
    main_top = [(78, 72, 92), (84, 78, 98), (72, 66, 86)]  # closer to body: less shelf-line
    floating_island(img, 30, 1250, 548, 24, main_top, body, 48,
                    tip_x=640, drop_rows=7)

    # obsidian pillars with glowing end crystals (kept off-centre and
    # clear of the far islands' silhouettes)
    obsidian = [(25, 17, 40), (32, 21, 49), (20, 13, 33)]
    crystal_col = (206, 130, 250)
    PILL_L_X, PILL_L_TOP = 318, 302
    block_column(img, PILL_L_X, PILL_L_TOP, 552, 54, 18, obsidian, 51)
    crystal(img, PILL_L_X + 27, PILL_L_TOP - 6, 44, 30, crystal_col, glow_alpha=110)
    PILL_R_X, PILL_R_TOP = 922, 348
    block_column(img, PILL_R_X, PILL_R_TOP, 552, 54, 18, obsidian, 53)
    crystal(img, PILL_R_X + 27, PILL_R_TOP - 6, 36, 26, crystal_col, glow_alpha=98)

    # drifting purple motes around the crystals and island edges
    rnd = random.Random(96)
    for _ in range(42):
        zone = rnd.random()
        if zone < 0.4:
            mx, my = PILL_L_X + 28 + rnd.uniform(-90, 90), rnd.uniform(210, 330)
        elif zone < 0.7:
            mx, my = PILL_R_X + 28 + rnd.uniform(-80, 80), rnd.uniform(260, 370)
        else:
            mx = rnd.choice([rnd.uniform(0, 260), rnd.uniform(1020, 1280)])
            my = rnd.uniform(330, 620)
        if rnd.random() < 0.3:
            glow_dot(img, mx, my, 6, (205, 150, 255), alpha=rnd.randint(50, 110), blur=8)
        else:
            s = rnd.uniform(2.5, 5)
            d = ImageDraw.Draw(img)
            d.rectangle([X(mx), X(my), X(mx + s), X(my + s)],
                        fill=L((220, 180, 255), rnd.randint(70, 160)))
    return finish(img)


def main():
    os.makedirs(OUT, exist_ok=True)
    scenes = [
        ("art2_ellen.jpg", art_ellen),
        ("art2_grass.jpg", art_grass),
        ("art2_diamond.jpg", art_diamond),
        ("art2_ender.jpg", art_ender),
    ]
    for name, fn in scenes:
        save_jpeg(fn(), name)
    print("done ->", OUT)


if __name__ == "__main__":
    main()
