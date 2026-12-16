#!/usr/bin/env python3
"""Generate pixelated Photon2 trails for the Bloodthirst Sickle."""
from __future__ import annotations

import gzip
import math
import random
import struct
import uuid
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets"
MATERIAL_PATH = "file(assets/photon_fx/material/spd_bloodthirst_sickle.material.nbt)"
TEXTURE = "spd:textures/particle/bloodthirst_sickle_particle.png"


def byte(value: int): return 1, value
def integer(value: int):
    value = ((int(value) + 2**31) % 2**32) - 2**31
    return 3, value
def floating(value: float): return 5, value
def string(value: str): return 8, value
def compound(value: dict): return 10, value
def list_tag(element_type: int, values: list): return 9, (element_type, values)


def write_string(value: str) -> bytes:
    encoded = value.encode("utf-8")
    return struct.pack(">H", len(encoded)) + encoded


def write_payload(entry) -> bytes:
    kind, value = entry
    if kind == 1:
        return struct.pack(">b", value)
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


def material_reference():
    return compound({"type": string("ui_resource_material"),
                     "data": compound({"resourcePath": string(MATERIAL_PATH)})})


def render_settings():
    blend = compound({
        "srcColorFactor": string("SRC_ALPHA"),
        "blendFunc": string("ADD"),
        "enableBlend": byte(1),
        "srcAlphaFactor": string("ONE"),
        "dstColorFactor": string("ONE_MINUS_SRC_ALPHA"),
        "dstAlphaFactor": string("ZERO"),
    })
    slot = compound({"cull": byte(0), "blendMode": blend, "material": material_reference(),
                     "renderStateSource": string("MATERIAL"), "depthMask": byte(0), "depthTest": byte(1)})
    return compound({
        "cull": compound({"_enable": byte(0)}), "orderInLayer": integer(0),
        "customMask": compound({"_enable": byte(0)}), "compositeMode": string("INHERIT"),
        "layer": string("Translucent"), "useGPUInstance": byte(0),
        "vertexSortingMode": string("NONE"),
        "materials": compound({"payload": list_tag(10, [slot]), "uid": integer(1)}),
        "renderMode": string("Billboard"), "shade": byte(0), "useBlockUV": byte(0),
        "tangent": byte(0), "modelPivot": list_tag(5, [0.0, 0.0, 0.0]),
        "velocityScale": floating(0.0), "lengthScale": floating(1.0),
    })


def emitter(name: str, position, rate: float, lifetime: int, speed: float, size: float,
            color: int, radius: float, angle: float, orbit: float):
    transform = compound({
        "_childrenId": list_tag(8, []),
        "_parentId": string("00000000-0000-0000-0000-000000000000"),
        "localRotation": list_tag(5, [0.0, 0.0, 0.0, 1.0]),
        "localScale": list_tag(5, [1.0, 1.0, 1.0]),
        "id": string(str(uuid.uuid5(uuid.NAMESPACE_URL, "spd:" + name))),
        "localPosition": list_tag(5, list(position)),
    })
    config = compound({
        "duration": integer(90), "looping": byte(1),
        "startLifetime": number_function(lifetime, integer_value=True), "lifetimeMode": string("Once"),
        "startSpeed": number_function(speed), "startSize": number_function3(size, size, size),
        "startRotation": number_function3(0.0, 0.0, 0.0),
        "startColor": compound({"type": string("color"), "data": compound({"number": integer(color)})}),
        "simulationSpace": string("World"), "maxParticles": integer(256),
        "emission": compound({"emissionRate": number_function(rate)}),
        "shape": compound({"shape": compound({"type": string("cone"), "data": compound({
            "angle": floating(angle), "radius": floating(radius),
            "radiusThickness": floating(0.8), "arc": floating(360.0),
        })})}),
        "velocityOverLifetime": compound({
            "_enable": byte(1), "space": string("World"),
            "orbitalMode": string("AngularVelocity"),
            "orbital": number_function3(0.0, orbit, 0.0),
        }),
        "renderer": render_settings(),
    })
    data = compound({"transform": transform, "version": integer(2), "name": string(name), "config": config})
    return compound({"type": string("particle_emitter"), "data": data})


