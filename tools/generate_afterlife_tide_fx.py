"""Generate two perspective tide sheets using Photon 2's custom shader material."""
from generate_newborn_cage_fx import byte, compound, emitter, save, string


def sheet(name, height, radius):
    obj = emitter(name, [0, height, 0], (radius, radius, 1), "afterlife_tide", lifetime=24000)
    renderer = obj[1]["data"][1]["config"][1]["renderer"][1]
    renderer["cull"] = compound({"_enable": byte(0)})
    slot = renderer["materials"][1]["payload"][1][1][0][1]
    slot["material"] = compound({
        "type": string("custom_shader"),
        "data": compound({"shaderLocation": string("spd:afterlife_tide")}),
    })
    slot["blendMode"][1]["dstColorFactor"] = string("ONE")
    return obj


if __name__ == "__main__":
    save("afterlife_tide", [sheet("undertow", -1.52, 64), sheet("inverted_surf", 3.9, 55)])
