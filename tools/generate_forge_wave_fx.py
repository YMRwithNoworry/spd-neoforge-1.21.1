"""Bake the three heights of the mother furnace pressure front for Photon 2.2.9."""
from generate_newborn_cage_fx import byte, compound, emitter, save, string
from generate_grudge_fire_tornado_fx import floating


def wave_layer(name, height, color):
    # The bright edge is at UV radius .8; root scale is the gameplay radius in blocks.
    layer = emitter(name, [0, height, 0], (1.25, 1.25, 1), "forge_wave",
                    lifetime=80, color=color)
    renderer = layer[1]["data"][1]["config"][1]["renderer"][1]
    renderer["cull"] = compound({"_enable": byte(0)})
    slot = renderer["materials"][1]["payload"][1][1][0][1]
    slot["material"] = compound({
        "type": string("custom_shader"),
        "data": compound({"shaderLocation": string("spd:forge_wave")}),
    })
    slot["blendMode"][1]["dstColorFactor"] = string("ONE")
    return layer


def crest():
    layer = emitter("rising_cinders", [0, .46, 0], (.017, .93, 1), "forge_flare",
                    mode="VerticalBillboard", speed=2.8, radius=.985, rate=16, lifetime=6,
                    count=96, color=0xB0FFAC72)
    config = layer[1]["data"][1]["config"][1]
    config["shape"][1]["shape"][1]["data"][1]["radiusThickness"] = floating(.04)
    config["renderer"][1]["cull"] = compound({"_enable": byte(0)})
    return layer


if __name__ == "__main__":
    # Red vertex channel selects the continuous front, trailing filaments or airborne sparks.
    save("forge_wave", [
        wave_layer("molten_front", 0, 0xFFFFFFFF),
        wave_layer("fractured_wake", .38, 0xFF80FFFF),
        wave_layer("crown_shards", .92, 0xFF00FFFF),
        crest(),
    ])
