# Incursion Protocol (Stages 1 and 2)

Fabric mod for Minecraft Java 1.21.11. All names and art are original.

**Status: not yet compiled or play-tested.** The first build may report errors. Send the log back and they can be fixed.

## Get the .jar with GitHub (nothing to install)
1. Create a free GitHub account and a new repository.
2. Unzip this project. On the repository page choose "uploading an existing file" and drag in everything inside the folder.
3. The `.github` folder is hidden on many computers and may be skipped. If so: "Add file" > "Create new file", name it `.github/workflows/build.yml`, and paste in the contents of that file.
4. Open the "Actions" tab and wait for "Build mod". Download `incursion-protocol-jar` from the finished run.
5. Unzip it. Use `incursion-protocol-0.1.0.jar` (not the `-sources` one).

Building on your own computer instead: install JDK 21 and Gradle 9.2 or newer, then run `gradle build`. The jar is in `build/libs`.

## Install
Install Fabric Loader for 1.21.11, then put this jar and Fabric API (the 1.21.11 version) in your `mods` folder.
Minecraft may warn about experimental settings because of the new dimensions. Try it on a new world first.

## Play
1. An incursion starts after 90 minutes of play, or with `/incursion start`. You get 30 minutes.
2. Mine **Antimatter Ore** (iron pickaxe or better, Y -64 to 16, newly generated chunks).
3. **Rift Jumper**: sneak + use picks an Earth, use jumps there, use again returns.
4. Stop it in one of two ways:
   * **Bomb:** jump to the incoming Earth, place the Incursion Bomb, right-click it with the Remote Detonator, leave, then use the detonator. That universe is destroyed.
   * **World Cannon:** build it on Earth Prime under open sky, load 4 Antimatter Cells, and after minute 25 right-click it with an empty hand. Both worlds survive.
5. Fail and both universes are lost: survival players on those two Earths die. Your save is not deleted.

## Recipes (rows top to bottom, `.` = empty)
I iron ingot, G glass, M raw antimatter, T TNT, C antimatter cell, R redstone, B stone button,
U copper ingot, D diamond, E ender pearl, O obsidian, K diamond block, F iron block

| Item | Row 1 | Row 2 | Row 3 |
|---|---|---|---|
| Antimatter Cell | I G I | G M G | I G I |
| Incursion Bomb | I T I | T C T | I T I |
| Remote Detonator | . R . | I B I | I R I |
| Rift Jumper | I U I | D E D | I R I |
| World Cannon | . O . | I K I | O F O |

## Testing commands (cheats on)
`/incursion start`, `/incursion skip 26` (opens the cannon window), `/incursion status`, `/incursion reset`

## Settings
`config/incursion.properties`: countdownMinutes, cannonReadyAfterMinutes, autoStartMinutes (0 = off), particles.

## Limits of this stage
* The alternate Earths differ in biomes and terrain style but share your world seed, and use vanilla mobs and structures.
* The planet is a screen overlay placed to the south and upward, not a true 3D sky object. It shows only when you can see sky.
* Antimatter has no processing machine yet; the cell is a crafting recipe.
* The World Cannon model is bigger than its one-block hitbox.

## Nexus events, agents and the Hollow
* Killing 10 creatures, or a boss, makes you wanted. Squads of agents arrive.
* Below half health, a hit from an agent captures you. First time: a headquarters cell. Second time: the Hollow.
* **Headquarters** repeats forever on four floors: cells, offices, archives, monitor rooms, armories, door chambers, atriums.
* The **Hollow** has dunes, broken towers, wrecked ships and the Null Maw.
* **Variance Pad** (armory chests or recipe) travels to headquarters and home. It does not work in the Hollow.
* **Salvage Pad** (needs a Salvage Core from a wreck) is the way out of the Hollow.
* **Prune Baton** erases ordinary creatures on hit.

| Item | Row 1 | Row 2 | Row 3 |
|---|---|---|---|
| Salvage Pad (I iron, R redstone, S salvage core, C copper) | I R I | R S R | I C I |
| Variance Pad (G glass, C cell, A gold, E eye of ender, R redstone) | G C G | A E A | A R A |
| Prune Baton (C cell, I iron, Z blaze rod) | . . C | . I . | Z . . |

## Ships, Earths, time and the end of time
* **Ship Kit**: place it, right-click to board. Look to steer, W/S thrust and brake, A/D strafe, space up, sprint down, sneak to leave. Climb past height 400 to reach space, then fly into a planet.
* Each alternate Earth has its own outposts and variants of you. An emerald turns a variant into an ally; defeated ones drop tokens.
* **Chrono Dial**: travel to the primordial age. Any kill there is a nexus event.
* **Officer Badge**: enlist at headquarters, then use it with tokens in your other hand to rank up.
* **End of time**: sneak and use the Variance Pad at headquarters (Field Agent), or sprint into the Null Maw.
* Cross the bridge to the World Tree. Killing the Keeper drops the World Heart and incursions come every 10 minutes. Use the heart on his statue to restore everything.
* Also: Reset Charge and Temporal Scanner.

Recipes for these are visible in the game files under `data/incursion/recipe`.

## Simpler than the original script, or missing
TemPad-style menu screen, TVA-style uniforms (armor), antimatter processing machine, interrogation and
security-checkpoint rooms, custom planet generation per Earth, cinematic animations.