def make_fx(name: str, emitters: list) -> bytes:
    return gzip.compress(write_root({
        "version": integer(5), "fxData": compound({"fxObjects": list_tag(10, emitters)}),
    }), mtime=0)


def png_chunk(kind: bytes, content: bytes) -> bytes:
    body = kind + content
    return struct.pack(">I", len(content)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)


def particle_texture() -> bytes:
    size = 32
    rng = random.Random(84721)
    palette = ((73, 21, 58), (112, 27, 68), (153, 34, 77),
               (189, 48, 88), (225, 87, 105), (247, 139, 143))
    rows = bytearray()
    for y in range(size):
        rows.append(0)
        for x in range(size):
            dx = (x - 15.5) / 14.5
            dy = (y - 15.5) / 14.5
            radius = math.sqrt(dx * dx + dy * dy)
            if radius > 0.98 or rng.random() > 0.88 - max(0.0, radius - 0.55) * 0.7:
                rows.extend((0, 0, 0, 0))
                continue
            shade = min(len(palette) - 1, int((1.0 - radius) * (len(palette) - 1)))
            shade = max(0, min(len(palette) - 1, shade + rng.choice((-1, 0, 0, 1))))
            red, green, blue = palette[shade]
            alpha = rng.choice((150, 190, 225, 255))
            rows.extend((red, green, blue, alpha))
    header = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", header) + png_chunk(b"IDAT", zlib.compress(rows, 9)) + png_chunk(b"IEND", b"")


def texture_material() -> bytes:
    return gzip.compress(write_root({
        "type": string("material"),
        "data": compound({
            "type": string("texture"),
            "data": compound({
                "softParticles": compound({"_enable": byte(0)}),
                "hdrMode": string("ADDITIVE"),
                "pixelArt": compound({"_enable": byte(1), "bits": integer(32)}),
                "litParticles": compound({"intensity": floating(1.5), "_enable": byte(1)}),
                "discardThreshold": floating(0.04),
                "texture": string(TEXTURE),
                "hdr": compound({"color": list_tag(5, [0.2, 0.0, 0.04, 1.0])}),
            }),
        }),
    }), mtime=0)


def main() -> None:
    effect_dir = ASSETS / "spd/fx"
    material_dir = ASSETS / "photon_fx/material"
    texture_dir = ASSETS / "spd/textures/particle"
    for directory in (effect_dir, material_dir, texture_dir):
        directory.mkdir(parents=True, exist_ok=True)

    movement_emitters = [
        emitter("sickle_movement_plum", (0.12, 1.0, 0.0), 18, 16, 0.45, 0.16, 0xFFC72E71, 0.16, 155.0, 1.2),
        emitter("sickle_movement_flesh", (-0.1, 1.12, 0.0), 14, 18, 0.38, 0.18, 0xFFFF7584, 0.24, 165.0, 0.8),
        emitter("sickle_movement_specks", (0.0, 0.94, 0.0), 8, 11, 0.75, 0.08, 0xFF9B1D58, 0.12, 175.0, 1.6),
    ]
    flight_emitters = [
        emitter("sickle_flight_plum", (0.0, 0.0, 0.0), 25, 15, 0.35, 0.15, 0xFFCF326D, 0.16, 160.0, 2.4),
        emitter("sickle_flight_flesh", (0.0, 0.04, 0.0), 18, 17, 0.52, 0.17, 0xFFFF7884, 0.24, 170.0, 1.7),
        emitter("sickle_flight_sparks", (0.0, 0.0, 0.0), 7, 10, 1.0, 0.07, 0xFFFF244F, 0.08, 175.0, 3.0),
    ]

    (effect_dir / "bloodthirst_sickle_movement.fx").write_bytes(make_fx("bloodthirst_sickle_movement", movement_emitters))
    (effect_dir / "bloodthirst_sickle_flight.fx").write_bytes(make_fx("bloodthirst_sickle_flight", flight_emitters))
    (material_dir / "spd_bloodthirst_sickle.material.nbt").write_bytes(texture_material())
    (texture_dir / "bloodthirst_sickle_particle.png").write_bytes(particle_texture())


if __name__ == "__main__":
    main()
