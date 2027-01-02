#!/usr/bin/env python3
"""Generate the Photon2 sigil and black-liquid cage used by Newborn."""
import gzip
import math
import struct
import uuid
import zlib

from generate_grudge_fire_tornado_fx import (
    ASSETS, byte, compound, floating, integer, list_tag, number_function,
    number_function3, png_chunk, string, write_root,
)

RADIUS = 1.65


def texture(name, width, height, pixel):
    rows = b"".join(b"\x00" + b"".join(bytes(pixel(x, y)) for x in range(width)) for y in range(height))
    data = b"\x89PNG\r\n\x1a\n"
    data += png_chunk(b"IHDR", struct.pack(">2I5B", width, height, 8, 6, 0, 0, 0))
    data += png_chunk(b"IDAT", zlib.compress(rows, 9)) + png_chunk(b"IEND", b"")
    path = ASSETS / f"spd/textures/particle/{name}.png"
    path.write_bytes(data)


def sigil_pixel(x, y):
    x, y = x - 63.5, y - 63.5
    radius, angle = math.hypot(x, y), math.atan2(y, x)
    # A slit pupil surrounded by six broken, branching veins and a toothed outer seal.
    sector = math.remainder(angle, math.pi / 3)
    vein = abs(sector + .065 * math.sin(radius * .44) + .025 * math.cos(radius)) * radius
    branch = abs(vein - .52 * (radius - 32))
    eye = abs(abs(y) + .016 * x * x - 10)
    if (abs(x) < 2 and abs(y) < 8) or abs(radius - 59) < 1 or (eye < 1.25 and abs(x) < 26):
        return (255, 203, 190, 255)
    tooth = abs(math.remainder(angle, math.pi / 12))
    if (radius < 57 and radius > 48 + tooth * 75) or (22 < radius < 53 and min(vein, branch) < 1.3):
        return (255, 30, 60, 255)
    if 56 < radius < 62 or (radius < 48 and abs(radius - 40) < 1 and tooth < .09):
        return (149, 4, 37, 240)
    if radius < 56:
        return (35, 2, 16, 110 if vein > 3 else 190)
    return (0, 0, 0, 0)


def flare_pixel(x, y):
    x, y = abs(x - 15.5), abs(y - 15.5)
    d = math.hypot(x, y)
    if d < 3 or min(x, y) < 1 and d < 11:
        return (255, 243, 217, 255)
    return (255, 16, 52, round(255 * max(0, 1 - d / 16) ** 2))


def liquid_pixel(x, y):
    sway = round(2.0 * math.sin(y * 0.23) + math.sin(y * 0.53))
    width = 6 + round(1.4 * math.cos(y * 0.44))
    offset = x - 11 - sway
    if abs(offset) > width:
        if offset == width + 3 and (y * 7 + x) % 21 < 4:
            return (126, 26, 44, 215)
        return (0, 0, 0, 0)
    if offset == -width + 1:
        return (250, 22, 50, 255)
    if offset < -1 and (x + y * 2) % 17 < 4:
        return (174, 15, 42, 255)
    if abs(offset + round(2 * math.sin(y * .55))) <= 1:
        return (255, 166, 139, 255) if y % 12 < 3 else (211, 6, 31, 255)
    if offset == width - 1:
        return (54, 11, 27, 255)
    return (10 + (x * 7 + y * 3) % 9, 6, 15, 255)


def seal_pixel(x, y):
    x, y = x - 63.5, y - 63.5
    r = math.hypot(x, y)
    angle = math.atan2(y, x)
    rim = 55.5 + 1.6 * math.sin(13 * angle) + 0.8 * math.sin(27 * angle)
    if abs(r - rim) < 0.85:
        return (255, 91, 85, 255)
    if abs(r - rim) < 4.1 or abs(r - 48) < 1.1:
        return (22, 8, 19, 250)
    if abs(r - rim + 2) < 5.6:
        return (113, 12, 38, 100)
    return (0, 0, 0, 0)


def save_material(texture_name):
    material = {"type": string("material"), "data": compound({"type": string("texture"), "data": compound({
        "texture": string(f"spd:textures/particle/{texture_name}.png"),
        "hdrMode": string("ADDITIVE"),
        "hdr": compound({"color": list_tag(5, [0.0, 0.0, 0.0, 1.0])}),
        "discardThreshold": floating(0.08),
        "pixelArt": compound({"_enable": byte(1), "bits": integer(128)}),
        "litParticles": compound({"_enable": byte(1), "intensity": floating(1.0)}),
    })})}
    (ASSETS / f"photon_fx/material/spd_{texture_name}.material.nbt").write_bytes(write_root(material))


def renderer(texture_name, mode):
    slot = compound({
        "material": compound({"type": string("ui_resource_material"), "data": compound({
            "resourcePath": string(f"file(assets/photon_fx/material/spd_{texture_name}.material.nbt)"),
        })}),
        "renderStateSource": string("MATERIAL"), "depthMask": byte(0), "depthTest": byte(1), "cull": byte(0),
        "blendMode": compound({
            "enableBlend": byte(1), "blendFunc": string("ADD"),
            "srcColorFactor": string("SRC_ALPHA"), "dstColorFactor": string("ONE_MINUS_SRC_ALPHA"),
            "srcAlphaFactor": string("ONE"), "dstAlphaFactor": string("ONE_MINUS_SRC_ALPHA"),
        }),
    })
    return compound({
        "layer": string("Translucent"), "renderMode": string(mode), "shade": byte(0), "useGPUInstance": byte(0),
        "materials": compound({"payload": list_tag(10, [slot]), "uid": integer(1)}),
    })


