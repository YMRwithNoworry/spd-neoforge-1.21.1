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
    spoke = abs(math.remainder(angle, math.pi / 6))
    diamond = abs(abs(x) + abs(y) - 49) < 1.4
    rotated = abs(math.sqrt(2) * max(abs(x), abs(y)) - 49) < 1.4
    if abs(radius - 59) < 1.8 or (49 < radius < 59 and spoke < 0.032):
        return (252, 87, 101, 255)
    if abs(radius - 49) < 1.3 or diamond or rotated or abs(radius - 12) < 1.35:
        return (193, 29, 53, 245)
    if radius < 62:
        return (65, 4, 19, 98 if radius > 46 else 45)
    return (0, 0, 0, 0)


def liquid_pixel(x, y):
    sway = round(2.0 * math.sin(y * 0.23) + math.sin(y * 0.53))
    width = 6 + round(1.4 * math.cos(y * 0.44))
    offset = x - 11 - sway
    if abs(offset) > width:
        if offset == width + 3 and (y * 7 + x) % 21 < 4:
            return (126, 26, 44, 215)
        return (0, 0, 0, 0)
    if offset == -width + 1:
        return (105, 34, 53, 255)
    if offset < -1 and (x + y * 2) % 17 < 4:
        return (133, 91, 109, 255)
    if offset == width - 1:
        return (54, 11, 27, 255)
    return (10 + (x * 7 + y * 3) % 9, 6, 15, 255)


def seal_pixel(x, y):
    x, y = x - 63.5, y - 63.5
    r = math.hypot(x, y)
    angle = math.atan2(y, x)
    rim = 55.5 + 1.6 * math.sin(13 * angle) + 0.8 * math.sin(27 * angle)
    if abs(r - rim) < 0.85:
        return (170, 41, 59, 255)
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
            radius=0.0, rate=1.0, lifetime=24, count=1, color=0xFFFFFFFF):
    transform = compound({
        "_childrenId": list_tag(8, []), "_parentId": string(str(uuid.UUID(int=0))),
        "localRotation": list_tag(5, [0, 0, 0, 1]), "localScale": list_tag(5, [1, 1, 1]),
        "id": string(str(uuid.uuid5(uuid.NAMESPACE_URL, f"spd:newborn_cage/{name}"))),
        "localPosition": list_tag(5, position),
    })
    config = compound({
        "duration": integer(100), "looping": byte(1), "simulationSpace": string("Local"),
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
