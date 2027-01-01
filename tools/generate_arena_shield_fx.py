"""Photon draws a single projected shell, even when the viewer is inside it."""
from generate_newborn_cage_fx import byte, compound, emitter, save, string


if __name__ == "__main__":
    shell = emitter("verdigris_dome", [0, 0, 0], (.001, .001, 1), "arena_shield", lifetime=5)
    renderer = shell[1]["data"][1]["config"][1]["renderer"][1]
    renderer["cull"] = compound({"_enable": byte(0)})
    slot = renderer["materials"][1]["payload"][1][1][0][1]
    slot["material"] = compound({
        "type": string("custom_shader"),
        "data": compound({"shaderLocation": string("spd:arena_shield")}),
    })
    slot["blendMode"][1]["dstColorFactor"] = string("ONE")
    save("arena_shield", [shell])