def emitter(name, position, size, sprite, *, mode="Horizontal", delay=0, speed=0.0,
            radius=0.0, rate=1.0, lifetime=24, count=1, color=0xFFFFFFFF, space="Local"):
    # Photon horizontal quads extend from -size to +size. Author them in block diameters.
    if mode == "Horizontal":
        size = (size[0] / 2, size[1] / 2, size[2])
    transform = compound({
        "_childrenId": list_tag(8, []), "_parentId": string(str(uuid.UUID(int=0))),
        "localRotation": list_tag(5, [0, 0, 0, 1]), "localScale": list_tag(5, [1, 1, 1]),
        "id": string(str(uuid.uuid5(uuid.NAMESPACE_URL, f"spd:newborn_cage/{name}"))),
        "localPosition": list_tag(5, position),
    })
    config = compound({
        "duration": integer(100), "looping": byte(1), "simulationSpace": string(space),
        "startDelay": number_function(delay, integer_value=True),
        "startLifetime": number_function(lifetime, integer_value=True), "startSpeed": number_function(speed),
        "startSize": number_function3(*size), "startRotation": number_function3(0, 0, 0),
        "startColor": compound({"type": string("color"), "data": compound({"number": integer(color)})}),
        "maxParticles": integer(count), "emission": compound({"emissionRate": number_function(rate)}),
        "shape": compound({"shape": compound({"type": string("cone"), "data": compound({
            "angle": floating(0), "radius": floating(radius),
            "radiusThickness": floating(0.30), "arc": floating(360),
        })})}),
        "renderer": renderer(sprite, mode),
    })
    return compound({"type": string("particle_emitter"), "data": compound({
        "version": integer(2), "name": string(name), "transform": transform, "config": config,
    })})


def save(name, emitters):
    root = {"version": integer(5), "fxData": compound({"fxObjects": list_tag(10, emitters)})}
    (ASSETS / f"spd/fx/{name}.fx").write_bytes(gzip.compress(write_root(root), mtime=0))


def main():
    texture("newborn_sigil", 128, 128, sigil_pixel)
    texture("newborn_liquid", 24, 48, liquid_pixel)
    texture("newborn_cage_seal", 128, 128, seal_pixel)
    for name in ("newborn_sigil", "newborn_liquid", "newborn_cage_seal"):
        save_material(name)
    texture("newborn_flare", 32, 32, flare_pixel)
    save_material("newborn_flare")
    save("newborn_pulse", [
        emitter("iris", [0, .06, 0], (13, 13, 1), "newborn_sigil", lifetime=40),
        emitter("blood_rim", [0, .12, 0], (.17, .72, .17), "newborn_flare",
                mode="VerticalBillboard", radius=6, rate=4, lifetime=9, count=36, speed=.85),
    ])
    save("newborn_ripple", [
        emitter("rupture", [0, .14, 0], (2.28, 2.28, 1), "newborn_cage_seal", lifetime=40),
        emitter("edge", [0, .22, 0], (.045, .45, .045), "newborn_flare",
                mode="VerticalBillboard", radius=1, rate=7, lifetime=6, count=42, speed=.65),
    ])
    save("newborn_lock", [
        emitter("target", [0, .09, 0], (1.95, 1.95, 1), "newborn_sigil", lifetime=36),
        emitter("beacon", [0, .72, 0], (.6, 2.8, .6), "newborn_flare", mode="VerticalBillboard"),
    ])
    save("newborn_thread", [
        emitter(f"nerve_{i}", [i / 24, 0, 0], (.056, .23, .16), "newborn_flare",
                mode="VerticalBillboard", lifetime=36) for i in range(1, 24)
    ])
    save("newborn_dash", [
        emitter("afterimage", [0, 1.1, 0], (.78, 2.25, .78), "newborn_liquid",
                mode="VerticalBillboard", lifetime=5, count=5, space="World", color=0xACFFFFFF),
        emitter("streak", [0, .93, 0], (.96, 1.75, .96), "newborn_flare",
                mode="VerticalBillboard", lifetime=4, count=4, space="World"),
        emitter("shreds", [0, .28, 0], (.22, .72, .22), "newborn_flare",
                mode="VerticalBillboard", radius=.65, rate=5, lifetime=8, count=40, speed=2, space="World"),
    ])
    save("newborn_sigil", [
        emitter("warning_sigil", [0, 0.036, 0], (3.62, 3.62, 1), "newborn_sigil", lifetime=76),
        emitter("rising_embers", [0, 0.04, 0], (0.055, 0.12, 0.055), "newborn_liquid",
                mode="VerticalBillboard", speed=0.4, radius=1.58, rate=0.8, lifetime=15, count=15,
                color=0xD7FF899C),
    ])
    cage = [
        emitter("liquid_base", [0, 0.043, 0], (3.97, 3.97, 1), "newborn_cage_seal"),
        emitter("liquid_crown", [0, 2.94, 0], (3.97, 3.97, 1), "newborn_cage_seal", delay=7),
        emitter("liquid_spray", [0, 0.05, 0], (0.16, 0.54, 0.16), "newborn_liquid",
                mode="VerticalBillboard", speed=1.9, radius=1.76, rate=1.6, count=34),
    ]
    for i in range(14):
        a = math.tau * i / 14
        radius = RADIUS + 0.12
        for tier in range(3):
            turn = a + (tier - 1) * 0.024 * (1 if i % 2 else -1)
            cage.append(emitter(
                f"liquid_bar_{i}_{tier}", [radius * math.cos(turn), 0.52 + tier * 0.96, radius * math.sin(turn)],
                (0.46 + (i % 3) * 0.035, 1.05, 0.46), "newborn_liquid", mode="VerticalBillboard",
                delay=tier * 3 + i % 2, lifetime=35 + i % 5,
            ))
    save("newborn_cage", cage)


if __name__ == "__main__":
    main()
