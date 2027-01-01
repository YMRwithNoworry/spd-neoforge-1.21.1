"""Photon draws a single projected shell, even when the viewer is inside it."""
from generate_newborn_cage_fx import byte, compound, emitter, save, string


def shield(name, emitter_name, lifetime):
    shell = emitter(emitter_name, [0, 0, 0], (.001, .001, 1), name, lifetime=lifetime)
    renderer = shell[1]["data"][1]["config"][1]["renderer"][1]
    renderer["cull"] = compound({"_enable": byte(0)})
    slot = renderer["materials"][1]["payload"][1][1][0][1]
    slot["material"] = compound({
        "type": string("custom_shader"),
        "data": compound({"shaderLocation": string(f"spd:{name}")}),
    })
    slot["blendMode"][1]["dstColorFactor"] = string("ONE")
    save(name, [shell])


if __name__ == "__main__":
    shield("arena_shield", "verdigris_dome", 5)
    shield("salt_shield", "crystal_facets", 24000)
