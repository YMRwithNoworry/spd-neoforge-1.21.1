"""Generate the cloning chamber's Photon 3 emitters."""
import math
from generate_arena_shield_fx import projected_fx
from generate_newborn_cage_fx import emitter, save, save_material, texture


def light(x, y):
    distance = math.hypot(x - 31.5, y - 31.5) / 32
    core = max(0, 1 - distance * 3)
    return (round(30 + core * 208), round(144 + core * 110), 255,
            round(255 * max(0, 1 - distance) ** 2))


def glow(name, size, **settings):
    return emitter(name, [0, 0, 0], size, "clone_light", mode="Billboard", **settings)


if __name__ == "__main__":
    texture("clone_light", 64, 64, light)
    save_material("clone_light")
    projected_fx("chamber_shield", "induction_waves", 24000)
    save("chamber_core", [
        glow("plasma", (.54, .92, .54), lifetime=24000),
        emitter("flux", [0, -.68, 0], (.045, .105, .045), "clone_light",
                mode="VerticalBillboard", speed=.84, radius=.23, rate=.65, count=20, lifetime=30),
    ])
    save("clone_energy", [
        glow("ion_sphere", (.46, .46, .46), lifetime=220),
        glow("afterglow", (.17, .17, .17), count=8, lifetime=8, space="World"),
        glow("satellites", (.055, .055, .055), rate=2, radius=.18, speed=.25, count=12, lifetime=6),
    ])
