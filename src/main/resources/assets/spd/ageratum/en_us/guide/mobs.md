---
title: Mobs
navigation:
  title: Mobs
---

# Mobs

The infection rewrites living things. These are the ones it has finished.

## Basic infected

### Mold Zombie

The baseline infected, a rot-corrupted zombie. Behaves like a vanilla zombie: it hunts anything not from this mod.

### Mold Husk

A skeletal infected that only appears in **hot, dry** biomes (desert, badlands, savanna). More fire-resistant.

### Abyssal Drowned

The underwater infected, found in the Abyssal Grudge Sea and other waters. Far worse in water than on land.

### Abyssal Eroded Silverfish (disabled)

An eroded silverfish. It used to **detonate nearby cysts** when struck, chaining across a whole wall. The creature is now **disabled by request**: it no longer spawns, no longer erodes stone, no longer hatches cysts, and no longer results from kill-conversion. A spawn egg or `/summon` still places one, but it is left with plain silverfish behaviour.

## Advanced infected

### Crimson Ripper

- **25** health, **13** attack damage, 0.30 movement speed
- Its arm blades throw targets back roughly **5 blocks**
- Spits **Crimson Spit** at range; the glob hurts on landing too

### Grudge Guardian

The abyssal guard: heavy health and armor, knockback on hit. One of the "tier above" infected.

### Grievewraith

The closest thing here to a hunter, and the only one that **actively, relentlessly and ever more furiously hunts you**.

- **It no longer needs you to look first** — it attacks players, villagers, animals, ordinary monsters and even
  other endermen; only spectators are exempt
- It keeps its own **hatred value**: it climbs slowly while it can see you, **spikes when you hit it (the more
  damage, the more hatred)**, and rises when creatures die nearby. Once raised it **does not decay for 15 seconds**,
  so **you cannot simply run away** — fleeing only stops the gain
- On finding you it **halts for 0.2–0.6 s**, turns its whole body to face you, then starts the chase — the lock-on is deliberate
- Close in but without an opening, it **faces you and trembles**, makes a low distorted sound, then suddenly teleports or swings
- **Five kinds of teleport**: cutting you off ahead (predicting your movement), flanking, backstabbing with an
  immediate hit, backing off after heavy damage, and a low-health encirclement. Every destination is safety-checked
- Below **30% health it enters a hatred frenzy**: faster, denser attacks, half the teleport cooldown, far more
  backstabs, and **it stops retreating** — the more hurt it is, the more it wants you dead
- Break eye contact and the timer resets, the red eyes dim, and you start over

::: warning
The duel gets **worse the longer it lasts**: erosion climbs up to level IV, draining health faster.
Either look away, or finish the stare in one go.
