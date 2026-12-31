# Incursion Protocol (Forge 1.20.1)

Universes collide. Branches split off the sacred line. Stop it, or lose both.

## Install
1. Install **Minecraft 1.20.1** with **Forge 47.3.0 or newer** (Java 17).
2. Download `incursion-protocol-jar` from the newest green run on this repository's **Actions** page and unzip it.
3. Put `incursion-protocol-forge-1.20.1-1.0.0.jar` in your `mods` folder. No other mods are needed.
4. Make a **new world**. It will warn that the settings are experimental (custom dimensions).

## Getting started
- Mine **chronite** (common, Y -48 to 72) and **antimatter** (rare, deep). Recipes unlock in the recipe book.
- **Temporal Pad**: opens doors to the other Earths, the past, headquarters and the End of Time.
- **Ship Kit**: fly with WASD, Space and Sprint. Climb above Y 400 to reach space.
- **Stop an incursion**: an Incursion Bomb on the other Earth plus the Detonator, or a World Cannon on Earth Prime with 4 Antimatter Cells in the last five minutes.

## Nexus events and branches
Killing 10 mobs, killing a boss or a variant, changing the past, mining 16 ores on another Earth or staying there
10 minutes splits a new branch. A branch grows, turns red at 5 minutes and diverges at 10. Three diverged branches
start an incursion. Prune them with a Branch Pruner or Reset Charge near where they began, a Branch Stabilizer, or
from inside the branch. The Holo Monitor or Timeline Console shows the tree.

## Commands (cheats on)
`/incursion start`, `skip <minutes>`, `status`, `reset`, `branch`, `timeline`

## Settings
`config/incursion.properties`: countdown, cannon window, automatic incursions, branch timing.

## What is checked automatically
Each push builds the jar, starts a real server (loads every dimension, spawns every new creature, uses every new item,
runs an incursion and the branch system), then starts the game and takes screenshots. Logs and pictures are on the
`build-log` branch.

**Not checked:** how it plays. Combat balance, ship flight, the full story line, sound and multiplayer have not been
play-tested by a person.

## Not included
Alternate Earths use vanilla biomes and vanilla terrain with their own ores, outposts, variants and creatures.
Most headquarters computers are decoration. Names, art and music are original.

## Building
`python3 tools/gen_assets.py` (needs numpy, Pillow, ffmpeg) then `gradle build` with Gradle 8.8 and Java 17.
