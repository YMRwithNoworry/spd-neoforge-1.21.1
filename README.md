# SPD

A NeoForge mod project for Minecraft 1.21.1.

## Requirements

- Java 21
- Minecraft 1.21.1
- NeoForge 21.1.244

## Build

On Windows:

```shell
gradlew.bat build
```

The built mod JAR is written to `build/libs/`.

## Development

Import the Gradle project into IntelliJ IDEA, then use the generated client,
server, or data run configurations. You can also start the development client
from a terminal:

```shell
gradlew.bat runClient
```

## Infection Campaign

The world stores six persistent, forward-only infection stages. Use a Resonance
Probe on infected terrain or a node to survey it; `/spd infection status`
reports evidence, regional activity, and the next stage requirement.

1. **Silent Deposit** advances after surveying two regions and witnessing the
   first infected conversion.
2. **Iron Whispers** advances after an infected conflict is recorded and an
   echo sample is collected with the probe.
3. **Grudge Resonance** advances after activating two Resonance Nodes and
   tracing their migration pulse (pressure 70% with linked nodes).
4. **Liquid Migration** advances after surveying both infected biomes and
   recording three active anchors.
5. **Blacktide Nest** advances when the three-anchor network has been
   established, one node is suppressed, and a player tunes an active node with
   a Hatefire Core in the offhand.
6. **Inverse Catastrophe** is the persistent finale state.

Nodes add local pressure every 1,200 ticks. Crouch-use an active node to
suppress it; Purifying Water also lowers local pressure or suppresses a node.
Quiet regions slowly recover. Entity exposure and recent attacker memories are
stored per entity and decay over time.
