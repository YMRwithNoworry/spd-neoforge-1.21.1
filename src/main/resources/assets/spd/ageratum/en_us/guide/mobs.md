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

An eroded silverfish. It used to detonate nearby cysts when struck. It is now disabled: it no longer spawns, erodes stone, hatches cysts, or results from kill-conversion. A spawn egg or `/summon` still places one with plain silverfish behaviour.

## Advanced infected

### Crimson Ripper

- **25** health, **13** attack damage, 0.30 movement speed
- Its arm blades throw targets back roughly **5 blocks**
- Spits **Crimson Spit** at range; the glob hurts on landing too

### Grudge Guardian

The abyssal guard: heavy health and armor, knockback on hit. One of the more advanced infected.

### Grievewraith

The Death-Interference Dreamer only attacks survival and adventure players. Its old gaze, execution, domain, bone-pickup, and variant mechanics are gone.

- About every 12 ticks it tries to blink behind the player and strike immediately; failed searches retry a few ticks later.
- When a player lands a successful hit, it immediately attempts a safe flank evade, checking collision, ground, hazards, and loaded chunks.
- It randomly moves nearby already-loaded infected mobs around the player as reinforcements. It never duplicates entities or force-loads chunks; reinforcements pursue for about 30 seconds and then return to their own AI.
- Every real hit adds a screen-interference strike: a red overlay and TV-like fault bars build to 8 strikes. Five seconds after the last hit they fade; death, dimension change, or logout clears them.

The awakened form uses the same frantic AI at a larger scale and is the stage VI finale entity.
