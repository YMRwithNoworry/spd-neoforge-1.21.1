#!/usr/bin/env python3
"""Generate Photon2 resources for a pixel-art flame tornado funnel."""
from __future__ import annotations

import gzip
import math
import struct
import uuid
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets"
FX_ID = "spd:grudge_fire_tornado"
MATERIAL_PATH = "file(assets/photon_fx/material/spd_grudge_fire_pixel.material.nbt)"


def tag(tag_type: int, value):
    return tag_type, value


def byte(value: int): return tag(1, value)
def short(value: int): return tag(2, value)
def integer(value: int):
    value = ((int(value) + 2**31) % 2**32) - 2**31
    return tag(3, value)
def floating(value: float): return tag(5, value)
def string(value: str): return tag(8, value)
def compound(value: dict): return tag(10, value)
def list_tag(element_type: int, values: list): return tag(9, (element_type, values))


def write_string(value: str) -> bytes:
    encoded = value.encode("utf-8")
    return struct.pack(">H", len(encoded)) + encoded


def write_payload(entry) -> bytes:
    kind, value = entry
    if kind == 1:
        return struct.pack(">b", value)
    if kind == 2:
        return struct.pack(">h", value)
    if kind == 3:
        return struct.pack(">i", value)
    if kind == 5:
        return struct.pack(">f", value)
    if kind == 8:
        return write_string(value)
    if kind == 9:
        element_type, children = value
        return bytes((element_type,)) + struct.pack(">i", len(children)) + b"".join(
            write_payload(child if isinstance(child, tuple) and len(child) == 2 and isinstance(child[0], int)
                          else (element_type, child))
            for child in children
        )
    if kind == 10:
        payload = bytearray()
        for name, child in value.items():
            child_type, child_value = child
            payload.append(child_type)
            payload.extend(write_string(name))
            payload.extend(write_payload((child_type, child_value)))
        payload.append(0)
        return bytes(payload)
    raise ValueError(f"Unsupported NBT type: {kind}")


def write_root(root: dict) -> bytes:
    return b"\x0a\x00\x00" + write_payload(compound(root))


def number_function(value: float, integer_value: bool = False):
    number = integer(round(value)) if integer_value else floating(value)
    return compound({"type": string("constant"), "data": compound({"number": number})})


def number_function3(x: float, y: float, z: float):
    return list_tag(10, [number_function(x), number_function(y), number_function(z)])


def texture_material() -> dict:
    return {
        "type": string("material"),
        "data": compound({
            "type": string("texture"),
            "data": compound({
                "softParticles": compound({"_enable": byte(0)}),
                "hdrMode": string("ADDITIVE"),
                "pixelArt": compound({"_enable": byte(1), "bits": integer(4)}),
                "litParticles": compound({"intensity": floating(1.35), "_enable": byte(1)}),
                "discardThreshold": floating(0.08),
                "texture": string("spd:textures/particle/grudge_fire_pixel.png"),
                "hdr": compound({"color": list_tag(5, [0.0, 0.0, 0.0, 1.0])}),
            }),
        }),
    }


def material_reference() -> dict:
    return compound({
        "type": string("ui_resource_material"),
        "data": compound({"resourcePath": string(MATERIAL_PATH)}),
    })


def render_settings() -> dict:
    blend = compound({
        "srcColorFactor": string("SRC_ALPHA"),
        "blendFunc": string("ADD"),
        "enableBlend": byte(1),
        "srcAlphaFactor": string("ONE"),
        "dstColorFactor": string("ONE_MINUS_SRC_ALPHA"),
        "dstAlphaFactor": string("ZERO"),
    })
    slot = compound({
        "cull": byte(0),
        "blendMode": blend,
        "material": material_reference(),
        "renderStateSource": string("MATERIAL"),
        "depthMask": byte(0),
        "depthTest": byte(1),
    })
    return compound({
        "cull": compound({"_enable": byte(0)}),
        "orderInLayer": integer(0),
        "customMask": compound({"_enable": byte(0)}),
        "compositeMode": string("INHERIT"),
        "layer": string("Translucent"),
        "useGPUInstance": byte(0),
        "vertexSortingMode": string("NONE"),
        "materials": compound({"payload": list_tag(10, [slot]), "uid": integer(1)}),
        "renderMode": string("Billboard"),
        "shade": byte(0),
        "useBlockUV": byte(0),
        "tangent": byte(0),
        "modelPivot": list_tag(5, [0.0, 0.0, 0.0]),
        "velocityScale": floating(0.0),
        "lengthScale": floating(2.0),
    })


def emitter_config(*, rate, lifetime, speed, size, color, radius, angle, orbit):
    return compound({
        "duration": integer(90),
        "looping": byte(1),
        "startLifetime": number_function(lifetime, integer_value=True),
        "lifetimeMode": string("Once"),
        "startSpeed": number_function(speed),
        "startSize": number_function3(*size),
        "startRotation": number_function3(0.0, 0.0, 0.0),
        "startColor": compound({"type": string("color"), "data": compound({"number": integer(color)})}),
        "simulationSpace": string("Local"),
        "maxParticles": integer(700),
        "emission": compound({"emissionRate": number_function(rate)}),
        "shape": compound({
            "shape": compound({
                "type": string("cone"),
                "data": compound({
                    "angle": floating(angle),
                    "radius": floating(radius),
                    "radiusThickness": floating(0.72),
                    "arc": floating(360.0),
                }),
            }),
        }),
        "velocityOverLifetime": compound({
            "_enable": byte(1),
            "space": string("Local"),
            "orbitalMode": string("AngularVelocity"),
            "orbital": number_function3(0.0, orbit, 0.0),
        }),
        "renderer": render_settings(),
    })


