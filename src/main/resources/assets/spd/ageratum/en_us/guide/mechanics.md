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
