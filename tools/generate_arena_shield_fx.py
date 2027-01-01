"""Photon draws a single projected shell, even when the viewer is inside it."""
from generate_newborn_cage_fx import byte, compound, emitter, save, string


def projected_fx(name, emitter_name, lifetime, *, additive=True, size=.001, mode="Horizontal"):
    shell = emitter(emitter_name, [0, 0, 0], (size, size, 1), name, lifetime=lifetime, mode=mode)
    renderer = shell[1]["data"][1]["config"][1]["renderer"][1]
    renderer["cull"] = compound({"_enable": byte(0)})
    slot = renderer["materials"][1]["payload"][1][1][0][1]
    slot["material"] = compound({
        "type": string("custom_shader"),
        "data": compound({"shaderLocation": string(f"spd:{name}")}),
    })
    if additive:
        slot["blendMode"][1]["dstColorFactor"] = string("ONE")
    save(name, [shell])


if __name__ == "__main__":
    projected_fx("arena_shield", "verdigris_dome", 5)
    projected_fx("salt_shield", "crystal_facets", 24000)
    projected_fx("storm_vortex", "tempest_eye", 100000, additive=False)
    projected_fx("ball_lightning", "ion_filaments", 1000, size=6., mode="Billboard")
    projected_fx("acid_clouds", "sulfur_front", 24000, additive=False)
