---
title: Mechanics
navigation:
  title: Mechanics
---

# Mechanics

## SPD Difficulty

The mod has **its own difficulty**, unrelated to vanilla Peaceful/Easy/Normal/Hard: vanilla governs
spawning and hunger, SPD difficulty governs **how vicious the infection is**. It is stored **per world**,
in five tiers:

| Tier | Health / Damage | Natural spawns | Conversion cap | Fusion / evolve | Execute stare |
| --- | --- | --- | --- | --- | --- |
| Very Easy | x0.6 / x0.5 | x0.4 | off | 15% / 5 fusions | 3 s |
| A Bit Easy | x0.8 / x0.75 | x0.7 | 8 | 20% / 4 fusions | 4 s |
| Normal | x1 / x1 | x1 | 16 | 30% / 3 fusions | 5 s |
| A Bit Hard | x1.4 / x1.5 | x1 | 32 | 50% / 2 fusions | 7 s |
| Is This Even Meant For Humans? | x2.5 / x2.5 | x2 | 64 | 80% / 1 fusion | 10 s |

**Normal is deliberately identical to the pre-difficulty numbers**, so existing worlds keep their balance.

- Choose it under the **Game** tab when creating a world.
- Change it any time in game: /spd difficulty to read, /spd difficulty set <tier> to change (permission 2).

## Blood Rain

The Overworld grows its own **blood rain**, independent of vanilla weather.

- About one storm every twenty minutes, lasting 2-5 minutes; more likely during thunderstorms.
- Manual control: /spd weather bloodrain [seconds], /spd weather clear, /spd weather.
- The sky darkens to red, rain lashes down at an angle, fog closes in, and thunder rolls occasionally.
- **Infected terrain runs wild during blood rain**: Grudge Entangling Vines climb block by block,
  hateful grass spreads faster.

## World Infection Stages

World infection is stored in persistent world data. It has six forward-only stages; cleansing a local region never rolls the world back. Regional pressure, nodes, and ecology continue to change independently.

Use a **Resonance Probe** on infected terrain, an infected biome, or a Resonance Node to survey a 4x4 chunk region, add pressure, and record evidence. Run `/spd infection status` to see the current stage, surveyed regions, active nodes, evidence, and the next requirement.

| Stage | Name | How to advance |
| --- | --- | --- |
| I | Silent Deposit | Start here. Survey two different regions with the probe and witness one infected conversion. |
| II | Iron Whispers | Hit an infected mob as a player to record a conflict, then collect an echo sample with the probe. |
| III | Grudge Resonance | Place at least two Resonance Nodes; let linked regions reach 70% pressure and survey the link with the probe to trace migration. |
| IV | Liquid Migration | Survey both infected biomes, Grudge Grove and Abyssal Grudge Sea, and keep three Resonance Nodes active for a three-anchor network. |
| V | Blacktide Nest | With the three-anchor network established, crouch-use an active node with an empty hand to suppress it; put a Hatefire Core in the offhand and tune a node with the probe. |
| VI | Inverse Catastrophe | The finale starts and spawns the Inverse Catastrophe entity. The world never returns to an earlier stage. |

Each node adds 1% pressure to its region every 1,200 ticks; a region crossing 70% announces an infection warning. A quiet region with no nodes decays by at most 1% every 6,000 ticks. A Resonance Valve can draw or release up to 25% pressure between regions; releasing pressure during the finale records the pressure-routing outcome.

The finale records three possible outcomes: defeat the Inverse Catastrophe, stabilize the infection by suppressing a node with Purifying Water, or reroute pressure with the Resonance Valve. These are outcome records and do not rewind the world stage.

## Regional Ecology

The current ecology is derived from pressure and node count: **Trace** (below 25%), **Infected Bloom** (25% or at least one node), **Liquid Migration** (50% or at least two nodes), and **Blacktide Nest** (80% or at least three nodes). `/spd infection status` reports the ecology at the player's position.

## The Infection Chain

When a modded mob kills a **non-modded** creature (cow, sheep, villager...), the corpse grows an extra
**tier 1 Grudge Remains Crawler**.

- Too many crawlers in one area stops the conversion (cap scales with difficulty; Very Easy disables it).
- So do not leave livestock in infected ground: that is feeding the infection.

## Grudge Remains Crawler

A **reversed** infected: it never attacks. It flees anything not from this mod, and eats only corpses
and dropped items.

- Eating carrion raises its tier, up to **three** (scale 0.85 / 1.15 / 1.45).
- Two crawlers below the cap may **fuse** (tier does not matter): the result takes the higher tier +1.
- After enough fusions for the current difficulty it enters an **evolution wind-up**, then becomes a random
  "tier above" infected: Grievewraith, Crimson Ripper, Grudge Guardian or Abyssal Drowned.

::: tip
Crawlers are the infection's **next generation**. Every corpse you leave behind in infected ground
eventually becomes one.

## The Death-Interference Dreamer

The Grievewraith has dropped its old gaze, execution, domain, bone-pickup, and variant mechanics. It targets survival and adventure players directly and keeps attacking:

- About every 12 ticks it tries to blink behind the player and strike immediately; failed searches retry a few ticks later.
- When a player successfully hits it, it immediately tries to evade behind the attacker's flank. Destinations check collision, ground, hazards, and loaded chunks.
- It periodically moves nearby already-loaded infected mobs around the player as reinforcements. It never duplicates entities or force-loads chunks; reinforcements pursue for about 30 seconds, then return to their own AI.
- Every real hit from it adds one screen-interference strike. A red overlay and TV-like fault bars build up to 8 strikes; five seconds after the last hit they fade, and death, dimension change, or logout clears them.

The awakened form uses the same frantic combat logic at a larger scale and serves as the stage VI finale entity.