def make_emitter(name: str, *, position, rate, lifetime, speed, size, color, radius, angle, orbit):
    emitter_id = str(uuid.uuid5(uuid.NAMESPACE_URL, name))
    transform = compound({
        "_childrenId": list_tag(8, []),
        "_parentId": string("00000000-0000-0000-0000-000000000000"),
        "localRotation": list_tag(5, [0.0, 0.0, 0.0, 1.0]),
        "localScale": list_tag(5, [1.0, 1.0, 1.0]),
        "id": string(emitter_id),
        "localPosition": list_tag(5, list(position)),
    })
    data = compound({
        "transform": transform,
        "version": integer(2),
        "name": string(name),
        "config": emitter_config(
            rate=rate, lifetime=lifetime, speed=speed, size=size, color=color,
            radius=radius, angle=angle, orbit=orbit,
        ),
    })
    return compound({"type": string("particle_emitter"), "data": data})


def make_fx() -> bytes:
    # Staggered, narrow upward cones make a tapered stem that widens into a crown.
    # Opposing orbit directions give the flame bands a visible rolling twist.
    emitters = [
        make_emitter(
            "funnel_ground_stem", position=(0.0, 0.0, 0.0), rate=7.0,
            lifetime=24, speed=4.0, size=(0.48, 1.3, 0.48), color=0xFFFF4312,
            radius=0.12, angle=8.0, orbit=13.0,
        ),
        make_emitter(
            "funnel_lower_band", position=(0.0, 0.9, 0.0), rate=7.0,
            lifetime=21, speed=3.6, size=(0.62, 1.45, 0.62), color=0xFFFF6415,
            radius=0.28, angle=10.0, orbit=-11.0,
        ),
        make_emitter(
            "funnel_mid_band", position=(0.0, 1.8, 0.0), rate=6.5,
            lifetime=19, speed=3.2, size=(0.78, 1.55, 0.78), color=0xFFFF8617,
            radius=0.58, angle=11.0, orbit=12.0,
        ),
        make_emitter(
            "funnel_upper_band", position=(0.0, 2.7, 0.0), rate=6.0,
            lifetime=17, speed=2.9, size=(0.92, 1.6, 0.92), color=0xFFFF5214,
            radius=0.98, angle=13.0, orbit=-10.0,
        ),
        make_emitter(
            "funnel_flared_band", position=(0.0, 3.45, 0.0), rate=5.0,
            lifetime=16, speed=2.5, size=(1.12, 1.5, 1.12), color=0xFFFF7417,
            radius=1.42, angle=16.0, orbit=9.0,
        ),
        make_emitter(
            "funnel_fire_crown", position=(0.0, 4.15, 0.0), rate=6.0,
            lifetime=15, speed=1.5, size=(1.3, 1.0, 1.3), color=0xFFFF9A1C,
            radius=1.55, angle=48.0, orbit=-8.0,
        ),
        make_emitter(
            "funnel_crown_embers", position=(0.0, 4.35, 0.0), rate=2.5,
            lifetime=12, speed=4.4, size=(0.24, 0.48, 0.24), color=0xFFFFE2A0,
            radius=1.75, angle=56.0, orbit=5.0,
        ),
    ]
    return gzip.compress(write_root({
        "version": integer(5),
        "fxData": compound({"fxObjects": list_tag(10, emitters)}),
    }), mtime=0)


def png_chunk(kind: bytes, content: bytes) -> bytes:
    body = kind + content
    return struct.pack(">I", len(content)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)


def fire_sprite() -> bytes:
    width, height = 32, 64
    rows = bytearray()
    tongues = ((16.0, 2, 7.8, 0.0), (8.0, 10, 4.0, -0.16), (24.0, 8, 4.2, 0.15))
    for y in range(height):
        rows.append(0)
        vertical = y / (height - 1)
        for x in range(width):
            active = False
            nearest = 99.0
            for center, tip, base_width, drift in tongues:
                if y < tip:
                    continue
                progress = (y - tip) / (height - tip - 1)
                width_here = max(0.7, base_width * (0.12 + 0.9 * math.sin(progress * math.pi / 2)))
                center_here = center + drift * y + math.sin(y * 0.55 + center) * 1.15
                distance = abs(x - center_here)
                if distance <= width_here:
                    active = True
                    nearest = min(nearest, distance / width_here)
            if not active:
                rows.extend((0, 0, 0, 0))
                continue
            core = max(0.0, 1.0 - nearest)
            if core > 0.72:
                rgb = (255, 238, 142)
            elif core > 0.43:
                rgb = (255, 183, 39)
            elif core > 0.17:
                rgb = (255, 91, 17)
            else:
                rgb = (184, 28, 10)
            alpha = int(218 + 37 * core)
            if y < 12:
                alpha = int(alpha * (0.62 + 0.38 * vertical))
            rows.extend((*rgb, alpha))
    header = struct.pack(">2I5B", width, height, 8, 6, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", header) + png_chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + png_chunk(b"IEND", b"")


def main():
    fx_path = ASSETS / "spd/fx/grudge_fire_tornado.fx"
    material_path = ASSETS / "photon_fx/material/spd_grudge_fire_pixel.material.nbt"
    texture_path = ASSETS / "spd/textures/particle/grudge_fire_pixel.png"
    fx_path.parent.mkdir(parents=True, exist_ok=True)
    material_path.parent.mkdir(parents=True, exist_ok=True)
    texture_path.parent.mkdir(parents=True, exist_ok=True)
    fx_path.write_bytes(make_fx())
    material_path.write_bytes(write_root(texture_material()))
    texture_path.write_bytes(fire_sprite())
    print(f"Generated {FX_ID}: {fx_path.relative_to(ROOT)}")


if __name__ == "__main__":
    main()