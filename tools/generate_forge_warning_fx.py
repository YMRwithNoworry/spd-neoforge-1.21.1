"""Bake the Forging Gaze ground warning for Photon 2.2.9."""
import math

from generate_newborn_cage_fx import emitter, texture, save
from generate_grudge_fire_tornado_fx import ASSETS, compound, floating, list_tag, string, write_root


def material(sprite):
    data = compound({
        "texture": string(f"spd:textures/particle/{sprite}.png"),
        "hdrMode": string("ADDITIVE"),
        "hdr": compound({"color": list_tag(5, [.42, .055, .018, 1])}),
        "discardThreshold": floating(.012),
    })
    path = ASSETS / f"photon_fx/material/spd_{sprite}.material.nbt"
    path.write_bytes(write_root({"type": string("material"), "data": compound({
        "type": string("texture"), "data": data,
    })}))


def sector(angle, n):
    return abs(math.remainder(angle, math.tau / n))


def seal(x, y):
    # 240 texels from the centre to the danger boundary. Leave a halo outside.
    x, y = x - 255.5, y - 255.5
    r, a = math.hypot(x, y), math.atan2(y, x)
    tooth = sector(a, 12) * r
    spoke = sector(a, 4) * r
    if abs(r - 240) < 2.6 or abs(r - 26) < 2:
        return 255, 208, 128, 255
    if abs(r - 240) < 7 or abs(r - 26) < 5:
        return 245, 16, 23, 255
    if 212 < r < 231 and sector(a, 96) * r < (3 if tooth < 5 else 1.6):
        return 255, 92, 32, 235
    if abs(r - 209) < 1.6 or (abs(r - 198) < 2 and tooth > 20):
        return 255, 51, 24, 235
    if min(abs(r - 175 - tooth), abs(r - 187 - tooth)) < 4 and tooth < 18:
        return 255, 155, 65, 255
    if spoke < 1.6 and 12 < r < 173:
        return 255, 72, 25, 235
    if r < 11 or (tooth < 3 and 34 < r < 48):
        return 255, 223, 159, 255
    # Jagged branching fissures, with gaps to keep the floor legible.
    crack = sector(a + .026 * math.sin(.15*r + 8*a) + .012 * math.sin(.41*r), 8) * r
    if 38 < r < 193 and crack < 1.7:
        return 224, 24, 18, 197
    glow = math.exp(-abs(r-240)/10) + math.exp(-abs(r-26)/13)
    return 186, 2, 19, min(240, int(205 * glow) + (47 if r < 240 else 0))


def timer(x, y):
    x, y = x - 127.5, y - 127.5
    r, a = math.hypot(x, y), math.atan2(y, x)
    inset = sector(a, 8) * r
    if abs(r - 114) < 2 or (abs(r - 88 - inset) < 3 and inset < 18):
        return 255, 243, 198, 255
    if abs(r - 114) < 6 or (abs(r - 103) < 2 and inset > 20):
        return 255, 104, 9, 255
    return 255, 62, 6, int(175 * math.exp(-abs(r - 114)/7))


def flare(x, y):
    u, v = abs(x-31.5)/32, y/128
    alpha = max(0, 1-u)**4 * math.sin(math.pi*v)**.65
    return 255, int(35 + 185*alpha), int(12 + 115*alpha), int(255*alpha)


def main():
    for sprite, w, h, fn in [('forge_seal', 512, 512, seal), ('forge_timer', 256, 256, timer),
                             ('forge_flare', 64, 128, flare)]:
        texture(sprite, w, h, fn)
        material(sprite)
    # TileParticleRenderer uses corners at +/-1. Size is the half-extent.
    half = 10 * 256 / 240
    layers = [
        emitter("forge_boundary", [0, .016, 0], (half, half, 1), "forge_seal", lifetime=40),
        emitter("forge_beacon", [0, 2.5, 0], (.72, 3, 1), "forge_flare",
                mode="VerticalBillboard", lifetime=40),
        emitter("forge_sparks", [0, .1, 0], (.09, .48, 1), "forge_flare",
                mode="VerticalBillboard", speed=2.4, radius=9.95, rate=3, lifetime=12, count=36),
    ]
    for n in range(12):
        a = n * math.tau / 12
        layers.append(emitter(f"forge_spike_{n}", [10*math.cos(a), .77, 10*math.sin(a)],
                              (.35, 1, 1), "forge_flare", mode="VerticalBillboard", lifetime=40))
    save("forge_seal", layers)
    save("forge_timer", [emitter("forge_countdown", [0, .055, 0], (10, 10, 1), "forge_timer", lifetime=40)])


if __name__ == "__main__":
    main()
